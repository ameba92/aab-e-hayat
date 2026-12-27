# Free ($0) Android App Distribution & Play Protect Guide — آبِ حیات (Aab-e-Hayat)

This kit contains everything required to publish **Aab-e-Hayat (`com.aabehayat.ahkam`)** across all major **$0 registration fee** Android stores, tester channels, and Google Play Protect's free appeals process — with zero paid Google Play Console account needed.

---

## 1. Verified Release Metadata (Copy-Paste Ready)

| Field | Value |
| :--- | :--- |
| **App Name** | `آبِ حیات (Aab-e-Hayat — احکامِ قرآن)` |
| **Short Title (30 chars)** | `Aab-e-Hayat — 100 Quran Ahkam` |
| **Package ID** | `com.aabehayat.ahkam` |
| **Current Version** | `2.7.1-beta` (`versionCode: 2007001`) |
| **Min / Target / Compile SDK** | `minSdk 24` / `targetSdk 35` / `compileSdk 36` |
| **License** | MIT Open Source (`LICENSE`) |
| **Category** | Lifestyle / Books & Reference |
| **Content Rating** | Everyone / All Ages (0+) |
| **Official Website (HTTPS)** | `https://ameba92.github.io/aab-e-hayat/` |
| **Live Privacy Policy (HTTPS)** | `https://ameba92.github.io/aab-e-hayat/privacy.html` |
| **Support Email** | `me@abdulqadoos.com` |
| **Release Signing Cert SHA-256** | `6c1acdb00272401ad4c24a9169c56b80ebece4f08da309505ed4ff2593f155c2` |
| **Release Signing Cert SHA-1** | `5c5c78dcca6d708276509fd0f5a5cc1b29c2d138` |

### Verifiable APK SHA-256 Checksums (`v2.7.1-beta`)
- **ARM Universal (`32.13 MB`):** `ade8e5677d9786408f4dad3623526df57a3e77778d4a362372f9c0e417f69912`
- **ARM-v8 64-bit (`18.85 MB`):** `58e6503fb4bee223ad2ce3ff67491dfbf5fe4e1396d34994cd4b7fb4be7b8c9f`
- **ARM-v7 32-bit (`15.98 MB`):** `e6bbebf563f2b86ac7e27537462001cdcdaa8ecadca36ea2d067074ef07bb334`

