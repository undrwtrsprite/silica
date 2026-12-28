import AppKit
import SwiftUI

/// `BetaVulkan --snapshots <dir>`: renders every page in light and dark mode, the setup stages, and dithered scenes.
@MainActor
enum Snapshots {
    private static func write<V: View>(_ view: V, _ name: String, _ out: URL, width: CGFloat, height: CGFloat) {
        let r = ImageRenderer(content: view.frame(width: width, height: height))
        r.scale = 2
        guard let img = r.nsImage, let tiff = img.tiffRepresentation, let rep = NSBitmapImageRep(data: tiff),
              let png = rep.representation(using: .png, properties: [:]) else {
            print("[snapshots] render failed for \(name)")
            return
        }
        try? png.write(to: out.appendingPathComponent("\(name).png"))
        print("[snapshots] wrote \(name).png \(Int(img.size.width))x\(Int(img.size.height))")
    }

    static func run(into dir: String) {
        let out = URL(fileURLWithPath: dir)
        try? FileManager.default.createDirectory(at: out, withIntermediateDirectories: true)
        let state = AppState()
        func root(_ scheme: ColorScheme) -> some View {
            RootView()
                .environmentObject(state)
                .environmentObject(state.install)
                .environmentObject(state.runner)
                .environmentObject(state.jars)
                .environmentObject(state.instances)
                .environmentObject(state.updates)
                .environmentObject(state.hotfixes)
                .environmentObject(state.versions)
                .environment(\.colorScheme, scheme)
        }

        state.install.jdk = .done("Java")
        state.install.client = .done("client")
        state.install.prepared = .done("ok")
        state.install.assets = .done("ok")
        state.wizardOpen = false
        state.whatsNewOpen = false

        let env = ProcessInfo.processInfo.environment
        let pageW = CGFloat(Double(env["SILICA_SNAPSHOT_WIDTH"] ?? "") ?? 1080)
        let pageH = CGFloat(Double(env["SILICA_SNAPSHOT_HEIGHT"] ?? "") ?? 700)

        state.settings.modsChosen = true
        for scheme in [ColorScheme.dark, .light] {
            for tab in Tab.allCases {
                state.tab = tab
                write(root(scheme), "\(tab.rawValue.lowercased())-\(scheme == .dark ? "dark" : "light")", out, width: pageW, height: pageH)
            }
            state.tab = .advanced
            write(root(scheme), "advanced-compact-\(scheme == .dark ? "dark" : "light")", out, width: 960, height: 700)
            state.advancedTab = .logs
            write(root(scheme), "advanced-logs-\(scheme == .dark ? "dark" : "light")", out, width: 960, height: 620)
            state.advancedTab = .benchmark
        }

        state.tab = .settings
        for section in SettingsView.Section.allCases.dropFirst() {
            SettingsView.startSection = section
            write(root(.dark), "settings-\(section)-dark", out, width: pageW, height: 820)
        }
        SettingsView.startSection = .performance

        state.tab = .textures
        state.packs = ["Faithful 32x", "Painterly"].enumerated().map {
            TexturePackInfo(url: URL(fileURLWithPath: "/tmp/\($0.element).zip"), name: "\($0.element).zip", size: 1_400_000 * Int64($0.offset + 1), tile: 32 << $0.offset, icon: nil)
        }
        state.packInUse = "Faithful 32x.zip"
        write(root(.dark), "textures-packs-dark", out, width: pageW, height: pageH)
        state.packs = []
        state.packInUse = nil

        state.tab = .mods
        write(root(.dark), "mods-dark", out, width: pageW, height: 820)
        ModGrid.startOpen = "minimap"
        write(root(.dark), "mods-open-dark", out, width: pageW, height: 820)
        ModGrid.startOpen = nil
        state.settings.modsChosen = nil
        write(root(.dark), "mods-intro-dark", out, width: pageW, height: 820)
        state.settings.modsChosen = true

        state.tab = .play
        state.install.jdk = .pending
        state.install.client = .pending
        state.install.prepared = .pending
        state.install.assets = .pending
        state.wizardOpen = true
        write(root(.dark), "setup-welcome", out, width: 1080, height: 700)

        state.install.jdk = .done("Native arm64 JDK 21")
        state.install.client = .done("client.jar verified")
        state.install.prepared = .running(0.55, "Remapping your jar…")
        state.install.busy = true
        write(root(.dark), "setup-running", out, width: 1080, height: 700)

        state.install.busy = false
        state.install.prepared = .done("readable jar ready")
        state.install.assets = .done("326 sound files verified")
        state.settings.modsChosen = nil
        write(root(.dark), "setup-mods", out, width: 1080, height: 700)
        ModsSetupStep.startAll = true
        write(root(.dark), "setup-mods-all", out, width: 1080, height: 700)
        ModsSetupStep.startAll = false
        state.settings.modsChosen = true
        write(root(.dark), "setup-done", out, width: 1080, height: 700)

        state.wizardOpen = false
        state.tab = .play
        let demoRelease: [String: Any] = [
            "tag_name": "v0.4.1",
            "name": "Silica 0.4.1 — In-App Update Screen & Auto-Check",
            "draft": false,
            "prerelease": false,
            "body": """
            - **Dedicated update prompt (`UpdateScreen`):** Appears automatically on launch and while Silica stays open when a newer signed release lands, showing release notes and download progress.
            - **Pro / Max / Ultra chip telemetry (`Telemetry`):** Distinguishes Apple Silicon tiers and VMs cleanly.
            """,
            "html_url": "https://github.com/undrwtrsprite/silica/releases/tag/v0.4.1",
            "assets": [
                ["name": "Silica-0.4.1.dmg", "browser_download_url": "https://github.com/undrwtrsprite/silica/releases/download/v0.4.1/Silica-0.4.1.dmg"],
                ["name": "Silica-0.4.1.dmg.sig", "browser_download_url": "https://github.com/undrwtrsprite/silica/releases/download/v0.4.1/Silica-0.4.1.dmg.sig"],
            ],
        ]
        if let jsonData = try? JSONSerialization.data(withJSONObject: demoRelease) {
            state.updates.applyReleaseData(jsonData, current: AppVersion("0.4.0")!, quiet: true)
            write(root(.dark), "update-screen-dark", out, width: pageW, height: pageH)
        }

        state.updates.dismissPrompt()
        // What stays in Settings after Later: the Updates tile turns into the update button.
        state.tab = .settings
        SettingsView.startSection = .updates
        write(root(.dark), "settings-update-available-dark", out, width: pageW, height: 820)
        SettingsView.startSection = .performance
        state.tab = .play
        state.whatsNewOpen = true
        write(root(.dark), "whats-new-dark", out, width: pageW, height: pageH)
        state.whatsNewOpen = false

        write(
            WaferStage(vulkan: true, running: false, fixedTime: 8).environment(\.colorScheme, .dark),
            "wafer-dark", out, width: 840, height: 260
        )
    }
}
