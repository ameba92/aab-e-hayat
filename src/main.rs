use axum::{
    extract::{Path, State},
    http::StatusCode,
    response::IntoResponse,
    routing::{get, post},
    Json, Router,
};
use serde::{Deserialize, Serialize};
use std::{
    collections::{BTreeMap, BTreeSet, HashMap},
    net::SocketAddr,
    path::PathBuf,
    sync::Arc,
    time::{SystemTime, UNIX_EPOCH},
};
use tokio::sync::RwLock;
use tower_http::{
    cors::CorsLayer,
    services::{ServeDir, ServeFile},
};

const COMMANDMENTS_RAW: &str = include_str!("../data/commandments.json");

#[derive(Debug, Clone, Serialize, Deserialize)]
struct CommandmentSeed {
    id: u32,
    arabic_ayah: String,
    text_ur: String,
    #[serde(default)]
    text_en: String,
    surah_ur: String,
    #[serde(default)]
    surah_en: String,
    ayah: String,
    reference_ur: String,
    #[serde(default)]
    reference_en: String,
    category: String,
    category_ur: String,
    moods: Vec<String>,
    bg_image: String,
}

#[derive(Debug, Clone, Serialize)]
struct CommandmentView {
    id: u32,
    arabic_ayah: String,
    text_ur: String,
    text_en: String,
    surah_ur: String,
    surah_en: String,
    ayah: String,
    reference_ur: String,
    reference_en: String,
    category: String,
    category_ur: String,
    moods: Vec<String>,
    bg_image: String,
    is_favorite: bool,
    is_read: bool,
    is_practiced: bool,
    note: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
struct UserState {
    favorites: BTreeSet<u32>,
    read_ids: BTreeSet<u32>,
    practiced_ids: BTreeSet<u32>,
    notes: BTreeMap<u32, String>,
    last_viewed_id: u32,
    background: String,
    bg_mode: String, // "per_commandment" | "fixed"
    show_arabic: bool,
    active_days: BTreeSet<u64>,
}

impl Default for UserState {
    fn default() -> Self {
        let mut read_ids = BTreeSet::new();
        read_ids.insert(1);
        let mut active_days = BTreeSet::new();
        active_days.insert(today_epoch_day());
        Self {
            favorites: BTreeSet::new(),
            read_ids,
            practiced_ids: BTreeSet::new(),
            notes: BTreeMap::new(),
            last_viewed_id: 1,
            background: "bg-emerald-sanctuary.jpg".to_string(),
            bg_mode: "per_commandment".to_string(),
            show_arabic: false,
            active_days,
        }
    }
}

fn today_epoch_day() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() / 86_400)
        .unwrap_or(20_000)
}

fn compute_streak(days: &BTreeSet<u64>) -> u32 {
    if days.is_empty() {
        return 0;
    }
    let today = today_epoch_day();
    let mut cursor = if days.contains(&today) {
        today
    } else if today > 0 && days.contains(&(today - 1)) {
        today - 1
    } else {
        return 0;
    };
    let mut streak = 0u32;
    while days.contains(&cursor) {
        streak += 1;
        if cursor == 0 {
            break;
        }
        cursor -= 1;
    }
    streak
}

fn daily_commandment_id(total: usize) -> u32 {
    if total == 0 {
        return 1;
    }
    ((today_epoch_day() % total as u64) + 1) as u32
}

#[derive(Clone)]
struct AppState {
    commandments: Arc<Vec<CommandmentSeed>>,
    user: Arc<RwLock<UserState>>,
    state_path: PathBuf,
}

impl AppState {
    fn load(state_path: PathBuf) -> Self {
        let commandments: Vec<CommandmentSeed> =
            serde_json::from_str(COMMANDMENTS_RAW).expect("valid embedded commandments.json");

        let user_state = std::fs::read_to_string(&state_path)
            .ok()
            .and_then(|raw| serde_json::from_str::<UserState>(&raw).ok())
            .unwrap_or_default();

        Self {
            commandments: Arc::new(commandments),
            user: Arc::new(RwLock::new(user_state)),
            state_path,
        }
    }