### Store Assets Already Prepared in This Repo
- **App Icon (512×512 PNG):** `docs/screenshots/app-icon.png`
- **Feature Graphic / Poster:** `docs/screenshots/poster-facebook-beta.png`
- **Store Showcase Screenshots:** `docs/screenshots/showcase-reader-khushu.png`, `showcase-dual-themes.png`, `showcase-notifications.png`, `showcase-worship-hub.png`, `showcase-qibla-share.png`
- **Fastlane Store Texts:** `fastlane/metadata/android/en-US/` (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/2007001.txt`)

---

## 2. Free ($0) Distribution Channels — Step-by-Step

### A. Already Live Today (Zero Extra Action Needed)
1. **GitHub Releases + SHA-256 Checksums:** `https://github.com/ameba92/aab-e-hayat/releases/tag/v2.7.1-beta` (`SHA256SUMS.txt` attached).
2. **Official HTTPS Website (GitHub Pages):** `https://ameba92.github.io/aab-e-hayat/` (with live 5-Ahkam interactive demo + EN/Urdu toggle + Privacy Policy).
3. **Obtainium Auto-Updates:** Users can add `https://github.com/ameba92/aab-e-hayat` in [Obtainium](https://obtainium.imranr.dev/) (one-tap link is live on the website!) to receive automatic background updates straight from GitHub Releases.

### B. Firebase App Distribution ($0 — Already Inside Your Existing Firebase Project!)
No Google Play Console account required!
1. Open [Firebase App Distribution (`aab-e-hayat-e3131`)](https://console.firebase.google.com/project/aab-e-hayat-e3131/appdistribution).
2. Click **Get started**, upload `releases/Aab-e-Hayat-2.7.1-arm-universal.apk`.
3. Create a tester group (e.g., `beta-testers`) or create a **Public Invite Link** so anyone can install & receive automatic beta update notifications via Google's official App Tester app.

### C. Samsung Galaxy Store ($0 Registration — Reaches All Samsung Phones Without Sideload Prompts!)
1. Register free at [Samsung Galaxy Store Seller Portal](https://seller.samsungapps.com/).
2. Click **Add New App → Android**, upload `Aab-e-Hayat-2.7.1-arm-universal.apk`.
3. Paste text from `fastlane/metadata/android/en-US/`, upload `docs/screenshots/app-icon.png` & the 5 showcase screenshots, set Privacy Policy URL to `https://ameba92.github.io/aab-e-hayat/privacy.html`, and submit for Samsung's free review (typically 2–4 business days).

### D. Amazon Appstore ($0 Registration)
1. Register free at [Amazon Developer Console](https://developer.amazon.com/apps-and-games/console/apps/list.html).
2. Add New Android App → upload `Aab-e-Hayat-2.7.1-arm-universal.apk`, paste Fastlane description & Privacy Policy URL, and submit for free review.

### E. Huawei AppGallery ($0 Registration)
1. Register free at [Huawei AppGallery Connect](https://developer.huawei.com/consumer/en/console).
2. Create Android App (`com.aabehayat.ahkam`), upload `Aab-e-Hayat-2.7.1-arm-universal.apk`, paste Fastlane description & Privacy Policy URL, and submit.

### F. F-Droid ($0 Open-Source Store — Highest User Trust)
- `LICENSE` (MIT) and `fastlane/metadata/android/en-US/` are already added in the repo.
- **Note for F-Droid:** F-Droid builds from source without proprietary Google Play Services / Firebase binaries (`com.google.gms.google-services`). Notice `mobile-android/src-tauri/gen/android/app/build.gradle.kts` ALREADY conditionally applies `google-services` ONLY when `google-services.json` exists — for full F-Droid FOSS compliance, an `foss` Gradle flavor omitting `firebase-messaging-ktx` can be added before submitting a merge request to [fdroiddata](https://gitlab.com/fdroid/fdroiddata).

### G. itch.io ($0 Indie Store)
1. Sign up free at [itch.io/developers](https://itch.io/developers) → **Create new project** (Classification: Tool / Lifestyle, Platform: Android).
2. Upload `Aab-e-Hayat-2.7.1-arm-universal.apk` & showcase images, set pricing to **Free ($0)**.

---

## 3. Google Play Protect Free Appeal Packet (If Ever Falsely Flagged)

Aab-e-Hayat already follows every clean release-signing practice:
- Consistent release keystore (`6c1acdb0...`), never debug-signed
- Modern `targetSdkVersion = 35` (`compileSdk = 36`)
- Minimal permissions (zero SMS, Call Logs, Contacts, Storage, Accessibility, or Overlay permissions; restricted `USE_EXACT_ALARM` removed)

If Google Play Protect ever flags a sideloaded install:
1. Open Google's free **[Google Play Protect Appeals Form](https://support.google.com/googleplay/android-developer/contact/protectappeals)** (no Play Console account needed).
2. Provide:
   - **Package name:** `com.aabehayat.ahkam`
   - **Direct APK URL:** `https://github.com/ameba92/aab-e-hayat/releases/download/v2.7.1-beta/Aab-e-Hayat-2.7.1-arm-universal.apk`
   - **APK SHA-256:** `ade8e5677d9786408f4dad3623526df57a3e77778d4a362372f9c0e417f69912`
   - **Privacy Policy:** `https://ameba92.github.io/aab-e-hayat/privacy.html`
   - **Summary:** *"Open-source (MIT), offline-first Islamic educational & prayer-time Android application with zero ads, zero tracking SDKs, and minimal permissions. Source code publicly verifiable at https://github.com/ameba92/aab-e-hayat."*
