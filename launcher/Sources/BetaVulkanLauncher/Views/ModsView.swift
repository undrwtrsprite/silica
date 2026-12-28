import AppKit
import AVFoundation
import SwiftUI

/// The picture for a mod: its screenshot when there is one, otherwise its symbol on a quiet backdrop.
/// A mod's short looping clip, silent.
private struct LoopingClip: NSViewRepresentable {
    let url: URL

    final class PlayerView: NSView {
        private let player = AVQueuePlayer()
        private var looper: AVPlayerLooper?

        init(url: URL) {
            super.init(frame: .zero)
            wantsLayer = true
            player.isMuted = true
            player.preventsDisplaySleepDuringVideoPlayback = false
            looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: url))
            let video = AVPlayerLayer(player: player)
            video.videoGravity = .resizeAspect
            layer = video
            player.play()
        }

        required init?(coder: NSCoder) { nil }

        override func viewDidMoveToWindow() {
            super.viewDidMoveToWindow()
            if window == nil { player.pause() } else { player.play() }
        }
    }

    func makeNSView(context: Context) -> PlayerView { PlayerView(url: url) }
    func updateNSView(_ view: PlayerView, context: Context) {}
}

struct ModPicture: View {
    let mod: BuiltInMod
    /// Only the still picture: used while it is moving, which a player view cannot follow cleanly.
    var still = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    static func file(_ name: String) -> URL? {
        let here = URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
        let places = [Bundle.main.resourceURL, here.appendingPathComponent("launcher"), here]
        return places.compactMap { $0?.appendingPathComponent("Mods/\(name)") }.first { FileManager.default.fileExists(atPath: $0.path) }
    }

    @MainActor private static var images: [String: NSImage] = [:]
    /// Kept once read: views ask again on every redraw, and a zoom redraws every frame.
    @MainActor static func image(_ id: String) -> NSImage? {
        if let known = images[id] { return known }
        let read = file("\(id).jpg").flatMap { NSImage(contentsOf: $0) }
        images[id] = read
        return read
    }

    var body: some View {
        Color.clear
            .aspectRatio(1.6, contentMode: .fit)
            .overlay {
                // --snapshots cannot draw a player view, so it shows the still picture
                if let image = Self.image(mod.id) {
                    ZStack {
                        Image(nsImage: image).resizable().interpolation(.medium).scaledToFit()
                        if !still, !reduceMotion, !CommandLine.arguments.contains("--snapshots"), let clip = Self.file("\(mod.id).mp4") {
                            LoopingClip(url: clip).id(clip)
                        }
                    }
                } else {
                    ZStack {
                        LinearGradient(colors: [Theme.tintDeep.opacity(0.35), Theme.accent.opacity(0.22)], startPoint: .topLeading, endPoint: .bottomTrailing)
                        Image(systemName: mod.symbol).font(.system(size: 30, weight: .medium)).foregroundStyle(Theme.accent)
                    }
                }
            }
            .clipped()
    }
}

/// The pill switch on a tile and in its details.
private struct ModSwitch: View {
    let mod: BuiltInMod
    @EnvironmentObject private var state: AppState

    var body: some View {
        let on = state.settings.modOn(mod.id)
        Button { state.settings.setMod(mod.id, !on) } label: {
            Capsule()
                .fill(on ? Theme.accent : Color.primary.opacity(0.14))
                .frame(width: 32, height: 18)
                .overlay(alignment: on ? .trailing : .leading) { Circle().fill(.white).frame(width: 14, height: 14).padding(2) }
                .padding(6)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(mod.name), \(on ? "on" : "off")")
        .animation(LauncherMotion.change, value: on)
    }
}

/// One line in the list: clicking it shows the mod on the right, the switch turns it on or off.
private struct ModRow: View {
    let mod: BuiltInMod
    let selected: Bool
    let select: () -> Void
    @EnvironmentObject private var state: AppState
    @Local private var hover = false

