# Volix

A native Android app (Kotlin, `minSdk 26`, `targetSdk 35`) that replaces broken hardware volume buttons with a conflict-free screen-edge swipe gesture and a customizable LottieFiles-animated volume HUD.

## Download APK

[![Download volix.apk](https://img.shields.io/badge/Download-volix.apk_(v1.0.3)-6B5CE7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)

**[⬇️ Direct One-Click Download: volix.apk](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)**

- Tap the button or link above on your Android device to download `volix.apk` directly, then open it to install.
- View all releases: [Volix Releases](https://github.com/vaishnavkk/volix/releases)

### Install via ADB

```bash
adb install -r volix.apk
```

## Features

- **System Overlay & Foreground Service** — Uses `SYSTEM_ALERT_WINDOW` with a guided permission card, an Android 14+ `specialUse` foreground service with a silent low-importance notification, and an optional `BOOT_COMPLETED` auto-start receiver.
- **Conflict-Free Edge Gesture** — Slim overlay handle with `setSystemGestureExclusionRects()` (capped at `200dp` on API 29+) and touch-slop axis locking so vertical Left/Right swipes and horizontal Top-edge swipes don't fight Android's Back gesture.
- **Material You Dynamic Tinting (Toggleable)** — Live DataStore-backed toggle to switch both bundled Lottie animations and the HUD card colors between your Android 12+ wallpaper palette (M3 fallback on Android 8–11) and original preset colors without restarting the service.
- **LottieFiles Scrubbed HUD** — Binds `LottieAnimationView.progress` directly to volume level (`0f..1f`), calls `AudioManager.setStreamVolume(..., flags = 0)` to suppress the stock volume UI, supports optional auto-detection of active stream (`STREAM_MUSIC`, `STREAM_VOICE_CALL`, `STREAM_RING`, `STREAM_ALARM`), and triggers `CLOCK_TICK` haptics per step.
- **Built-in & Custom Animations** — Bundles **Minimal Vertical Liquid Bar** (auto-rotates `90°` with swapped bounds in Landscape Top-edge mode) and **Pulsing Speaker Icon** (always upright), plus SAF import for custom `.json` / `.lottie` files with validation and automatic fallback.
- **Portrait & Landscape Profiles** — Separate DataStore profiles for edge side, position, length, thickness, opacity, color, sensitivity, HUD size, and HUD screen position, updated in place via `onConfigurationChanged()`.
- **Material 3 Settings UI** — Jetpack Compose dashboard with live `lottie-compose` scrubbing preview, mini phone layout preview, presets/import manager, orientation tabs, and in-app version display (`v1.0.3`).

## Build from Source

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/volix-debug.apk
```

## Publishing a New Release

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, commit, and push a tag matching `v*`:

```bash
git tag v1.0.1
git push origin v1.0.1
```

The GitHub Actions workflow in `.github/workflows/release.yml` automatically runs unit tests, builds the debug APK, and publishes it to GitHub Releases.
