# Google Play release checklist – ClipFlow

Policies change. Treat this as a working list and re-check the linked Play Console pages before each submission.
Items marked **[code]** are already implemented in this repo; **[you]** needs your action.

## 1. Build and signing
- [code] R8 shrink/obfuscate/optimize enabled for `release` (`app/build.gradle.kts`, rules in `app/src/main/keepRules/rules.keep`).
- [code] Signing config reads `keystore.properties` (git-ignored) or env vars `CLIPFLOW_STORE_FILE`, `CLIPFLOW_STORE_PASSWORD`, `CLIPFLOW_KEY_ALIAS`, `CLIPFLOW_KEY_PASSWORD`.
- [you] Create an upload key: `keytool -genkeypair -v -keystore clipflow-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`. Back it up offline. **Never commit it.**
- [you] Enrol in **Play App Signing** (Google holds the app-signing key; you keep only the upload key).
- [you] Upload an **Android App Bundle**: `gradlew :app:bundleRelease`. Increase `versionCode` for every upload.
- [you] Upload `app/build/outputs/mapping/release/mapping.txt` so crash stack traces are readable.
- [code] No native code, so 64-bit requirements are met.
- [you] Keep `targetSdk` at the level Play currently requires (check "Target API level requirements").
- [code] Lint runs on release builds and fails on errors.

## 2. Security hardening
| Control | Status |
|---|---|
| No `INTERNET` permission, so recordings cannot leave the device | [code] |
| `allowBackup=false` and empty backup/extraction rules (plan and settings can't be restored from a backup) | [code] |
| Cleartext traffic disabled | [code] |
| Only the Quick Settings tile is exported, guarded by `BIND_QUICK_SETTINGS_TILE` | [code] |
| Service/activities `exported=false` | [code] |
| Scoped storage via MediaStore; no storage permissions | [code] |
| Shared via `content://` URIs with temporary read grants, never `file://` | [code] |
| Debug billing grants Premium only in debuggable builds; release refuses | [code] |
| Free-plan limits enforced in UI **and** in `RecorderService` (unit-tested in `PlanTest`) | [code] |
| Verbose logs stripped in release | [code] |
| **Verify purchases with Play Billing on every launch** (cached plan is not proof) | [you] before release |
| Add Play Integrity / server-side receipt validation if you sell a lifetime plan at scale | [you] optional |

## 3. Play Console declarations
1. **Foreground service types** (App content > Foreground service): declare `mediaProjection`, `microphone` and `camera` (the camera type is only used by the optional face-camera bubble; each type needs its own explanation and short demo video).
   - Also check the **Permissions declaration** for CAMERA is accurate, and mention phone-audio capture and the face camera in the store description and Data safety notes (nothing is collected or shared).
   Provide a short video showing: tap Record > system capture dialog > notification with Stop > saved video.
2. **Permissions**
   - `RECORD_AUDIO`: microphone narration in recordings, user-initiated, indicated by the system mic indicator.
   - `SYSTEM_ALERT_WINDOW`: the floating pause/stop control. It is optional; the app works without it. Be ready to justify it in the listing/review notes.
   - `POST_NOTIFICATIONS`: required recording-status notification.
3. **Accessibility API declaration (IMPORTANT):** `ScreenshotService` is an AccessibilityService used only for the optional
   "screenshot while recording" button. Play requires a declaration form and a **prominent in-app disclosure** before the user
   is sent to Accessibility settings. The Settings card explains it, but add a confirm dialog with the same wording before
   release. The service is non-essential and opt-in. If review pushes back, remove it (delete the manifest `<service>`, the
   Settings card and the pill button); nothing else depends on it.
4. **Data safety form:** no data collected or shared (everything stays on device). Purchases are handled by Google Play. If you later add analytics/crash reporting/ads, update this form first.
5. **Privacy policy URL:** required (the app uses microphone and screen capture). Template: `docs/PRIVACY_POLICY.md`; host it on a public URL.
6. **App access / ads / content rating / target audience:** complete the questionnaires. Do not target children.
7. **Subscriptions** (only when `Monetization.ENABLED` is turned on; skip while the app is fully free): clear price, billing period, trial and cancellation info on the paywall; link to Terms and Privacy; "Restore purchases" present [code]. Replace the placeholder prices with prices loaded from Play Billing.

## 4. Store listing content rules
- Don't claim to record DRM/protected apps, calls, or with the screen off. Those don't work and are misleading.
- Don't use competitor names/logos or "official" wording. Screenshots must show the real app.
- Remind users to respect other people's privacy and local recording laws (in-app: onboarding and listing text).
- Provide: app name, short and full description, 512 px icon, 1024x500 feature graphic, 2-8 phone screenshots.

## 5. Testing before production
- Test on Android 10, 12, 13, 14, 15/16 devices or emulators: capture, pause/resume, notification actions, tile, overlay, rotation, low storage, mic denied, notification denied, consent cancelled.
- Run `gradlew testDebugUnitTest lintRelease`.
- Install the **release** (minified) build and repeat a recording: this catches R8 problems.
- Use Internal testing, then Closed testing. New personal developer accounts must meet Google's closed-test requirements (number of testers and days) before applying for production. Check the current numbers in Play Console.
- Use a staged rollout (e.g. 10% > 50% > 100%) and watch Android vitals (crashes, ANRs).

## 6. Before every release
- [ ] versionCode bumped, versionName updated
- [ ] `gradlew clean testDebugUnitTest lintRelease bundleRelease` passes
- [ ] Real Play Billing in place, placeholder prices removed
- [ ] Privacy policy URL live and matching the Data safety form
- [ ] mapping.txt uploaded
- [ ] Keystore and `keystore.properties` are NOT in git (`git status`)
