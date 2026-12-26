# SleepMind: Personal Sleep Intelligence & Circadian Tracking

SleepMind is an offline-first, privacy-first passive sleep intelligence app for **Android (API 26 to 35)**, **iOS (17+)**, and **Mobile Web**. All data stays on your device with zero ad SDKs and zero cloud lock-in.

## Direct Downloads from GitHub

Every push to `main` automatically builds and publishes ready-to-install binaries in this repository's **Releases** section (no login or zip extraction required):

1. **Android APK (`SleepMind-Android.apk`)**: Open **Releases** on the right sidebar and click **`SleepMind-Android.apk`** under **SleepMind Android APK (Latest)**.
2. **iOS IPA (`SleepMind-iOS-Unsigned.ipa`)**: Open **Releases** and click **`SleepMind-iOS-Unsigned.ipa`** under **SleepMind iOS IPA (Latest Unsigned)**.
3. **Web App (Installable PWA)**: Enable GitHub Pages from the `/docs` folder (`docs/index.html`) in repository Settings, then open it in Safari or Chrome and tap **Add to Home Screen**.

## How to Install

### Android (8.0 to 15 / API 26 to 35)
1. Download `SleepMind-Android.apk` directly from the **Releases** page on your Android device.
2. Open the downloaded `.apk` in your Files app, allow **Install from unknown sources** if prompted, and tap **Install**.
3. Open **SleepMind**, tap **Enable Tracking**, and grant **Usage Access** in Android Settings.
4. Set SleepMind battery usage to **Unrestricted** in Android App Info so background tracking runs reliably overnight.
5. Optional: Connect **Google Health Connect** in **Profile** to sync wearable sleep stages, heart rate, SpO2, and respiratory rate.

### iOS (17+)
1. Download `SleepMind-iOS-Unsigned.ipa` directly from the **Releases** page and sign/install it with AltStore, SideStore, Sideloadly, or Xcode (`iosApp/project.yml`).
2. Or open the GitHub Pages web app in Safari and tap **Share > Add to Home Screen** for instant offline use.

## Architecture

### Android (9 Gradle Modules, Kotlin + Jetpack Compose)
- `:core`: Domain models, circular clock-time statistics, and shared utilities.
- `:database`: Encrypted Room v2 database using SQLCipher + Android Keystore AES-256-GCM wrapped passphrase, DataStore preferences, and CSV/JSON/ICS/encrypted `.smbak` export.
- `:tracking`: Passive signal collection (`UsageStatsCollector`, `ScreenStateReceiver`, `BootCompletedReceiver`, `SleepTrackingWorker`, and `BackgroundHealthDiagnostics`).
- `:sleep-engine`: Rule-based `SleepEstimationEngine`, `NighttimeInterruptionDetector`, `NapDetector`, `CalibrationFeedbackEngine`, `HealthConnectReconciler`, Forger99 circadian ODE, Cole-Kripke & Sadeh epoch scorers, and MCTQ chronotype math.
- `:health-connect`: Official `androidx.health.connect:connect-client` integration with `UnifiedSleepStageNormalizer` for multi-wearable sleep stages and vitals.
- `:analytics`: 6-factor `SleepScoreCalculator` (0 to 100), daily/weekly/monthly analytics, phone-vs-sleep correlation, and offline deterministic `LocalSleepCoachAndNeedEngine`.
- `:notifications`: Wind-down, bedtime, morning, and weekly reminders plus smart alarm scheduling.
- `:ui`: Nocturnal Obsidian (default dark) and Apple Daylight (light) Material 3 theme, 360 degree radial sleep score ring, interactive Compose Canvas charts, and 5-tab navigation (`Today`, `Rhythm`, `Trends`, `Sleep`, `Profile`).
- `:app`: Hilt application, `MainActivity`, `HealthConnectRationaleActivity`, and manifest permissions.

### iOS (SwiftUI + HealthKit)
- `iosApp/SleepMind/`: Native SwiftUI app mirroring the Nocturnal Obsidian and Apple Daylight design, 5-tab layout (`Today`, `Rhythm`, `Trends`, `Sleep`, `Profile`), anchored HealthKit delta sync with `HKObserverQuery`, and offline circadian/coach engines.

### Mobile Web (`docs/index.html`)
- Zero-dependency single-file offline web app with localStorage persistence, Forger99 circadian light schedule, offline Web Audio soundscape mixer, live snore monitor, and Open mHealth JSON + `.ics` calendar export.

## Privacy & Scientific Transparency

- **Local-first & Encrypted**: Data stays on your device. Android uses an AES-256 SQLCipher Room database with its key wrapped by Android Keystore (`android:allowBackup="false"`). Zero ad SDKs and zero third-party analytics SDKs.
- **Honest Passive Detection**: Screen inactivity does not prove biological sleep. SleepMind displays confidence scores, uncertainty ranges, and supporting evidence, and never fabricates REM, Deep, or Light stages from phone usage alone.
- **Not a Medical Device**: Sleep scores, sleep debt, and coaching notes are habit-tracking estimates, not medical diagnoses.
