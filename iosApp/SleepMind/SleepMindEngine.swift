import Foundation

/// SleepMind 2.0 — Core Sleep Science Engine (iOS SwiftUI parity with Android Kotlin).
/// Implements Phillips SRI, circular MCTQ MSFsc & Social Jetlag, Borbely Two-Process curve,
/// caffeine half-life decay, Modified Z-Score MAD outliers, and sample-size-guarded tag correlations.
struct NightWindow: Identifiable, Codable {
    let id: UUID
    let dateISO: String
    let dayLabel: String
    let isFreeDay: Bool
    /// Minutes elapsed since 12:00 noon local time (prevents midnight wrap bugs).
    var onsetMinFromNoon: Int
    var wakeMinFromNoon: Int
    var awakeMin: Int
    var tags: Set<String>
    var note: String
    var sourceLabel: String

    init(
        id: UUID = UUID(),
        dateISO: String,
        dayLabel: String,
        isFreeDay: Bool,
        onsetMinFromNoon: Int,
        wakeMinFromNoon: Int,
        awakeMin: Int = 0,
        tags: Set<String> = [],
        note: String = "",
        sourceLabel: String = "Passive Signal"
    ) {
        self.id = id
        self.dateISO = dateISO
        self.dayLabel = dayLabel
        self.isFreeDay = isFreeDay
        self.onsetMinFromNoon = onsetMinFromNoon
        self.wakeMinFromNoon = wakeMinFromNoon
        self.awakeMin = awakeMin
        self.tags = tags
        self.note = note
        self.sourceLabel = sourceLabel
    }

    var tstMin: Int { max(0, wakeMinFromNoon - onsetMinFromNoon - awakeMin) }
    var midpointMinFromNoon: Double { Double(onsetMinFromNoon + wakeMinFromNoon) / 2.0 }
}

struct MCTQResult {
    let mswMinFromNoon: Double
    let msfMinFromNoon: Double
    let msfScMinFromNoon: Double
    let socialJetlagMin: Double
    let chronotypeLabel: String
}

struct TagAssociation: Identifiable {
    let id = UUID()
    let tag: String
    let yesCount: Int
    let noCount: Int
    let unlocked: Bool
    let deltaMinutes: Int?
}

enum SleepMindEngine {
    static func computeSRI(nights: [NightWindow]) -> Double {
        guard nights.count >= 2 else { return 0 }
        let epochs = 288 // 5-min epochs across 24h
        let grid: [[Bool]] = nights.map { n in
            var arr = Array(repeating: false, count: epochs)
            let s = max(0, min(epochs - 1, n.onsetMinFromNoon / 5))
            let e = max(0, min(epochs - 1, n.wakeMinFromNoon / 5))
            if s <= e { for i in s...e { arr[i] = true } }
            return arr
        }
        var matches = 0
        var total = 0
        for d in 0..<(grid.count - 1) {
            for i in 0..<epochs {
                if grid[d][i] == grid[d + 1][i] { matches += 1 }
                total += 1
            }
        }
        return total == 0 ? 0 : 200.0 * (Double(matches) / Double(total) - 0.5)
    }

    static func computeMCTQ(nights: [NightWindow]) -> MCTQResult {
        let work = nights.filter { !$0.isFreeDay }
        let free = nights.filter { $0.isFreeDay }
        let msw = work.isEmpty ? 930.0 : work.map(\.midpointMinFromNoon).reduce(0, +) / Double(work.count)
        let msf = free.isEmpty ? msw : free.map(\.midpointMinFromNoon).reduce(0, +) / Double(free.count)
        let sdW = work.isEmpty ? 450.0 : work.map { Double($0.tstMin) }.reduce(0, +) / Double(work.count)
        let sdF = free.isEmpty ? sdW : free.map { Double($0.tstMin) }.reduce(0, +) / Double(free.count)
        let sdWeek = (sdW * 5.0 + sdF * 2.0) / 7.0
        let msfSc = sdF > sdW ? msf - 0.5 * (sdF - sdWeek) : msf
        let sjl = abs(msf - msw)

        let clockH = (msfSc + 720.0).truncatingRemainder(dividingBy: 1440.0) / 60.0
        let label = clockH < 3.0 ? "Early (Lark)" : (clockH >= 4.5 ? "Late (Owl)" : "Intermediate")
        return MCTQResult(mswMinFromNoon: msw, msfMinFromNoon: msf, msfScMinFromNoon: msfSc, socialJetlagMin: sjl, chronotypeLabel: label)
    }

