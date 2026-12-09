import SwiftUI

/// Calm, airy settings view matching website surfaces and pill toggle switches.
struct SettingsView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @EnvironmentObject private var state: AppState
    @EnvironmentObject private var updates: UpdateManager
    @EnvironmentObject private var hotfixes: StageHotfixManager
    @EnvironmentObject private var runner: GameRunner
    @Local private var advanced = false

    private let sizes: [(String, Int, Int)] = [
        ("1280 × 720", 1280, 720),
        ("1600 × 900", 1600, 900),
        ("1920 × 1080", 1920, 1080),
        ("2560 × 1440", 2560, 1440),
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            PageHeader(
                eyebrow: "Configuration",
                title: "Settings",
                subtitle: "Tuned defaults for Apple Silicon. Individual instances can override renderer or screen mode."
            )

            Card(title: "Performance", subtitle: "Applies on the next launch.") {
                HStack(spacing: 12) {
                    ForEach(Preset.allCases) { p in presetCard(p) }
                }
                DisclosureRow(title: "Fine-tune", open: $advanced) {
                    VStack(alignment: .leading, spacing: 12) {
                        Stepper("Memory: \(String(format: "%.1f", Double(state.settings.memoryMB) / 1024)) GB", value: $state.settings.memoryMB, in: 1024...16384, step: 512)
                        Text("Needs about 250 MB plus 70 KB per loaded chunk; 2 to 4 GB is plenty.")
                            .font(.system(size: 11.5)).foregroundStyle(.secondary)
                        Stepper("Chunk building threads: \(state.settings.meshWorkers)", value: $state.settings.meshWorkers, in: 0...4)
                        Stepper("Terrain generation threads: \(state.settings.genWorkers)", value: $state.settings.genWorkers, in: 0...6)
                        Toggle("VSync", isOn: $state.settings.vsync)
                            .toggleStyle(SilicaToggleStyle())
                        Picker("Garbage collector", selection: $state.settings.gcProfile) {
                            ForEach(GCProfile.allCases) { Text($0.title).tag($0) }
                        }
                    }
                }
            }

            Card(title: "Display and privacy") {
                VStack(alignment: .leading, spacing: 4) {
                    Toggle(
                        "Show player skins and capes",
                        isOn: Binding(get: { state.settings.showSkins != false }, set: { state.settings.showSkins = $0 })
                    )
                    .toggleStyle(SilicaToggleStyle())
                    Text("Looks up skins and capes by username from Mojang.")
                        .font(.system(size: 11.5)).foregroundStyle(.secondary)
                }

                HStack {
                    Text("Mode").font(.system(size: 13.5))
                    Spacer()
                    Segmented(options: [false, true], selection: $state.settings.fullscreen) {
                        $0 ? "Fullscreen" : "Window"
                    }
                }

                if !state.settings.fullscreen {
                    HStack {
                        Text("Window size").font(.system(size: 13.5))
                        Spacer()
                        Picker(
                            "",
                            selection: Binding(
                                get: { sizes.first { $0.1 == state.settings.width && $0.2 == state.settings.height }?.0 ?? "Custom" },
                                set: { name in
                                    if let s = sizes.first(where: { $0.0 == name }) {
                                        state.settings.width = s.1
                                        state.settings.height = s.2
                                    }
                                }
                            )
                        ) {
                            ForEach(sizes, id: \.0) { Text($0.0).tag($0.0) }
                            if !sizes.contains(where: { $0.1 == state.settings.width && $0.2 == state.settings.height }) {
                                Text("Custom (\(state.settings.width) × \(state.settings.height))").tag("Custom")
                            }
                        }
                        .labelsHidden()
                        .frame(width: 190)
                    }
                }
            }

            Card(title: "Files and setup") {
                PathRow(title: "Default game folder", path: state.settings.gameDir) {
                    state.choose(\.gameDir, message: "Choose the game data folder")
                }
                HStack(spacing: 10) {
                    Button { NSWorkspace.shared.activateFileViewerSelecting([AppPaths.support]) } label: {
                        Label("Show in Finder", systemImage: "folder")
                    }
                    .buttonStyle(SecondaryButtonStyle())
                    Button { state.reopenSetup() } label: {
                        Label("Run setup again", systemImage: "arrow.clockwise")
                    }
                    .buttonStyle(SecondaryButtonStyle())
                }
                Text("Java, client files, and sounds live in ~/Library/Application Support/BetaVulkan. Nothing of Mojang's ships inside this app.")
                    .font(.system(size: 11.5)).foregroundStyle(.secondary)
                if AppPaths.bundledStage == nil {
                    PathRow(title: "Game build (gradle :hooks:stageGame)", path: state.settings.stageDir) {
                        state.choose(\.stageDir, message: "Choose hooks/build/stage")
                    }
                }
            }

            Card(title: "About Silica") {
                HStack(spacing: 14) {
                    Image(nsImage: Theme.appMark)
                        .resizable()
                        .frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Silica \(UpdateManager.currentVersionText)").font(.system(size: 14.5, weight: .semibold))
                        Text("Golden Age Minecraft on Apple Silicon — native Vulkan rendering and real-block distant LODs. Zero Mojang code or assets bundled.")
                            .font(.system(size: 12)).foregroundStyle(.secondary)
                    }
                }

                HStack(spacing: 12) {
                    Text(updateLine).font(.system(size: 12.5)).foregroundStyle(.secondary)
                    Spacer()
                    if let info = updates.available {
                        Button(updates.isUpdateReadyToApply ? "Restart to \(info.version.description)" : "Update to \(info.version.description)") {
                            updates.presentPrompt()
                        }
                        .buttonStyle(PrimaryButtonStyle())
                        .disabled(updates.isBusy)
                    } else {
                        Button("Check for updates") {
                            updates.presentPrompt()
                            Task {
                                await updates.check(quiet: false)
                                _ = await hotfixes.checkAndApply()
                            }
                        }
                        .buttonStyle(SecondaryButtonStyle())
                        .disabled(updates.isBusy || hotfixes.checking)
                    }
                }

                if let hotfixVersion = hotfixes.installedVersion {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Engine hotfix v\(hotfixVersion.description) active")
                                .font(.system(size: 12.5, weight: .semibold))
                            if let summary = hotfixes.installedSummary {
                                Text(summary)
                                    .font(.system(size: 11.5))
                                    .foregroundStyle(.secondary)
                            }
                        }
                        Spacer()
                        Button("Reset hotfix") {
                            hotfixes.clearHotfix()
                        }
                        .buttonStyle(SecondaryButtonStyle())
                        .disabled(runner.isRunning)
                    }
                    .padding(12)
                    .surface(radius: 12, fill: Theme.cardHigh)
                }

                if let release = updates.latestRelease {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text(release.tagline)
                                .font(.system(size: 13, weight: .semibold))
                            Spacer()
                            Link("View on GitHub", destination: release.pageURL)
                                .font(.system(size: 11.5, weight: .medium))
                                .foregroundStyle(Theme.accent)
                        }
                        if !release.notes.isEmpty {
                            MarkdownView(text: release.notes)
                        }
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .surface(radius: 12, fill: Theme.cardHigh)
                }

                VStack(alignment: .leading, spacing: 4) {
                    Toggle(
                        "Automatically check for updates",
                        isOn: Binding(get: { state.settings.checkForUpdates != false }, set: { state.settings.checkForUpdates = $0 })
                    )
                    .toggleStyle(SilicaToggleStyle())
                    Text("Checks signed GitHub releases on launch and while Silica stays open (sends only Silica's version string).")
                        .font(.system(size: 11.5)).foregroundStyle(.secondary)
                }

                VStack(alignment: .leading, spacing: 4) {
                    Toggle(
                        "Share anonymous player count",
                        isOn: Binding(get: { state.settings.shareAnonymousCount != false }, set: { state.settings.shareAnonymousCount = $0 })
                    )
                    .toggleStyle(SilicaToggleStyle())
                    Text("Sends a random local ID, active renderer, version, and chip family while open.")
                        .font(.system(size: 11.5)).foregroundStyle(.secondary)
                }
            }
        }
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
            .frame(maxWidth: .infinity, minHeight: 90, alignment: .topLeading)
            .surface(radius: 13, fill: on ? Theme.cardHigh : Theme.card, selected: on)
        }
        .buttonStyle(.plain)
    }
}

struct DisclosureRow<Content: View>: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let title: String
    @Binding var open: Bool
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button {
                withAnimation(reduceMotion ? nil : LauncherMotion.change) { open.toggle() }
            } label: {
                HStack(spacing: 6) {
                    Image(systemName: "chevron.right").font(.system(size: 10, weight: .bold)).rotationEffect(.degrees(open ? 90 : 0))
                    Text(title).font(.system(size: 12.5, weight: .semibold))
                }
                .foregroundStyle(.secondary).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if open { content.transition(.opacity.combined(with: .offset(y: -5))) }
        }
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
