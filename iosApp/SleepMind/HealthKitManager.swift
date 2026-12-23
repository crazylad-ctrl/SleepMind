import Foundation
import HealthKit

/// Honest iOS HealthKit integration for SleepMind.
/// Strictly distinguishes Apple Watch wearable sleep stages from passive/manual session bounds
/// and never fabricates REM, Core, or Deep stages from phone inactivity.
@MainActor
final class HealthKitManager: ObservableObject {
    private let store = HKHealthStore()
    @Published var isAuthorized = false
    @Published var lastSyncLabel = "Not synced yet"
    @Published var importedNights: [NightWindow] = []

    var isAvailable: Bool { HKHealthStore.isHealthDataAvailable() }

    func requestAuthorization() async {
        guard isAvailable,
              let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis),
              let hrType = HKObjectType.quantityType(forIdentifier: .restingHeartRate),
              let hrvType = HKObjectType.quantityType(forIdentifier: .heartRateVariabilitySDNN),
              let respType = HKObjectType.quantityType(forIdentifier: .respiratoryRate) else {
            return
        }
        let readTypes: Set<HKObjectType> = [sleepType, hrType, hrvType, respType]
        let writeTypes: Set<HKSampleType> = [sleepType]
        do {
            try await store.requestAuthorization(toShare: writeTypes, read: readTypes)
            isAuthorized = true
            await syncLast14Nights()
        } catch {
            lastSyncLabel = "Authorization failed"
        }
    }

    func syncLast14Nights() async {
        guard isAvailable,
              let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) else { return }
        let end = Date()
        let start = Calendar.current.date(byAdding: .day, value: -14, to: end) ?? end
        let predicate = HKQuery.predicateForSamples(withStart: start, end: end, options: .strictStartDate)

        let samples: [HKCategorySample] = await withCheckedContinuation { cont in
            let query = HKSampleQuery(
                sampleType: sleepType,
                predicate: predicate,
                limit: HKObjectQueryNoLimit,
                sortDescriptors: [NSSortDescriptor(key: HKSampleSortIdentifierStartDate, ascending: true)]
            ) { _, results, _ in
                cont.resume(returning: (results as? [HKCategorySample]) ?? [])
            }
            store.execute(query)
        }

        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        let dayFmt = DateFormatter()
        dayFmt.dateFormat = "EEE"

        // Group samples by noon-anchored bucket to avoid splitting midnight crossings
        var buckets: [String: (start: Date, end: Date, source: String)] = [:]
        for sample in samples {
            guard sample.value != HKCategoryValueSleepAnalysis.inBed.rawValue else { continue }
            let shifted = sample.startDate.addingTimeInterval(-12 * 3600)
            let key = formatter.string(from: shifted)
            let src = sample.sourceRevision.source.name
            if let existing = buckets[key] {
                buckets[key] = (min(existing.start, sample.startDate), max(existing.end, sample.endDate), src)
            } else {
                buckets[key] = (sample.startDate, sample.endDate, src)
            }
        }

        let cal = Calendar.current
        importedNights = buckets.keys.sorted().compactMap { key in
            guard let b = buckets[key],
                  let noon = cal.date(bySettingHour: 12, minute: 0, second: 0, of: b.start.addingTimeInterval(-12 * 3600)) else { return nil }
            let onset = Int(b.start.timeIntervalSince(noon) / 60)
            let wake = Int(b.end.timeIntervalSince(noon) / 60)
            let weekday = cal.component(.weekday, from: b.end)
            return NightWindow(
                dateISO: key,
                dayLabel: dayFmt.string(from: b.end),
                isFreeDay: weekday == 1 || weekday == 7,
                onsetMinFromNoon: onset,
                wakeMinFromNoon: wake,
                sourceLabel: "HealthKit · \(b.source)"
            )
        }

        let timeFmt = DateFormatter()
        timeFmt.dateFormat = "HH:mm"
        lastSyncLabel = "Synced \(timeFmt.string(from: Date())) · \(importedNights.count) nights"
    }

    /// Writes an honest passive/manual sleep estimate to HealthKit using `.asleepUnspecified`
    /// (never fabricating `.asleepREM` or `.asleepDeep`).
    func writeEstimatedSession(start: Date, end: Date) async throws {
        guard isAvailable,
              let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) else { return }
        let sample = HKCategorySample(
            type: sleepType,
            value: HKCategoryValueSleepAnalysis.asleepUnspecified.rawValue,
            start: start,
            end: end,
            metadata: ["SleepMindProvenance": "EstimatedOrManual"]
        )
        try await store.save(sample)
    }
}
