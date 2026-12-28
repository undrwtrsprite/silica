import AppKit
import Foundation

struct TexturePackInfo: Identifiable {
    let url: URL
    let name: String
    let size: Int64
    /// Pixels along one block's face, when the pack changes the blocks.
    let tile: Int?
    let icon: NSImage?
    var id: String { name }
    var title: String { url.deletingPathExtension().lastPathComponent }
}

/// The zips in an instance's texturepacks folder. Adding one runs the engine's own converter, so the launcher and the game always agree.
enum TexturePacks {
    static func folder(gameDir: String) -> URL {
        URL(fileURLWithPath: gameDir).appendingPathComponent("texturepacks", isDirectory: true)
    }

    static func list(gameDir: String) -> [TexturePackInfo] {
        let files = (try? FileManager.default.contentsOfDirectory(at: folder(gameDir: gameDir), includingPropertiesForKeys: [.fileSizeKey])) ?? []
        return files.filter { $0.pathExtension.lowercased() == "zip" }
            .sorted { $0.lastPathComponent.localizedStandardCompare($1.lastPathComponent) == .orderedAscending }
            .map { url in
                // a PNG keeps its width at byte 16, so the sheet's size needs no decoding
                let head = [UInt8](read(url, "terrain.png")?.prefix(24) ?? Data())
                let width = head.count == 24 ? head[16..<20].reduce(0) { $0 << 8 | Int($1) } : 0
                return TexturePackInfo(url: url, name: url.lastPathComponent,
                                       size: Int64((try? url.resourceValues(forKeys: [.fileSizeKey]))?.fileSize ?? 0),
                                       tile: width >= 16 ? width / 16 : nil, icon: read(url, "pack.png").flatMap(NSImage.init(data:)))
            }
    }

    private static func read(_ zip: URL, _ entry: String) -> Data? {
        let p = Process()
        p.executableURL = URL(fileURLWithPath: "/usr/bin/unzip")
        p.arguments = ["-p", zip.path, entry]
        let out = Pipe()
        p.standardOutput = out
        p.standardError = FileHandle.nullDevice
        guard (try? p.run()) != nil else { return nil }
        let data = out.fileHandleForReading.readDataToEndOfFile()
        p.waitUntilExit()
        return data.isEmpty ? nil : data
    }

    /// Converts `source` into the texturepacks folder and says what happened.
    static func add(_ source: URL, gameDir: String, java: String, stageDir: String, resources: URL) throws -> String {
        let dir = folder(gameDir: gameDir)
        AppPaths.ensure(dir)
        let target = dir.appendingPathComponent(source.lastPathComponent)
        guard target.standardizedFileURL != source.standardizedFileURL else { return "\(source.lastPathComponent) is already here." }
        let hooks = URL(fileURLWithPath: stageDir).appendingPathComponent("lib/hooks.jar").path
        let out: String
        do {
            out = try ProcessRunner.run(java, ["-Djava.awt.headless=true", "-cp", "\(hooks):\(resources.path)", "dev.betavk.hooks.PackConvert", source.path, target.path])
        } catch {
            let said = error.localizedDescription
            throw DownloadError(message: said.components(separatedBy: "FAIL ").last ?? said)
        }
        let name = source.deletingPathExtension().lastPathComponent
        return out.contains("OK modern") ? "Converted \(name) from a modern resource pack." : "Added \(name)."
    }

    /// The pack the game will start with, or nil for its own pictures. Alpha 1.0 and 1.1 keep the choice in the folder; later versions in options.txt.
    static func inUse(gameDir: String) -> String? {
        let options = (try? String(contentsOf: URL(fileURLWithPath: gameDir).appendingPathComponent("options.txt"), encoding: .utf8)) ?? ""
        let saved = options.split(whereSeparator: \.isNewline).first { $0.hasPrefix("skin:") }.map { String($0.dropFirst(5)) }
            ?? (try? String(contentsOf: folder(gameDir: gameDir).appendingPathComponent("selected.txt"), encoding: .utf8))
        guard let name = saved, FileManager.default.fileExists(atPath: folder(gameDir: gameDir).appendingPathComponent(name).path),
              name.lowercased().hasSuffix(".zip") else { return nil }
        return name
    }

    static func use(_ name: String?, gameDir: String) throws {
        AppPaths.ensure(folder(gameDir: gameDir))
        let file = URL(fileURLWithPath: gameDir).appendingPathComponent("options.txt")
        let old = (try? String(contentsOf: file, encoding: .utf8)) ?? ""
        var lines = old.split(whereSeparator: \.isNewline).map(String.init).filter { !$0.hasPrefix("skin:") }
        lines.append("skin:\(name ?? "Default")")
        try (lines.joined(separator: "\n") + "\n").write(to: file, atomically: true, encoding: .utf8)
        try (name ?? "Default").write(to: folder(gameDir: gameDir).appendingPathComponent("selected.txt"), atomically: true, encoding: .utf8)
    }
}
