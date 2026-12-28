<div align="center">

<img src="app/src/main/res/drawable/ic_sonora_note_fg.png" alt="Sonora App Icon" width="112" />

# Sonora

**Studio-grade, offline-first local music player for Android.**

Built with Kotlin, Jetpack Compose, Material 3 Expressive, Media3 ExoPlayer, Room + FTS4, Hilt, and full English / Arabic RTL support.

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024–37)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Compose%20BOM-2026.06.01-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Material 3](https://img.shields.io/badge/Material%203-1.5.0%20Expressive-6750A4)](https://m3.material.io)
[![Media3](https://img.shields.io/badge/Media3-1.8.0-00897B)](https://developer.android.com/media/media3)
[![Offline First](https://img.shields.io/badge/Privacy-Zero%20Ads%20%7C%20Zero%20Internet-111111)](#privacy--permissions)

[Features](#-features) • [Design Process](#-design-process) • [Visual Customization](#-visual-customization) • [Architecture](#-architecture) • [Tech Stack](#-tech-stack) • [Getting Started](#-getting-started) • [CI/CD & Releases](#-github-actions-builds)

</div>

---

## Overview

**Sonora** is an offline-first Android music player engineered around two goals: **honest, rock-solid local audio playback** and **bold, deeply customizable Material 3 Expressive design**. There are no ads, no accounts, no analytics, and no `INTERNET` permission—your files, ratings, tags, playlists, and listening history stay entirely on your device.

> **Core philosophy:** Simple on the surface, deep underneath. Personal data (favorites, ratings, play counts, moods, tags, notes, bookmarks, trim points) is keyed by an **audio content fingerprint** so your library curation survives moved or renamed files.

---

## ✨ Features

### Playback & Audio Engine
- **Media3 ExoPlayer inside `MediaLibraryService`** (`SonoraPlaybackService`) with full background playback, lock-screen & notification controls, audio focus handling, and headphone-disconnect behavior.
- **Honest hardware inspection & signal path preview** detecting native output sample rate, frames per buffer, connected audio devices, and USB bit-perfect mixer capability (`UsbBitPerfectManager`, `AudioCapabilitiesDetector`).
- **Custom DSP engine** (`SonoraDspEngine` + `SonoraDspAudioProcessor` + `RealFft`) featuring parametric EQ curve math (peaking and shelf biquads), preset saving, **AutoEq** text import, ReplayGain modes, gapless playback, crossfade duration & curves, resampler quality options, and playback speed/pitch parameters.
- **Rich queue & playback controls:** drag-to-reorder queue with Undo snackbars, Random & Smart Shuffle, Repeat Off / All / One / N-times, **A–B loop points**, and a **Sleep Timer** with *Finish current track* and `+5 min` extend.

### Library, Scanning & Organization
- **Incremental `MediaStore` scanner** (`LibraryScanWorker`, `ScanDiffEngine`) with configurable include/exclude folders, `.nomedia` support, minimum duration/size filters, recording & short-clip hiding, and detailed scan reports (added, changed, moved, missing, unreadable).
- **Audio-fingerprinted personal layer** preserving favorites, half-star ratings (0–5.0), play/skip counts, last position, custom tags, built-in & custom moods, timestamped bookmarks, and track notes across file moves.
- **Multi-value tag splitting & Artist Index:** splits artists, genres, and composers using user-configurable delimiters. Tapping any multi-value tag anywhere opens a bouncy **Multi-Value Picker dialog** asking which artist, genre, or composer to open. Artist artwork automatically uses the latest song's album cover.
- **Dedicated entity pages** for Artists, Albums, Genres, Composers, Years, and Moods with full sorting, multi-select actions, and hierarchical back-stack navigation.
- **Safe tag editor & library health tools** powered by **TagLib** (`io.github.kyant0:taglib`) with edit history and batch undo.
- **Multi-select floating action bar** across Songs, Liked, Playlists, and detail screens (Play Now, Play Next, Add to Queue, Add to Playlist, Favorite, Edit Tags, Share, Remove).
- **Universal remembered sorting** (`SonoraSortPill`) independently persisted per screen and list (Title, Artist, Album, Year, Artist & Year, Duration, Date Added, Date Modified, Song Count, and Custom drag order).

### Playlists & Smart Playlists
- **Dedicated full-screen Playlist page** (`PlaylistDetailScreen`) with Play/Shuffle controls, per-playlist sorting, long-press multi-select, delete confirmation, and drag-to-reorder handles for manual playlists.
- **Auto-generated 2×2 cover collages** built dynamically from a playlist's first 4 distinct-album tracks (1 = full cover, 2 = split, 3 = asymmetric collage, 4+ = 2×2 grid), plus **custom gallery cover photos** via the zero-permission Android Photo Picker (`PickVisualMedia`), copied safely into app internal storage.
- **Live Smart Playlists** (`SmartPlaylistEngine`) supporting nested `AND` / `OR` / `NOT` rule groups over metadata, play counts, ratings, dates, tags, moods, and notes—updated reactively whenever your library or personal state changes.
- **Built-in dynamic collections:** Favorites, Most Played, History, and Recently Added.
- **Playlist import & export** (`PlaylistFormats`) plus custom drag-and-drop playlist ordering.

### Lyrics
- **Dual-source smart loading** (`LyricsLoader`): reads **embedded tags via TagLib** (`LYRICS`, `USLT`, `UNSYNCEDLYRICS`, `SYNCEDLYRICS`, `SYLT`, `©lyr`, `WM/LYRICS`) and **sidecar `.lrc` / `.txt` files** via a persisted Storage Access Framework folder (`ACTION_OPEN_DOCUMENT_TREE`—no broad storage permission required).
- **User-selectable source preference** (prefer `.lrc` files vs. embedded tags) in Settings.
- **Synced & Normal lyrics toggle** right in the Lyrics screen top bar, smartly detecting where each exists and offering a clean timestamp-stripped plain view when only synced lyrics are available.
- **Automatic text encoding detection** (UTF-8 BOM, UTF-16 LE/BE BOM, strict UTF-8, and **Windows-1256 fallback for Arabic** to prevent mojibake), timestamp offset adjustment, tap-to-seek, RTL support, and glowing accent indicator on Now Playing whenever lyrics exist.

### Instant Search & Arabic RTL Support
- **Offline Room FTS4 full-text search** with structured query filters (e.g., `mood:calm year:>2015`) and saved recent searches.
- **Arabic text normalization** (`TextNormalizer`) handling alef variants, ta marbuta, ya, and diacritics alongside full RTL layout support (`android:supportsRtl="true"`).

### System Integrations & Backups
- **Home screen widget** (`SonoraWidgetProvider`), **Quick Settings tile** (`SonoraTileService`), **app shortcuts** (Resume, Search, Car Mode), **Android Auto** media browser descriptor, **Tasker / MacroDroid** broadcast receiver (`AutomationReceiver`), and **playlist alarms** (`AlarmReceiver`).
- **Local stats & backup:** JSON backup export/restore to a user-chosen SAF folder with optional scheduled `WorkManager` auto-backups (`AutoBackupWorker`).
- **Local crash resilience:** unhandled crashes are captured locally (`SonoraCrashHandler`) and surfaced in a copyable diagnostic dialog on next launch rather than silently failing.

---

## 🎨 Visual Customization

Sonora treats personalization as a first-class design system built with **Material 3 Expressive**, **MaterialKolor**, **Haze**, **Backdrop**, **Cloudy**, and **`androidx.graphics:graphics-shapes`**:

| Category | Options Built In |
| --- | --- |
| **Now Playing Designs (10)** | Expressive · Minimal · Full Cover · Vinyl Turntable · Cassette · Card Stack · Big Typography · Lyrics First · Gesture Only · Split Controls |
| **Glass & Blur Styles (7)** | Frosted (`Haze`) · Liquid Glass (`Backdrop` refractive lens) · Soft Blur (`Cloudy`) · Progressive Fade · Acrylic with Grain · Clear Glass · Solid Tonal |
| **Typography Presets (11)** | Nunito Rounded *(default, bundled locally: Nunito ExtraBold + Quicksand)* · Google Sans Flex · Unbounded + Manrope · Syne + Inter · Bricolage + DM Sans · Outfit · Sora + Figtree · Space Grotesk · Fraunces + Jakarta · Urbanist · Lexend + Nunito |
| **Element Shapes (24 + 10 presets)** | Circle, Rectangle, Rounded Square, Squircle, Pill, Triangle, Diamond, Pentagon, Hexagon, Octagon, Star, Burst, Heart, Arch, Semicircle, Drop, Leaf, Ticket, Slanted Square, Cookie, Clover, Flower, Gem, Shield — plus 10 curated mixed presets (`Playful Mix`, `Editorial`, `Botanical`, `Retro Pop`, `Cosmic`, `Bold Geo`, `Soft Arc`, `Royal`, `Clean Modern`, `Crystal`) & full per-element Custom mode |
| **Ambient Effects (14)** | Particles · Fireworks · Twinkling Stars · Flying Birds · Walking Sprites · Snow · Snowflakes · Rain · Bubbles · Fireflies · Falling Petals · Autumn Leaves · Music Notes · Shooting Stars |
| **Background Styles (11)** | Default · Flowing Mesh · Aurora · Liquid Waves · Synthwave Horizon · Fireworks · Spectrum Rings · Constellation · Bokeh · Ink Swirl · Moving Artwork |
| **Track Transitions (9)** | Slide · Cube · Flip · Shape Morph · Zoom Through · Card Toss · Vinyl Swap · Dissolve Shader · Random |
| **Expressive Color Controls** | Live artwork-driven color extraction (off main thread, cached per album, animated at 500ms across all screens) + fine-tuned **Saturation**, **Brightness**, and **Color Strength** sliders |
| **Adaptive Navigation** | Customizable tab order, visibility toggles, **pick any visible tab as your Home screen**, dynamically sized horizontally scrollable floating glass bottom bar on phones, and `NavigationRail` on tablets/foldables (`>= 600dp`) |

---

## 🧠 Design Process

Sonora evolved through deliberate, user-driven iterations rather than a single static mockup:

### 1. Stability & Honest Architecture First
Before pushing visual ambition, playback and data persistence were rebuilt around **Media3 `MediaLibraryService`**, **Room + FTS4**, **DataStore**, and **Hilt**. Main-thread disk I/O, unsafe metadata/artwork handling, duplicate `LazyColumn` keys, foreground-service lifecycle leaks, and unguarded blur API crashes were systematically eliminated. Artwork extraction and smart-playlist evaluation run off the main thread on `Dispatchers.Default`, and crash diagnostics stay locally inspectable.

### 2. Live, Artwork-Driven Color System
Rather than refreshing theme colors only when a modal closes, a single theme state at the app root reacts directly to `Player.Listener.onMediaItemTransition`. Palette extraction runs off-thread and caches per album, animating every Material color role smoothly while browsing any screen. In the Expressive Now Playing design, HSV-tuned controls let listeners adjust background saturation, brightness, and strength so darker or muted covers stay vivid instead of turning muddy.

### 3. Clean Translucent Glass & Refractive Liquid Glass
Early translucent bars suffered from muddy grey elevation halos and hollow blur containers. Elevation shadows were stripped beneath translucent surfaces, clipping was strictly bound to the active element shape, and a three-engine glass abstraction (`SonoraGlass.kt`) was built:
- **`Haze`** for crisp frosted blur, progressive fade, and acrylic grain.
- **`Backdrop` (`io.github.kyant0:backdrop`)** for real refractive Liquid Glass with lens distortion, vibrancy, chromatic aberration (safely gated by minimum surface size), and vertical specular rim highlights.
- **`Cloudy`** for soft diffused blur compatible with older Android versions—plus automatic tonal fallback so no container ever renders empty.

### 4. Tactile Expressive Motion & Brand Identity
- **Bouncy spring choreography:** gentle fade + spring scale transitions connect tabs, sub-screens, entity pages, playlist pages, and dialogs. Now Playing buttons use instant zero-delay bouncy press feedback and remain clickable immediately upon opening.
- **Water-glass bubble morph:** expanding the mini player into Now Playing uses a buoyant single-container spring transition with subtle bubble bulge and luminous specular rim highlight.
- **Clipped album art transitions:** track-skip transitions (`SonoraTrackTransition`) clip strictly inside the active artwork shape mask with preloaded neighbor artwork and calm tonal loading placeholders to prevent bright flashes or edges slipping outside the mask.
- **Shapes, font & identity:** polygon and squircle vertices were softened for a cohesive M3 Expressive feel, **Nunito ExtraBold + Quicksand** were bundled locally as the default rounded font pair, and the launcher icon pairs a glossy white musical note on pure `#000000` black with a matching animated splash screen.

### 5. Adaptive Ergonomics & Zero-Clutter Controls
- **Floating dynamic bottom bar:** the pill sizes dynamically to fit the visible tabs (centered cleanly for 2–3 tabs, horizontally scrollable with edge fades when tabs exceed width) and switches to a `NavigationRail` on expanded screens.
- **Full-screen workflows:** playlists moved out of cramped bottom sheets into dedicated hero-header screens. Only the Expressive Now Playing layout keeps `"Play"`/`"Pause"` text inside the wide pill; all other 9 designs keep pure iconic controls.
- **Hierarchical back stack:** pressing Back cleanly unwinds `subScreen → playlist → entity → search → non-home tab` before exiting from the user's chosen Home tab.

---

## 🏗 Architecture

Sonora follows **MVVM with unidirectional data flow** using Kotlin Coroutines, `StateFlow`, `collectAsStateWithLifecycle`, and Hilt dependency injection.

```mermaid
flowchart TB
    UI["Jetpack Compose UI\n(Home · Library · Search · Playlist · Entity · Player · Lyrics · Studio)"]
    VM["SonoraViewModel + SonoraCompanionHub\n(StateFlow / Unidirectional Data Flow)"]

    subgraph Core["Core Layer"]
        Playback["Media3 Layer\nSonoraPlaybackService · SonoraPlayerController\nQueueManager · SleepTimer"]
        DSP["Audio & DSP\nSonoraDspEngine · SonoraDspAudioProcessor\nRealFft · UsbBitPerfectManager"]
        Data["Library & Persistence\nRoom (FTS4) · DataStore\nLibraryRepository · SettingsRepository"]
        Scan["Scanner & Tags\nMediaStoreScanner · ScanDiffEngine\nAudioFingerprint · ArtistIndex · TagLibHelper"]
        Comp["Companion\nLyricsLoader · LrcParser · SmartPlaylistEngine\nStatsEngine · BackupManager · AutoBackupWorker"]
        DS["Design System\nSonoraTheme · SonoraGlass · SonoraShapes\nSonoraTypography · SonoraTransitions · SonoraParticles"]
    end

    UI --> VM
    UI -.-> DS
    VM --> Playback
    VM --> Data
    VM --> Comp
    Playback --> DSP
    Data --> Scan
    Scan --> Comp
```

### Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # App root, hierarchical back stack, animated routing, multi-value dialog
├── SonoraApplication.kt             # Hilt entry point & crash handler setup
├── di/AppModule.kt                  # Dependency injection bindings
├── ui/
│   ├── SonoraViewModel.kt           # Primary state holder, smart playlists & cover art flows
│   └── SonoraCompanionHub.kt        # Personal layer, EQ presets, playlists, lyrics, history
├── core/
│   ├── audio/                       # Media3 service, controller, queue, DSP, FFT, USB bit-perfect
│   ├── companion/                   # LyricsLoader, LrcParser, Stats, Backup, Widget, Tile, Alarms
│   ├── crash/                       # Local crash log capture & recovery dialog
│   ├── designsystem/                # Tokens, Theme, Typography, Shapes, Glass, Haze, Transitions, Particles
│   ├── library/                     # Room DB, DAOs, DataStore prefs, Scanner, FTS4/Arabic normalizer, Sorting, Tags, Smart Playlists
│   └── ui/                          # BottomBar, SortControl, SelectionBar, AlbumArtLoader, MultiValuePickerDialog
└── feature/
    ├── home/                        # Home dashboard & studio quick tools
    ├── library/                     # Tabs catalog, EntityDetailScreen, PlaylistDetailScreen, PlaylistCoverArt
    ├── player/                      # SonoraPlayerOverlay, 10 NowPlayingDesigns, QueueSheet, SleepTimerSheet
    ├── search/                      # FTS4 & query-syntax search screen
    ├── companion/                   # LyricsScreen, Stats & Backup, Extras
    ├── tags/                        # TagEditorAndHealthScreen, SmartPlaylistBuilderScreen, PersonalLayerComponents
    ├── more/                        # SettingsScreen, AppearanceStudioSheets, AudioEngineScreen, ScannerScreen, AboutScreen
    ├── onboarding/                  # First-run setup & least-privilege audio permission flow
    └── splash/                      # Pure-black animated splash overlay
```

---

## 🛠 Tech Stack

| Layer | Libraries & Versions |
| --- | --- |
| **Android / Build** | AGP `9.1.1` · Kotlin `2.4.21` · KSP `2.3.14` · `minSdk 24` · `compileSdk / targetSdk 37` · R8 minify & resource shrinking |
| **UI & Motion** | Jetpack Compose BOM `2026.06.01` · Material 3 `1.5.0` · `androidx.graphics:graphics-shapes` `1.1.0` · `sh.calvin.reorderable` `3.1.0` · `core-splashscreen` `1.2.0` |
| **Color & Glass** | `com.materialkolor:material-kolor-material3` `6.1.0` · `androidx.palette:palette-ktx` `1.0.0` · `dev.chrisbanes.haze` `1.7.3` · `io.github.kyant0:backdrop` `2.0.2` · `com.github.skydoves:cloudy` `0.7.1` |
| **Audio & Tags** | AndroidX Media3 (`exoplayer`, `session`, `common`) `1.8.0` · `io.github.kyant0:taglib` `1.0.6` |
| **Images** | Coil 3 (`coil-compose`) `3.7.0` |
| **Data & Background** | Room `2.7.0` (with FTS4) · Preferences DataStore `1.1.7` · WorkManager `2.10.1` · Kotlinx Coroutines `1.10.2` |
| **DI & Navigation** | Hilt `2.61` · `hilt-navigation-compose` `1.4.0` · Navigation Compose `2.8.9` |
| **Testing** | JUnit `4.13.2` · Robolectric `4.16.1` · `kotlinx-coroutines-test` `1.10.2` · Compose UI Test |

---

## 🔒 Privacy & Permissions

Sonora declares **no `INTERNET` permission** and **no broad image/video storage permissions**:

| Permission / Mechanism | Why It Is Used |
| --- | --- |
| `READ_MEDIA_AUDIO` *(API 33+)* / `READ_EXTERNAL_STORAGE` *(≤ API 32)* | Scans local audio files on the device. |
| `POST_NOTIFICATIONS` *(optional)* | Displays playback controls and background library scan progress. |
| `FOREGROUND_SERVICE` / `MEDIA_PLAYBACK` / `DATA_SYNC` | Keeps playback and incremental scanning alive reliably. |
| **Android Photo Picker** (`PickVisualMedia`) | Zero-permission selection of custom playlist cover images. |
| **Storage Access Framework** (`ACTION_OPEN_DOCUMENT_TREE`) | Optional user-granted access for sidecar `.lrc` lyrics folders and local backups. |

---

## 🧪 Testing

Sonora ships with **16 unit and Robolectric test suites** under `app/src/test/java/com/example/`:

- `AudioMathTest` · `SonoraDspEngineTest` · `SleepTimerTest`
- `QueueOperationsTest` · `SonoraQueueRobolectricTest`
- `ScanDiffEngineTest` · `SonoraDatabaseRobolectricTest`
- `SmartPlaylistEngineTest` · `PlaylistFormatsTest` · `TagToolsTest`
- `TextNormalizerTest` *(English & Arabic normalization)*
- `CompanionEnginesTest` · `SonoraRebuildTest` · `SonoraV3RobolectricTest`

Run all local JVM & Robolectric tests with:

```bash
./gradlew :app:testDebugUnitTest
```

---

## 🚀 Getting Started

### Prerequisites
- Android Studio (supporting AGP `9.1.1` & Kotlin `2.4.21`)
- JDK 21
- Android SDK 37

### Local Builds

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build signed release APK & AAB (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD)
./gradlew :app:assembleRelease :app:bundleRelease
```

> **Note:** No `google-services.json` or `.env` file is required for local offline builds; Gradle gracefully falls back to `.env.example` and warns when Google Services config is absent. Never commit `*.jks`, `debug.keystore`, or `.env` files (already excluded in `.gitignore`).

---

## ⚙️ GitHub Actions Builds

Two workflows are pre-configured in `.github/workflows/`:

### 1. Android Release CI (`android-ci.yml`)
- **Triggers:** push to `main` / `master`, pull requests, and manual run (`workflow_dispatch`).
- **Steps:** sets up JDK 21 + Android SDK 37, runs `:app:testDebugUnitTest`, and builds `:app:assembleRelease` + `:app:bundleRelease`.
- **Keystore:** signs with your `RELEASE_*` secrets when configured, or falls back to a clearly warned temporary CI signing key so an installable Release APK is produced right away.
- **Artifacts:** `sonora-release-apk`, `sonora-release-aab`, and `unit-test-reports`.

### 2. Android Release (`android-release.yml`)
- **Triggers:** pushing a version tag matching `v*` (e.g., `v1.0.0`) or manual run (`workflow_dispatch`).
- **Steps:** requires real signing secrets, runs tests, builds signed `:app:assembleRelease` APK and `:app:bundleRelease` AAB, uploads artifacts, and creates a GitHub Release for `v*` tags.
- **Required GitHub Repository Secrets** (*Settings → Secrets and variables → Actions*):

| Secret | Description |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded contents of your upload keystore (`.jks`, key alias must be `upload`) |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_PASSWORD` | Key password |

To base64-encode an existing keystore:

```bash
base64 -w 0 my-upload-key.jks   # Linux
base64 -i my-upload-key.jks     # macOS
```

To generate a new upload keystore with the expected `upload` alias:

```bash
keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

---

## 📸 Screenshots

Add screenshots or screen recordings to `docs/screenshots/` and reference them here:

```markdown
| Home & Library | Expressive Now Playing | Lyrics & Smart Playlists | Theme Studio |
| :---: | :---: | :---: | :---: |
| ![Home](docs/screenshots/home.png) | ![Now Playing](docs/screenshots/now_playing.png) | ![Lyrics](docs/screenshots/lyrics.png) | ![Studio](docs/screenshots/studio.png) |
```

---

## 🤝 Contributing

Contributions, bug reports, and feature ideas are welcome:
1. Open an issue describing the bug or proposal (include Android version, device, and crash log if applicable).
2. Fork the repository and create a focused branch.
3. Ensure `./gradlew :app:testDebugUnitTest` passes before opening a pull request.
4. Keep code offline-first and avoid adding ads, tracking, or unnecessary permissions.