    async fn persist(&self, state: &UserState) {
        if let Some(parent) = self.state_path.parent() {
            let _ = std::fs::create_dir_all(parent);
        }
        if let Ok(json) = serde_json::to_string_pretty(state) {
            let _ = std::fs::write(&self.state_path, json);
        }
    }
}

#[derive(Serialize)]
struct ToggleFavoriteResponse {
    id: u32,
    is_favorite: bool,
    favorites_count: usize,
}

#[derive(Serialize)]
struct TogglePracticedResponse {
    id: u32,
    is_practiced: bool,
    practiced_count: usize,
}

#[derive(Deserialize)]
struct SaveNoteRequest {
    note: String,
}

#[derive(Serialize)]
struct ProgressResponse {
    id: u32,
    read_count: usize,
    last_viewed_id: u32,
}

#[derive(Deserialize)]
struct PreferencesRequest {
    background: Option<String>,
    bg_mode: Option<String>,
    show_arabic: Option<bool>,
}

#[derive(Serialize)]
struct CategoryStat {
    key: String,
    label_ur: String,
    count: usize,
    favorites_count: usize,
    read_count: usize,
    practiced_count: usize,
}

#[derive(Serialize)]
struct SurahStat {
    surah_ur: String,
    count: usize,
}

#[derive(Serialize)]
struct StatsResponse {
    total: usize,
    favorites_count: usize,
    read_count: usize,
    practiced_count: usize,
    notes_count: usize,
    completion_pct: u32,
    streak_days: u32,
    daily_id: u32,
    last_viewed_id: u32,
    background: String,
    bg_mode: String,
    show_arabic: bool,
    categories: Vec<CategoryStat>,
    top_surahs: Vec<SurahStat>,
}

async fn list_commandments(State(app): State<AppState>) -> Json<Vec<CommandmentView>> {
    let user = app.user.read().await;
    let items = app
        .commandments
        .iter()
        .map(|c| CommandmentView {
            id: c.id,
            arabic_ayah: c.arabic_ayah.clone(),
            text_ur: c.text_ur.clone(),
            text_en: c.text_en.clone(),
            surah_ur: c.surah_ur.clone(),
            surah_en: c.surah_en.clone(),
            ayah: c.ayah.clone(),
            reference_ur: c.reference_ur.clone(),
            reference_en: c.reference_en.clone(),
            category: c.category.clone(),
            category_ur: c.category_ur.clone(),
            moods: c.moods.clone(),
            bg_image: c.bg_image.clone(),
            is_favorite: user.favorites.contains(&c.id),
            is_read: user.read_ids.contains(&c.id),
            is_practiced: user.practiced_ids.contains(&c.id),
            note: user.notes.get(&c.id).cloned().unwrap_or_default(),
        })
        .collect();
    Json(items)
}

async fn get_commandment(State(app): State<AppState>, Path(id): Path<u32>) -> impl IntoResponse {
    let Some(c) = app.commandments.iter().find(|item| item.id == id) else {
        return (
            StatusCode::NOT_FOUND,
            Json(serde_json::json!({"error": "Not found"})),
        )
            .into_response();
    };
    let user = app.user.read().await;
    Json(CommandmentView {
        id: c.id,
        arabic_ayah: c.arabic_ayah.clone(),
        text_ur: c.text_ur.clone(),
        text_en: c.text_en.clone(),
        surah_ur: c.surah_ur.clone(),
        surah_en: c.surah_en.clone(),
        ayah: c.ayah.clone(),
        reference_ur: c.reference_ur.clone(),
        reference_en: c.reference_en.clone(),
        category: c.category.clone(),
        category_ur: c.category_ur.clone(),
        moods: c.moods.clone(),
        bg_image: c.bg_image.clone(),
        is_favorite: user.favorites.contains(&c.id),
        is_read: user.read_ids.contains(&c.id),
        is_practiced: user.practiced_ids.contains(&c.id),
        note: user.notes.get(&c.id).cloned().unwrap_or_default(),
    })
    .into_response()
}

