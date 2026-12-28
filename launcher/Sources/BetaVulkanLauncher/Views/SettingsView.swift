import SwiftUI

/// Calm, airy settings view matching website surfaces and pill toggle switches.
struct SettingsView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @EnvironmentObject private var state: AppState
    @EnvironmentObject private var updates: UpdateManager
    @EnvironmentObject private var hotfixes: StageHotfixManager
    @EnvironmentObject private var runner: GameRunner
    /// The section shown, and for --snapshots the one shown first.
    static var startSection = Section.performance
    @Local private var section = SettingsView.startSection

    enum Section: String, CaseIterable {
        case performance = "Performance", display = "Display", files = "Files and setup", updates = "Updates", privacy = "Privacy"

        var symbol: String {
            switch self {
            case .performance: return "speedometer"
            case .display: return "display"
            case .files: return "folder.fill"
            case .updates: return "arrow.down.circle.fill"
            case .privacy: return "hand.raised.fill"
            }
        }

        var about: String {
            switch self {
            case .performance: return "Applies on the next launch."
            case .display: return "How the game opens. Individual instances can override it."
            case .files: return "Java, client files and sounds live in Silica's folder. Nothing of Mojang's ships inside this app."
            case .updates: return "Silica's own version and how it stays current."
            case .privacy: return "What Silica shares while you use it. The update check is under Updates."
            }
        }
    }

    private let sizes: [(String, Int, Int)] = [
        ("1280 × 720", 1280, 720),
        ("1600 × 900", 1600, 900),
        ("1920 × 1080", 1920, 1080),
        ("2560 × 1440", 2560, 1440),
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            PageHeader(eyebrow: "Configuration", title: "Settings", subtitle: "Tuned defaults for Apple Silicon.")
            FlushColumns(leftWidth: 240) {
                SectionList(items: Section.allCases.map { (value: $0, title: $0.rawValue, symbol: $0.symbol) }, selection: $section)
                aboutCard
            } right: {
                panel
            }
        }
    }

    /// The version, poured out of sand.
    private var aboutCard: some View {
        ZStack(alignment: .topLeading) {
            Theme.card
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 8) {
                    Image(nsImage: Theme.appMark).resizable().frame(width: 26, height: 26)
                        .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))
                    Text("Silica").font(.system(size: 14, weight: .semibold))
                }
                if let stamp = UpdateManager.devBuild {
                    VStack(alignment: .leading, spacing: 2) {
                        Label("DEV BUILD", systemImage: "hammer.fill").font(.system(size: 12, weight: .heavy, design: .monospaced))
                        Text(stamp).font(.system(size: 10, weight: .medium, design: .monospaced)).opacity(0.75).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(.black)
                    .padding(.horizontal, 10).padding(.vertical, 8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Theme.sand, in: RoundedRectangle(cornerRadius: 9, style: .continuous))
                    .padding(.top, 14)
                    .accessibilityElement(children: .combine)
                } else {
                    Eyebrow(text: "Version").padding(.top, 18)
                }
                ToyTrainNumber(text: UpdateManager.currentVersionText)
                    .frame(maxWidth: .infinity, minHeight: UpdateManager.devBuild == nil ? 120 : 76, maxHeight: .infinity).padding(.bottom, 8)
                Text("\(Telemetry.detectChipFamily()) · macOS \(ProcessInfo.processInfo.operatingSystemVersion.majorVersion)")
                    .font(.system(size: 12, weight: .medium)).foregroundStyle(.secondary)
                Text("Golden Age Minecraft on Apple Silicon. Zero Mojang code or assets bundled.")
                    .font(.system(size: 11.5)).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true).padding(.top, 12)
            }
            .padding(16)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay {
            // Dashed sand edge: unmistakable even at a glance.
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(UpdateManager.devBuild == nil ? Theme.stroke : Theme.sand,
                              style: StrokeStyle(lineWidth: UpdateManager.devBuild == nil ? 1 : 2, dash: UpdateManager.devBuild == nil ? [] : [7, 5]))
        }
    }

    private var panel: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 3) {
                Text(section.rawValue).font(.system(size: 17, weight: .semibold))
                Text(section.about).font(.system(size: 12)).foregroundStyle(.secondary).lineLimit(2, reservesSpace: false)
            }
            Group {
                switch section {
                case .performance: performance
                case .display: display
                case .files: files
                case .updates: updatesPanel
                case .privacy: privacy
                }
            }
            .id(section)
            .transition(.opacity)
            .frame(maxHeight: .infinity, alignment: .top)
        }
        .padding(20)
        // one height for every section, so nothing moves when you switch
        .frame(maxWidth: .infinity, minHeight: 500, maxHeight: .infinity, alignment: .topLeading)
        .surface()
    }

    private var performance: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                ForEach(Preset.allCases) { p in presetCard(p) }
            }
            .fixedSize(horizontal: false, vertical: true)
            VStack(spacing: 0) {
                row("Memory", "About 250 MB plus 70 KB per loaded chunk; 2 to 4 GB is plenty.") {
                    NumberStepper(value: $state.settings.memoryMB, range: 1024...16384, step: 512) { String(format: "%.1f GB", Double($0) / 1024) }
                }
                Divider()
                row("Chunk building threads") { NumberStepper(value: $state.settings.meshWorkers, range: 0...4) { "\($0)" } }
                Divider()
                row("Terrain generation threads") { NumberStepper(value: $state.settings.genWorkers, range: 0...6) { "\($0)" } }
                Divider()
                row("VSync") { Toggle("", isOn: $state.settings.vsync).toggleStyle(SilicaToggleStyle()).fixedSize() }
                Divider()
                row("Garbage collector", state.settings.gcProfile.title) {
                    Segmented(options: GCProfile.allCases, selection: $state.settings.gcProfile) {
                        switch $0 {
                        case .balanced: return "Balanced"
                        case .lowLatency: return "Low latency"
                        case .throughput: return "Throughput"
                        }
                    }
                }
            }
            .padding(.horizontal, 14)
            .surface(radius: 12, fill: Theme.cardHigh)
        }
    }

    private var display: some View {
        VStack(spacing: 10) {
            HStack(spacing: 10) {
                FillTile(symbol: "macwindow", title: "Window", detail: "Plays in a window you can move and resize.",
                         selected: !state.settings.fullscreen) { state.settings.fullscreen = false }
                FillTile(symbol: "arrow.up.left.and.arrow.down.right", title: "Fullscreen", detail: "Covers the whole screen.",
                         selected: state.settings.fullscreen) { state.settings.fullscreen = true }
            }
            HStack(spacing: 10) {
                ForEach(sizes, id: \.0) { size in
                    FillTile(symbol: "rectangle.dashed", title: "\(size.2)p", detail: size.0,
                             selected: state.settings.width == size.1 && state.settings.height == size.2) {
                        state.settings.width = size.1
                        state.settings.height = size.2
                    }
                }
            }
            .disabled(state.settings.fullscreen)
        }
    }

    private var files: some View {
        VStack(alignment: .leading, spacing: 10) {
            VStack(spacing: 0) {
                PathRow(title: "Default game folder", path: state.settings.gameDir) {
                    state.choose(\.gameDir, message: "Choose the game data folder")
                }
                .padding(.vertical, 12)
                if AppPaths.bundledStage == nil {
                    Divider()
                    PathRow(title: "Game build (gradle :hooks:stageGame)", path: state.settings.stageDir) {
                        state.choose(\.stageDir, message: "Choose hooks/build/stage")
                    }
                    .padding(.vertical, 12)
                }
            }
            .padding(.horizontal, 14)
            .surface(radius: 12, fill: Theme.cardHigh)
            HStack(spacing: 10) {
                FillTile(symbol: "folder.fill", title: "Show in Finder", detail: "Opens Silica's folder: Java, client files and sounds.") {
                    NSWorkspace.shared.activateFileViewerSelecting([AppPaths.support])
                }
                FillTile(symbol: "arrow.clockwise", title: "Run setup again", detail: "Checks the downloads and repairs what is missing.") {
                    state.reopenSetup()
                }
            }
        }
    }

    private var updatesPanel: some View {
        let automatic = state.settings.checkForUpdates != false
        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                if let info = updates.available {
                    FillTile(symbol: "arrow.down.circle.fill",
                             title: updates.isUpdateReadyToApply ? "Restart to \(info.version.description)" : "Update to \(info.version.description)",
                             detail: updateLine, prominent: true) { updates.presentPrompt() }
                        .disabled(updates.isBusy)
                } else {
                    FillTile(symbol: "arrow.triangle.2.circlepath", title: "Check for updates", detail: updateLine) {
                        updates.presentPrompt()
                        Task {
                            await updates.check(quiet: false)
                            _ = await hotfixes.checkAndApply()
                        }
                    }
                    .disabled(updates.isBusy || hotfixes.checking)
                }
                FillTile(symbol: automatic ? "checkmark.circle.fill" : "circle", title: "Automatic checks: \(automatic ? "on" : "off")",
                         detail: "Looks for signed releases on launch and while open. Sends only Silica's version.", selected: automatic) {
                    state.settings.checkForUpdates = !automatic
                }
            }

            if let hotfixVersion = hotfixes.installedVersion {
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Engine hotfix v\(hotfixVersion.description) active").font(.system(size: 12.5, weight: .semibold))
                        if let summary = hotfixes.installedSummary {
                            Text(summary).font(.system(size: 11.5)).foregroundStyle(.secondary)
                        }
                    }
                    Spacer()
                    Button("Reset hotfix") { hotfixes.clearHotfix() }
                        .buttonStyle(SecondaryButtonStyle())
                        .disabled(runner.isRunning)
                }
                .padding(12)
                .surface(radius: 12, fill: Theme.cardHigh)
            }

            if let release = updates.latestRelease {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text(release.tagline).font(.system(size: 13, weight: .semibold))
                        Spacer()
                        Button("View on GitHub ↗") { NSWorkspace.shared.open(release.pageURL) }
                            .buttonStyle(.plain)
                            .font(.system(size: 11.5, weight: .medium))
                            .foregroundStyle(Theme.accent)
                    }
                    if !release.notes.isEmpty {
                        ScrollOrPlain { MarkdownView(text: release.notes).frame(maxWidth: .infinity, alignment: .leading) }
                            .frame(height: 170)
                    }
                }
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .surface(radius: 12, fill: Theme.cardHigh)
            }
        }
    }

    private var privacy: some View {
        VStack(alignment: .leading, spacing: 14) {
        VStack(spacing: 0) {
            row("Discord Status", "Shows friends your version and what you are doing. Never your server or coordinates.") {
                Toggle("", isOn: $state.settings.discordOn).toggleStyle(SilicaToggleStyle()).fixedSize()
            }
            Divider()
            row("Show player skins and capes", "Looks up other players' skins and capes by username from Mojang.") {
                Toggle("", isOn: Binding(get: { state.settings.showSkins != false }, set: { state.settings.showSkins = $0 }))
                    .toggleStyle(SilicaToggleStyle()).fixedSize()
            }
            Divider()
            row("Share anonymous player count", "Sends a random local ID, active renderer, version, and chip family while open.") {
                Toggle("", isOn: Binding(get: { state.settings.shareAnonymousCount != false }, set: { state.settings.shareAnonymousCount = $0 }))
                    .toggleStyle(SilicaToggleStyle()).fixedSize()
            }
        }
        .padding(.horizontal, 14)
        .surface(radius: 12, fill: Theme.cardHigh)
        .fixedSize(horizontal: false, vertical: true)
        DiscordPreview()
            .frame(minHeight: 190, maxHeight: .infinity)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            .opacity(state.settings.discordOn ? 1 : 0.4)
        }
    }

    private func row<Control: View>(_ title: String, _ detail: String? = nil, @ViewBuilder control: () -> Control) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 13, weight: .medium))
                if let detail { Text(detail).font(.system(size: 11.5)).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true) }
            }
            Spacer(minLength: 8)
            control()
        }
        .frame(minHeight: 50, maxHeight: .infinity)
    }

    private var updateLine: String {
        switch updates.status {
        case .idle: return "Updates come from signed GitHub releases."
        case .checking: return "Checking…"
        case .upToDate: return "You have the latest version."
        case .available(let info): return "Version \(info.version) is available."
        case .downloading(let p): return "Downloading \(Int((p * 100).rounded()))%…"
        case .verifying: return "Checking the signature…"
        case .installing: return "Installing…"
        case .failed(let message): return message
        }
    }

    private func presetCard(_ p: Preset) -> some View {
        let on = state.settings.preset == p
        return Button {
            withAnimation(reduceMotion ? nil : LauncherMotion.change) { state.settings.apply(p) }
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(p.title).font(.system(size: 14, weight: .semibold))
                    Spacer()
                    Image(systemName: on ? "checkmark.circle.fill" : "circle")
                        .foregroundStyle(on ? AnyShapeStyle(Theme.accent) : AnyShapeStyle(Color.secondary.opacity(0.45)))
                }
                Text(p.detail)
                    .font(.system(size: 11.5)).foregroundStyle(.secondary)
                    .fixedSize(horizontal: false, vertical: true).lineLimit(3)
            }
            .padding(14)
            .frame(maxWidth: .infinity, minHeight: 90, maxHeight: .infinity, alignment: .topLeading)
            .surface(radius: 13, fill: on ? Theme.cardHigh : Theme.card, selected: on)
        }
        .buttonStyle(.plain)
    }
}