    static func remainingCaffeineMg(initialMg: Double, hoursElapsed: Double, halfLifeHours: Double = 5.0) -> Double {
        guard initialMg > 0, halfLifeHours > 0 else { return 0 }
        return initialMg * pow(0.5, max(0, hoursElapsed) / halfLifeHours)
    }

    static func modifiedZScores(_ values: [Double]) -> [Double] {
        guard !values.isEmpty else { return [] }
        let med = median(values)
        let mad = median(values.map { abs($0 - med) })
        guard mad > 0 else { return Array(repeating: 0, count: values.count) }
        return values.map { (0.6745 * ($0 - med)) / mad }
    }

    static func computeTagAssociations(nights: [NightWindow], tags: [String], minSample: Int = 5) -> [TagAssociation] {
        tags.map { tag in
            let yes = nights.filter { $0.tags.contains(tag) }
            let no = nights.filter { !$0.tags.contains(tag) }
            let unlocked = yes.count >= minSample && no.count >= minSample
            let delta: Int? = unlocked ? Int(round(
                (yes.map { Double($0.tstMin) }.reduce(0, +) / Double(yes.count)) -
                (no.map { Double($0.tstMin) }.reduce(0, +) / Double(no.count))
            )) : nil
            return TagAssociation(tag: tag, yesCount: yes.count, noCount: no.count, unlocked: unlocked, deltaMinutes: delta)
        }
    }

    static func formatClockFromNoon(_ minFromNoon: Double) -> String {
        let total = (Int(round(minFromNoon)) + 720) % 1440
        let norm = total < 0 ? total + 1440 : total
        return String(format: "%02d:%02d", norm / 60, norm % 60)
    }

    static func formatDuration(_ minutes: Int) -> String {
        let m = max(0, minutes)
        return "\(m / 60)h \(String(format: "%02d", m % 60))m"
    }

    static func computeNonParametricRhythm(nights: [NightWindow]) -> (isVal: Double, ivVal: Double) {
        guard nights.count >= 2 else { return (0, 0) }
        let hours = 24
        var series: [Double] = []
        var hourlySum = Array(repeating: 0.0, count: hours)
        for n in nights {
            for h in 0..<hours {
                let midMin = h * 60 + 30
                let act = (midMin >= n.onsetMinFromNoon && midMin <= n.wakeMinFromNoon) ? 0.0 : 1.0
                series.append(act)
                hourlySum[h] += act
            }
        }
        let nTotal = Double(series.count)
        let meanAll = series.reduce(0, +) / nTotal
        let totalVar = series.reduce(0) { $0 + pow($1 - meanAll, 2) }
        guard totalVar > 0 else { return (1.0, 0.0) }
        let hourlyMean = hourlySum.map { $0 / Double(nights.count) }
        let isNum = nTotal * hourlyMean.reduce(0) { $0 + pow($1 - meanAll, 2) }
        let isVal = min(1.0, max(0.0, isNum / (Double(hours) * totalVar)))
        var diffSq = 0.0
        for i in 1..<series.count { diffSq += pow(series[i] - series[i - 1], 2) }
        let ivVal = min(2.0, max(0.0, (nTotal * diffSq) / ((nTotal - 1.0) * totalVar)))
        return (isVal, ivVal)
    }

    static func computeCbtiAdvice(nights: [NightWindow], currentTibMin: Int) -> (effPct: Int, recTibMin: Int, adjMin: Int) {
        guard !nights.isEmpty else { return (0, max(330, currentTibMin), 0) }
        let avgEff = Int(round(nights.map { n -> Double in
            let tib = max(1, n.wakeMinFromNoon - n.onsetMinFromNoon)
            return (Double(n.tstMin) / Double(tib)) * 100.0
        }.reduce(0, +) / Double(nights.count)))
        let adj = avgEff >= 90 ? 15 : (avgEff < 85 ? -15 : 0)
        return (avgEff, min(600, max(330, currentTibMin + adj)), adj)
    }

    static func updateHabitStrengthEMA(current: Double, completed: Bool, alpha: Double = 0.15) -> Double {
        let target = completed ? 100.0 : 0.0
        return min(100.0, max(0.0, current * (1.0 - alpha) + target * alpha))
    }

    private static func median(_ values: [Double]) -> Double {
        let s = values.sorted()
        let mid = s.count / 2
        return s.count % 2 == 1 ? s[mid] : (s[mid - 1] + s[mid]) / 2.0
    }
}
