import CryptoKit
import XCTest
@testable import BetaVulkanLauncher

final class StageHotfixTests: XCTestCase {
    private func manifestData(
        active: Bool = true,
        version: String = "0.3.8.1",
        minApp: String? = "0.3.8",
        maxApp: String? = nil,
        summary: String = "Fix b1.5_01 textures",
        archive: String = "https://github.com/undrwtrsprite/silica/releases/download/stage-0.3.8.1/Silica-stage-0.3.8.1.tar.gz",
        sig: String = "https://github.com/undrwtrsprite/silica/releases/download/stage-0.3.8.1/Silica-stage-0.3.8.1.tar.gz.sig"
    ) -> Data {
        var obj: [String: Any] = [
            "active": active,
            "version": version,
            "summary": summary,
            "archiveURL": archive,
            "signatureURL": sig,
        ]
        if let minApp { obj["minApp"] = minApp }
        if let maxApp { obj["maxApp"] = maxApp }
        return try! JSONSerialization.data(withJSONObject: obj)
    }

    private func writeStageTree(at root: URL, hotfixVersion: String? = nil) throws {
        let fm = FileManager.default
        try fm.createDirectory(at: root.appendingPathComponent("lib"), withIntermediateDirectories: true)
        try fm.createDirectory(at: root.appendingPathComponent("agent"), withIntermediateDirectories: true)
        try fm.createDirectory(at: root.appendingPathComponent("prep"), withIntermediateDirectories: true)
        let launch = #"{"mainClass":"dev.betavk.boot.Boot","classpath":["lib/hooks.jar"],"jvmArgs":[],"prepMain":"dev.betavk.mcprep.Main"}"#
        try Data(launch.utf8).write(to: root.appendingPathComponent("launch.json"))
        try Data("jar".utf8).write(to: root.appendingPathComponent("lib/hooks.jar"))
        try Data("agent".utf8).write(to: root.appendingPathComponent("agent/patch-agent.jar"))
        try Data("prep".utf8).write(to: root.appendingPathComponent("prep/mcprep.jar"))
        if let hotfixVersion {
            let rec = StageHotfixRecord(version: hotfixVersion, minApp: "0.3.8", maxApp: nil, summary: "Test fix", appliedAt: Date())
            try JSONEncoder().encode(rec).write(to: root.appendingPathComponent("hotfix.json"))
        }
    }