/// What friends see on Discord, shown under its switch.
private struct DiscordPreview: View {
    private let doing = ["In the launcher", "Singleplayer - Exploring", "Singleplayer - Mining blocks", "Multiplayer - Building"]

    var body: some View {
        TimelineView(.periodic(from: .now, by: 2)) { time in
            let line = doing[Int(time.date.timeIntervalSinceReferenceDate / 2) % doing.count]
            ZStack {
                LinearGradient(colors: [Theme.tintDeep.opacity(0.35), Theme.accent.opacity(0.18)], startPoint: .topLeading, endPoint: .bottomTrailing)
                HStack(spacing: 14) {
                    Image(systemName: "cube.fill").font(.system(size: 28)).foregroundStyle(Theme.accent)
                        .frame(width: 66, height: 66)
                        .background(Theme.cardHigh, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    VStack(alignment: .leading, spacing: 3) {
                        Text("Playing Silica").font(.system(size: 11, weight: .semibold)).foregroundStyle(.secondary)
                        Text("Minecraft Beta 1.7.3").font(.system(size: 15, weight: .semibold)).foregroundStyle(Theme.text)
                        Text(line).font(.system(size: 13)).foregroundStyle(Theme.text).id(line).transition(.opacity)
                    }
                    Spacer(minLength: 0)
                }
                .padding(16)
                .frame(maxWidth: 360)
                .surface(radius: 14)
                .animation(LauncherMotion.change, value: line)
            }
        }
    }
}

/// A number with a button either side.
struct NumberStepper: View {
    @Binding var value: Int
    let range: ClosedRange<Int>
    var step = 1
    let text: (Int) -> String

