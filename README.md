# Sonora

Offline-first local music player for Android built with Kotlin, Jetpack Compose, Material 3 Expressive, and Media3.

## Highlights

- **Adaptive Visual System:** Live album-art palette extraction with smooth color transitions across the entire app, light/dark/AMOLED/dynamic themes, custom blur modes (Standard, Glass, Frosted, Liquid Glass), and 10 distinct Now Playing designs.
- **24 Expressive Shapes:** Mix-and-match shape presets and per-element customization for album art, Play pill, skip buttons, and mini player cards.
- **Smooth Transitions & Cache:** Shared-element mini-player to Now Playing expansion with `AnchoredDraggable`, disk-backed artwork thumbnail cache, and neighbor preloading for zero-flash skips.
- **Rich Local Library:** Fast indexing via direct filesystem access (`MANAGE_EXTERNAL_STORAGE` with `MediaStore` fallback), in-app folder explorer, multi-value artist/genre/composer splitting, pre-indexed entity pages, smart playlists, custom playlist covers, and locked/unlocked drag reordering.
- **Synced Lyrics:** Supports TagLib embedded lyrics (`USLT`/`SYLT`) and sidecar `.lrc` files (with Arabic/RTL encoding detection, timestamp offset parsing, tap-to-seek, synced/normal toggle, and source preference).
- **Audio & Queue Tools:** Gapless playback, crossfade, A-B loop, smart/random shuffle with original queue restoration on toggle off, sleep timer, playback speed/pitch control, ReplayGain, and multi-band DSP equalizer.
- **Personal Organization:** Star ratings, moods, custom tags, timestamped notes, listening stats, bookmarks, play counts, and backup/restore — all preserved locally across rescans.

## Tech Stack

- **UI:** Kotlin, Jetpack Compose, Material 3 Expressive, `graphics-shapes`, Haze, `backdrop`, `cloudy`, Coil 3, `reorderable`
- **Playback & Media:** AndroidX Media3 (ExoPlayer + MediaSession), TagLib (`1.0.6`), `material-kolor-material3`
- **Data & DI:** Room, Preferences DataStore, Hilt, Kotlin Coroutines & Flow, WorkManager
- **Testing:** JUnit 4, Robolectric

## Build & Test

```bash
# Debug APK
./gradlew :app:assembleDebug

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest --no-daemon
```

## Permissions

- `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` (legacy): Scan device audio library.
- `MANAGE_EXTERNAL_STORAGE` *(optional, user-granted)*: Enables the in-app music folder explorer, fast direct-filesystem indexing, direct sidecar `.lrc` discovery, and the `Music/.thumbnail` cache. Falls back gracefully to `MediaStore` and app cache when not granted.
- `POST_NOTIFICATIONS` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK`: Persistent media controls and background playback.
- `MODIFY_AUDIO_SETTINGS`: Equalizer and DSP audio effects.
