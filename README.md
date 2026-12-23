# Kural Pay

**Kural Pay** (குரல், "voice") announces every incoming UPI payment out loud,
with the sender's name and amount. It works with Google Pay, PhonePe, Paytm, BHIM,
Amazon Pay, CRED, MobiKwik, Freecharge, WhatsApp Pay and bank apps.

- 100% on-device: no servers, no analytics, no cloud backup. Only Google Play Billing (Pro subscription) talks to Google Play.
- Voice announcements in Tamil (default), Hindi and English.
- Android only (iOS doesn't let apps read other apps' notifications).

## Tech stack

Kotlin 2.1 · Jetpack Compose (Material 3) · Hilt · Room · DataStore · Coroutines/Flow ·
Navigation Compose (type-safe routes) · minSdk 24 · targetSdk 35

## Project structure

```
app/src/main/java/com/kuralpay/
├─ app/        KuralPayApp (Hilt), MainActivity, MainViewModel
├─ core/       listener, parser, dedup, announcer, sms, boot, oem    (Phases 2–8)
├─ data/       prefs (DataStore), db (Room), repo
├─ domain/     Payment, SourceApp, Settings, TodaySummary
└─ ui/         onboarding, dashboard, history, settings, debug, components, theme, navigation
```

## Build

1. Open the `kural-pay` folder in **Android Studio** (latest stable). It uses its bundled JDK 17.
2. If Android Studio reports that the Gradle wrapper is missing, accept its offer to create it,
   or run `gradle wrapper --gradle-version 8.11.1` once with a local Gradle install.
3. Let Gradle sync download dependencies.
4. Run the `app` configuration on a **real Android phone** (emulators don't receive real UPI notifications).

### Build variants

| Flavor | For | SMS backup |
|---|---|---|
| `play` | Google Play | ❌ no SMS permission at all (Play restricts SMS access) |
| `full` | Sideloading (APK) | ✅ optional bank-SMS backup, off by default |

In Android Studio pick the variant in **Build Variants** (e.g. `fullDebug`).

Command line (after the wrapper exists):

```
gradlew.bat assembleFullDebug        :: or assemblePlayDebug
gradlew.bat installFullDebug
gradlew.bat test                     :: unit tests for every variant
```

## Release

1. **Signing (once):** create a keystore and `keystore.properties`. The steps are in
   [`keystore.properties.example`](keystore.properties.example). Both files are git-ignored. Back them up:
   losing the keystore means you can't publish updates.
2. Increase `versionCode` / `versionName` in [`app/build.gradle.kts`](app/build.gradle.kts).
3. Build:

   ```
   gradlew.bat test
   gradlew.bat bundlePlayRelease      :: Google Play  -> app/build/outputs/bundle/playRelease/
   gradlew.bat assembleFullRelease    :: Sideload APK -> app/build/outputs/apk/full/release/
   ```

   Without `keystore.properties`, release outputs are built **unsigned** (fine for checking that the build works).
4. **Google Play:** follow [`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) for the listing text, Data safety answers,
   permission justifications and the pre-launch checklist. Host [`docs/PRIVACY_POLICY.md`](docs/PRIVACY_POLICY.md).
5. **Sideloading (full):** share the signed `app-full-release.apk`. Users allow "Install unknown apps" for their
   file manager or browser.

Release builds are shrunk and obfuscated by R8 ([`proguard-rules.pro`](app/proguard-rules.pro)): enum names
stored in the database are kept, and debug/info logs are stripped. Lint runs on release builds and fails on errors.

## Parser rules

Payment detection is driven by [`app/src/main/assets/parser_rules.json`](app/src/main/assets/parser_rules.json):

- **`reject`** rules run first and always win (sent money, requests, cashback, failed, refunds, bills, OTPs).
- **`common`** credit rules apply to every app; **`apps.<package>`** adds per-app `credit`/`reject`
  rules, `skipCategories` (e.g. WhatsApp chat messages) and `useCommon`.
- Patterns are Java regex (case-insensitive, multiline) with named groups `amount` (required),
  `name`, `vpa`, `utr`, and macros `${AMT}`, `${NAME}`, `${END}`, `${START}`, `${VPA}`.

To support new wording:

1. Copy the notification's exact title and text. Take a screenshot of the notification shade, or
   run `adb shell dumpsys notification --noredact` and find the package.
2. Add a sample to `app/src/test/resources/samples/notification_samples.json`
   (`expect: credit` with the exact fields, or `expect: ignore`; title on the first line).
3. Fix the rule until `gradlew.bat testPlayDebugUnitTest` passes.

The in-app Debug tab was removed before release.

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Skeleton, Gradle, Hilt, theme, navigation, empty screens, strings (en/ta/hi) | ✅ |
| 2 | Notification listener + log-only mode + Debug screen | ✅ |
| 3 | Parser engine + rules JSON + tests | ✅ |
| 4 | Room DB + dedup + repository | ✅ |
| 5 | Announcer (TTS, chime, Tamil/Hindi/English) | ✅ |
| 6 | Full UI (Settings, History, CSV export, 7-day chart) | ✅ |
| 7 | Reliability (boot, rebind, battery, autostart, health) | ✅ |
| 8 | SMS backup (`full` flavor) | ✅ |
| 9 | Polish & release (icon, R8, signing, Play docs) | ✅ |