async fn toggle_favorite(State(app): State<AppState>, Path(id): Path<u32>) -> impl IntoResponse {
    if !app.commandments.iter().any(|c| c.id == id) {
        return (
            StatusCode::NOT_FOUND,
            Json(serde_json::json!({"error": "Not found"})),
        )
            .into_response();
    }

    let snapshot = {
        let mut user = app.user.write().await;
        user.active_days.insert(today_epoch_day());
        let is_fav = if user.favorites.contains(&id) {
            user.favorites.remove(&id);
            false
        } else {
            user.favorites.insert(id);
            true
        };
        let snap = user.clone();
        drop(user);
        app.persist(&snap).await;
        (is_fav, snap.favorites.len())
    };

    Json(ToggleFavoriteResponse {
        id,
        is_favorite: snapshot.0,
        favorites_count: snapshot.1,
    })
    .into_response()
}

async fn toggle_practiced(State(app): State<AppState>, Path(id): Path<u32>) -> impl IntoResponse {
    if !app.commandments.iter().any(|c| c.id == id) {
        return (
            StatusCode::NOT_FOUND,
            Json(serde_json::json!({"error": "Not found"})),
        )
            .into_response();
    }

    let snapshot = {
        let mut user = app.user.write().await;
        user.active_days.insert(today_epoch_day());
        let is_prac = if user.practiced_ids.contains(&id) {
            user.practiced_ids.remove(&id);
            false
        } else {
            user.practiced_ids.insert(id);
            true
        };
        let snap = user.clone();
        drop(user);
        app.persist(&snap).await;
        (is_prac, snap.practiced_ids.len())
    };

    Json(TogglePracticedResponse {
        id,
        is_practiced: snapshot.0,
        practiced_count: snapshot.1,
    })
    .into_response()
}

async fn save_note(
    State(app): State<AppState>,
    Path(id): Path<u32>,
    Json(payload): Json<SaveNoteRequest>,
) -> impl IntoResponse {
    if !app.commandments.iter().any(|c| c.id == id) {
        return (
            StatusCode::NOT_FOUND,
            Json(serde_json::json!({"error": "Not found"})),
        )
            .into_response();
    }
    let trimmed = payload.note.trim().to_string();
    let snap = {
        let mut user = app.user.write().await;
        user.active_days.insert(today_epoch_day());
        if trimmed.is_empty() {
            user.notes.remove(&id);
        } else {
            user.notes.insert(id, trimmed.clone());
        }
        let snap = user.clone();
        drop(user);
        app.persist(&snap).await;
        snap
    };
    Json(serde_json::json!({
        "id": id,
        "note": trimmed,
        "notes_count": snap.notes.len()
    }))
    .into_response()
}

async fn mark_progress(State(app): State<AppState>, Path(id): Path<u32>) -> impl IntoResponse {
    if !app.commandments.iter().any(|c| c.id == id) {
        return (
            StatusCode::NOT_FOUND,
            Json(serde_json::json!({"error": "Not found"})),
        )
            .into_response();
    }

    let snap = {
        let mut user = app.user.write().await;
        user.active_days.insert(today_epoch_day());
        user.read_ids.insert(id);
        user.last_viewed_id = id;
        let snap = user.clone();
        drop(user);
        app.persist(&snap).await;
        snap
    };

    Json(ProgressResponse {
        id,
        read_count: snap.read_ids.len(),
        last_viewed_id: snap.last_viewed_id,
    })
    .into_response()
}

async fn update_preferences(
    State(app): State<AppState>,
    Json(payload): Json<PreferencesRequest>,
) -> impl IntoResponse {
    let snap = {
        let mut user = app.user.write().await;
        if let Some(bg) = payload.background {
            user.background = bg;
        }
        if let Some(mode) = payload.bg_mode {
            if mode == "per_commandment" || mode == "fixed" {
                user.bg_mode = mode;
            }
        }
        if let Some(show_arabic) = payload.show_arabic {
            user.show_arabic = show_arabic;
        }
        let snap = user.clone();
        drop(user);
        app.persist(&snap).await;
        snap
    };

    Json(serde_json::json!({
        "background": snap.background,
        "bg_mode": snap.bg_mode,
        "show_arabic": snap.show_arabic
    }))
    .into_response()
}

