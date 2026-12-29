# Volix

A native Android app (Kotlin, `minSdk 26`, `targetSdk 35`) that replaces broken hardware volume buttons with a zero-delay screen-edge swipe gesture and a customizable liquid-glass Lottie volume overlay.

[![Android](https://img.shields.io/badge/Android-8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

## Download

[![Download volix.apk](https://img.shields.io/badge/Download-volix.apk_(v1.1.0)-6B5CE7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)

**[Download the latest APK](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)** from GitHub Releases.

```bash
# Optional: install from a downloaded APK
adb install -r volix.apk
```

## Features

- **Zero-delay direct-touch tracking** — Instantaneous 1:1 `MotionEvent` mapping past `scaledTouchSlop` directly to `LottieAnimationView.progress`, percentage readout, and `AudioManager.setStreamVolume(..., flags = 0)` with zero lerp/spring/easing lag, ignoring stale volume broadcasts during active drags + a `150ms` post-release debounce.
- **Crisp step haptics (`VibratorManager`)** — Uses `VibratorManager` (API 31+) with `Vibrator` fallback (API 26–30), `VibrationEffect.createPredefined(EFFECT_TICK)` per step and `EFFECT_HEAVY_CLICK` at `0%` / `100%` (with `createOneShot(10ms, DEFAULT_AMPLITUDE)` fallback), `VibrationAttributes.USAGE_TOUCH` on API 33+, and per-step duplicate debouncing.
- **Compact & Standard modes** — Strictly 2 slider size options (**Compact** and **Standard**) compute tight, gravity-anchored `WindowManager.LayoutParams` bounds with zero dead transparent padding blocking touches to underlying apps.
- **Screen-guard friendly swipe area** — Pick **Left** or **Right** edge, move the portrait swipe handle and bar **Top / Center / Bottom**, and pick **Swipe area thickness** (**Thin `14 dp`**, **Standard `22 dp`**, or **Wide `36 dp`**) for easy grabbing past raised screen guards.
- **Locked rotation tracking (`0° / 90° / 180° / 270°`)** — `DisplayManager.DisplayListener` and `onConfigurationChanged` lock both Left and Right edge handles seamlessly across portrait and landscape, rotating bar styles `90°` clockwise while keeping labels, speaker icon, and optional sound sprite upright (`0°`).
- **Liquid-glass pill clipping & fixed Standard Liquid Bar** — Root `PillGlassContainer` enforces a unified pill `Path` clip with adaptive light/dark scrim, inner sheen, `1.25dp` translucent gradient rim highlight, and alpha-matted full-width liquid fill that never pinches or breaks at low volume (`0%–20%`).
- **Optional playful blob sound sprite** — Toggleable buddy hovering cleanly above the volume pill (perks up while rising, softens while lowering, closes eyes at `0%` muted, always upright in landscape).
- **6 Good Lock / Sound Assistant Lottie styles** — Bundles **Wave**, **Sound Assistant**, **Standard Liquid Bar**, **Pulsing Speaker**, **Equalizer Glow**, and **Minimal Neon Pill**.
- **In-app web search & local cache** — Search public LottieFiles animations, preview live, paste direct `.json` / `.lottie` URLs, or import local files via Storage Access Framework with validation and internal caching.
- **Material You dynamic tinting** — Toggleable wallpaper palette tinting for supported bundled animations and overlay glass colors on Android 12+ (M3 fallback on Android 8–11).
- **Adaptive audio streams** — Control media, call, ringtone, or alarm volume, or auto-detect the active stream.
- **Mandatory foreground service rationale** — Clear in-app rationale dialog before requesting `SYSTEM_ALERT_WINDOW` and `POST_NOTIFICATIONS`, plus **Pause** and **Settings** actions inside the persistent notification.
- **Material 3 settings UI** — Clean Jetpack Compose dashboard with `−`/`+` preview steppers, snap markers, adaptive + Android 13+ monochrome app icon, and standardized SemVer formatting (`v1.1.0`).

## Permissions

Volix requests only the permissions needed for its overlay, haptics, background service, and optional Lottie web search:

| Permission | Purpose |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | Draw the edge handle and floating volume overlay over other apps |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Keep Volix active to show the edge volume overlay instantly |
| `POST_NOTIFICATIONS` | Show the required persistent foreground-service notification (with Pause & Settings) on Android 13+ |
| `VIBRATE` | Provide crisp discrete haptic feedback on volume steps |
| `RECEIVE_BOOT_COMPLETED` | Restart the service after reboot when auto-start is enabled |
| `INTERNET` | Search and download optional `.json` / `.lottie` animations from the web |

## How to Use

1. Install Volix and open the app.
2. Review the permission rationale and grant **Display over other apps** (and notification access on Android 13+).
3. Turn Volix on with the main switch.
4. Pick **Compact** or **Standard** mode, **Left** or **Right** edge, opacity, sensitivity, timeout, and haptics.
5. Choose one of the 6 built-in styles, search LottieFiles online, or import a local `.json` / `.lottie` file.
6. Swipe along your screen edge to change volume instantly.

## Requirements

- Android 8.0 (API 26) or newer
- Android Studio with JDK 17 for building from source
- Overlay permission

## Build from Source

```bash
git clone https://github.com/vaishnavkk/volix.git
cd volix
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is created at:

```text
app/build/outputs/apk/debug/volix-debug.apk
```

## Tests

```bash
./gradlew testDebugUnitTest
```

The test suite covers audio stream resolution, volume-step mapping, `StateFlow` broadcast decoupling, locked rotation layouts, Material You tinting, Lottie web search parsing, and all 6 bundled animation assets.

## Release Process

The `.github/workflows/release.yml` workflow runs unit tests and builds `volix.apk` when a `v*` tag is pushed.

```bash
# Update versionCode and versionName in app/build.gradle.kts first
git tag v1.1.0
git push origin v1.1.0
```

## Contributing

Bug reports and pull requests are welcome. Include Android version, device model, reproduction steps, and relevant logs for gesture or overlay issues.
