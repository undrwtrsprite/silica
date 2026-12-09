import AppKit
import SwiftUI

/// Centered update prompt shown on launch and while Silica stays open whenever a newer signed release is published.
struct UpdateScreen: View {
    @EnvironmentObject private var updates: UpdateManager
    @EnvironmentObject private var runner: GameRunner

    private var info: UpdateInfo? {
        updates.available ?? updates.activeUpdate
    }

    private var notesText: String {
        let raw = info?.notes.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return raw.isEmpty ? "Includes the latest fixes and stability improvements." : raw
    }

    private var badgeText: String {
        switch updates.status {
        case .downloading, .verifying, .installing: return "Updating Silica"
        case .failed: return "Update failed"
        default: return "Update available"
        }
    }

    var body: some View {
        ZStack {
            Theme.bg.opacity(0.76)
                .ignoresSafeArea()
                .contentShape(Rectangle())

            VStack(alignment: .leading, spacing: 0) {
                header
                Rectangle().fill(Theme.stroke).frame(height: 1)
                notesSection
                Rectangle().fill(Theme.stroke).frame(height: 1)
                footer
            }
            .frame(width: 580)
            .surface(radius: 18, fill: Theme.card)
            .shadow(color: .black.opacity(0.35), radius: 32, y: 12)
        }
    }

    private var header: some View {
        HStack(alignment: .top, spacing: 14) {
            Image(nsImage: Theme.appMark)
                .resizable()
                .frame(width: 46, height: 46)
                .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 5) {
                Eyebrow(text: badgeText)
                Text(info?.tagline ?? "A new version of Silica is ready")
                    .font(.system(size: 17, weight: .bold))
                    .foregroundStyle(Theme.text)
                    .fixedSize(horizontal: false, vertical: true)

                if let info {
                    HStack(spacing: 8) {
                        Text(UpdateManager.currentVersionText == "dev" ? "dev" : "v\(UpdateManager.currentVersionText)")
                            .foregroundStyle(Theme.dim)
                        Text("→")
                            .foregroundStyle(Theme.dim)
                        Text("v\(info.version.description)")
                            .fontWeight(.semibold)
                            .foregroundStyle(Theme.accent)
                        Spacer()
                        Button("Release notes ↗") {
                            NSWorkspace.shared.open(info.pageURL)
                        }
                        .buttonStyle(.plain)
                        .font(.system(size: 11.5, weight: .medium))
                        .foregroundStyle(Theme.accent)
                    }
                    .font(.system(size: 12, design: .monospaced))
                }
            }
        }
        .padding(22)
    }

    private var notesSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("LATEST FIXES & CHANGES")
                .font(.system(size: 10.5, weight: .semibold, design: .monospaced))
                .foregroundStyle(Theme.dim)

            ScrollOrPlain {
                MarkdownView(text: notesText)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(14)
            }
            .frame(height: 190)
            .surface(radius: 12, fill: Theme.cardHigh)
        }
        .padding(22)
    }

    @ViewBuilder
    private var footer: some View {
        Group {
            switch updates.status {
            case .downloading(let progress):
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Downloading signed update…")
                            .font(.system(size: 13, weight: .medium))
                        Spacer()
                        Text("\(Int((progress * 100).rounded()))%")
                            .font(.system(size: 12, design: .monospaced))
                            .foregroundStyle(.secondary)
                    }
                    ProgressView(value: progress)
                        .tint(Theme.accent)
                }

            case .verifying, .installing:
                HStack(spacing: 10) {
                    ProgressView().controlSize(.small)
                    Text(updates.status == .verifying
                         ? "Verifying signature…"
                         : "Installing update and restarting Silica…")
                        .font(.system(size: 13, weight: .medium))
                    Spacer()
                }

            case .failed(let message):
                VStack(alignment: .leading, spacing: 12) {
                    Text(message)
                        .font(.system(size: 12.5))
                        .foregroundStyle(Theme.bad)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(10)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(Theme.bad.opacity(0.1), in: RoundedRectangle(cornerRadius: 9, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 9, style: .continuous).strokeBorder(Theme.bad.opacity(0.3), lineWidth: 1))

                    HStack(spacing: 10) {
                        if let pageURL = info?.pageURL {
                            Button("Download Manually ↗") {
                                NSWorkspace.shared.open(pageURL)
                            }
                            .buttonStyle(.plain)
                            .font(.system(size: 12.5, weight: .medium))
                            .foregroundStyle(Theme.accent)
                        }
                        Spacer()
                        Button("Close") { updates.clearInstallError() }
                            .buttonStyle(SecondaryButtonStyle())
                            .keyboardShortcut(.cancelAction)
                        if let info, UpdateManager.cannotReplace(Bundle.main.bundleURL) == nil {
                            Button("Try Again") { Task { await updates.install(info) } }
                                .buttonStyle(PrimaryButtonStyle())
                        }
                    }
                }

            default:
                HStack(spacing: 12) {
                    Text(runner.isRunning
                         ? "Close Minecraft to update and restart."
                         : (updates.isUpdateReadyToApply
                            ? "Downloaded & verified · swaps and restarts instantly."
                            : "Signed GitHub release · restarts automatically."))
                        .font(.system(size: 12))
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                    Spacer()
                    Button("Later") { updates.dismissPrompt() }
                        .buttonStyle(SecondaryButtonStyle())
                        .keyboardShortcut(.cancelAction)
                    if let info {
                        Button(updates.isUpdateReadyToApply ? "Restart to Update" : "Update & Restart") {
                            Task { await updates.install(info) }
                        }
                        .buttonStyle(PrimaryButtonStyle())
                        .disabled(runner.isRunning)
                        .keyboardShortcut(.defaultAction)
                    }
                }
            }
        }
        .padding(.horizontal, 22)
        .padding(.vertical, 16)
        .background(Theme.bar)
    }
}