async fn get_stats(State(app): State<AppState>) -> Json<StatsResponse> {
    let user = app.user.read().await;
    let total = app.commandments.len();
    let favorites_count = user.favorites.len();
    let read_count = user.read_ids.len();
    let practiced_count = user.practiced_ids.len();
    let notes_count = user.notes.len();
    let completion_pct = if total == 0 {
        0
    } else {
        ((read_count as f64 / total as f64) * 100.0).round() as u32
    };

    let mut cat_map: HashMap<String, CategoryStat> = HashMap::new();
    let mut surah_map: HashMap<String, usize> = HashMap::new();

    for c in app.commandments.iter() {
        let entry = cat_map.entry(c.category.clone()).or_insert(CategoryStat {
            key: c.category.clone(),
            label_ur: c.category_ur.clone(),
            count: 0,
            favorites_count: 0,
            read_count: 0,
            practiced_count: 0,
        });
        entry.count += 1;
        if user.favorites.contains(&c.id) {
            entry.favorites_count += 1;
        }
        if user.read_ids.contains(&c.id) {
            entry.read_count += 1;
        }
        if user.practiced_ids.contains(&c.id) {
            entry.practiced_count += 1;
        }
        *surah_map.entry(c.surah_ur.clone()).or_insert(0) += 1;
    }

    let mut categories: Vec<CategoryStat> = cat_map.into_values().collect();
    categories.sort_by(|a, b| b.count.cmp(&a.count).then_with(|| a.key.cmp(&b.key)));

    let mut top_surahs: Vec<SurahStat> = surah_map
        .into_iter()
        .map(|(surah_ur, count)| SurahStat { surah_ur, count })
        .collect();
    top_surahs.sort_by(|a, b| b.count.cmp(&a.count).then_with(|| a.surah_ur.cmp(&b.surah_ur)));
    top_surahs.truncate(8);

    Json(StatsResponse {
        total,
        favorites_count,
        read_count,
        practiced_count,
        notes_count,
        completion_pct,
        streak_days: compute_streak(&user.active_days),
        daily_id: daily_commandment_id(total),
        last_viewed_id: user.last_viewed_id,
        background: user.background.clone(),
        bg_mode: user.bg_mode.clone(),
        show_arabic: user.show_arabic,
        categories,
        top_surahs,
    })
}

fn build_router(state: AppState, dist_dir: PathBuf) -> Router {
    let index_file = dist_dir.join("index.html");
    let static_service = ServeDir::new(dist_dir).not_found_service(ServeFile::new(index_file));

    Router::new()
        .route("/api/commandments", get(list_commandments))
        .route("/api/commandments/{id}", get(get_commandment))
        .route("/api/favorites/{id}/toggle", post(toggle_favorite))
        .route("/api/practiced/{id}/toggle", post(toggle_practiced))
        .route("/api/notes/{id}", post(save_note))
        .route("/api/progress/{id}", post(mark_progress))
        .route("/api/preferences", post(update_preferences))
        .route("/api/stats", get(get_stats))
        .fallback_service(static_service)
        .layer(CorsLayer::permissive())
        .with_state(state)
}

#[tokio::main]
async fn main() {
    let port: u16 = std::env::var("PORT")
        .ok()
        .and_then(|v| v.parse().ok())
        .unwrap_or(3080);

    let state_path = PathBuf::from("data/user_state.json");
    let dist_dir = PathBuf::from("frontend/dist");
    let app_state = AppState::load(state_path);
    let app = build_router(app_state, dist_dir);

    let addr = SocketAddr::from(([127, 0, 0, 1], port));
    println!("Aab-e-Hayat (احکامِ قرآن 100) server running at http://{}", addr);

    let listener = tokio::net::TcpListener::bind(addr)
        .await
        .expect("failed to bind TCP listener");
    axum::serve(listener, app)
        .await
        .expect("server exited unexpectedly");
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn loads_all_100_enriched_commandments() {
        let items: Vec<CommandmentSeed> =
            serde_json::from_str(COMMANDMENTS_RAW).expect("parse commandments");
        assert_eq!(items.len(), 100);
        assert!(items.iter().all(|c| !c.arabic_ayah.is_empty()));
        assert!(items.iter().all(|c| !c.bg_image.is_empty()));
        assert!(items.iter().all(|c| !c.moods.is_empty()));
    }
}
