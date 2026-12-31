# Volix

A native Android app (Kotlin, `minSdk 26`, `targetSdk 35`) that replaces broken hardware volume buttons with a zero-delay screen-edge swipe gesture, liquid-glass controls, and four clean volume styles in **Monochrome + Signal Orange**.

[![Android](https://img.shields.io/badge/Android-8.0+-18181B?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-18181B?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-FF5722?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

## Download

[![Download volix.apk](https://img.shields.io/badge/Download-volix.apk_(v2.0.1)-FF5722?style=for-the-badge&logo=android&logoColor=white)](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)

**[Download the latest APK](https://github.com/vaishnavkk/volix/releases/latest/download/volix.apk)** from GitHub Releases.

```bash
# Optional: install from a downloaded APK
adb install -r volix.apk
```

## Features

- **Monochrome + Signal Orange theme** — Industrial minimalist design with **System / Light / OLED** modes (`#F4F4F5` light, true `#000000` OLED, `#FF4D00` / `#FF5722` Signal Orange accents, neutral cards, and tabular numerals).
- **iOS Liquid Glass controls & jump-in/out motion** — Elastic spring toggles, refractive pill-thumb sliders, monochrome sliding segmented pills, and bouncy jump-in / jump-out overlay transitions.
- **4 volume slider styles**:
  - **System** — Triggers Android's native system volume slider (`AudioManager.FLAG_SHOW_UI`) directly from the edge swipe.
  - **iOS** — Elastic black bezel bulge with wide-to-narrow morphing white-on-dark slider and rubber-band overscroll.
  - **One UI** — Frosted outer shell with slim Signal Orange track, floating round thumb knob, and circular speaker badge.
  - **Liquid** — Signal Orange ember-gradient Lottie liquid fill bar with rising bubbles.
- **Optional Buddy** — Expressive upright companion above custom styles (`0–39%` neutral monochrome, `40–100%` Signal Orange with floating dots at `≥ 85%`).
- **Zero-delay direct-touch tracking** — Instantaneous 1:1 `MotionEvent` mapping during active drags with `150ms` post-release broadcast debounce.
- **Edge & rotation support** — Left or Right edge handle, Top / Center / Bottom placement, Thin / Standard / Wide thickness, opacity, sensitivity, 5 monochrome/orange swatches, and seamless `0° / 90° / 180° / 270°` rotation tracking.

## Permissions

| Permission | Purpose |
| --- | --- |
| `SYSTEM_ALERT_WINDOW` | Draw the edge handle and floating volume overlay over other apps |
| `FOREGROUND_SERVICE` / `SPECIAL_USE` | Keep Volix active to respond instantly to edge swipes |
| `POST_NOTIFICATIONS` | Show the persistent silent foreground notification (with Pause & Settings) on Android 13+ |
| `RECEIVE_BOOT_COMPLETED` | Restart the service after reboot when auto-start is enabled |

## Build from Source

```bash
git clone https://github.com/vaishnavkk/volix.git
cd volix
./gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/volix-debug.apk
```

## Release Process

The `.github/workflows/release.yml` workflow runs unit tests, builds `volix.apk`, and publishes the GitHub Release whenever a `v*` tag is pushed.

```bash
git tag v2.0.0
git push origin v2.0.0
```
