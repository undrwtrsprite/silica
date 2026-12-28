import SwiftUI

/// Shown once, the first time: what each mod is, with a picture, so the player picks their own set.
struct ModsIntro: View {
    @EnvironmentObject private var state: AppState
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Local private var shown = CommandLine.arguments.contains("--snapshots")

    var body: some View {
        ZStack {
            Theme.bg.ignoresSafeArea().contentShape(Rectangle())
            VStack(spacing: 0) {
                VStack(spacing: 8) {
                    Eyebrow(text: "Before you play")
                    Text("Choose your mods").font(.system(size: 30, weight: .bold)).tracking(-0.9)
                    Text("Click a mod to see what it looks like. You can change your mind any time on the Mods page.")
                        .font(.system(size: 13)).foregroundStyle(.secondary)
                }
                .padding(.top, 40)
                .padding(.bottom, 18)
                ScrollOrPlain {
                    ModGrid()
                        .frame(maxWidth: 860)
                        .frame(maxWidth: .infinity)
                        .padding(.horizontal, 28)
                        .padding(.bottom, 20)
                }
                Rectangle().fill(Theme.stroke).frame(height: 1)
                HStack(spacing: 12) {
                    Text("\(BuiltInMod.all.filter { state.settings.modOn($0.id) }.count) of \(BuiltInMod.all.count) on")
                        .font(.system(size: 12, weight: .medium)).foregroundStyle(.secondary)
                    Spacer()
                    Button("Start playing") { state.settings.modsChosen = true }
                        .buttonStyle(PrimaryButtonStyle(large: true))
                        .keyboardShortcut(.defaultAction)
                }
                .padding(.horizontal, 28)
                .padding(.vertical, 14)
                .background(Theme.bar)
            }
            .opacity(shown ? 1 : 0)
            .offset(y: shown || reduceMotion ? 0 : 12)
        }
        .onAppear { withAnimation(reduceMotion ? nil : .spring(duration: 0.5, bounce: 0.2)) { shown = true } }
    }
}
