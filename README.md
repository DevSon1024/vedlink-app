<div align="center">

<img src="Screenshots/Vedlink-Logo.png" alt="VedLink Logo" width="120" height="120" />

# VedLink

**Offline-first Android link manager, reader, and personal knowledge workspace built with Jetpack Compose and Material 3.**

[![Latest Release](https://img.shields.io/github/v/release/DevSon1024/vedlink-app?style=for-the-badge&color=2563EB&label=Latest%20Release)](https://github.com/DevSon1024/vedlink-app/releases/latest)
[![Total Downloads](https://img.shields.io/github/downloads/DevSon1024/vedlink-app/total?style=for-the-badge&color=059669&label=Downloads)](https://github.com/DevSon1024/vedlink-app/releases)
[![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%20%7C%20Compose%20M3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Offline First](https://img.shields.io/badge/Privacy-100%25%20Offline-1E293B?style=for-the-badge)](https://github.com/DevSon1024/vedlink-app)

</div>

---

## Screenshots

<div align="center">

| Links Feed | Collections | Notes | Settings |
| :---: | :---: | :---: | :---: |
| <img src="Screenshots/1-HomeScreen.jpg" alt="Links Screen" width="200" /> | <img src="Screenshots/2-CollectionScreen.jpg" alt="Collections Screen" width="200" /> | <img src="Screenshots/3-NotesScreen.jpg" alt="Notes Screen" width="200" /> | <img src="Screenshots/4-SettingsScreen.jpg" alt="Settings Screen" width="200" /> |

</div>

---

## What VedLink Can Do

- **Instant Link Capture & Share Sheet:** Save URLs in one tap from any app (`Share -> VedLink`) or via clipboard paste with automatic URL normalization and tracking-parameter stripping (`utm_*`, `fbclid`, `gclid`, `si`, etc.).
- **Fast Multi-Tier Metadata & Previews:** Lightweight oEmbed fast-paths (`YouTube`, `X/Twitter`, `Reddit`, `Spotify`, `Vimeo`, `SoundCloud`, `TikTok`), bounded `512 KB` HTML `<head>` streaming, crawler fallback, and reliable domain favicons (`Instagram`, `X`, `Reddit`, etc.).
- **Flexible Links Workspace:** Switch between **List** and **2–4 Column Grid** views, customize visible fields (`Favicon`, `URL`, `Tags`, `Date`), filter by `All`, `Favorites`, `Unread`, `Uncategorized`, or Tags, and use long-press multi-select actions.
- **Collections & Auto Domain Grouping:** Organize links into custom color-accented folders or browse automatically grouped **By Domain** collections (`Instagram`, `YouTube`, `GitHub`, etc.).
- **Dedicated Plain-Text Notes:** Separate, distraction-free Notes tab with Grid/List views, pinned notes, word/character counts, and automatic save on exit.
- **Rich Link Details, Reader Mode & QR Sharing:** Swipe smoothly between saved links, open in **Chrome Custom Tabs** or external browser, edit/restore original URLs, generate scannable QR codes, and read articles distraction-free on demand.
- **Material 3 Expressive & Liquid Glass UI:** Supports **System**, **Light**, **Dark**, **AMOLED True-Black**, **Android 12+ Dynamic Color**, and a toggleable **Liquid Glass** floating capsule navigation bar.
- **100% Local Backups:** Export and import **JSON** backups or standard **Netscape HTML** browser bookmarks anytime, zero accounts, zero telemetry.

---

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material Design 3 Expressive, Navigation Compose, Coil
- **Data & Background:** Room SQLite (v8), Preferences DataStore, WorkManager, Dagger Hilt
- **Networking & Parsing:** OkHttp 4, Jsoup, Gson, ZXing Core, AndroidX Browser (Custom Tabs)

---

## Build From Source

```bash
git clone https://github.com/DevSon1024/vedlink-app.git
cd vedlink-app
./gradlew assembleDebug
```
