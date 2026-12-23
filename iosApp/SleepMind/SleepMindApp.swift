import SwiftUI

/// SleepMind 2.0 — Editorial Alabaster & Obsidian Theme Tokens for SwiftUI (iOS 17+).
struct SleepMindPalette {
    let canvas: Color
    let paper: Color
    let sunk: Color
    let inkPrimary: Color
    let inkSecondary: Color
    let inkMuted: Color
    let hairline: Color
    let indigo: Color
    let amber: Color
    let sage: Color
    let clay: Color

    static let light = SleepMindPalette(
        canvas: Color(red: 0.969, green: 0.953, blue: 0.925),      // #F7F3EC
        paper: Color(red: 0.988, green: 0.984, blue: 0.973),       // #FCFBF8
        sunk: Color(red: 0.937, green: 0.914, blue: 0.875),        // #EFE9DF
        inkPrimary: Color(red: 0.106, green: 0.098, blue: 0.090),  // #1B1917
        inkSecondary: Color(red: 0.306, green: 0.286, blue: 0.259),// #4E4942
        inkMuted: Color(red: 0.420, green: 0.392, blue: 0.357),    // #6B645B
        hairline: Color(red: 0.867, green: 0.839, blue: 0.792),    // #DDD6CA
        indigo: Color(red: 0.180, green: 0.290, blue: 0.420),      // #2E4A6B
        amber: Color(red: 0.561, green: 0.369, blue: 0.090),       // #8F5E17
        sage: Color(red: 0.247, green: 0.369, blue: 0.282),        // #3F5E48
        clay: Color(red: 0.541, green: 0.247, blue: 0.196)         // #8A3F32
    )

    static let dark = SleepMindPalette(
        canvas: Color(red: 0.055, green: 0.059, blue: 0.063),      // #0E0F10
        paper: Color(red: 0.086, green: 0.090, blue: 0.098),       // #161719
        sunk: Color(red: 0.035, green: 0.039, blue: 0.043),        // #090A0B
        inkPrimary: Color(red: 0.918, green: 0.902, blue: 0.875),  // #EAE6DF
        inkSecondary: Color(red: 0.702, green: 0.675, blue: 0.635),// #B3ACA2
        inkMuted: Color(red: 0.549, green: 0.522, blue: 0.482),    // #8C857B
        hairline: Color(red: 0.149, green: 0.153, blue: 0.165),    // #26272A
        indigo: Color(red: 0.510, green: 0.651, blue: 0.800),      // #82A6CC
        amber: Color(red: 0.831, green: 0.627, blue: 0.337),       // #D4A056
        sage: Color(red: 0.498, green: 0.663, blue: 0.545),        // #7FA98B
        clay: Color(red: 0.851, green: 0.502, blue: 0.439)         // #D98070
    )
}

@main
struct SleepMindApp: App {
    @StateObject private var healthKit = HealthKitManager()
    @AppStorage("sleepmind_dark_mode") private var isDark = false

    var body: some Scene {
        WindowGroup {
            SleepMindRootView(isDark: $isDark)
                .environmentObject(healthKit)
                .preferredColorScheme(isDark ? .dark : .light)
        }
    }
}

struct SleepMindRootView: View {
    @Binding var isDark: Bool
    @EnvironmentObject var healthKit: HealthKitManager
    @State private var nights: [NightWindow] = SampleNights.default14
    @State private var sleepNeedHours: Double = 7.8
    @State private var caffeineMg: Double = 95
    @State private var hoursToBed: Double = 8.5

    var palette: SleepMindPalette { isDark ? .dark : .light }

    var body: some View {
        TabView {
            BriefingView(nights: $nights, sleepNeedHours: sleepNeedHours, isDark: $isDark, palette: palette)
                .tabItem { Label("Briefing", systemImage: "moon.stars") }

            CircadianView(nights: nights, caffeineMg: $caffeineMg, hoursToBed: $hoursToBed, palette: palette)
                .tabItem { Label("Circadian", systemImage: "clock") }

            AnalyticsView(nights: nights, sleepNeedHours: $sleepNeedHours, palette: palette)
                .tabItem { Label("Analytics", systemImage: "chart.bar.xaxis") }

            RitualsView(palette: palette)
                .tabItem { Label("Rituals", systemImage: "wind") }

            SystemView(palette: palette)
                .tabItem { Label("System", systemImage: "slider.horizontal.3") }
        }
        .tint(palette.indigo)
    }
}

