import AppKit
import SwiftUI

struct LogsView: View {
    @EnvironmentObject private var runner: GameRunner
    @Local private var filter = ""
    @Local private var follow = true

    private var shown: [(Int, String)] {
        let all = Array(runner.lines.enumerated())
        guard !filter.isEmpty else { return all.map { ($0.offset, $0.element) } }
        return all.filter { $0.element.localizedCaseInsensitiveContains(filter) }.map { ($0.offset, $0.element) }
    }

    var body: some View {
        let shown = self.shown   // up to 5000 lines, refreshed ten times a second while the game runs: build the list once
        return AdvancedColumns {
            Text("Game output").font(.system(size: 15, weight: .semibold))
            if runner.isRunning { StatusDot(ok: true, text: "Game running") }
            Toggle("Follow new lines", isOn: $follow)
                .toggleStyle(SilicaToggleStyle())
                .font(.system(size: 13))
            FillTile(symbol: "doc.on.doc.fill", title: "Copy all", detail: "\(runner.lines.count) lines, ready to paste into a report.") {
                NSPasteboard.general.clearContents()
                NSPasteboard.general.setString(runner.lines.joined(separator: "\n"), forType: .string)
            }
            .disabled(runner.lines.isEmpty)
            FillTile(symbol: "trash.fill", title: "Clear", detail: "Empties the list. Nothing on disk is deleted.", tint: Theme.bad) {
                runner.clearLog()
            }
            .disabled(runner.isRunning || runner.lines.isEmpty)
        } panel: {
            output(shown)
        }
    }

    private func output(_ shown: [(Int, String)]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                if CommandLine.arguments.contains("--snapshots") {
                    Text("Filter logs").font(.system(size: 13)).foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                } else {
                    TextField("Filter logs", text: $filter).textFieldStyle(.plain)
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 8)
            .surface(radius: 10, fill: Theme.cardHigh)

            ForEach(runner.hints) { h in
                HStack(alignment: .top, spacing: 10) {
                    Image(systemName: "lightbulb.fill").foregroundStyle(Theme.sand)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(h.title).fontWeight(.semibold)
                        Text(h.advice).font(.callout).foregroundStyle(.secondary)
                    }
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .surface(radius: 10, fill: Theme.sand.opacity(0.12))
            }

            if runner.lines.isEmpty {
                ContentUnavailable(title: "Nothing yet", detail: "Output from the game appears here while it runs.", symbol: "text.alignleft")
                    .frame(maxHeight: .infinity)
                    .surface(radius: 12, fill: Theme.cardHigh)
            } else if shown.isEmpty {
                ContentUnavailable(title: "No matching lines", detail: "Try a different filter.", symbol: "magnifyingglass")
                    .frame(maxHeight: .infinity)
                    .surface(radius: 12, fill: Theme.cardHigh)
            } else {
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 1) {
                            ForEach(shown, id: \.0) { i, line in
                                Text(line)
                                    .font(.system(size: 11.5, design: .monospaced))
                                    .foregroundStyle(color(for: line))
                                    .textSelection(.enabled)
                                    .frame(maxWidth: .infinity, alignment: .leading)
                                    .id(i)
                            }
                        }
                        .padding(10)
                    }
                    .frame(minHeight: 350, maxHeight: .infinity)
                    .surface(radius: 12, fill: Theme.cardHigh)
                    .onChange(of: runner.lines.count) { _, _ in
                        if follow, let last = shown.last { proxy.scrollTo(last.0, anchor: .bottom) }
                    }
                }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, minHeight: 460, maxHeight: .infinity, alignment: .topLeading)
        .surface()
    }

    private func color(for line: String) -> Color {
        if line.contains("Exception") || line.contains("Error") || line.hasPrefix("\tat ") { return Theme.bad }
        if line.contains("WARN") { return .orange }
        if line.hasPrefix("[betavk]") || line.hasPrefix("[bench]") { return Theme.tintDeep }
        return .primary.opacity(0.88)
    }
}
