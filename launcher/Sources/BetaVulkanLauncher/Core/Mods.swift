import Foundation

/// Silica's own features, each switchable here and only here. The game is told which are on with -Dbetavk.mods (ids must match hooks/.../Mods.java).
/// Performance work and bug fixes are not listed: they are not optional.
struct BuiltInMod: Identifiable, Equatable {
    let id: String
    let name: String
    let summary: String
    let symbol: String
    let defaultOn: Bool
    let group: Group

    enum Group: String, CaseIterable { case quality = "Quality of life", visuals = "Visuals", extras = "Extras" }

    static let all: [BuiltInMod] = [
        BuiltInMod(id: "inventory", name: "Inventory Tools", summary: "Sort buttons, number-key swaps, drag to spread and scroll to move items.", symbol: "square.grid.3x3.fill", defaultOn: true, group: .quality),
        BuiltInMod(id: "pickblock", name: "Pick Block", summary: "Middle-click a block to hold it, if you have it.", symbol: "hand.point.up.left.fill", defaultOn: true, group: .quality),
        BuiltInMod(id: "beds", name: "Daytime Bed Spawn", summary: "Using a bed by day still sets where you respawn.", symbol: "bed.double.fill", defaultOn: true, group: .quality),

        BuiltInMod(id: "lods", name: "Distant Terrain (LODs)", summary: "See far past your render distance. Change how far in Video Settings.", symbol: "mountain.2.fill", defaultOn: true, group: .visuals),
        BuiltInMod(id: "bettergrass", name: "Better Grass", summary: "Grass runs down the sides of hills.", symbol: "leaf.fill", defaultOn: true, group: .visuals),
        BuiltInMod(id: "connectedtextures", name: "Connected Textures", summary: "Glass side by side becomes one window, and bookshelves join up.", symbol: "square.split.2x2", defaultOn: true, group: .visuals),
        BuiltInMod(id: "chunkanimation", name: "Chunk Animation", summary: "New chunks sprout up out of the ground.", symbol: "arrow.up.to.line", defaultOn: true, group: .visuals),

        BuiltInMod(id: "minimap", name: "Minimap & Waypoints", summary: "A map in the corner. B saves a spot, M lists them, and a marker floats over each one.", symbol: "map.fill", defaultOn: false, group: .extras),
        BuiltInMod(id: "commands", name: "Commands & Flight", summary: "/fly, /time, /give and more in single player, with suggestions.", symbol: "terminal.fill", defaultOn: true, group: .extras),
    ]
}

extension Settings {
    func modOn(_ id: String) -> Bool {
        if let chosen = mods?[id] { return chosen }
        return BuiltInMod.all.first { $0.id == id }?.defaultOn ?? false
    }

    mutating func setMod(_ id: String, _ on: Bool) {
        var m = mods ?? [:]
        m[id] = on
        mods = m
    }

    /// Discord Status is switched in Settings, under Privacy. A choice made while it was still listed with the mods is kept.
    var discordOn: Bool {
        get { discordStatus ?? mods?["discord"] ?? true }
        set { discordStatus = newValue }
    }

    var enabledModList: String { (BuiltInMod.all.map(\.id).filter(modOn) + (discordOn ? ["discord"] : [])).joined(separator: ",") }
}

/// A mod someone else wrote: a jar in the game folder's silica-mods, described by silica.mod.properties inside it.
struct CommunityMod: Identifiable, Equatable {
    let id: String
    let name: String
    let version: String
    let author: String
    let summary: String
    let jar: URL

    static func folder(gameDir: String) -> URL { URL(fileURLWithPath: gameDir).appendingPathComponent("silica-mods", isDirectory: true) }

    /// `key=value` lines; # starts a comment.
    static func parse(_ text: String, jar: URL) -> CommunityMod? {
        var p: [String: String] = [:]
        for line in text.split(whereSeparator: \.isNewline) where !line.hasPrefix("#") {
            guard let eq = line.firstIndex(of: "=") else { continue }
            p[line[..<eq].trimmingCharacters(in: .whitespaces)] = line[line.index(after: eq)...].trimmingCharacters(in: .whitespaces)
        }
        guard let id = p["id"], !id.isEmpty, p["main"] != nil else { return nil }
        return CommunityMod(id: id, name: p["name"] ?? id, version: p["version"] ?? "", author: p["author"] ?? "", summary: p["description"] ?? "", jar: jar)
    }

    static func scan(gameDir: String) -> [CommunityMod] {
        let jars = (try? FileManager.default.contentsOfDirectory(at: folder(gameDir: gameDir), includingPropertiesForKeys: nil)) ?? []
        return jars.filter { $0.pathExtension == "jar" }.sorted { $0.lastPathComponent < $1.lastPathComponent }.compactMap { jar in
            let unzip = Process()
            unzip.executableURL = URL(fileURLWithPath: "/usr/bin/unzip")
            unzip.arguments = ["-p", jar.path, "silica.mod.properties"]
            let out = Pipe()
            unzip.standardOutput = out
            unzip.standardError = Pipe()
            guard (try? unzip.run()) != nil else { return nil }
            let data = out.fileHandleForReading.readDataToEndOfFile()
            unzip.waitUntilExit()
            return parse(String(decoding: data.prefix(16_384), as: UTF8.self), jar: jar)
        }
    }
}
