# Sonora

Offline-first local music player for Android built with Kotlin, Jetpack Compose, Material 3 Expressive, Room + FTS4, DataStore, WorkManager, and full English/Arabic RTL support.

## GitHub Actions Builds

Two workflows are pre-configured in `.github/workflows/`:

### 1. Android CI (`android-ci.yml`)
- **Triggers:** push to `main` / `master`, pull requests, and manual run (`workflow_dispatch`).
- **Steps:** runs `:app:testDebugUnitTest` (unit + Robolectric tests) and builds `:app:assembleDebug`.
- **Keystore:** automatically decodes `debug.keystore.base64` (if present) or generates an ephemeral `debug.keystore` matching `debugConfig` (`androiddebugkey` / `android`).
- **Artifacts:** `sonora-debug-apk` and `unit-test-reports`.

### 2. Android Release (`android-release.yml`)
- **Triggers:** pushing a version tag matching `v*` (for example `v1.0.0`) or manual run (`workflow_dispatch`).
- **Steps:** runs tests, builds signed `:app:assembleRelease` APK and `:app:bundleRelease` AAB, uploads artifacts, and creates a GitHub Release when triggered by a `v*` tag.
- **Required GitHub Repository Secrets** (*Settings → Secrets and variables → Actions*):
  | Secret | Description |
  | --- | --- |
  | `RELEASE_KEYSTORE_BASE64` | Base64-encoded contents of your upload keystore (`.jks`, key alias must be `upload`) |
  | `RELEASE_STORE_PASSWORD` | Keystore password |
  | `RELEASE_KEY_PASSWORD` | Key password |

To base64-encode an existing keystore on Linux/macOS:
```bash
base64 -w 0 my-upload-key.jks   # Linux
base64 -i my-upload-key.jks     # macOS
```

To generate a new upload keystore with the expected `upload` alias:
```bash
keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

## Local Builds

- Unit & Robolectric tests:
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- Debug APK:
  ```bash
  ./gradlew :app:assembleDebug
  ```
- Signed release APK & AAB (requires `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` env vars):
  ```bash
  ./gradlew :app:assembleRelease :app:bundleRelease
  ```

## Notes

- No `google-services.json` or `.env` file is required for Phase 1; Gradle gracefully falls back to `.env.example` and skips missing Google Services config.
- Never commit `*.jks`, `debug.keystore`, or `.env` files (already ignored in `.gitignore`).
