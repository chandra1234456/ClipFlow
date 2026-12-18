<div align="center">

<img src="docs/screenshots/app-icon.png" width="120" alt="ClipFlow icon" />

# ClipFlow

**A modern, no-watermark screen recorder for Android, built with Jetpack Compose.**

![Platform](https://img.shields.io/badge/platform-Android%2010%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-29-blue)
![targetSdk](https://img.shields.io/badge/targetSdk-37-blue)

</div>

ClipFlow records your screen with one tap, with microphone narration, a countdown, and controls you can reach from the
notification, a floating pill, the Quick Settings tile, a home-screen widget or an app shortcut. Recordings stay on your
device, there is **no watermark and no time limit**, and you can trim and merge clips, in six languages. All features are
currently unlocked; a Free/Premium split is built in but switched off (see [Monetisation](#monetisation)).

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/record.png" width="220" /><br/><sub><b>Record</b></sub></td>
    <td align="center"><img src="docs/screenshots/recording.png" width="220" /><br/><sub><b>Recording</b> (with floating pill)</sub></td>
    <td align="center"><img src="docs/screenshots/player.png" width="220" /><br/><sub><b>Player</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/library.png" width="220" /><br/><sub><b>Library</b></sub></td>
    <td align="center"><img src="docs/screenshots/settings.png" width="220" /><br/><sub><b>Settings</b></sub></td>
    <td align="center"><img src="docs/screenshots/settings-2.png" width="220" /><br/><sub><b>Settings (more)</b></sub></td>
  </tr>
</table>

> Dark theme shown. The app also has a light theme and follows the system setting by default.
> Screenshots were captured on a physical Android device and predate the Edit tab, the intro pages, the Language and Font
> cards and the tutorial screen; refresh them after the next build.
> Captured on a physical Android device. The Library shot is the empty state; the Player shot is playing back a clip recorded
> with ClipFlow itself.

## Features

> The Free and Premium columns describe the built-in plan split. While `Monetization.ENABLED = false` (the current state),
> every user gets the Premium column.

| Feature | Free | Premium |
|---|:---:|:---:|
| Screen recording, portrait and landscape | ✅ | ✅ |
| No watermark, no time limit | ✅ | ✅ |
| Resolution | up to 1080p | up to 4K* |
| Frame rate | 30 fps | 30 / 60 fps* |
| Bitrate | 2–12 Mbps | 2–40 Mbps |
| Audio: none, microphone, **phone (internal) audio**, or both (Android 10+) | ✅ | ✅ |
| Pause / resume / stop | ✅ | ✅ |
| Countdown (off / 3 / 5 / 10 s) and auto-stop timer | ✅ | ✅ |
| Notification with Pause and Stop | ✅ | ✅ |
| Floating draggable control pill | ✅ | ✅ |
| Quick Settings tile | ✅ | ✅ |
| Storage monitor, time-left estimate, auto-stop on low space | ✅ | ✅ |
| Library: thumbnails, search, sort, favorites, rename, delete, share | ✅ | ✅ |
| In-app video player with seek and ±10 s skip | ✅ | ✅ |
| Dark / light / system theme, adaptive phone and tablet layout | ✅ | ✅ |
| **Trim** (Edit tab): cut start/end, saves a copy, original kept | ✅ | ✅ |
| **Merge** several clips into one, in the order you tap them (Edit tab) | ✅ | ✅ |
| **Home-screen widget** and **long-press app shortcut** to start recording | ✅ | ✅ |
| **Screenshot button** on the floating pill (opt-in accessibility service) | ✅ | ✅ |
| **Area screenshot**: Settings switch shows a floating button; drag a box over the area and capture it (Android 11+, same accessibility service) | ✅ | ✅ |
| **Face camera** bubble (front camera, drag and resize, recorded with the screen) | ✅ | ✅ |
| **Draw on screen** with pen and highlighter from the floating pill | ✅ | ✅ |
| Optional **"Made with ClipFlow"** mark (off by default) and **shake to stop** | ✅ | ✅ |
| **Share card** after each recording: WhatsApp, YouTube, Instagram or any app | ✅ | ✅ |
| **Save as GIF** from the Trim screen (up to 12 s) and **Compress and share** (480p / 720p copy) | ✅ | ✅ |
| **Languages:** English, Hindi, Telugu, Kannada, Tamil, Malayalam | ✅ | ✅ |
| **Fonts:** System, Inter, Nunito, Montserrat, Open Sans (bundled, open-source) | ✅ | ✅ |
| **Before you record** checklist (permissions, protected-app and Do-Not-Disturb tips) | ✅ | ✅ |
| **How to use** guide with feature list and a bundled sample tutorial video | ✅ | ✅ |
| Battery-optimization guidance | ✅ | ✅ |

\* Device-dependent: the phone's hardware encoder decides what is actually available.

### Roadmap (not built yet)
Internal audio (`AudioPlaybackCapture` with a MediaCodec engine), facecam overlay (Camera2), touch indicators,
re-encoding editor (speed, crop, merging clips of different sizes), biometric-locked private library, scheduled recording, cloud backup, real Play Billing.

### Known Android limits
Protected apps (banking, DRM video) record as black · no screen-off recording · the floating pill is captured in the video
(tap its dot to collapse it).

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.2.10 |
| UI | Jetpack Compose, Material 3 (Compose BOM 2026.02.01), `material-icons-extended` |
| Navigation | Navigation Compose 2.9.0 (adaptive: bottom bar on phones, side rail on tablets) |
| Architecture | Layered MVVM, unidirectional data flow with `StateFlow`, hand-rolled DI (`AppContainer`) |
| Async | Kotlin Coroutines and Flow |
| Lifecycle | AndroidX Lifecycle 2.11.1 (`ViewModel`, `collectAsStateWithLifecycle`), Activity Compose 1.13.0 |
| Screen capture | `MediaProjection`, `VirtualDisplay`, `MediaRecorder` behind a `RecorderEngine` interface |
| Background work | Foreground Service (`mediaProjection` + `microphone` types), `TileService` |
| Overlay | `WindowManager` with `ComposeView` (`SYSTEM_ALERT_WINDOW`) |
| Storage | `MediaStore` (scoped storage, no storage permission) and DataStore Preferences 1.1.7 |
| Playback | `VideoView` with custom Compose controls |
| Monetisation | `BillingGateway` seam (debug stub today, Google Play Billing planned) |
| Build | Gradle 9.6 (Kotlin DSL), Android Gradle Plugin 9.4.1, version catalog, build and configuration caching |
| Release | R8 shrink and obfuscation, signing from a git-ignored `keystore.properties` or CI env vars, lint on release |
| Testing | JUnit 4 (plan and entitlement rules) |
| SDK | minSdk 29 (Android 10) · compileSdk / targetSdk 37 · JDK 17 |

## Architecture

```
UI (Compose)       ui/record  ui/library  ui/player  ui/settings  ui/paywall  ui/onboarding  ui/legal  ui/components  ui/theme
Presentation       ui/Vm.kt  ->  AppViewModel, LibraryViewModel (+ VmFactory)
System surfaces    service/RecorderService · CaptureConsentActivity · RecorderTileService · overlay/FloatingControls
Engine             recorder/RecorderEngine  <-  ScreenRecorder
Data               data/SettingsRepository · UserRepository · RecordingsRepository · EntitlementRepository · StorageMonitor
Core               core/Models.kt (config + RecorderState) · core/Plan.kt (Free / Premium rules)
```

Key ideas (details in [ARCHITECTURE.md](ARCHITECTURE.md)):

- **One `RecorderState` flow**, written only by `RecorderService`. The UI, notification, tile and overlay all read it, so
  they can never disagree.
- **The service owns the recording session.** The UI is stateless, so a recording survives the app being closed.
- **MediaStore is the library.** There is no duplicate database, and files appear in the system gallery.
- **Plan rules live in one file** (`core/Plan.kt`) and are enforced in the UI and again in the service (`clampTo`).
- **The capture engine is an interface**, so a MediaCodec pipeline (needed for internal audio) can replace `MediaRecorder`
  without touching the service or UI.

## Getting started

**Requirements:** Android Studio (recent stable), JDK 17+, an Android 10+ device or emulator.

```bash
git clone <your-repo-url>
cd ClipFlow
```

1. Open the folder in Android Studio and let Gradle sync.
2. Run the `app` configuration on a device or emulator.
3. Allow microphone and notifications when asked, then confirm Android's screen-capture dialog.
4. Optional: grant "Display over other apps" for the floating pill, and add the **Record screen** tile in Quick Settings.

Build from the command line:

```powershell
.\gradlew.bat :app:assembleDebug        # debug APK
.\gradlew.bat testDebugUnitTest         # unit tests
.\gradlew.bat :app:bundleRelease        # signed release bundle (needs keystore.properties)
```

Debug builds include a **Debug: Premium plan** switch on the paywall so you can test gating without a purchase.

## Monetisation

> **Current state: everything is unlocked.** `Monetization.ENABLED = false` in `core/Plan.kt` gives every user the full
> feature set and hides all Pro/Premium labels, locks, the paywall entry and upgrade buttons. Set it to `true` to bring back
> the Free/Premium split described below (the paywall, plan gates and billing seam are all still in the code).

- `core/Plan.kt` defines `Plan`, `Limits`, the `allows(...)` checks and the paywall comparison table.
- `data/EntitlementRepository.kt` holds the plan and talks to a `BillingGateway`.
- Today `DebugBilling` grants Premium only in debuggable builds and refuses in release builds. Paywall prices (INR) are placeholders.
- To ship: implement `PlayBilling : BillingGateway` with Google Play Billing, create the products in Play Console, swap it in
  `AppContainer`, and re-verify purchases on every launch (a cached plan is not proof of purchase).

## Security and release

- Release builds use R8, are signed from `keystore.properties` or CI env vars, and run lint with errors failing the build.
- No `INTERNET` permission, backups disabled, minimal exported components, scoped storage only.
- Never commit `keystore.properties`, `*.jks` or `*.keystore` (they are git-ignored).
- Full Play Store steps (declarations, Data safety, signing, testing): [docs/PLAY_STORE_CHECKLIST.md](docs/PLAY_STORE_CHECKLIST.md).
- Privacy policy template: [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md).

## Project layout

```
app/src/main/java/com/chandra/clipflow/
  ClipFlowApp.kt, MainActivity.kt
  core/       Models.kt, Plan.kt
  data/       Settings / User / Recordings / Entitlement repositories, StorageMonitor
  recorder/   ScreenRecorder.kt (capture engine)
  service/    RecorderService, CaptureConsentActivity, RecorderTileService
  overlay/    FloatingControls.kt
  ui/         theme, components, record, library, player, settings, paywall, onboarding, legal, ClipFlowRoot, Vm
docs/         ARCHITECTURE, PLAY_STORE_CHECKLIST, PRIVACY_POLICY, screenshots, store assets
```

## Third-party assets

Fonts: Inter, Nunito, Montserrat and Open Sans, SIL Open Font License 1.1. See [docs/licenses/FONTS.md](docs/licenses/FONTS.md).

## Permissions

| Permission | Why |
|---|---|
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `FOREGROUND_SERVICE_MICROPHONE` | Keep recording alive in the background |
| `RECORD_AUDIO` | Optional microphone narration |
| `POST_NOTIFICATIONS` (Android 13+) | Recording status notification with Pause and Stop |
| `SYSTEM_ALERT_WINDOW` | Optional floating control pill |
| Accessibility service (`BIND_ACCESSIBILITY_SERVICE`), opt-in | Only to take the screenshot the user asks for. No events subscribed, no screen content read |

No storage permission is needed: videos are saved through MediaStore.

## Android version notes

| Version | Handled |
|---|---|
| 10 | Scoped storage, thumbnails via `loadThumbnail` |
| 12 | Foreground-service launch limits: the service starts from a visible activity |
| 13 | Notification permission requested before recording |
| 14 | Foreground service type required, single-use projection token, entire-screen capture option |
| 15 / 16 | Foreground-service rules declared; re-validate on device |

## Contributing

Issues and pull requests are welcome. Please keep gating rules in `core/Plan.kt`, keep new UI in Compose, and add a unit
test for any rule that changes what Free users can do.

## License

License to be decided by the project owner (add a `LICENSE` file before publishing the repository).
