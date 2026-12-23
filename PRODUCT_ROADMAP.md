# SleepMind Product Roadmap

Date: December 23, 2026

## 1. Implemented Features (Current Release)

### Core Architecture & Privacy
- 100% offline first local storage (Android Room + DataStore; iOS UserDefaults/SwiftData; Web local state) with zero mandatory cloud accounts.
- Universal Android (API 26 to 35) and iOS (17+) parity with zero OEM or device specific bias.
- Transparent sensor provenance labeling (`Passive Phone`, `Health Connect`, `Apple Health`, `Manual`) with explicit confidence intervals and zero fabricated EEG sleep stages.

### Circadian Science & Analytics Engine (Android Kotlin, iOS Swift, Web JS)
- Phillips **Sleep Regularity Index (SRI)** across rolling 14 night schedules.
- Circular **MCTQ** clock arithmetic for sleep corrected chronotype (`MSFsc`) and **Social Jetlag (SJL)**.
- Borbély **Two Process** alertness and melatonin window curve.
- **Caffeine Half Life Decay** (`t1/2 = 5h`) bedtime load calculator.
- **Guarded Habit Tag Associations** requiring at least 5 yes nights and 5 no nights before displaying correlation deltas (preventing spurious claims).

### UX & Anti Orthosomnia Craft
- **Calm Mode** toggle across Android `HomeScreen.kt`, iOS `SleepMindApp.swift`, and Mobile Web `docs/index.html` to hide composite morning scores.
- **1 Tap Boundary Trimming** (`TrimWindowSheet` on iOS, `Correct Times` on Android, live trim sliders on Web).
- **Shift Worker Flexible Rollover** and **Partner or Pet in Bed** calibration toggles.
- **Bedside Rituals:** 4 · 7 · 8 breathing pacer, cognitive shuffle word cues, and procedural Web Audio noise generator.
- **Open Exports:** 1 tap `.csv` sleep log export and `.ics` melatonin window calendar export.

## 2. Prioritized Future Roadmap

### P1: Near Term (Next Sprint)
1. **Android Exact Alarm + Dismiss Challenges:** Extend `SmartAlarmScheduler.kt` with optional math/QR dismiss challenges (clean room reference from `SysAdminDoc/AlarmClockXtreme`) and an OEM agnostic battery optimization health check.
2. **iOS AlarmKit & Background Delivery:** Adopt iOS AlarmKit for resilient wake windows and `StanfordSpezi/SpeziHealthKit` anchored queries for incremental background sync.
3. **Kotlin Multiplatform (KMP) Shared Science Core:** Unify `CircadianAndRegularityEngine.kt` and `SleepMindEngine.swift` into a single KMP module (modeled on `vitoksmile/HealthKMP`) to eliminate duplicated math.

### P2: Medium Term
4. **Optional On Device Snore Detection (Zero Audio Storage):** Integrate a 400ms in memory YAMNet TFLite ring buffer (adapted from MIT `dragon1satanic/snorewatch`) with zero `INTERNET` permission and zero raw audio persistence.
5. **Home Screen Widgets & Live Activities:** Glanceable Melatonin Window countdown and last night duration widget on iOS WidgetKit and Android Glance.
6. **48 Hour Double Plotted Actogram:** Add toggleable 48 hour raster view (inspired by `circadia-bio/zeitR`) for shift workers and delayed sleep phase tracking.

## 3. Known Limitations

- **Phone Only Staging Boundary:** Without a connected wearable (Apple Watch, Wear OS, Oura, Garmin, or Health Connect source), SleepMind intentionally reports rest/inactivity windows rather than REM or Deep sleep stages.
- **Local Compile Verification:** Full Android Gradle JVM tests and iOS Xcode builds require a local JDK 17+ and Xcode 15+ toolchain.
