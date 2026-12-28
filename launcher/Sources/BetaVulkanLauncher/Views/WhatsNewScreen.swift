import AppKit
import SwiftUI

/// The notes shown once after updating to a version. Written for players; the full list is in CHANGELOG.md.
enum WhatsNew {
    static let version = "0.4.0"
    static let headline = "The Toybox Update"
    static let tagline = "Pick your own extras, map your world, and run it all a lot faster."
    static let seenKey = "whatsNewSeenVersion"

    struct Section: Identifiable {
        let id: Int
        let title: String
        let color: Color
        let bullets: [String]
    }

    static let sections: [Section] = [
        Section(id: 0, title: "New: Mods", color: Color(red: 0.68, green: 0.52, blue: 0.86), bullets: [
            "**Pick your extras** on the new Mods page, each with a short video of what it does.",
            "**Minimap & Waypoints**, **Connected Textures** and **Commands & Flight** are in the box.",
            "A **mod API** for your own, and classic Beta 1.7.3 jar mods (experimental).",
        ]),
        Section(id: 1, title: "Faster", color: Theme.tint, bullets: [
            "**Much lighter on the processor,** with and without distant terrain.",
            "**No more flickering light** on Alpha.",
            "Older versions now **save and generate chunks in the background**, like Beta 1.7.3.",
        ]),
        Section(id: 2, title: "Texture packs", color: Theme.sand, bullets: [
            "**Sharper packs work on every version**, and so do modern resource packs.",
            "Add, convert and pick them on the new **Textures** tab.",
        ]),
        Section(id: 3, title: "Same everywhere", color: Theme.good, bullets: [
            "Every version has **the same menus, with each button in the same place**.",
            "Distant terrain and its fog look right on the older versions too.",
        ]),
    ]

    /// Only for people who already had Silica: a first install has nothing to compare with.
    static func shouldShow(current: String, seen: String?, freshInstall: Bool) -> Bool {
        current == version && seen != version && !freshInstall
    }
}

struct WhatsNewScreen: View {
    @EnvironmentObject private var state: AppState
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Local private var shown = CommandLine.arguments.contains("--snapshots")

    var body: some View {
        ZStack {
            Theme.bg.opacity(0.8)
                .ignoresSafeArea()
                .contentShape(Rectangle())

            VStack(spacing: 0) {
                banner
                ScrollOrPlain {
                    VStack(alignment: .leading, spacing: 18) {
                        ForEach(WhatsNew.sections) { section($0) }
                    }
                    .padding(22)
                }
                .frame(height: 280)
                Rectangle().fill(Theme.stroke).frame(height: 1)
                footer
            }
            .frame(width: 640)
            .background(Theme.card)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(Theme.stroke, lineWidth: 1))
            .shadow(color: .black.opacity(0.45), radius: 36, y: 14)
            .scaleEffect(shown || reduceMotion ? 1 : 0.96)
            .opacity(shown ? 1 : 0)
        }
        .onAppear {
            withAnimation(reduceMotion ? nil : .spring(duration: 0.5, bounce: 0.22)) { shown = true }
        }
    }

    private var banner: some View {
        ZStack(alignment: .topLeading) {
            ToyboxBanner()
            VStack(alignment: .leading, spacing: 6) {
                Eyebrow(text: "What's new in \(WhatsNew.version)")
                Text(WhatsNew.headline)
                    .font(.system(size: 30, weight: .bold))
                    .tracking(-0.9)
                    .foregroundStyle(.white)
                Text(WhatsNew.tagline)
                    .font(.system(size: 12.5))
                    .foregroundStyle(.white.opacity(0.78))
                    .frame(maxWidth: 360, alignment: .leading)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .shadow(color: .black.opacity(0.7), radius: 6, y: 1)
            .padding(22)
        }
        .frame(height: 220)
    }

    private func section(_ s: WhatsNew.Section) -> some View {
        VStack(alignment: .leading, spacing: 7) {
            HStack(spacing: 8) {
                Rectangle().fill(s.color).frame(width: 9, height: 9)
                Text(s.title)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Theme.text)
            }
            ForEach(s.bullets, id: \.self) { line in
                HStack(alignment: .firstTextBaseline, spacing: 9) {
                    Rectangle().fill(s.color.opacity(0.55)).frame(width: 4, height: 4).offset(y: -2)
                    Text((try? AttributedString(markdown: line)) ?? AttributedString(line))
                        .font(.system(size: 12.5))
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.leading, 2)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .opacity(shown ? 1 : 0)
        .offset(y: shown || reduceMotion ? 0 : 14)
        .animation(reduceMotion ? nil : .easeOut(duration: 0.45).delay(0.35 + Double(s.id) * 0.14), value: shown)
    }

    private var footer: some View {
        HStack(spacing: 12) {
            Button("Full release notes ↗") {
                if let url = URL(string: "https://github.com/undrwtrsprite/silica/releases/tag/v\(WhatsNew.version)") {
                    NSWorkspace.shared.open(url)
                }
            }
            .buttonStyle(.plain)
            .font(.system(size: 12, weight: .medium))
            .foregroundStyle(Theme.accent)
            Spacer()
            Button("Let's play") { state.dismissWhatsNew() }
                .buttonStyle(PrimaryButtonStyle())
                .keyboardShortcut(.defaultAction)
        }
        .padding(.horizontal, 22)
        .padding(.vertical, 16)
        .background(Theme.bar)
        .background { Button("") { state.dismissWhatsNew() }.keyboardShortcut(.cancelAction).opacity(0).accessibilityHidden(true) }
    }
}
