import Foundation

enum StageHotfixConfig {
    /// Lightweight hotfix feed served alongside the site; archive payloads still live on github.com and must carry an Ed25519 .sig.
    static let manifestURL = URL(string: "https://silicalauncher.xyz/hotfix.json")!
}

struct StageHotfixManifest: Equatable {
    let version: AppVersion
    let minApp: AppVersion?
    let maxApp: AppVersion?
    let summary: String
    let archiveURL: URL
    let signatureURL: URL
}

struct StageHotfixRecord: Codable, Equatable {
    let version: String
    let minApp: String?
    let maxApp: String?
    let summary: String
    let appliedAt: Date
}

enum StageHotfixParsing {
    static func candidate(from data: Data, currentApp: AppVersion, installedHotfix: AppVersion?) -> StageHotfixManifest? {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        if root["active"] as? Bool == false { return nil }
        guard let rawVer = root["version"] as? String, let version = AppVersion(rawVer),
              let rawSummary = root["summary"] as? String,
              let archiveStr = root["archiveURL"] as? String, let archiveURL = URL(string: archiveStr),
              let sigStr = root["signatureURL"] as? String, let signatureURL = URL(string: sigStr),
              archiveURL.scheme == "https", archiveURL.host == "github.com",
              signatureURL.scheme == "https", signatureURL.host == "github.com" else {
            return nil
        }

        let summary = rawSummary.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !summary.isEmpty else { return nil }

        let minApp = (root["minApp"] as? String).flatMap(AppVersion.init)
        let maxApp = (root["maxApp"] as? String).flatMap(AppVersion.init)
        if let minApp, currentApp < minApp { return nil }
        if let maxApp, currentApp > maxApp { return nil }

        guard version > currentApp else { return nil }
        if let installedHotfix, version <= installedHotfix { return nil }

        return StageHotfixManifest(version: version, minApp: minApp, maxApp: maxApp, summary: summary, archiveURL: archiveURL, signatureURL: signatureURL)
    }

    static func isSafeArchiveEntryList(_ output: String) -> Bool {
        let lines = output
            .replacingOccurrences(of: "\r\n", with: "\n")
            .components(separatedBy: "\n")
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
        guard !lines.isEmpty else { return false }
        for entry in lines {
            if entry.hasPrefix("/") { return false }
            let parts = entry.split(separator: "/")
            if parts.contains("..") { return false }
        }
        return true
    }
}

/// Checks for Ed25519-signed engine/shader hotfixes (`hooks` + `mcprep` + `patch-agent`) and swaps them atomically for the next game launch.
@MainActor
final class StageHotfixManager: ObservableObject {
    @Published private(set) var installedVersion: AppVersion?
    @Published private(set) var installedSummary: String?
    @Published private(set) var recentToastVersion: AppVersion?
    @Published private(set) var recentToastSummary: String?
    @Published private(set) var checking = false

    private let hotfixRoot: URL
    private let bundledStage: URL?
    private let currentAppVersion: AppVersion

    init(hotfixRoot: URL = AppPaths.hotfixStage, bundledStage: URL? = AppPaths.bundledStage, currentAppVersion: AppVersion? = nil) {
        self.hotfixRoot = hotfixRoot
        self.bundledStage = bundledStage
        self.currentAppVersion = currentAppVersion ?? UpdateManager.currentVersion
        refreshLocalState()
    }

    func dismissToast() {
        recentToastVersion = nil
        recentToastSummary = nil
    }

    func refreshLocalState() {
        Self.cleanupObsolete(hotfixRoot: hotfixRoot, appVersion: currentAppVersion)
        if let rec = Self.loadRecord(in: hotfixRoot),
           let ver = AppVersion(rec.version),
           Self.isHotfixCompatible(rec, appVersion: currentAppVersion),
           Self.validateExtractedStage(hotfixRoot) {
            installedVersion = ver
            installedSummary = rec.summary
        } else {
            installedVersion = nil
            installedSummary = nil
        }
    }