    var body: some View {
        let on = state.settings.modOn(mod.id)
        HStack(spacing: 4) {
            Button(action: select) {
                HStack(spacing: 10) {
                    Image(systemName: mod.symbol)
                        .font(.system(size: 12.5, weight: .semibold))
                        .foregroundStyle(on ? Theme.accent : Theme.dim)
                        .frame(width: 26, height: 26)
                        .background((on ? Theme.accent : Theme.dim).opacity(0.14), in: RoundedRectangle(cornerRadius: 7, style: .continuous))
                    Text(mod.name).font(.system(size: 13, weight: selected ? .semibold : .regular)).foregroundStyle(Theme.text)
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(selected ? .isSelected : [])
            ModSwitch(mod: mod)
        }
        .padding(.horizontal, 8)
        .frame(height: 50)
        .background(selected ? Theme.cardHigh : Theme.cardHigh.opacity(hover ? 0.5 : 0), in: RoundedRectangle(cornerRadius: 9, style: .continuous))
        .onHover { hover = $0 }
    }
}

private struct ModDetail: View {
    let mod: BuiltInMod
    @EnvironmentObject private var state: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            ModPicture(mod: mod)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            Text(mod.name).font(.system(size: 17, weight: .semibold)).foregroundStyle(Theme.text)
            Text(mod.summary).font(.system(size: 13)).foregroundStyle(.secondary).lineLimit(2, reservesSpace: true)
            Spacer(minLength: 0)
            // detail rows and a full-width switch fill the card, however tall the list beside it is
            VStack(spacing: 0) {
                row("Group", mod.group.rawValue)
                Divider()
                row("In the game", ["connectedtextures", "chunkanimation"].contains(mod.id) ? "Turn it on in Video Settings" : "Active from your next launch")
            }
            let on = state.settings.modOn(mod.id)
            Button { state.settings.setMod(mod.id, !on) } label: {
                Label(on ? "On: click to turn off" : "Off: click to turn on", systemImage: on ? "checkmark.circle.fill" : "circle")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(SecondaryButtonStyle())
            .accessibilityLabel("\(mod.name), \(on ? "on" : "off")")
        }
        .padding(18)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .surface()
    }

    private func row(_ name: String, _ value: String) -> some View {
        HStack {
            Text(name).foregroundStyle(.secondary)
            Spacer()
            Text(value).fontWeight(.medium).foregroundStyle(Theme.text)
        }
        .font(.system(size: 12.5))
        .frame(height: 32)
    }
}

/// A picture on its way between a tile and the big view. It resizes its real frame and re-crops as it goes, so both ends match exactly.
private struct ZoomPicture: View, Animatable {
    let image: NSImage?
    let from: CGRect
    let to: CGRect
    var zoom: CGFloat

    var animatableData: CGFloat {
        get { zoom }
        set { zoom = newValue }
    }

    var body: some View {
        func mix(_ a: CGFloat, _ b: CGFloat) -> CGFloat { a + (b - a) * zoom }
        return Color.clear
            .frame(width: mix(from.width, to.width), height: mix(from.height, to.height))
            .overlay { if let image { Image(nsImage: image).resizable().interpolation(.medium).scaledToFill() } }
            .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
            .offset(x: mix(from.minX, to.minX), y: mix(from.minY, to.minY))
            .allowsHitTesting(false)
    }
}

/// Choosing mods as a step of the setup window: one big clip at a time, or all of them at once to jump between.
struct ModsSetupStep: View {
    /// Which view opens, for --snapshots.
    static var startAll = false
    @EnvironmentObject private var state: AppState
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Local private var index = 0
    @Local private var all = ModsSetupStep.startAll
    /// 0: the picture sits where its tile is. 1: full size.
    @Local private var zoom: CGFloat = 1
    @Local private var moving = false
    @Local private var opening = true

    private static let gap: CGFloat = 10, labelHeight: CGFloat = 30

    private var mods: [BuiltInMod] { BuiltInMod.all }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Choose your mods")
                    .font(.system(size: 22, weight: .bold))
                    .tracking(-0.5)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                // once the mods fill the whole grid there is no tile left for this, so it sits up here
                if all && mods.count >= 9 {
                    let allOn = mods.allSatisfy { state.settings.modOn($0.id) }
                    Button { mods.forEach { state.settings.setMod($0.id, !allOn) } } label: {
                        Label(allOn ? "Turn all off" : "Turn all on", systemImage: allOn ? "circle.slash" : "checkmark.circle.fill")
                    }
                    .buttonStyle(SecondaryButtonStyle())
                }
                Button { all ? open(index) : collapse() } label: {
                    Label(all ? "One at a time" : "Show all", systemImage: all ? "rectangle" : "square.grid.3x3")
                }
                .buttonStyle(SecondaryButtonStyle())
            }

            // The grid stays loaded underneath. A zoom is one separate picture travelling between two exact rectangles:
            // the chosen tile's picture and the big one.
            GeometryReader { geo in
                ZStack(alignment: .topLeading) {
                    grid
                        .frame(width: geo.size.width, height: geo.size.height)
                        .opacity(all ? 1 : moving ? Double(1 - zoom) : 0)
                        .allowsHitTesting(all && !moving)
                        .accessibilityHidden(!all)
                    if !all && !moving {
                        carousel.frame(width: geo.size.width, alignment: .top).transition(.identity)
                    }
                    if moving {
                        ZoomPicture(image: ModPicture.image(mods[index].id), from: tileRect(index, in: geo.size),
                                    to: CGRect(x: 0, y: 0, width: geo.size.width, height: geo.size.width / 1.6), zoom: zoom)
                            .transition(.identity)
                            .onAppear { travel() }
                    }
                }
            }

