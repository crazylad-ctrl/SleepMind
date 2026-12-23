# SleepMind for iOS (SwiftUI + HealthKit)

Native iOS 17+ companion sharing 1:1 visual tokens (Warm Alabaster `#F7F3EC` / Deep Obsidian `#0E0F10`) and sleep-science math with the Android Kotlin app.

## Opening in Xcode (macOS)
1. Open Xcode → **File → New → Project → iOS App** (`SleepMind`, Interface: SwiftUI, Language: Swift).
2. Drag `SleepMindEngine.swift`, `HealthKitManager.swift`, and `SleepMindApp.swift` into the project target (replacing the starter `ContentView.swift` / `App.swift`).
3. Under **Signing & Capabilities**, click **+ Capability → HealthKit**, and add `NSHealthShareUsageDescription` and `NSHealthUpdateUsageDescription` to `Info.plist`.
