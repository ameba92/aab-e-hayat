<div align="center">

<img src="docs/screenshots/app-icon.png" alt="Aab-e-Hayat App Icon" width="136" />

# آبِ حیات — Aab-e-Hayat
### **احکامِ قرآن 100** • *100 Direct Quranic Commandments in Urdu*

**A 100% offline-first Rust + Tauri v2 + Vue 3 + PrimeVue 4 Android & Web Spiritual Companion**

[![Status](https://img.shields.io/badge/Release-v2.1.0--beta-D4AF37?style=flat-square)](https://github.com/ameba92/aab-e-hayat/releases/tag/v2.1.0-beta)
[![Rust](https://img.shields.io/badge/Rust-1.96%2B-orange?logo=rust&style=flat-square)](https://www.rust-lang.org/)
[![Tauri v2](https://img.shields.io/badge/Tauri-v2%20Android-24C8DB?logo=tauri&style=flat-square)](https://v2.tauri.app/)
[![Vue 3](https://img.shields.io/badge/Vue-3.5-4FC08D?logo=vuedotjs&style=flat-square)](https://vuejs.org/)
[![PrimeVue 4](https://img.shields.io/badge/PrimeVue-4%20Aura-10B981&style=flat-square)](https://primevue.org/)
[![Android](https://img.shields.io/badge/Android-API%2024%2B%20ARM64-3DDC84?logo=android&style=flat-square)](https://developer.android.com/)

> **Public Beta Notice (`v2.0.0-beta`):** Aab-e-Hayat is currently in **Android Beta Testing**. Feedback, bug reports, and feature suggestions are warmly welcomed via GitHub Issues!

</div>

---

## 📖 Introduction

**آبِ حیات (Aab-e-Hayat — احکامِ قرآن 100)** brings together **100 essential, actionable commandments from the Holy Quran** in clear, refined **Urdu Nastaliq** alongside verified Surah & Ayah references and optional Quranic Arabic highlights — crafted into a tranquil, distraction-free mobile & desktop experience.

Built with **Rust** at its core (embedded inside the Android APK via **Tauri v2** and runnable locally as a standalone **Axum** web server), the app operates **100% offline** with zero ads, zero tracking, and zero external backend requirements.

---

## 📣 Beta Launch Posters (Facebook & WhatsApp)

<p align="center">
  <img src="docs/screenshots/poster-facebook-beta.png" alt="Aab-e-Hayat Beta Facebook Announcement Poster" width="48%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/poster-whatsapp-beta.png" alt="Aab-e-Hayat Beta WhatsApp Status Poster" width="34%" />
</p>

---

## 🎨 Visual Atmosphere Showcase

Every single commandment (`#1` through `#100`) features its own **thematically matched, unique WebP background** (`bg-001.webp` – `bg-100.webp`) alongside three curated Sanctuary themes:

<p align="center">
  <img src="docs/screenshots/theme-emerald-sanctuary.jpg" alt="Emerald Sanctuary Theme" width="31%" />
  <img src="docs/screenshots/theme-fajr-courtyard.jpg" alt="Fajr Courtyard Theme" width="31%" />
  <img src="docs/screenshots/theme-ottoman-night.jpg" alt="Ottoman Night Theme" width="31%" />
</p>

---

## ✨ Key Features

### 1. احکام — One Commandment Per Page (Swipe Reader)
- **Single-Viewport Mobile Design:** Smooth left/right touch swipe physics, visible **`اگلا حکم`** / **`پچھلا حکم`** navigation buttons, and instant jump (`#1`–`#100`) or random shuffle (`R`).
- **100 Unique Backgrounds:** Each commandment loads its own vibrant, context-matched background image with automatic neighbor preloading.
- **Optional Arabic Ayah Highlight (`عربی`):** Cleanly disabled by default for uncluttered Urdu reading, with a 1-tap toggle to display the Quranic Arabic phrase in calligraphic **Amiri** script.
- **Practice Tracker (`آج عمل کیا`) & Private Notes (`ذاتی نوٹ`):** Mark commandments you practiced today and jot private Urdu/English reflections persisted natively on-device.

### 2. شیئر اسٹوڈیو — Calligraphic Poster & Social Media Share Studio
- Renders crisp **1080×1920 Story (9:16)** and **1080×1080 Square (1:1)** PNG posters on-device featuring:
  - The commandment's unique background artwork & double antique-gold frame
  - Bismillah, **Arabic Ayah**, **Urdu Nastaliq Commandment**, and **Surah/Ayah Reference**
  - Dedicated **bottom-left `Aab-e-Hayat • آبِ حیات | احکامِ قرآن 100` watermark** with app icon
- **Native Android `FileProvider` Share Bridge (`MainActivity.kt`):** Shares **both the PNG poster AND the Urdu + Arabic text caption together** directly to **WhatsApp, Instagram, Facebook, Telegram, X**, or the Android system share sheet.

### 3. نماز، رمضان اور تسبیح — Offline Namaz, Custom Real Azan, Ramadan & Digital Tasbeeh
- **Offline Astronomical Solar Calculation:** Computes accurate Fajr, Sunrise, Dhuhr, Asr, Maghrib, and Isha timings with a live next-prayer countdown timer.
- **Custom Real Offline Azan Audio:** Choose between bundled offline **Makkah**, **Madinah**, **Sheikh Mishary Alafasy**, or system alarm sounds with live in-app preview.
- **Flexible Location:** Supports **Auto GPS**, **45+ built-in cities**, and **manual Latitude/Longitude + UTC Offset**; Karachi / MWL / Umm al-Qura / ISNA / Egypt methods & Hanafi / Shafi'i Asr.
- **Reliable Native Alarms (`AlarmManager.setAlarmClock`):** Per-prayer alarm toggles, configurable lead time (`0 / 5 / 10 / 15` mins), automatic reboot restoration (`BootCompletedReceiver.kt`), and a **5-Second Real Azan Alarm Test**.
- **Ramadan Sehri & Iftar Mode (`رمضان سحر/افطار`):** Live Sehri/Iftar countdown with Arabic & Urdu Sehri/Iftar Duas.
- **Digital Tasbeeh Companion (`تسبیح کاؤنٹر`):** 6 Zikr presets (`33`/`34`/`100`), radial SVG progress tap-ring, haptic pulse per bead, celebratory completion pulse, optional click tone, and persistent cycle/total counters.

### 4. Android Home Screen Widget, Offline Fonts & Audio Narration
- **4×2 Android Home Screen Widget (`AabEHayatWidgetProvider.kt`):** Glanceable emerald & gold widget displaying today's **حکمِ روز** and the next Namaz time right on your home screen.
- **100% Offline Calligraphic Fonts:** Bundled local `.woff2` **Noto Nastaliq Urdu**, **Amiri**, and **Noto Naskh Arabic** fonts (`672 KB`) — renders identically in airplane mode.
- **Audio Urdu / Arabic Narration:** Tap the speaker button on any commandment to hear Urdu narration (and optional Arabic Ayah) via Android's native `TextToSpeech` engine.

### 4. قبلہ — True-North Native Android Qibla Compass (`QiblaSensorManager.kt`)
- **Native Hardware-Fused Sensor (`TYPE_ROTATION_VECTOR` + Magnetometer fallback):** Replaces unreliable WebView orientation events with Android's native `SensorManager`, tilt-compensation, circular low-pass smoothing, and **`GeomagneticField` True-North magnetic declination correction**.
- **Real-Time Calibration & Visual Sun Cross-Check:** Displays magnetometer accuracy status (with Figure-8 interference alert), live **daytime Sun azimuth marker (`☀`)** on the dial for instant sky verification, and a 1-tap **Google Qibla AR** check.
- **Native Android GPS (`LocationManager`):** Reliable 1-tap GPS fix for both Qibla and Namaz timings.

### 5. ڈیش بورڈ و پسندیدہ — Custom PrimeVue 4 Dashboard & Favorites
- **Top 4 Clickable KPI Cards:** Favorites count, Practiced count, Studied/Notes count, and radial completion `Knob` + daily reflection streak (`مسلسل دن`).
- **8 Mood / Situation Finder Chips (`آج کی کیفیت`):** Jump directly to curated Quranic decks for *غصہ و صبر*, *مایوسی و امید*, *والدین و خاندان*, *رزق و معاملات*, *معاشرہ و صلح*, *حق و انصاف*, *پاکیزگی و اخلاق*, and *ایمان و حکمت*.
- **Favorites Collection (`پسندیدہ`):** Searchable favorites gallery with per-card background artwork, one-tap Share, and **Favorites-Only Swipe Mode**.

---

## 🏗️ Architecture

```
quran-100-ahkam/
├── data/
│   └── commandments.json         # All 100 Urdu commandments, Arabic ayahs, moods, references
├── src/
│   └── main.rs                   # Standalone Rust Axum web server (desktop/browser mode)
├── frontend/                     # Vue 3 + PrimeVue 4 (Custom Emerald & Gold Aura preset)
│   ├── public/backgrounds/cards/ # 100 unique compressed WebP backgrounds (bg-001..bg-100)
│   └── src/
│       ├── api.js                # Dual-mode bridge (Tauri IPC on Android / HTTP on Web)
│       ├── utils/prayerTimes.js  # Offline astronomical Namaz & Qibla math engine
│       └── components/
│           ├── SwipeReader.vue
│           ├── ShareStudioDialog.vue
│           ├── PrayerTimesView.vue
│           ├── QiblaView.vue
│           ├── DashboardView.vue
│           └── FavoritesView.vue
├── mobile-android/               # Tauri v2 Android project
│   └── src-tauri/
│       ├── src/lib.rs            # Offline Rust IPC backend + native on-device persistence
│       └── gen/android/.../
│           ├── MainActivity.kt         # System insets, back handler, FileProvider Share bridge
│           ├── PrayerAlarmReceiver.kt  # Exact AlarmManager.setAlarmClock notifications
│           └── BootCompletedReceiver.kt # Restores daily alarms after phone reboot
└── scripts/
    └── build_100_backgrounds.py  # WebP background & Android adaptive icon pipeline
```

---

## 🚀 Installation & Build Guide

### Install Pre-Built Android APK
Download or transfer `Aab-e-Hayat-2.1.0-arm64.apk` from [GitHub Releases](https://github.com/ameba92/aab-e-hayat/releases/latest) to your Android device (Android 7.0+ / API 24+, ARM64) or install via ADB:

```powershell
adb install -r Aab-e-Hayat-2.1.0-arm64.apk
```

### Build Frontend (Vue 3 + PrimeVue 4)
```powershell
cd frontend
npm install
npm run build
```

### Build Signed Android APK (Tauri v2 + Rust)
Requires **Rust** (`aarch64-linux-android` target), **JDK 17**, **Android SDK**, and **NDK 27**:

```powershell
cd mobile-android
npm install
npx tauri android build --apk --target aarch64
```

Then zipalign and sign with Android `apksigner` (V2/V3 signature scheme).

### Run Desktop Web Version (Rust Axum)
```powershell
cargo run --release
# Opens on http://127.0.0.1:3080
```

---

## 🛡️ Android Security & Google Play Readiness

- **Strict Release Security:** `android:usesCleartextTraffic="false"`, non-debuggable release binary, explicit `android:exported` declarations for Android 12–15, and 4KB zipaligned V2/V3 APK signing.
- **Minimal Permissions:** Only requests location (for GPS Namaz/Qibla), notifications/alarms (for Namaz alerts), and vibration — zero access to contacts, SMS, call logs, camera, or microphone.
- **Google Play Distribution:** Sideloaded APKs signed with a local keystore always display Google Play Protect's unknown-developer scan notice on Android. Publishing an `.aab` bundle (`npx tauri android build --aab`) via **Google Play Console** (even on an *Internal Testing* track) registers the app with Google Play App Signing so installs proceed smoothly without unknown-developer warnings.

---

## 📜 Source Attribution

The 100 Quranic Commandments Urdu compilation is based on *"Quran Ke 100 Ahkamat | By Meraj Afzaly"* (Markaz e Afzaliya), cross-checked against the Holy Quran for Surah & Ayah accuracy.

---

<div align="center">
  <sub>Built with Rust, Tauri v2, Vue 3 & PrimeVue 4 • <strong>آبِ حیات — احکامِ قرآن 100</strong></sub>
</div>
