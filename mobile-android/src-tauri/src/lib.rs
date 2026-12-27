use serde::{Deserialize, Serialize};
use std::{
    collections::{BTreeMap, BTreeSet, HashMap},
    path::PathBuf,
    sync::RwLock,
    time::{SystemTime, UNIX_EPOCH},
};
use tauri::{Manager, State};

const COMMANDMENTS_RAW: &str = include_str!("../../../data/commandments.json");

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CommandmentSeed {
    pub id: u32,
    pub arabic_ayah: String,
    pub text_ur: String,
    #[serde(default)]
    pub text_en: String,
    pub surah_ur: String,
    #[serde(default)]
    pub surah_en: String,
    pub ayah: String,
    pub reference_ur: String,
    #[serde(default)]
    pub reference_en: String,
    pub category: String,
    pub category_ur: String,
    pub moods: Vec<String>,
    pub bg_image: String,
}

#[derive(Debug, Clone, Serialize)]
pub struct CommandmentView {
    pub id: u32,
    pub arabic_ayah: String,
    pub text_ur: String,
    pub text_en: String,
    pub surah_ur: String,
    pub surah_en: String,
    pub ayah: String,
    pub reference_ur: String,
    pub reference_en: String,
    pub category: String,
    pub category_ur: String,
    pub moods: Vec<String>,
    pub bg_image: String,
    pub is_favorite: bool,
    pub is_read: bool,
    pub is_practiced: bool,
    pub note: String,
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
    bg_mode: String,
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

struct AppStore {
    commandments: Vec<CommandmentSeed>,
    user: RwLock<UserState>,
    state_path: PathBuf,
}

impl AppStore {
    fn new(state_path: PathBuf) -> Self {
        let commandments: Vec<CommandmentSeed> =
            serde_json::from_str(COMMANDMENTS_RAW).expect("valid embedded commandments.json");
        let user_state = std::fs::read_to_string(&state_path)
            .ok()
            .and_then(|raw| serde_json::from_str::<UserState>(&raw).ok())
            .unwrap_or_default();
        Self {
            commandments,
            user: RwLock::new(user_state),
            state_path,
        }
    }

    fn persist(&self, state: &UserState) {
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

#[derive(Serialize)]
struct SaveNoteResponse {
    id: u32,
    note: String,
    notes_count: usize,
}

#[derive(Serialize)]
struct ProgressResponse {
    id: u32,
    read_count: usize,
    last_viewed_id: u32,
}

#[derive(Deserialize)]
struct PreferencesInput {
    background: Option<String>,
    bg_mode: Option<String>,
    show_arabic: Option<bool>,
}

#[derive(Serialize)]
struct PreferencesResponse {
    background: String,
    bg_mode: String,
    show_arabic: bool,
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

#[tauri::command]
fn get_commandments(store: State<'_, AppStore>) -> Result<Vec<CommandmentView>, String> {
    let user = store.user.read().map_err(|_| "lock poisoned".to_string())?;
    Ok(store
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
        .collect())
}

#[tauri::command]
fn toggle_favorite(store: State<'_, AppStore>, id: u32) -> Result<ToggleFavoriteResponse, String> {
    let mut user = store.user.write().map_err(|_| "lock poisoned".to_string())?;
    user.active_days.insert(today_epoch_day());
    let is_fav = if user.favorites.contains(&id) {
        user.favorites.remove(&id);
        false
    } else {
        user.favorites.insert(id);
        true
    };
    let count = user.favorites.len();
    store.persist(&user);
    Ok(ToggleFavoriteResponse {
        id,
        is_favorite: is_fav,
        favorites_count: count,
    })
}

#[tauri::command]
fn toggle_practiced(
    store: State<'_, AppStore>,
    id: u32,
) -> Result<TogglePracticedResponse, String> {
    let mut user = store.user.write().map_err(|_| "lock poisoned".to_string())?;
    user.active_days.insert(today_epoch_day());
    let is_prac = if user.practiced_ids.contains(&id) {
        user.practiced_ids.remove(&id);
        false
    } else {
        user.practiced_ids.insert(id);
        true
    };
    let count = user.practiced_ids.len();
    store.persist(&user);
    Ok(TogglePracticedResponse {
        id,
        is_practiced: is_prac,
        practiced_count: count,
    })
}

#[tauri::command]
fn save_note(
    store: State<'_, AppStore>,
    id: u32,
    note: String,
) -> Result<SaveNoteResponse, String> {
    let mut user = store.user.write().map_err(|_| "lock poisoned".to_string())?;
    user.active_days.insert(today_epoch_day());
    let trimmed = note.trim().to_string();
    if trimmed.is_empty() {
        user.notes.remove(&id);
    } else {
        user.notes.insert(id, trimmed.clone());
    }
    let notes_count = user.notes.len();
    store.persist(&user);
    Ok(SaveNoteResponse {
        id,
        note: trimmed,
        notes_count,
    })
}

#[tauri::command]
fn mark_progress(store: State<'_, AppStore>, id: u32) -> Result<ProgressResponse, String> {
    let mut user = store.user.write().map_err(|_| "lock poisoned".to_string())?;
    user.active_days.insert(today_epoch_day());
    user.read_ids.insert(id);
    user.last_viewed_id = id;
    let read_count = user.read_ids.len();
    store.persist(&user);
    Ok(ProgressResponse {
        id,
        read_count,
        last_viewed_id: id,
    })
}

#[tauri::command]
fn save_preferences(
    store: State<'_, AppStore>,
    prefs: PreferencesInput,
) -> Result<PreferencesResponse, String> {
    let mut user = store.user.write().map_err(|_| "lock poisoned".to_string())?;
    if let Some(bg) = prefs.background {
        user.background = bg;
    }
    if let Some(mode) = prefs.bg_mode {
        if mode == "per_commandment" || mode == "fixed" {
            user.bg_mode = mode;
        }
    }
    if let Some(sa) = prefs.show_arabic {
        user.show_arabic = sa;
    }
    let resp = PreferencesResponse {
        background: user.background.clone(),
        bg_mode: user.bg_mode.clone(),
        show_arabic: user.show_arabic,
    };
    store.persist(&user);
    Ok(resp)
}

#[tauri::command]
fn get_stats(store: State<'_, AppStore>) -> Result<StatsResponse, String> {
    let user = store.user.read().map_err(|_| "lock poisoned".to_string())?;
    let total = store.commandments.len();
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

    for c in store.commandments.iter() {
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

    Ok(StatsResponse {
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

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let data_dir = app
                .path()
                .app_data_dir()
                .unwrap_or_else(|_| PathBuf::from("."));
            let store = AppStore::new(data_dir.join("aab_e_hayat_state.json"));
            app.manage(store);
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            get_commandments,
            get_stats,
            toggle_favorite,
            toggle_practiced,
            save_note,
            mark_progress,
            save_preferences
        ])
        .run(tauri::generate_context!())
        .expect("Aab-e-Hayat startup failed");
}
