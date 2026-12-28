import SwiftUI

/// Texture packs for the active instance: add any zip, old layout or modern, and pick the one the game starts with.
struct TexturesView: View {
    @EnvironmentObject private var state: AppState
    @Local private var confirmDelete: TexturePackInfo?
    @Local private var targeted = false

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            HStack(alignment: .bottom) {
                PageHeader(
                    eyebrow: "Looks",
                    title: "Textures",
                    subtitle: "Packs for \"\(state.activeInstance.name)\". Old texture packs and modern resource packs both work."
                )
                Spacer()
                HStack(spacing: 8) {
                    if state.packBusy { ProgressView().controlSize(.small) }
                    Button {
                        let folder = TexturePacks.folder(gameDir: state.activeGameDir)
                        AppPaths.ensure(folder)
                        NSWorkspace.shared.open(folder)
                    } label: { Label("Folder", systemImage: "folder") }
                        .buttonStyle(SecondaryButtonStyle())
                    Button { state.choosePacks() } label: { Label("Add pack", systemImage: "plus") }
                        .buttonStyle(PrimaryButtonStyle())
                        .disabled(state.packBusy)
                }
            }

            VStack(spacing: 10) {
                row(title: "Default", detail: "The game's own textures", icon: nil, name: nil)
                ForEach(state.packs) { pack in
                    row(title: pack.title, detail: detail(pack), icon: pack.icon, name: pack.name, pack: pack)
                }
            }

            VStack(spacing: 8) {
                Image(systemName: "square.and.arrow.down").font(.system(size: 22)).foregroundStyle(targeted ? Theme.accent : Theme.dim)
                Text(state.packBusy ? "Converting…" : "Drop pack .zip files here")
                    .font(.system(size: 15, weight: .semibold))
                Text("Silica turns each one into a pack the game can read, at its full resolution. Your original file is left as it is.")
                    .font(.system(size: 12.5))
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 34)
            .padding(.horizontal, 20)
            .surface()
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(targeted ? Theme.accent : Color.clear, lineWidth: 2))
        }
        .modifier(PackDrop(targeted: $targeted) { state.addPacks($0) })
        .onAppear { state.refreshPacks() }
        .confirmationDialog(
            "Move \(confirmDelete?.title ?? "") to the Trash?",
            isPresented: Binding(get: { confirmDelete != nil }, set: { if !$0 { confirmDelete = nil } })
        ) {
            Button("Move to Trash", role: .destructive) {
                if let pack = confirmDelete { state.trash(pack) }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("You can restore it from the Trash.")
        }
    }

    private func detail(_ pack: TexturePackInfo) -> String {
        let size = ByteCountFormatter.string(fromByteCount: pack.size, countStyle: .file)
        return pack.tile.map { "\($0)×\($0) textures · \(size)" } ?? size
    }

    private func row(title: String, detail: String, icon: NSImage?, name: String?, pack: TexturePackInfo? = nil) -> some View {
        let used = state.packInUse == name
        return HStack(spacing: 16) {
            Group {
                if let icon {
                    Image(nsImage: icon).resizable().interpolation(.none)
                } else {
                    WorldDitherMap(seedName: title)
                }
            }
            .frame(width: 54, height: 54)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Theme.stroke, lineWidth: 1))
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 3) {
                Text(title).font(.system(size: 15, weight: .semibold))
                Text(detail).font(.system(size: 12)).foregroundStyle(.secondary)
            }
            Spacer()
            if used {
                Label("In use", systemImage: "checkmark").font(.system(size: 12.5, weight: .semibold)).foregroundStyle(Theme.accent)
            } else {
                Button("Use") { state.usePack(name) }.buttonStyle(SecondaryButtonStyle())
            }
            if let pack {
                Button { confirmDelete = pack } label: { Image(systemName: "trash") }
                    .buttonStyle(SecondaryButtonStyle(tint: Theme.bad))
                    .accessibilityLabel("Delete \(title)")
            }
        }
        .padding(14)
        .surface(radius: 16)
    }
}

/// Takes dropped zips. Left out of --snapshots, where a drop target draws as a "not allowed" block.
private struct PackDrop: ViewModifier {
    @Binding var targeted: Bool
    let add: ([URL]) -> Void

    func body(content: Content) -> some View {
        if CommandLine.arguments.contains("--snapshots") {
            content
        } else {
            content.dropDestination(for: URL.self) { urls, _ in
                let zips = urls.filter { $0.pathExtension.lowercased() == "zip" }
                add(zips)
                return !zips.isEmpty
            } isTargeted: { targeted = $0 }
        }
    }
}
