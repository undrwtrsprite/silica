import SwiftUI

/// Benchmark and Logs: the sections and that section's controls on the left, its results or output on the right.
struct AdvancedView: View {
    @EnvironmentObject private var state: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            PageHeader(eyebrow: "Diagnostics", title: "Advanced", subtitle: "Compare Vulkan against OpenGL and inspect runtime output.")
            switch state.advancedTab {
            case .benchmark: BenchmarkView()
            case .logs: LogsView()
            }
        }
    }
}

/// The layout both sections share.
struct AdvancedColumns<Controls: View, Panel: View>: View {
    @EnvironmentObject private var state: AppState
    @ViewBuilder var controls: Controls
    @ViewBuilder var panel: Panel

    var body: some View {
        FlushColumns(leftWidth: 270) {
            SectionList(items: AdvancedTab.allCases.map { (value: $0, title: $0.rawValue, symbol: $0 == .benchmark ? "speedometer" : "text.alignleft") },
                        selection: $state.advancedTab)
            VStack(alignment: .leading, spacing: 10) {
                controls
            }
            .padding(14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .surface()
        } right: {
            panel
        }
    }
}
