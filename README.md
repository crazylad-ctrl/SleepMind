# SleepMind — Personal AI Sleep Intelligence & Tracking System

SleepMind is a privacy-first, offline-capable Android application built with Kotlin, Jetpack Compose, Material 3, Room + SQLCipher (AES-256), Hilt, WorkManager, UsageStatsManager, and Google Health Connect.

## Modular Architecture (9 Gradle Modules)

- `:core` — Domain models (`PhoneActivityEvent`, `SleepSession`, `NighttimeInterruption`, `HealthVitalsSnapshot`, `SleepJournalEntry`, `SleepEnvironmentEntry`, `NapRecord`, `SmartAlarmConfig`, `CalibrationProfile`), circular clock-time statistics (`TimeUtils`).
- `:database` — Encrypted Room v2 database using SQLCipher + Android Keystore AES-256-GCM wrapped passphrase, explicit `MIGRATION_1_2`, DataStore preferences, and CSV/JSON/PDF/encrypted `.smbak` backup manager.
- `:tracking` — Passive signal collection (`UsageStatsCollector`, runtime `ScreenStateReceiver`, `BootCompletedReceiver`, periodic `SleepTrackingWorker`, and `DeviceCompatibilityHelper` with live Android API & Xiaomi/Redmi detection).
- `:sleep-engine` — Pure Kotlin, UI-independent rule-based `SleepEstimationEngine`, `NighttimeInterruptionDetector`, `NapDetector`, `CalibrationFeedbackEngine`, and `HealthConnectReconciler` (9 unit-tested edge-case scenarios).
- `:health-connect` — Official `androidx.health.connect:connect-client` integration reading sleep sessions, genuine wearable stages, HR, resting HR, SpO2, respiratory rate, steps, and exercise; writing deduplicated SleepMind estimates without fabricating stages.
- `:analytics` — Transparent 6-factor `SleepScoreCalculator` (0–100), daily/weekly/monthly `SleepAnalyticsEngine`, `PhoneSleepCorrelationAnalyzer` (with 5-night sample guardrail & scatter plot data), and offline `AiSleepCoachEngine` (with optional user-configured OpenAI-compatible API support).
- `:notifications` — Notification channels, periodic wind-down/bedtime/morning/weekly `ReminderWorker`, exact-alarm compliant `SmartAlarmScheduler`, and gradual-volume `SmartAlarmService`.
- `:ui` — Material 3 Dark/Light/System theme, interactive Compose Canvas charts with touch tooltips, and 5-tab navigation (Home, Trends, Insights, History, Settings).
- `:app` — Hilt application, `MainActivity`, `HealthConnectRationaleActivity`, `FileProvider`, and manifest permissions.

## Installing on Your Xiaomi Redmi Note 12 4G

1. Transfer `SleepMind-v1.0.0-debug.apk` to your Redmi Note 12 4G (USB cable, AirDrop alternative, or Google Drive).
2. Tap the APK in **Files** → allow **Install from unknown sources** for your file manager → tap **Install**.
3. Open **SleepMind** → tap **Enable Tracking** and **Grant Usage Access** (Settings → Privacy/Special app access → Usage access → SleepMind → Allow).
4. **Important for MIUI / HyperOS background reliability**:
   - Open **Settings → Apps → Manage apps → SleepMind → Battery saver** → select **No restrictions**.
   - Enable **Autostart** (if shown in MIUI/HyperOS App Info) so tracking resumes after phone reboots.
   - Optionally lock SleepMind in the Recents view if MIUI aggressively kills background workers.
5. **Health Connect Setup**:
   - On Android 14+, Health Connect is built into **Settings → Security & privacy → Privacy → Health Connect**.
   - On Android 13 or older, install **Health Connect** from the Google Play Store first.
   - In SleepMind → **Settings → Google Health Connect**, tap **Manage Permissions**, grant desired read/write scopes, then tap **Sync Now**.

## Privacy & Scientific Transparency

- **Local-first & Encrypted**: All data is stored locally in an AES-256 SQLCipher Room database with its key wrapped by Android Keystore. `android:allowBackup="false"`. Zero ad SDKs, zero third-party analytics SDKs.
- **Honest Passive Detection**: Screen inactivity does not prove biological sleep. SleepMind displays confidence scores, uncertainty ranges, supporting evidence, and alternative explanations, and **never fabricates REM/Deep/Light sleep stages** from phone usage.
- **Not a Medical Device**: Sleep scores, sleep debt, and AI coaching notes are habit-tracking estimates, not medical diagnoses.
