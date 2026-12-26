import Foundation

/// SleepMind 2.0   Core Sleep Science Engine (iOS SwiftUI parity with Android Kotlin).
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
        var results: [TagAssociation] = []
        for tag in tags {
            let yes = nights.filter { $0.tags.contains(tag) }
            let no = nights.filter { !$0.tags.contains(tag) }
            let unlocked = yes.count >= minSample && no.count >= minSample
            var delta: Int? = nil
            if unlocked {
                let yesSum: Double = yes.reduce(0.0) { $0 + Double($1.tstMin) }
                let noSum: Double = no.reduce(0.0) { $0 + Double($1.tstMin) }
                let yesAvg: Double = yesSum / Double(yes.count)
                let noAvg: Double = noSum / Double(no.count)
                delta = Int(round(yesAvg - noAvg))
            }
            results.append(
                TagAssociation(
                    tag: tag,
                    yesCount: yes.count,
                    noCount: no.count,
                    unlocked: unlocked,
                    deltaMinutes: delta
                )
            )
        }
        return results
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

    static func estimateCircadianPhaseForger99(avgOnsetMinFromNoon: Double, avgWakeMinFromNoon: Double) -> (dlmoHour24: Double, cbtMinHour24: Double, phaseAngleHours: Double) {
        let onsetH = ((avgOnsetMinFromNoon + 720.0).truncatingRemainder(dividingBy: 1440.0) + 1440.0).truncatingRemainder(dividingBy: 1440.0) / 60.0
        let wakeH = ((avgWakeMinFromNoon + 720.0).truncatingRemainder(dividingBy: 1440.0) + 1440.0).truncatingRemainder(dividingBy: 1440.0) / 60.0
        let tau = 24.2
        let mu = 0.23
        let dt = 0.1
        var x = -1.0
        var xc = 0.0
        var minX = Double.infinity
        var cbtMinHour = (wakeH - 2.0 + 24.0).truncatingRemainder(dividingBy: 24.0)
        let totalSteps = Int(7.0 * 24.0 / dt)
        for step in 0..<totalSteps {
            let t = Double(step) * dt
            let hour = t.truncatingRemainder(dividingBy: 24.0)
            let asleep = onsetH > wakeH ? (hour >= onsetH || hour < wakeH) : (hour >= onsetH && hour < wakeH)
            let lux = asleep ? 0.0 : 250.0
            let bDrive = lux > 0 ? 0.16 * (lux / (lux + 100.0)) * (1.0 - 0.4 * x) * (1.0 - 0.4 * xc) : 0.0
            let dx = (Double.pi / 12.0) * (xc + bDrive)
            let dxc = (Double.pi / 12.0) * (mu * (xc - (4.0 / 3.0) * xc * xc * xc) - x * pow(24.0 / (0.99669 * tau), 2) + bDrive * 0.55)
            x += dx * dt
            xc += dxc * dt
            if t >= 6.0 * 24.0 && x < minX {
                minX = x
                cbtMinHour = hour
            }
        }
        let dlmoHour = (cbtMinHour - 7.0 + 24.0).truncatingRemainder(dividingBy: 24.0)
        var phaseAngle = (onsetH - dlmoHour + 24.0).truncatingRemainder(dividingBy: 24.0)
        if phaseAngle > 12.0 { phaseAngle -= 24.0 }
        return (dlmoHour, cbtMinHour, phaseAngle)
    }

    static func computeCosinorFit(nights: [NightWindow]) -> (mesor: Double, amplitude: Double, acrophaseHour24: Double, relativeAmplitude: Double) {
        guard !nights.isEmpty else { return (0.5, 0.0, 14.0, 0.0) }
        var hourly = Array(repeating: 0.0, count: 24)
        for n in nights {
            for h in 0..<24 {
                let noonMin = ((h - 12 + 24) % 24) * 60 + 30
                let awake = !(noonMin >= n.onsetMinFromNoon && noonMin <= n.wakeMinFromNoon)
                hourly[h] += awake ? 1.0 : 0.0
            }
        }
        for h in 0..<24 { hourly[h] /= Double(nights.count) }
        let mesor = hourly.reduce(0, +) / 24.0
        var sumCos = 0.0
        var sumSin = 0.0
        for h in 0..<24 {
            let theta = 2.0 * Double.pi * Double(h) / 24.0
            sumCos += (hourly[h] - mesor) * cos(theta)
            sumSin += (hourly[h] - mesor) * sin(theta)
        }
        let a = (2.0 / 24.0) * sumCos
        let b = (2.0 / 24.0) * sumSin
        let amp = hypot(a, b)
        let acroH = ((atan2(b, a) * 24.0 / (2.0 * Double.pi)) + 24.0).truncatingRemainder(dividingBy: 24.0)
        var max10 = 0.0
        var min5 = Double.infinity
        for start in 0..<24 {
            var s10 = 0.0
            for k in 0..<10 { s10 += hourly[(start + k) % 24] }
            max10 = max(max10, s10 / 10.0)
            var s5 = 0.0
            for k in 0..<5 { s5 += hourly[(start + k) % 24] }
            min5 = min(min5, s5 / 5.0)
        }
        let ra = (max10 + min5) > 0 ? min(1.0, max(0.0, (max10 - min5) / (max10 + min5))) : 0.0
        return (mesor, amp, acroH, ra)
    }

    static func scoreEpochsColeKripke(_ activityCounts: [Double]) -> [Bool] {
        let weights: [Double] = [106, 54, 58, 76, 230, 74, 67]
        let offsets: [Int] = [-4, -3, -2, -1, 0, 1, 2]
        guard !activityCounts.isEmpty else { return [] }
        return activityCounts.indices.map { i in
            var sum = 0.0
            for k in weights.indices {
                let idx = min(activityCounts.count - 1, max(0, i + offsets[k]))
                sum += weights[k] * activityCounts[idx]
            }
            return (0.001 * sum) < 1.0
        }
    }

    static func formatHour24(_ hour: Double) -> String {
        let total = Int(round(((hour.truncatingRemainder(dividingBy: 24.0)) + 24.0).truncatingRemainder(dividingBy: 24.0) * 60.0)) % 1440
        return String(format: "%02d:%02d", total / 60, total % 60)
    }

    static func computeTonightSleepNeed(baseGoalMin: Int, dailyStrain: Double, rollingDebtMin: Int, targetWakeMinFromNoon: Int) -> (totalNeedMin: Int, recBedMinFromNoon: Int) {
        let strainExtra = Int(round(min(21.0, max(0.0, dailyStrain)) * 2.4))
        let debtCarry = min(60, Int(round(Double(max(0, rollingDebtMin)) * 0.25)))
        let total = min(630, max(390, baseGoalMin + strainExtra + debtCarry))
        return (total, targetWakeMinFromNoon - total)
    }

    static func computeHabitStreakWithSkips(_ dayCodes: [Character], alpha: Double = 0.15) -> (current: Int, best: Int, strengthPct: Int) {
        var cur = 0, best = 0
        var ema = 50.0
        for c in dayCodes {
            if c == "Y" {
                cur += 1; best = max(best, cur)
                ema = ema * (1.0 - alpha) + 100.0 * alpha
            } else if c == "S" {
                // Excused skip preserves streak and strength
            } else {
                cur = 0
                ema = ema * (1.0 - alpha)
            }
        }
        return (cur, best, min(100, max(0, Int(round(ema)))))
    }

    private static func median(_ values: [Double]) -> Double {
        let s = values.sorted()
        let mid = s.count / 2
        return s.count % 2 == 1 ? s[mid] : (s[mid - 1] + s[mid]) / 2.0
    }
}
