import Foundation
import HealthKit

/// Codable wrapper for HKQueryAnchor (adapted from StanfordSpezi/SpeziHealthKit, MIT).
struct SleepQueryAnchor: Codable, Sendable {
    let hkAnchor: HKQueryAnchor?

    init(_ hkAnchor: HKQueryAnchor? = nil) { self.hkAnchor = hkAnchor }

    init(from decoder: any Decoder) throws {
        let container = try decoder.singleValueContainer()
        if container.decodeNil() { self.hkAnchor = nil; return }
        let data = try container.decode(Data.self)
        self.hkAnchor = try NSKeyedUnarchiver.unarchivedObject(ofClass: HKQueryAnchor.self, from: data)
    }

    func encode(to encoder: any Encoder) throws {
        var container = encoder.singleValueContainer()
        guard let anchor = hkAnchor else { try container.encodeNil(); return }
        let data = try NSKeyedArchiver.archivedData(withRootObject: anchor, requiringSecureCoding: true)
        try container.encode(data)
    }
}

/// Honest iOS HealthKit integration for SleepMind with anchored delta sync,
/// background delivery observer, explicit write auth state, and multi-source overlap guard.
@MainActor
final class HealthKitManager: ObservableObject {
    private let store = HKHealthStore()
    private let anchorStorageKey = "sleepmind_hk_sleep_anchor_v1"
    private var observerQuery: HKObserverQuery?

    @Published var isAuthorized = false
    @Published var didAskWriteAuthorization = false
    @Published var canWriteSleep = false
    @Published var lastSyncLabel = "Not synced yet"
    @Published var importedNights: [NightWindow] = []

    var isAvailable: Bool { HKHealthStore.isHealthDataAvailable() }

    func refreshWriteAuthState() {
        guard let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) else { return }
        switch store.authorizationStatus(for: sleepType) {
        case .notDetermined:
            didAskWriteAuthorization = false; canWriteSleep = false
        case .sharingDenied:
            didAskWriteAuthorization = true; canWriteSleep = false
        case .sharingAuthorized:
            didAskWriteAuthorization = true; canWriteSleep = true
        @unknown default:
            didAskWriteAuthorization = false; canWriteSleep = false
        }
    }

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
            refreshWriteAuthState()
            await enableBackgroundSleepObserver()
            await syncAnchoredSleepDelta()
        } catch {
            lastSyncLabel = "Authorization failed"
        }
    }

    /// Registers HKObserverQuery + enableBackgroundDelivery (SpeziHealthKit pattern: always calls completionHandler).
    func enableBackgroundSleepObserver() async {
        guard isAvailable, observerQuery == nil,
              let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) else { return }
        let query = HKObserverQuery(sampleType: sleepType, predicate: nil) { [weak self] _, completionHandler, error in
            if error != nil {
                completionHandler()
                return
            }
            Task { @MainActor in
                await self?.syncAnchoredSleepDelta()
                completionHandler()
            }
        }
        observerQuery = query
        store.execute(query)
        try? await store.enableBackgroundDelivery(for: sleepType, frequency: .hourly)
    }

    /// Incremental HKAnchoredObjectQueryDescriptor delta sync with multi-source separation.
    func syncAnchoredSleepDelta() async {
        guard isAvailable else { return }
        let sleepType = HKCategoryType(.sleepAnalysis)
        let savedAnchor = loadAnchor()
        let descriptor = HKAnchoredObjectQueryDescriptor<HKCategorySample>(
            predicates: [.categorySample(type: sleepType)],
            anchor: savedAnchor.hkAnchor
        )
        do {
            let result = try await descriptor.result(for: store)
            saveAnchor(SleepQueryAnchor(result.newAnchor))
            let samples = result.addedSamples
            if !samples.isEmpty {
                mergeSamplesBySource(samples)
            }
            let timeFmt = DateFormatter()
            timeFmt.dateFormat = "HH:mm"
            lastSyncLabel = "Delta synced \(timeFmt.string(from: Date())) · \(importedNights.count) nights"
        } catch {
            lastSyncLabel = "Delta sync error"
        }
    }

    /// Separates samples by sourceRevision.source before grouping to prevent Watch + app double counting.
    private func mergeSamplesBySource(_ samples: [HKCategorySample]) {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        let dayFmt = DateFormatter()
        dayFmt.dateFormat = "EEE"
        let cal = Calendar.current

        var buckets: [String: (start: Date, end: Date, source: String)] = [:]
        for sample in samples {
            guard sample.value != HKCategoryValueSleepAnalysis.inBed.rawValue else { continue }
            let shifted = sample.startDate.addingTimeInterval(-12 * 3600)
            let dayKey = formatter.string(from: shifted)
            let src = sample.sourceRevision.source.name
            let compositeKey = "\(dayKey)|\(src)"
            if let existing = buckets[compositeKey] {
                buckets[compositeKey] = (min(existing.start, sample.startDate), max(existing.end, sample.endDate), src)
            } else {
                buckets[compositeKey] = (sample.startDate, sample.endDate, src)
            }
        }

        // Pick primary source per date (prefer Apple Watch if multiple sources exist for same night)
        var perDate: [String: (start: Date, end: Date, source: String)] = [:]
        for (compKey, val) in buckets {
            let dateKey = String(compKey.split(separator: "|").first ?? "")
            if let prev = perDate[dateKey] {
                if val.source.localizedCaseInsensitiveContains("Watch") && !prev.source.localizedCaseInsensitiveContains("Watch") {
                    perDate[dateKey] = val
                }
            } else {
                perDate[dateKey] = val
            }
        }

        importedNights = perDate.keys.sorted().compactMap { key in
            guard let b = perDate[key],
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
    }

    private func loadAnchor() -> SleepQueryAnchor {
        guard let data = UserDefaults.standard.data(forKey: anchorStorageKey),
              let decoded = try? JSONDecoder().decode(SleepQueryAnchor.self, from: data) else {
            return SleepQueryAnchor(nil)
        }
        return decoded
    }

    private func saveAnchor(_ anchor: SleepQueryAnchor) {
        if let data = try? JSONEncoder().encode(anchor) {
            UserDefaults.standard.set(data, forKey: anchorStorageKey)
        }
    }

    /// Writes an honest passive/manual sleep estimate to HealthKit using `.asleepUnspecified`.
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