            HStack {
                if all {
                    Text("\(mods.filter { state.settings.modOn($0.id) }.count) of \(mods.count) on · change these any time on the Mods page")
                        .font(.system(size: 11.5, weight: .medium)).foregroundStyle(.secondary)
                } else {
                    dots
                }
                Spacer()
                Button { state.settings.modsChosen = true } label: { Label("Finish setup", systemImage: "arrow.right") }
                    .buttonStyle(PrimaryButtonStyle(large: true))
                    .keyboardShortcut(.defaultAction)
            }
        }
        .padding(28)
    }

    private var carousel: some View {
        let mod = mods[index]
        return VStack(alignment: .leading, spacing: 10) {
            ModPicture(mod: mod)
                .id(mod.id)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Theme.stroke, lineWidth: 1))
                .overlay {
                    HStack {
                        arrow("chevron.left", "Previous mod", .leftArrow, -1)
                        Spacer()
                        arrow("chevron.right", "Next mod", .rightArrow, 1)
                    }
                    .padding(.horizontal, 10)
                }
            HStack(alignment: .top, spacing: 10) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(mod.name).font(.system(size: 15, weight: .semibold))
                    Text(mod.summary).font(.system(size: 12)).foregroundStyle(.secondary).lineLimit(2, reservesSpace: true)
                }
                Spacer(minLength: 0)
                ModSwitch(mod: mod)
            }
        }
    }

    private var dots: some View {
        HStack(spacing: 2) {
            ForEach(mods.indices, id: \.self) { i in
                Button { index = i } label: {
                    Capsule()
                        .fill(i == index ? Theme.accent : Color.primary.opacity(0.18))
                        .frame(width: i == index ? 18 : 7, height: 7)
                        .padding(.horizontal, 2).padding(.vertical, 8)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(mods[i].name)
            }
        }
    }

    private var grid: some View {
        let allOn = mods.allSatisfy { state.settings.modOn($0.id) }
        return VStack(spacing: 10) {
            ForEach(0..<3, id: \.self) { row in
                HStack(spacing: 10) {
                    ForEach(row * 3..<row * 3 + 3, id: \.self) { i in
                        if i < mods.count {
                            tile(i).opacity(moving && i == index ? 0 : 1)   // its picture is the one travelling
                        } else {
                            // a space left over
                            Button { mods.forEach { state.settings.setMod($0.id, !allOn) } } label: {
                                VStack(spacing: 8) {
                                    Image(systemName: allOn ? "circle.slash" : "checkmark.circle.fill").font(.system(size: 24, weight: .medium)).foregroundStyle(Theme.accent)
                                    Text(allOn ? "Turn all off" : "Turn all on").font(.system(size: 12.5, weight: .semibold))
                                }
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .surface(radius: 11, fill: Theme.cardHigh)
                                .contentShape(Rectangle())
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
        }
    }

    private func tile(_ i: Int) -> some View {
        let mod = mods[i]
        return VStack(spacing: 0) {
            Button { open(i) } label: {
                Color.clear
                    .overlay { if let image = ModPicture.image(mod.id) { Image(nsImage: image).resizable().scaledToFill() } }
                    .clipped()
                    .overlay(alignment: .topTrailing) {
                        Image(systemName: "arrow.up.left.and.arrow.down.right")
                            .font(.system(size: 9, weight: .bold)).foregroundStyle(.white)
                            .padding(5).background(.black.opacity(0.55), in: RoundedRectangle(cornerRadius: 5))
                            .padding(5)
                    }
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("See \(mod.name)")
            HStack(spacing: 2) {
                Text(mod.name).font(.system(size: 11, weight: .semibold)).lineLimit(1).minimumScaleFactor(0.75)
                Spacer(minLength: 0)
                ModSwitch(mod: mod)
            }
            .padding(.leading, 8)
            .frame(height: Self.labelHeight)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Theme.cardHigh)
        .clipShape(RoundedRectangle(cornerRadius: 11, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 11, style: .continuous).strokeBorder(Theme.stroke, lineWidth: 1))
    }

    private func arrow(_ symbol: String, _ label: String, _ key: KeyEquivalent, _ step: Int) -> some View {
        Button { index = (index + step + mods.count) % mods.count } label: {
            Image(systemName: symbol)
                .font(.system(size: 14, weight: .bold)).foregroundStyle(.white)
                .frame(width: 34, height: 34)
                .background(.black.opacity(0.55), in: Circle())
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .keyboardShortcut(key, modifiers: [])
        .accessibilityLabel(label)
    }

    /// Where a tile's picture sits in the grid.
    private func tileRect(_ i: Int, in size: CGSize) -> CGRect {
        let width = (size.width - 2 * Self.gap) / 3, height = (size.height - 2 * Self.gap) / 3
        return CGRect(x: CGFloat(i % 3) * (width + Self.gap), y: CGFloat(i / 3) * (height + Self.gap), width: width, height: height - Self.labelHeight)
    }

    /// The clicked picture grows out of its tile.
    private func open(_ i: Int) {
        guard !moving else { return }
        index = i
        if reduceMotion { all = false; return }
        zoom = 0
        opening = true
        all = false
        moving = true
    }

    /// The reverse: it shrinks back into its tile while the others come back.
    private func collapse() {
        guard !moving else { return }
        if reduceMotion { all = true; return }
        zoom = 1
        opening = false
        moving = true
    }

    /// Runs once the travelling picture is on screen at its starting size.
    private func travel() {
        withAnimation(.smooth(duration: 0.34)) { zoom = opening ? 1 : 0 } completion: {
            if !opening { all = true }
            moving = false
            zoom = 1
        }
    }
}

/// The list on the left and the chosen mod on the right. Choosing never moves the list.
struct ModGrid: View {
    /// The mod shown first, for --snapshots.
    static var startOpen: String?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Local private var chosen: String = ModGrid.startOpen ?? BuiltInMod.all[0].id

    var body: some View {
        FlushColumns(leftWidth: 320) {
                ForEach(BuiltInMod.Group.allCases, id: \.self) { group in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(group.rawValue).font(.system(size: 11.5, weight: .semibold)).foregroundStyle(.secondary)
                            .padding(.horizontal, 8).padding(.bottom, 2)
                        ForEach(BuiltInMod.all.filter { $0.group == group }) { mod in
                            ModRow(mod: mod, selected: chosen == mod.id) {
                                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.18)) { chosen = mod.id }
                            }
                        }
                    }
                    .padding(8)
                    .frame(maxWidth: .infinity, maxHeight: group == BuiltInMod.Group.allCases.last ? .infinity : nil, alignment: .topLeading)
                    .surface()
                }
        } right: {
            if let mod = BuiltInMod.all.first(where: { $0.id == chosen }) {
                ModDetail(mod: mod)
                    .id(mod.id)
                    .transition(.opacity)
            }
        }
    }
}

struct ModsView: View {
    @EnvironmentObject private var state: AppState
    @Local private var community: [CommunityMod] = []

    var body: some View {
        VStack(alignment: .leading, spacing: 20) {
            PageHeader(eyebrow: "Make it yours", title: "Mods",
                       subtitle: "Silica's features, switched on and off here. Changes apply the next time you launch.")
            ModGrid()
            Card(title: "Community mods (experimental)", subtitle: "Silica mods, and classic jar mods as their own instance. Mods run with full access to your Mac. Only add ones from people you trust.") {
                Label("Back up your game folder before trying a community mod. It can break or erase your worlds.", systemImage: "exclamationmark.triangle.fill")
                    .font(.system(size: 12.5, weight: .semibold))
                    .foregroundStyle(Theme.bad)
                    .fixedSize(horizontal: false, vertical: true)
                ForEach(community) { mod in
                    Toggle(isOn: Binding(
                        get: { !(state.settings.communityModsOff ?? []).contains(mod.id) },
                        set: { on in
                            var off = Set(state.settings.communityModsOff ?? [])
                            if on { off.remove(mod.id) } else { off.insert(mod.id) }
                            state.settings.communityModsOff = off.sorted()
                        })) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(mod.name) \(mod.version)").font(.system(size: 13.5, weight: .medium))
                            Text([mod.author, mod.summary].filter { !$0.isEmpty }.joined(separator: " · ")).font(.system(size: 11.5)).foregroundStyle(.secondary)
                        }
                    }
                    .toggleStyle(SilicaToggleStyle())
                }
                if community.isEmpty {
                    Text("None yet. Drop a Silica mod's .jar into this instance's mods folder.").font(.system(size: 12)).foregroundStyle(.secondary)
                }
                HStack(spacing: 8) {
                    Button("Open mods folder") {
                        let folder = CommunityMod.folder(gameDir: state.activeGameDir)
                        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
                        NSWorkspace.shared.open(folder)
                    }
                    Button("Add a classic mod…") { state.addClassicMods() }
                    Button("Make your own ↗") { if let u = URL(string: "https://silicalauncher.xyz/mods") { NSWorkspace.shared.open(u) } }
                    Button { community = CommunityMod.scan(gameDir: state.activeGameDir) } label: { Image(systemName: "arrow.clockwise") }.help("Refresh")
                }
                .buttonStyle(SecondaryButtonStyle())
            }
        }
        .onAppear { community = CommunityMod.scan(gameDir: state.activeGameDir) }
    }
}
