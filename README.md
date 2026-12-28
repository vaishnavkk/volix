# Volix

**A customizable screen-edge volume control for Android.**

Volix replaces unreliable or broken hardware volume buttons with configurable edge gestures and an animated floating volume HUD. It is built with Kotlin and Jetpack Compose for Android 8.0 and newer.

[![Latest Release](https://img.shields.io/github/v/release/vaishnavkk/volix?style=for-the-badge&logo=github)](https://github.com/vaishnavkk/volix/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

## Download

[![Download volix.apk](https://img.shields.io/badge/Download-volix.apk_(latest)-6B5CE7?style=for-the-badge&logo=android&logoColor=white)](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)

**[Download the latest APK](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)** from GitHub Releases.

```bash
# Optional: install from a downloaded APK
adb install -r volix.apk
```

## Features

- **Screen-edge gestures** — Swipe along a configurable left, right, or top edge to adjust volume without changing the hardware buttons.
- **Fluid volume HUD** — Use the bundled liquid bar or pulsing speaker animation; a uniform HUD scale control adjusts the full display without changing the edge handle size.
- **Fast, lag-free updates** — During drags, the overlay tracks user input immediately and briefly suppresses external volume broadcasts to keep the fill bar and percentage synchronized.
- **Conflict-free overlays** — System gesture exclusion areas and axis locking help preserve Android back gestures and avoid accidental edge conflicts.
- **Custom Lottie presets** — Import `.json` or `.lottie` animations through Android Storage Access Framework.
- **Rotation-aware layout** — Portrait and landscape profiles track the physical screen edge, including direct 180-degree rotations.
- **Material You support** — Dynamically tint animations and interface colors with your wallpaper palette on Android 12+.
- **Adaptive audio streams** — Optionally control media, call, ringtone, or alarm volume, or select the active stream automatically.
- **Haptic feedback** — Get tactile feedback at volume steps and at minimum or maximum volume.
- **Launch controls** — Start Volix manually or automatically after a reboot.
- **Material 3 settings** — Preview, test, and configure the HUD with live scale, position, and preset controls from a Jetpack Compose dashboard.

## Permissions

Volix requests only the permissions needed for its overlay and background behavior:

| Permission | Purpose |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | Draw the edge handle and floating volume HUD over other apps |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Keep the configured edge gesture service running |
| `POST_NOTIFICATIONS` | Show the required foreground-service status notification on Android 13+ |
| `VIBRATE` | Provide optional haptic feedback |
| `RECEIVE_BOOT_COMPLETED` | Start the service after reboot when auto-start is enabled |

The notification can be muted in Android notification settings. Volix does not require accounts, internet access, or runtime media permissions.

## How to Use

1. Install Volix and open the app.
2. Grant **Draw over other apps** permission.
3. Enable Volix with the main switch.
4. Choose a screen edge and adjust position, size, sensitivity, timeout, and haptics.
5. Select a built-in animation or import a custom Lottie preset.
6. Swipe along the edge to change volume.

The gesture is designed to avoid conflict with Android system gestures and to leave system gesture areas available. OEM behavior and Android gesture exclusions may vary.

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

The test suite covers audio stream resolution, volume-step mapping, orientation positioning, Lottie validation/tinting, and bundled animation assets.

## Release Process

The `.github/workflows/release.yml` workflow runs unit tests and builds `volix.apk` when a `v*` tag is pushed.

```bash
# Update versionCode and versionName in app/build.gradle.kts first
git tag v1.0.5
git push origin v1.0.5
```

## Contributing

Bug reports and pull requests are welcome. Include Android version, device model, reproduction steps, and relevant logs for gesture or overlay issues.
