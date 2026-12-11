# ClipFlow – System Design

## 1. Layers (dependencies point down only)

```
 UI (Compose)        ui/record  ui/library  ui/player  ui/settings  ui/components  ui/theme
   │  observes StateFlow, sends intents via ViewModel or Service commands
 Presentation        AppViewModel (config + recorder state)   LibraryViewModel (list/rename/delete)
   │
 System surfaces     service/RecorderService  (foreground; owns a session)
                     service/CaptureConsentActivity (permissions -> projection consent)
                     service/RecorderTileService (Quick Settings)
                     overlay/FloatingControls (WindowManager + ComposeView)
   │
 Engine              recorder/RecorderEngine  <- ScreenRecorder (MediaProjection + VirtualDisplay + MediaRecorder)
   │
 Data                data/SettingsRepository (DataStore)   data/RecordingsRepository (MediaStore)
 Core                core/Models.kt  (RecordingConfig, RecorderState, enums)
```

## 2. Key decisions

| Decision | Why |
|---|---|
| **One `RecorderState` StateFlow** in `AppContainer`, written only by `RecorderService` | UI, notification, tile and overlay can never disagree. The UI never binds to the service. |
| **Service owns the session; UI is stateless** | Recording must survive the Activity dying. Commands go in as `Intent` actions (START/PAUSE/RESUME/STOP). |
| **`CaptureConsentActivity` trampoline** | One path for "start" from app button *and* tile: permissions -> system consent -> service. |
| **Foreground first, projection second** | Android 14+: `startForeground(mediaProjection)` must precede `getMediaProjection`; token is single-use, so it is forwarded immediately. |
| **MediaStore is the library** (no Room) | Single source of truth, files appear in Gallery, no sync bugs, no storage permission on API 29+ (`IS_PENDING` while writing). Room can be added only if we need tags/folders/cloud state. |
| **`RecorderEngine` interface** | v1 uses `MediaRecorder` (pause/resume, mic, AAC). Internal audio (`AudioPlaybackCapture`) requires `AudioRecord` + `MediaCodec` + `MediaMuxer`; that's a drop-in engine, no service/UI changes. |
| **Hand-rolled DI (`AppContainer`)** | Three singletons; avoids KSP/Hilt coupling with AGP 9. Move to Hilt if the graph grows. |
| **Fixed brand palette, not dynamic color** | The red record affordance must stay recognisable. |

## 2b. Free / Premium design

- `core/Plan.kt` is the only place that knows the limits; UI gates call `plan.allows(...)`.
- **Defence in depth:** `AppViewModel.config` clamps for display, `RecorderService` clamps again before capture.
- `BillingGateway` is the payment seam (`DebugBilling` today; Play Billing before release).
- Guard rails run in the service tick loop: auto-stop timer and low-storage stop (`RecorderState.Stopped(reason)`).

## 2c. Editing, languages, widget, screenshots

- **Trim** (`data/VideoTrimmer.kt`): MediaExtractor to MediaMuxer sample copy, no re-encode. Fast and lossless, cuts snap to the
  previous keyframe. Always writes a new MediaStore file; the original is never touched.
- **Languages** (`core/AppLocale.kt`): choice kept in SharedPreferences (needed synchronously in `attachBaseContext`); each Activity
  and the recorder service wrap their base context, and changing language calls `recreate()`. Strings live in `res/values-*`
  (hi, te, kn, ta, ml), generated from one table so no key can be missing in a language. Legal text, paywall and error notices
  are still English.
- **Widget and shortcut:** `widget/RecordWidget` and `res/xml/shortcuts.xml` both launch `CaptureConsentActivity`, the same entry the
  app button and Quick Settings tile use, so all four share one code path.
- **Screenshot while recording:** a still cannot be taken from MediaProjection without extra capture, so an opt-in
  AccessibilityService (`ScreenshotService`) calls `takeScreenshot` (API 30+; API 29 falls back to the system screenshot action).
  The pill hides for ~0.25 s so it is not in the picture.

## 3. Session lifecycle

```
Idle --tap--> [perms] -> [consent] -> Countdown(n..1) -> Recording <-> Paused -> Saving -> Idle
                   cancel -> Idle                              \-> Failed(msg)
Stop sources: in-app button, notification action, floating pill, QS tile, system "stop sharing" chip
```

## 4. Android version matrix handled in code

- **10 (29)** minSdk: MediaStore scoped storage, `loadThumbnail`.
- **12** FGS launch limits: service is started from a visible activity only.
- **13** `POST_NOTIFICATIONS` requested in the consent flow.
- **14** FGS type `mediaProjection`, callback registered before `createVirtualDisplay`, single-use token.
- **15/16** Declared `FOREGROUND_SERVICE_MEDIA_PROJECTION` + `_MICROPHONE`; re-validate on device.

## 5. Status vs. the requirement list

| Done | Not yet (planned, in priority order) |
|---|---|
| Free/Premium gating (switched off via `Monetization.ENABLED`), paywall (stub billing), trim and merge, widget and shortcut, screenshot button, six languages, fonts, storage monitor, auto-stop, library search/sort/favorites, onboarding, Screen capture, FGS, mic audio, pause/resume/stop, notification actions, floating pill, MediaStore save, library grid + thumbnails, player, share, rename/delete, QS tile, resolution/fps/bitrate/countdown, dark/light | Internal audio (new engine), facecam (Camera2 overlay), touch indicators (needs user-granted secure setting), biometric lock, re-encoding editor (speed, crop), scheduled recording, cloud backup, premium gating (Play Billing) |

## 6. Known limits (don't promise in marketing)
Protected (`FLAG_SECURE`/DRM) apps record black; no screen-off recording; the floating pill is captured in the video (tap its dot to collapse).