struct BriefingView: View {
    @Binding var nights: [NightWindow]
    let sleepNeedHours: Double
    @Binding var isDark: Bool
    let palette: SleepMindPalette

    var latest: NightWindow { nights.last ?? SampleNights.default14[0] }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack {
                        Text(latest.sourceLabel.uppercased())
                            .font(.system(size: 11, design: .monospaced))
                            .foregroundStyle(palette.indigo)
                        Spacer()
                        Button(action: { isDark.toggle() }) {
                            Image(systemName: isDark ? "sun.max" : "moon")
                                .foregroundStyle(palette.inkPrimary)
                        }
                    }

                    Text("Steady recovery, aligned with your rhythm.")
                        .font(.system(size: 28, weight: .regular, design: .serif))
                        .foregroundStyle(palette.inkPrimary)

                    HStack(alignment: .firstTextBaseline, spacing: 24) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("ESTIMATED SLEEP")
                                .font(.system(size: 10, design: .monospaced))
                                .foregroundStyle(palette.inkMuted)
                            Text(SleepMindEngine.formatDuration(latest.tstMin))
                                .font(.system(size: 36, weight: .light, design: .serif))
                                .monospacedDigit()
                                .foregroundStyle(palette.inkPrimary)
                        }
                        Spacer()
                        VStack(alignment: .trailing, spacing: 4) {
                            Text("ONSET → WAKE")
                                .font(.system(size: 10, design: .monospaced))
                                .foregroundStyle(palette.inkMuted)
                            Text("\(SleepMindEngine.formatClockFromNoon(Double(latest.onsetMinFromNoon))) – \(SleepMindEngine.formatClockFromNoon(Double(latest.wakeMinFromNoon)))")
                                .font(.system(size: 14, design: .monospaced))
                                .foregroundStyle(palette.inkPrimary)
                        }
                    }
                    .padding(.vertical, 12)
                    .overlay(Rectangle().frame(height: 1).foregroundStyle(palette.hairline), alignment: .top)
                    .overlay(Rectangle().frame(height: 1).foregroundStyle(palette.hairline), alignment: .bottom)

                    Text("Screen inactivity does not prove sleep. Trim boundaries if you were reading, studying, or charging your phone away from bed. SleepMind never fabricates REM or deep stages without wearable data.")
                        .font(.footnote)
                        .foregroundStyle(palette.inkSecondary)
                }
                .padding(20)
            }
            .background(palette.canvas.ignoresSafeArea())
            .navigationTitle("SleepMind")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct CircadianView: View {
    let nights: [NightWindow]
    @Binding var caffeineMg: Double
    @Binding var hoursToBed: Double
    let palette: SleepMindPalette

    var mctq: MCTQResult { SleepMindEngine.computeMCTQ(nights: nights) }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Text("24-Hour Polar Sleep Dial")
                        .font(.system(size: 24, design: .serif))
                        .foregroundStyle(palette.inkPrimary)

                    Canvas { ctx, size in
                        let center = CGPoint(x: size.width / 2, y: size.height / 2)
                        let outerR = min(size.width, size.height) / 2 - 12
                        ctx.stroke(Path(ellipseIn: CGRect(x: center.x - outerR, y: center.y - outerR, width: outerR * 2, height: outerR * 2)), with: .color(palette.hairline), lineWidth: 1)

                        let last7 = Array(nights.suffix(7))
                        for (idx, n) in last7.enumerated() {
                            let r = 36 + CGFloat(idx) * ((outerR - 42) / CGFloat(max(1, last7.count)))
                            let startH = Double((n.onsetMinFromNoon + 720) % 1440) / 60.0
                            let endH = Double((n.wakeMinFromNoon + 720) % 1440) / 60.0
                            var arc = Path()
                            arc.addArc(center: center, radius: r, startAngle: .degrees(startH / 24 * 360 - 90), endAngle: .degrees(endH / 24 * 360 - 90), clockwise: false)
                            ctx.stroke(arc, with: .color((n.isFreeDay ? palette.amber : palette.indigo).opacity(idx == last7.count - 1 ? 1.0 : 0.55)), lineWidth: 5)
                        }
                    }
                    .frame(height: 240)
                    .padding()
                    .background(palette.paper)
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.hairline, lineWidth: 1))

                    HStack {
                        VStack(alignment: .leading) {
                            Text("CHRONOTYPE (MSFsc)").font(.system(size: 10, design: .monospaced)).foregroundStyle(palette.inkMuted)
                            Text("\(SleepMindEngine.formatClockFromNoon(mctq.msfScMinFromNoon)) · \(mctq.chronotypeLabel)")
                                .font(.system(size: 14, design: .monospaced))
                        }
                        Spacer()
                        VStack(alignment: .trailing) {
                            Text("SOCIAL JETLAG").font(.system(size: 10, design: .monospaced)).foregroundStyle(palette.inkMuted)
                            Text("\(Int(round(mctq.socialJetlagMin))) min")
                                .font(.system(size: 14, design: .monospaced))
                                .foregroundStyle(mctq.socialJetlagMin < 60 ? palette.sage : palette.clay)
                        }
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        Text("Caffeine Half-Life Decay (t½ = 5h)")
                            .font(.system(size: 18, design: .serif))
                        Slider(value: $caffeineMg, in: 0...300, step: 15)
                        let rem = Int(round(SleepMindEngine.remainingCaffeineMg(initialMg: caffeineMg, hoursElapsed: hoursToBed)))
                        Text("Intake \(Int(caffeineMg)) mg · Estimated \(rem) mg active at bedtime.")
                            .font(.system(size: 13, design: .monospaced))
                            .foregroundStyle(rem > 50 ? palette.clay : palette.sage)
                    }
                    .padding()
                    .background(palette.paper)
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.hairline, lineWidth: 1))
                }
                .padding(20)
            }
            .background(palette.canvas.ignoresSafeArea())
            .navigationTitle("Circadian")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct AnalyticsView: View {
    let nights: [NightWindow]
    @Binding var sleepNeedHours: Double
    let palette: SleepMindPalette

    var sri: Double { SleepMindEngine.computeSRI(nights: nights) }
    var tags: [TagAssociation] {
        SleepMindEngine.computeTagAssociations(nights: nights, tags: ["Cool Room", "Evening Walk", "Screen After Midnight", "Late Caffeine", "Heavy Study"])
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    HStack {
                        VStack(alignment: .leading) {
                            Text("SLEEP REGULARITY (SRI)").font(.system(size: 10, design: .monospaced)).foregroundStyle(palette.inkMuted)
                            Text(String(format: "%.1f / 100", sri)).font(.system(size: 24, design: .serif)).monospacedDigit()
                        }
                        Spacer()
                        VStack(alignment: .trailing) {
                            Text("TARGET NEED").font(.system(size: 10, design: .monospaced)).foregroundStyle(palette.inkMuted)
                            Text(String(format: "%.1f h", sleepNeedHours)).font(.system(size: 20, design: .monospaced))
                        }
                    }

                    Slider(value: $sleepNeedHours, in: 6.5...9.5, step: 0.1)

                    Text("Behavior Associations (≥ 5 yes & ≥ 5 no guard)")
                        .font(.system(size: 18, design: .serif))
                    VStack(spacing: 0) {
                        ForEach(tags) { item in
                            HStack {
                                Text(item.tag).font(.subheadline)
                                Spacer()
                                if let delta = item.deltaMinutes {
                                    Text("\(delta >= 0 ? "+" : "−")\(abs(delta)) min (\(item.yesCount)y/\(item.noCount)n)")
                                        .font(.system(size: 12, design: .monospaced))
                                        .foregroundStyle(delta >= 0 ? palette.sage : palette.clay)
                                } else {
                                    Text("Locked (\(item.yesCount)y/\(item.noCount)n)")
                                        .font(.system(size: 12, design: .monospaced))
                                        .foregroundStyle(palette.inkMuted)
                                }
                            }
                            .padding(.vertical, 10)
                            Divider().overlay(palette.hairline)
                        }
                    }
                }
                .padding(20)
            }
            .background(palette.canvas.ignoresSafeArea())
            .navigationTitle("Analytics")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct RitualsView: View {
    let palette: SleepMindPalette
    private let cues = ["Lantern", "Cedar", "Pebble", "Harbor", "Linen", "Compass", "Meadow", "Porcelain"]
    @State private var cueIndex = 0

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Text("Cognitive Shuffle")
                        .font(.system(size: 22, design: .serif))
                    HStack {
                        Text(cues[cueIndex]).font(.system(size: 32, design: .serif))
                        Spacer()
                        Button("Next cue") { cueIndex = (cueIndex + 1) % cues.count }
                            .buttonStyle(.bordered)
                    }
                    .padding()
                    .background(palette.paper)
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(palette.hairline, lineWidth: 1))
                }
                .padding(20)
            }
            .background(palette.canvas.ignoresSafeArea())
            .navigationTitle("Rituals")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