    func testManifestParsingEnforcesVersionBoundsAndGitHubHost() {
        let app = AppVersion("0.3.8")!

        let valid = StageHotfixParsing.candidate(from: manifestData(), currentApp: app, installedHotfix: nil)
        XCTAssertEqual(valid?.version, AppVersion("0.3.8.1"))

        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(active: false), currentApp: app, installedHotfix: nil))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(version: "0.3.8"), currentApp: app, installedHotfix: nil))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(minApp: "0.3.9"), currentApp: app, installedHotfix: nil))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(maxApp: "0.3.7"), currentApp: app, installedHotfix: nil))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(), currentApp: app, installedHotfix: AppVersion("0.3.8.1")))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(archive: "https://evil.example/stage.tar.gz"), currentApp: app, installedHotfix: nil))
        XCTAssertNil(StageHotfixParsing.candidate(from: manifestData(sig: "http://github.com/a/b.sig"), currentApp: app, installedHotfix: nil))
    }

    func testArchivePathSafetyRejectsTraversalAndAbsoluteEntries() {
        XCTAssertTrue(StageHotfixParsing.isSafeArchiveEntryList("./\n./launch.json\n./lib/hooks.jar\n./agent/patch-agent.jar\n"))
        XCTAssertFalse(StageHotfixParsing.isSafeArchiveEntryList(""))
        XCTAssertFalse(StageHotfixParsing.isSafeArchiveEntryList("/etc/passwd\n./launch.json\n"))
        XCTAssertFalse(StageHotfixParsing.isSafeArchiveEntryList("../evil.jar\n"))
        XCTAssertFalse(StageHotfixParsing.isSafeArchiveEntryList("./lib/../../evil.jar\n"))
    }

    func testEffectiveStageDirUsesHotfixUntilSupersededByNewerApp() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("stage-hotfix-test-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: root) }

        let bundled = root.appendingPathComponent("Silica.app/Contents/Resources/stage", isDirectory: true)
        let hotfix = root.appendingPathComponent("hotfix-stage", isDirectory: true)
        try writeStageTree(at: bundled)
        try writeStageTree(at: hotfix, hotfixVersion: "0.3.8.1")

        // Dev build (bundled == nil) never overrides configured stage.
        XCTAssertEqual(
            StageHotfixManager.effectiveStageDir(configured: "/dev/hooks/build/stage", bundled: nil, hotfixRoot: hotfix, appVersion: AppVersion("0.3.8")!),
            "/dev/hooks/build/stage"
        )

        // Bundled 0.3.8 picks up 0.3.8.1 hotfix.
        XCTAssertEqual(
            StageHotfixManager.effectiveStageDir(configured: bundled.path, bundled: bundled, hotfixRoot: hotfix, appVersion: AppVersion("0.3.8")!),
            hotfix.path
        )

        // Newer bundled app 0.3.9 supersedes and cleans up older 0.3.8.1 hotfix.
        XCTAssertEqual(
            StageHotfixManager.effectiveStageDir(configured: bundled.path, bundled: bundled, hotfixRoot: hotfix, appVersion: AppVersion("0.3.9")!),
            bundled.path
        )
        XCTAssertFalse(FileManager.default.fileExists(atPath: hotfix.path))
    }

    func testSignedStageArchiveInstallsVerifiedHotfixAndRejectsBadSignature() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("stage-archive-e2e-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: root) }

        let srcStage = root.appendingPathComponent("src-stage", isDirectory: true)
        let bundled = root.appendingPathComponent("Silica.app/Contents/Resources/stage", isDirectory: true)
        let hotfixRoot = root.appendingPathComponent("hotfix-stage", isDirectory: true)
        try writeStageTree(at: srcStage)
        try writeStageTree(at: bundled)

        let archive = root.appendingPathComponent("Silica-stage-0.3.8.1.tar.gz")
        _ = try ProcessRunner.run("/usr/bin/tar", ["-C", srcStage.path, "-czf", archive.path, "."])

        let key = Curve25519.Signing.PrivateKey()
        let pub = key.publicKey.rawRepresentation.base64EncodedString()
        let bytes = try Data(contentsOf: archive)
        let sig = try key.signature(for: bytes).base64EncodedString()

        let manifest = StageHotfixManifest(
            version: AppVersion("0.3.8.1")!,
            minApp: AppVersion("0.3.8")!,
            maxApp: nil,
            summary: "E2E fix",
            archiveURL: URL(string: "https://github.com/undrwtrsprite/silica/releases/download/stage-0.3.8.1/Silica-stage-0.3.8.1.tar.gz")!,
            signatureURL: URL(string: "https://github.com/undrwtrsprite/silica/releases/download/stage-0.3.8.1/Silica-stage-0.3.8.1.tar.gz.sig")!
        )

        // Wrong signature must be rejected without touching hotfixRoot.
        let otherPub = Curve25519.Signing.PrivateKey().publicKey.rawRepresentation.base64EncodedString()
        XCTAssertFalse(try StageHotfixManager.installArchive(archive, signatureBase64: sig, manifest: manifest, hotfixRoot: hotfixRoot, publicKeyBase64: otherPub))
        XCTAssertFalse(FileManager.default.fileExists(atPath: hotfixRoot.path))

        // Valid signature extracts, validates, writes hotfix.json, and becomes active.
        XCTAssertTrue(try StageHotfixManager.installArchive(archive, signatureBase64: sig, manifest: manifest, hotfixRoot: hotfixRoot, publicKeyBase64: pub))
        XCTAssertEqual(
            StageHotfixManager.effectiveStageDir(configured: bundled.path, bundled: bundled, hotfixRoot: hotfixRoot, appVersion: AppVersion("0.3.8")!),
            hotfixRoot.path
        )
        XCTAssertTrue(StageHotfixManager.validateExtractedStage(hotfixRoot))
    }
}
