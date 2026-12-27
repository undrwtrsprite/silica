import AppKit
import SwiftUI

/// The notes shown once after updating to a version. Written for players; the full list is in CHANGELOG.md.
enum WhatsNew {
    static let version = "0.3.9"
    static let headline = "The Little Sprout Update"
    static let tagline = "Chunks can now sprout up out of the ground, LODs lose their holes, and Alpha runs much smoother."
    static let seenKey = "whatsNewSeenVersion"

    struct Section: Identifiable {
        let id: Int
        let title: String
        let color: Color
        let bullets: [String]
    }

    static let sections: [Section] = [
        Section(id: 0, title: "New: Chunk Animation", color: Color(red: 0.95, green: 0.55, blue: 0.68), bullets: [
            "New chunks **rise up into place** as they load.",
            "It's off to start with: switch it on in **Video Settings → Chunk Animation**.",
        ]),
        Section(id: 1, title: "Distant terrain", color: Theme.good, bullets: [
            "**No more holes of sky** when you fly back and forth.",
            "LODs and real chunks **fade into each other** instead of popping.",
            "Trees, lakes, ores, caves and ice holes now **come from the game's own world generation**.",
            "Snow is right the first time, and the random blocks of dirt are gone.",
            "Your saved LOD cache rebuilds once per world.",
        ]),
        Section(id: 2, title: "Performance", color: Theme.tint, bullets: [
            "**Alpha stutter while generating chunks** is far smaller: slow frames went from about 98 ms to 24 ms in our 1.2.6 flight test.",
            "**Less CPU** while flying into new ground (about 4.1 cores down to 2.9 on Beta 1.7.3).",
            "Chunks appear in a more sensible order, with fewer memory-cleanup pauses.",
        ]),
        Section(id: 3, title: "Looks", color: Theme.sand, bullets: [
            "The thin dark lines on grass and snow are gone.",
            "Fullscreen stays on the monitor your window is on.",
        ]),
        Section(id: 4, title: "Stability", color: Color(red: 0.68, green: 0.52, blue: 0.86), bullets: [
            "Graphics memory is freed when you quit to the title.",
            "Fixed leaks and crashes in distant terrain and on older versions.",
            "The launcher no longer freezes or drops the end of the game log.",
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
            SproutBanner()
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