struct SystemView: View {
    @EnvironmentObject var healthKit: HealthKitManager
    let palette: SleepMindPalette

    var body: some View {
        NavigationStack {
            List {
                Section("Apple HealthKit") {
                    HStack {
                        Text("Sync Status")
                        Spacer()
                        Text(healthKit.lastSyncLabel).font(.system(size: 12, design: .monospaced)).foregroundStyle(palette.inkMuted)
                    }
                    Button("Connect & Sync HealthKit") {
                        Task { await healthKit.requestAuthorization() }
                    }
                }
                Section("Honesty & Privacy") {
                    Text("SleepMind keeps all analytics on-device and never fabricates REM or Deep sleep stages from phone inactivity.")
                        .font(.footnote)
                        .foregroundStyle(palette.inkSecondary)
                }
            }
            .navigationTitle("System")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

enum SampleNights {
    static let default14: [NightWindow] = [
        NightWindow(dateISO: "2026-12-10", dayLabel: "Thu", isFreeDay: false, onsetMinFromNoon: 708, wakeMinFromNoon: 1152, awakeMin: 8, tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-11", dayLabel: "Fri", isFreeDay: false, onsetMinFromNoon: 760, wakeMinFromNoon: 1170, awakeMin: 14, tags: ["Screen After Midnight", "Heavy Study"]),
        NightWindow(dateISO: "2026-12-12", dayLabel: "Sat", isFreeDay: true,  onsetMinFromNoon: 798, wakeMinFromNoon: 1265, awakeMin: 10, tags: ["Screen After Midnight"]),
        NightWindow(dateISO: "2026-12-13", dayLabel: "Sun", isFreeDay: true,  onsetMinFromNoon: 768, wakeMinFromNoon: 1232, awakeMin: 6,  tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-14", dayLabel: "Mon", isFreeDay: false, onsetMinFromNoon: 720, wakeMinFromNoon: 1148, awakeMin: 12, tags: ["Late Caffeine", "Heavy Study"]),
        NightWindow(dateISO: "2026-12-15", dayLabel: "Tue", isFreeDay: false, onsetMinFromNoon: 702, wakeMinFromNoon: 1155, awakeMin: 5,  tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-16", dayLabel: "Wed", isFreeDay: false, onsetMinFromNoon: 735, wakeMinFromNoon: 1158, awakeMin: 9,  tags: ["Heavy Study"]),
        NightWindow(dateISO: "2026-12-17", dayLabel: "Thu", isFreeDay: false, onsetMinFromNoon: 830, wakeMinFromNoon: 1130, awakeMin: 22, tags: ["Screen After Midnight", "Late Caffeine", "Heavy Study"]),
        NightWindow(dateISO: "2026-12-18", dayLabel: "Fri", isFreeDay: false, onsetMinFromNoon: 690, wakeMinFromNoon: 1175, awakeMin: 4,  tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-19", dayLabel: "Sat", isFreeDay: true,  onsetMinFromNoon: 780, wakeMinFromNoon: 1254, awakeMin: 8,  tags: ["Screen After Midnight"]),
        NightWindow(dateISO: "2026-12-20", dayLabel: "Sun", isFreeDay: true,  onsetMinFromNoon: 740, wakeMinFromNoon: 1210, awakeMin: 6,  tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-21", dayLabel: "Mon", isFreeDay: false, onsetMinFromNoon: 715, wakeMinFromNoon: 1150, awakeMin: 10, tags: ["Heavy Study", "Late Caffeine"]),
        NightWindow(dateISO: "2026-12-22", dayLabel: "Tue", isFreeDay: false, onsetMinFromNoon: 726, wakeMinFromNoon: 1154, awakeMin: 7,  tags: ["Cool Room", "Evening Walk"]),
        NightWindow(dateISO: "2026-12-23", dayLabel: "Wed", isFreeDay: false, onsetMinFromNoon: 718, wakeMinFromNoon: 1155, awakeMin: 7,  tags: ["Cool Room", "Evening Walk"])
    ]
}