    func clearHotfix() {
        try? FileManager.default.removeItem(at: hotfixRoot)
        installedVersion = nil
        installedSummary = nil
        dismissToast()
    }

    func resolvedStageDir(configured: String) -> String {
        Self.effectiveStageDir(configured: configured, bundled: bundledStage, hotfixRoot: hotfixRoot, appVersion: currentAppVersion)
    }

    /// Returns `true` if a new hotfix was downloaded, verified, and installed.
    @discardableResult
    func checkAndApply(manifestURL: URL = StageHotfixConfig.manifestURL) async -> Bool {
        let args = CommandLine.arguments
        if args.contains("--snapshots") || args.contains("--selftest") || AppPaths.isTestRun { return false }
        guard bundledStage != nil, !checking else { return false }
        checking = true
        defer { checking = false }

        refreshLocalState()

        var request = URLRequest(url: manifestURL, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 12)
        request.setValue("Silica/\(UpdateManager.currentVersionText)", forHTTPHeaderField: "User-Agent")

        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard (response as? HTTPURLResponse)?.statusCode == 200 else { return false }
            guard let manifest = StageHotfixParsing.candidate(from: data, currentApp: currentAppVersion, installedHotfix: installedVersion) else {
                return false
            }

            let work = FileManager.default.temporaryDirectory.appendingPathComponent("silica-hotfix-\(UUID().uuidString)", isDirectory: true)
            defer { try? FileManager.default.removeItem(at: work) }
            try FileManager.default.createDirectory(at: work, withIntermediateDirectories: true)

            let archive = work.appendingPathComponent("stage.tar.gz")
            try await Downloader.fetch(manifest.archiveURL, to: archive)
            let sigData = try await URLSession.shared.data(from: manifest.signatureURL).0
            let sigText = String(decoding: sigData, as: UTF8.self)

            let targetRoot = hotfixRoot
            let applied = try await Task.detached(priority: .userInitiated) {
                try Self.installArchive(archive, signatureBase64: sigText, manifest: manifest, hotfixRoot: targetRoot)
            }.value
            guard applied else { return false }

            installedVersion = manifest.version
            installedSummary = manifest.summary
            recentToastVersion = manifest.version
            recentToastSummary = manifest.summary
            return true
        } catch {
            return false
        }
    }

    nonisolated static func installArchive(
        _ archive: URL,
        signatureBase64: String,
        manifest: StageHotfixManifest,
        hotfixRoot: URL,
        publicKeyBase64: String = UpdateConfig.publicKeyBase64
    ) throws -> Bool {
        guard UpdateVerifier.isValid(file: archive, signatureBase64: signatureBase64, publicKeyBase64: publicKeyBase64) else {
            return false
        }

        let work = FileManager.default.temporaryDirectory.appendingPathComponent("silica-hotfix-unpack-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: work) }
        let extracted = work.appendingPathComponent("extracted", isDirectory: true)
        try FileManager.default.createDirectory(at: extracted, withIntermediateDirectories: true)

        let listing = try ProcessRunner.run("/usr/bin/tar", ["-tzf", archive.path])
        guard StageHotfixParsing.isSafeArchiveEntryList(listing) else { return false }
        _ = try ProcessRunner.run("/usr/bin/tar", ["--no-same-owner", "-xzf", archive.path, "-C", extracted.path])
        guard Self.validateExtractedStage(extracted) else { return false }

        let rec = StageHotfixRecord(
            version: manifest.version.description,
            minApp: manifest.minApp?.description,
            maxApp: manifest.maxApp?.description,
            summary: manifest.summary,
            appliedAt: Date()
        )
        let recData = try JSONEncoder().encode(rec)
        try recData.write(to: extracted.appendingPathComponent("hotfix.json"), options: .atomic)

        try Self.swapDirectory(newDir: extracted, replacing: hotfixRoot)
        return true
    }

    nonisolated static func effectiveStageDir(
        configured: String,
        bundled: URL? = AppPaths.bundledStage,
        hotfixRoot: URL = AppPaths.hotfixStage,
        appVersion: AppVersion = UpdateManager.currentVersion
    ) -> String {
        guard let bundled else { return configured }
        let standardizedConfigured = URL(fileURLWithPath: configured).standardizedFileURL.path
        let standardizedBundled = bundled.standardizedFileURL.path
        guard standardizedConfigured == standardizedBundled || standardizedConfigured == hotfixRoot.standardizedFileURL.path else {
            return configured
        }
        guard let rec = loadRecord(in: hotfixRoot),
              isHotfixCompatible(rec, appVersion: appVersion),
              validateExtractedStage(hotfixRoot) else {
            cleanupObsolete(hotfixRoot: hotfixRoot, appVersion: appVersion)
            return configured
        }
        return hotfixRoot.path
    }

    nonisolated static func validateExtractedStage(_ dir: URL) -> Bool {
        let fm = FileManager.default
        guard GameRunner.stageConfig(dir.path) != nil else { return false }
        let agent = dir.appendingPathComponent("agent/patch-agent.jar")
        let lib = dir.appendingPathComponent("lib", isDirectory: true)
        let prep = dir.appendingPathComponent("prep", isDirectory: true)
        guard fm.fileExists(atPath: agent.path),
              let libJars = try? fm.contentsOfDirectory(at: lib, includingPropertiesForKeys: nil),
              libJars.contains(where: { $0.pathExtension == "jar" }),
              let prepJars = try? fm.contentsOfDirectory(at: prep, includingPropertiesForKeys: nil),
              prepJars.contains(where: { $0.pathExtension == "jar" }) else {
            return false
        }
        // Reject symlinks anywhere inside the extracted stage tree.
        if let enumerator = fm.enumerator(at: dir, includingPropertiesForKeys: [.isSymbolicLinkKey]) {
            for case let item as URL in enumerator {
                let isLink = (try? item.resourceValues(forKeys: [.isSymbolicLinkKey]).isSymbolicLink) ?? false
                if isLink { return false }
            }
        }
        return true
    }

    nonisolated private static func loadRecord(in dir: URL) -> StageHotfixRecord? {
        guard let data = try? Data(contentsOf: dir.appendingPathComponent("hotfix.json")),
              let rec = try? JSONDecoder().decode(StageHotfixRecord.self, from: data) else {
            return nil
        }
        return rec
    }

    nonisolated private static func isHotfixCompatible(_ rec: StageHotfixRecord, appVersion: AppVersion) -> Bool {
        guard let ver = AppVersion(rec.version), ver > appVersion else { return false }
        if let minText = rec.minApp, let minVer = AppVersion(minText), appVersion < minVer { return false }
        if let maxText = rec.maxApp, let maxVer = AppVersion(maxText), appVersion > maxVer { return false }
        return true
    }

    nonisolated private static func cleanupObsolete(hotfixRoot: URL, appVersion: AppVersion) {
        let fm = FileManager.default
        guard fm.fileExists(atPath: hotfixRoot.path) else { return }
        guard let rec = loadRecord(in: hotfixRoot), isHotfixCompatible(rec, appVersion: appVersion) else {
            try? fm.removeItem(at: hotfixRoot)
            return
        }
    }

    nonisolated private static func swapDirectory(newDir: URL, replacing target: URL) throws {
        let fm = FileManager.default
        AppPaths.ensure(target.deletingLastPathComponent())
        let backup = target.deletingLastPathComponent().appendingPathComponent("\(target.lastPathComponent).previous", isDirectory: true)
        try? fm.removeItem(at: backup)

        if fm.fileExists(atPath: target.path) {
            try fm.moveItem(at: target, to: backup)
            do {
                try fm.moveItem(at: newDir, to: target)
                try? fm.removeItem(at: backup)
            } catch {
                try? fm.moveItem(at: backup, to: target)
                throw error
            }
        } else {
            try fm.moveItem(at: newDir, to: target)
        }
    }
}