    var body: some View {
        HStack(spacing: 8) {
            button("minus", by: -step)
            Text(text(value)).font(.system(size: 13, weight: .semibold)).monospacedDigit().frame(minWidth: 56)
            button("plus", by: step)
        }
    }

    private func button(_ symbol: String, by delta: Int) -> some View {
        Button { value = min(range.upperBound, max(range.lowerBound, value + delta)) } label: {
            Image(systemName: symbol).frame(width: 10, height: 14)
        }
        .buttonStyle(SecondaryButtonStyle())
        .disabled(delta < 0 ? value <= range.lowerBound : value >= range.upperBound)
        .accessibilityLabel(delta < 0 ? "Less" : "More")
    }
}

struct PathRow: View {
    let title: String
    let path: String
    let choose: () -> Void

    private var displayPath: String {
        if let override = ProcessInfo.processInfo.environment["SILICA_SUPPORT_DIR"], !override.isEmpty, path.hasPrefix(override) {
            return "~/Library/Application Support/BetaVulkan" + String(path.dropFirst(override.count))
        }
        return (path as NSString).abbreviatingWithTildeInPath
    }

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 13))
                Text(displayPath).font(.system(size: 11.5)).foregroundStyle(.secondary).lineLimit(1).truncationMode(.middle)
            }
            Spacer()
            Button("Choose…", action: choose).buttonStyle(SecondaryButtonStyle())
        }
    }
}
