# Kural Pay

**Kural Pay** (குரல், "voice") announces every incoming UPI payment out loud,
with the sender's name and amount. It works with Google Pay, PhonePe, Paytm, BHIM,
Amazon Pay, CRED, MobiKwik, Freecharge, WhatsApp Pay and bank apps.

- 100% on-device: no internet permission, no analytics, no cloud backup.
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

Command line (after the wrapper exists):

```
gradlew.bat assembleDebug
gradlew.bat testDebugUnitTest
```

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 1 | Skeleton, Gradle, Hilt, theme, navigation, empty screens, strings (en/ta/hi) | ✅ |
| 2 | Notification listener + log-only mode + Debug screen | ⏳ |
| 3 | Parser engine + rules JSON + tests | ⏳ |
| 4 | Room DB + dedup + repository | ⏳ |
| 5 | Announcer (TTS, chime, Tamil/Hindi/English) | ⏳ |
| 6 | Full UI | ⏳ |
| 7 | Reliability (boot, rebind, battery, autostart, health) | ⏳ |
| 8 | SMS backup (`full` flavor) | ⏳ |
| 9 | Polish & release | ⏳ |
