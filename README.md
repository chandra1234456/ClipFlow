# ClipFlow

A modern Android screen recorder built with **Jetpack Compose**. Free to use with no watermark and no time limit;
**Premium** adds higher quality: 2K/4K, 60 fps and higher bitrate.

> Status: feature-complete v1 source, written without a local build. Open in Android Studio, sync, and fix any
> first-build compile nits. Billing is a **stub** (see [Monetisation](#monetisation)).

## Features

| Feature | Free | Premium |
|---|:---:|:---:|
| Screen recording (portrait/landscape), no watermark, no time limit | ✅ | ✅ |
| Resolution | up to 1080p | up to 4K* |
| Frame rate | 30 fps | 30 / 60 fps* |
| Bitrate | 2–12 Mbps | 2–40 Mbps |
| Microphone audio | ✅ | ✅ |
| Pause / resume / stop | ✅ | ✅ |
| Countdown (off/3/5/10 s) and auto-stop timer | ✅ | ✅ |
| Foreground notification with Pause/Stop | ✅ | ✅ |
| Floating draggable control pill | ✅ | ✅ |
| Quick Settings tile | ✅ | ✅ |
| Storage monitor, time-left estimate, auto-stop on low space | ✅ | ✅ |
| Library: thumbnails, search, sort, favorites, rename, delete, share | ✅ | ✅ |
| First-run onboarding, dark/light/system theme | ✅ | ✅ |
| Battery-optimization guidance | ✅ | ✅ |

\* Device-dependent: the phone's hardware encoder decides what is really available.

### Roadmap (not built yet)
Internal audio (`AudioPlaybackCapture` + MediaCodec engine), facecam overlay (Camera2), touch indicators, screenshot during
recording, video trim/editor, biometric-locked private library, scheduled recording, cloud backup, real Play Billing.

### Known Android limits (don't promise these)
Protected apps (banking/DRM) record black · no screen-off recording · the floating pill is captured in the video.

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose + Material 3 (BOM 2026.02.01), Navigation Compose, material-icons-extended |
| Architecture | Layered MVVM, unidirectional data flow (`StateFlow`), hand-rolled DI (`AppContainer`) |
| Async | Kotlin Coroutines + Flow |
| Capture | `MediaProjection`, `VirtualDisplay`, `MediaRecorder` behind a `RecorderEngine` interface |
| Background | Foreground Service (`mediaProjection` + `microphone` types), `TileService` |
| Overlay | `WindowManager` + `ComposeView` (`SYSTEM_ALERT_WINDOW`) |
| Storage | `MediaStore` (scoped storage, no storage permission), DataStore Preferences |
| Build | Gradle (Kotlin DSL), AGP 9.4, version catalog, build cache + configuration cache |
| SDK | minSdk 29 (Android 10) · compileSdk/targetSdk 37 |

## Architecture

```
UI (Compose)       ui/record  ui/library  ui/player  ui/settings  ui/paywall  ui/onboarding  ui/components  ui/theme
Presentation       ui/Vm.kt  -> AppViewModel, LibraryViewModel (+ VmFactory)
System surfaces    service/RecorderService · CaptureConsentActivity · RecorderTileService · overlay/FloatingControls
Engine             recorder/RecorderEngine  <-  ScreenRecorder
Data               data/SettingsRepository · UserRepository · RecordingsRepository · EntitlementRepository · StorageMonitor
Core               core/Models.kt (config + RecorderState) · core/Plan.kt (Free/Premium rules)
```

Key ideas (full detail in [ARCHITECTURE.md](ARCHITECTURE.md)):
- **One `RecorderState` flow**, written only by `RecorderService`. UI, notification, tile and overlay all read it.
- **The service owns the session**; the UI is stateless, so recording survives the app closing.
- **MediaStore is the library**: no duplicate database, files appear in the gallery.
- **Plan rules live in one file** (`core/Plan.kt`) and are enforced in the UI *and* in the service (`clampTo`).

## Monetisation

- `core/Plan.kt` defines `Plan`, `Limits`, per-feature `allows(...)` checks and the paywall table.
- `data/EntitlementRepository.kt` holds the plan and talks to a `BillingGateway`.
- **Today** `DebugBilling` grants Premium only in *debuggable* builds (so you can test everything) and refuses in release.
  Prices on the paywall are **placeholders**.
- **To ship:** implement `PlayBilling : BillingGateway` with Google Play Billing, define the real product ids/prices in Play
  Console, swap it in `AppContainer`, and re-verify purchases on every launch (the cached plan is not proof of purchase).

## Security and release

- Release builds use **R8** (shrink/obfuscate), are signed from a git-ignored `keystore.properties` or CI env vars, and run **lint** with errors failing the build.
- No `INTERNET` permission, backups disabled, minimal exported components, scoped storage only.
- `gradlew testDebugUnitTest` runs `PlanTest`, which guards the Free/Premium limits.
- Full Play Store steps (declarations, Data safety, signing, testing): [docs/PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md).
  Privacy policy template: [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md).

Build a signed bundle:

```powershell
.\gradlew.bat :app:bundleRelease
```

## Run it

1. Open the folder in Android Studio (JDK 17+), let Gradle sync.
2. Run on a device or emulator (API 29+). Allow microphone/notification when asked, then the screen-capture dialog.
3. Optional: grant "Display over other apps" for the floating pill; add the **Record screen** tile from Quick Settings.
4. Debug builds: Paywall → "Debug: Premium plan" switch toggles plans to test gating.

## Project layout

```
app/src/main/java/com/chandra/clipflow/
  ClipFlowApp.kt, MainActivity.kt
  core/       Models.kt, Plan.kt
  data/       Settings/User/Recordings/Entitlement repositories, StorageMonitor
  recorder/   ScreenRecorder.kt (engine)
  service/    RecorderService, CaptureConsentActivity, RecorderTileService
  overlay/    FloatingControls.kt
  ui/         theme, components, record, library, player, settings, paywall, onboarding, ClipFlowRoot, Vm
```

## Permissions

`FOREGROUND_SERVICE(_MEDIA_PROJECTION/_MICROPHONE)`, `RECORD_AUDIO`, `POST_NOTIFICATIONS` (13+), `SYSTEM_ALERT_WINDOW`
(floating pill). No storage permission is needed.

## Android version notes

10: scoped storage · 12: FGS launch limits · 13: notification permission · 14: single-use projection token, FGS type
required · 15/16: re-validate FGS rules on device.
