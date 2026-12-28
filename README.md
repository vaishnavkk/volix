# Volix

A native Android app (Kotlin, `minSdk 26`, `targetSdk 35`) that replaces broken hardware volume buttons with a conflict-free screen-edge swipe gesture and a customizable LottieFiles-animated floating volume bar.

## Download APK

[![Download volix.apk](https://img.shields.io/badge/Download-volix.apk_(v1.0.5)-6B5CE7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)

**[⬇️ Direct One-Click Download: volix.apk](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)**

- Tap the button or link above on your Android device to download `volix.apk` directly, then open it to install.
- View all releases: [Volix Releases](https://github.com/vaishnavkk/volix/releases)

### Install via ADB

```bash
adb install -r volix.apk
```

## Features

- **System Overlay & Foreground Service** — Uses `SYSTEM_ALERT_WINDOW` with a guided permission card, an Android 14+ `specialUse` foreground service with a silent low-importance notification, and an optional `BOOT_COMPLETED` auto-start receiver.
- **Single Source of Truth (`StateFlow<VolixUiState>`)** — Drives the edge handle and floating volume overlay synchronously during drags while ignoring incoming `AudioManager` volume broadcasts until touch release + a `150ms` debounce window, eliminating fill-bar/percentage lag.
- **Conflict-Free Edge Gesture** — Slim overlay handle with `setSystemGestureExclusionRects()` (capped at `200dp` on API 29+) and tightened touch-slop axis locking so vertical Left/Right swipes and horizontal Top-edge swipes don't fight Android's Back gesture.
- **Uniform HUD Scale (`0.5x`–`1.2x`)** — Dedicated slider and **Compact (`0.6x`) / Standard (`1.0x`) / Large (`1.2x`)** quick chips persisted in DataStore, scaling container bounds, corner radius, padding, typography, and inner Lottie track proportionally without clipping or affecting the edge handle size.
- **Rigid-Body Rotation & Landscape Centering** — Single unified edge setting that automatically tracks the physical side of your phone across `0°`, `+90°`, `-90°`, and `180°` rotations (including direct `180°` landscape flips via `DisplayListener`) and centers cleanly along the edge in landscape.
- **Material You Dynamic Tinting (Toggleable)** — Live DataStore-backed toggle to switch both bundled Lottie animations and card colors between your Android 12+ wallpaper palette (M3 fallback on Android 8–11) and original preset colors without restarting the service.
- **Rapid Fluid Lottie Volume Bar & Predefined Haptics** — Hardware-accelerated `LottieAnimationView` that pops in instantly, throttles `AudioManager.setStreamVolume(..., flags = 0)` to integer step boundaries, supports optional auto-detection of active stream (`STREAM_MUSIC`, `STREAM_VOICE_CALL`, `STREAM_RING`, `STREAM_ALARM`), and emits `VibrationEffect.createPredefined(EFFECT_TICK)` (with fallback) per step plus a stronger boundary pulse at `0%`/`100%`.
- **Upgraded Built-in & Custom Animations** — Bundles fluid **Minimal Vertical Liquid Bar** (auto-rotates with swapped bounds) and **Pulsing Speaker Icon** (always upright), plus SAF import for custom `.json` / `.lottie` files with validation and automatic fallback.
- **Material 3 Settings UI** — Clean Jetpack Compose dashboard with a minimal On/Off toggle, spring-animated live preview reflecting HUD Scale in real time with Test button and quick `0% / 50% / 100%` buttons, presets/import manager, unified edge & overlay card, and in-app version display (`v1.0.5`).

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
