import CryptoKit
import XCTest
@testable import BetaVulkanLauncher

final class UpdaterTests: XCTestCase {
    func testVersionsCompareNumberByNumber() {
        XCTAssertTrue(AppVersion("0.9")! < AppVersion("0.10")!)
        XCTAssertTrue(AppVersion("v0.1.1")! < AppVersion("0.1.2")!)
        XCTAssertTrue(AppVersion("1.0")! == AppVersion("1.0.0")!)
        XCTAssertFalse(AppVersion("0.2.0")! < AppVersion("0.1.9")!)
        XCTAssertNil(AppVersion("0.1.beta"))
        XCTAssertNil(AppVersion(""))
    }

    private func release(tag: String = "v0.2.0", name: String = "Silica 0.2.0 — Clean UI & Instances", draft: Bool = false, prerelease: Bool = false, dmg: String? = "https://github.com/undrwtrsprite/silica/releases/download/v0.2.0/Silica-0.2.0.dmg", sig: String? = "https://github.com/undrwtrsprite/silica/releases/download/v0.2.0/Silica-0.2.0.dmg.sig") -> Data {
        var assets: [[String: Any]] = []
        if let dmg { assets.append(["name": "Silica-0.2.0.dmg", "browser_download_url": dmg]) }
        if let sig { assets.append(["name": "Silica-0.2.0.dmg.sig", "browser_download_url": sig]) }
        let json: [String: Any] = ["tag_name": tag, "name": name, "draft": draft, "prerelease": prerelease, "body": "Notes", "html_url": "https://github.com/undrwtrsprite/silica/releases/tag/\(tag)", "assets": assets]
        return try! JSONSerialization.data(withJSONObject: json)
    }

    func testNewerReleaseIsOffered() {
        let info = UpdateParsing.newerRelease(from: release(), than: AppVersion("0.1.1")!)
        XCTAssertEqual(info?.version, AppVersion("0.2.0"))
        XCTAssertEqual(info?.tagline, "Silica 0.2.0 — Clean UI & Instances")
        XCTAssertEqual(info?.dmgURL.lastPathComponent, "Silica-0.2.0.dmg")
        XCTAssertEqual(info?.signatureURL.lastPathComponent, "Silica-0.2.0.dmg.sig")
    }

    func testLatestReleaseParsesTaglineAndNotes() {
        let latest = UpdateParsing.latestRelease(from: release())
        XCTAssertEqual(latest?.version, AppVersion("0.2.0"))
        XCTAssertEqual(latest?.tagline, "Silica 0.2.0 — Clean UI & Instances")
        XCTAssertEqual(latest?.notes, "Notes")
        XCTAssertNil(UpdateParsing.latestRelease(from: release(draft: true)))
        XCTAssertNil(UpdateParsing.latestRelease(from: release(prerelease: true)))
    }

    func testSameOlderDraftPrereleaseAndUnsignedReleasesAreNotOffered() {
        let now = AppVersion("0.2.0")!
        XCTAssertNil(UpdateParsing.newerRelease(from: release(), than: now))
        XCTAssertNil(UpdateParsing.newerRelease(from: release(tag: "v0.1.0"), than: now))
        XCTAssertNil(UpdateParsing.newerRelease(from: release(draft: true), than: AppVersion("0.1.0")!))
        XCTAssertNil(UpdateParsing.newerRelease(from: release(prerelease: true), than: AppVersion("0.1.0")!))
        XCTAssertNil(UpdateParsing.newerRelease(from: release(sig: nil), than: AppVersion("0.1.0")!), "no signature file: never offered")
        XCTAssertNil(UpdateParsing.newerRelease(from: release(dmg: nil), than: AppVersion("0.1.0")!))
        XCTAssertNil(UpdateParsing.newerRelease(from: Data("not json".utf8), than: now))
    }

    func testDownloadsMustComeFromGitHub() {
        XCTAssertNil(UpdateParsing.newerRelease(from: release(dmg: "https://evil.example/Silica-0.2.0.dmg"), than: AppVersion("0.1.0")!))
        XCTAssertNil(UpdateParsing.newerRelease(from: release(sig: "https://evil.example/Silica-0.2.0.dmg.sig"), than: AppVersion("0.1.0")!))
    }

    func testSignatureAcceptsTheRightFileAndRejectsChangesAndOtherKeys() throws {
        let key = Curve25519.Signing.PrivateKey()
        let publicKey = key.publicKey.rawRepresentation.base64EncodedString()
        let file = FileManager.default.temporaryDirectory.appendingPathComponent("updater-test-\(UUID().uuidString).dmg")
        defer { try? FileManager.default.removeItem(at: file) }
        let bytes = Data((0..<4096).map { UInt8($0 % 251) })
        try bytes.write(to: file)
        let signature = try key.signature(for: bytes).base64EncodedString()

        XCTAssertTrue(UpdateVerifier.isValid(file: file, signatureBase64: signature + "\n", publicKeyBase64: publicKey))

        var changed = bytes; changed[100] ^= 1
        try changed.write(to: file)
        XCTAssertFalse(UpdateVerifier.isValid(file: file, signatureBase64: signature, publicKeyBase64: publicKey), "a changed file must fail")

        try bytes.write(to: file)
        let other = Curve25519.Signing.PrivateKey().publicKey.rawRepresentation.base64EncodedString()
        XCTAssertFalse(UpdateVerifier.isValid(file: file, signatureBase64: signature, publicKeyBase64: other), "a signature by another key must fail")
        XCTAssertFalse(UpdateVerifier.isValid(file: file, signatureBase64: "garbage", publicKeyBase64: publicKey))
    }

    func testTheBuiltInPublicKeyIsAValidKey() {
        let data = Data(base64Encoded: UpdateConfig.publicKeyBase64)
        XCTAssertEqual(data?.count, 32)
        XCTAssertNotNil(try? Curve25519.Signing.PublicKey(rawRepresentation: data!))
    }

    func testAppsInsideADiskImageOrDevBuildsCannotBeReplaced() {
        XCTAssertNotNil(UpdateManager.cannotReplace(URL(fileURLWithPath: "/Volumes/Silica/Silica.app")))
        XCTAssertNotNil(UpdateManager.cannotReplace(URL(fileURLWithPath: "/private/var/folders/x/AppTranslocation/ABC/d/Silica.app")))
        XCTAssertNotNil(UpdateManager.cannotReplace(URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("BetaVulkanLauncher")))
    }

    @MainActor
    func testUpdateScreenVisibilityAndPromptDismissalLifecycle() {
        let manager = UpdateManager()
        let current = AppVersion("0.3.6")!

        // Initial newer release opens the update screen.
        manager.applyReleaseData(release(tag: "v0.3.7", name: "Silica 0.3.7 — Fixes"), current: current, quiet: true)
        XCTAssertTrue(manager.showsUpdateScreen)
        XCTAssertEqual(manager.available?.version, AppVersion("0.3.7"))

        // Clicking Later hides it for 0.3.7 even when background polling re-checks 0.3.7.
        manager.dismissPrompt()
        XCTAssertFalse(manager.showsUpdateScreen)
        manager.applyReleaseData(release(tag: "v0.3.7", name: "Silica 0.3.7 — Fixes"), current: current, quiet: true)
        XCTAssertFalse(manager.showsUpdateScreen)

        // When an even newer release (0.3.8) lands while open, the update screen re-opens automatically.
        manager.applyReleaseData(release(tag: "v0.3.8", name: "Silica 0.3.8 — More fixes"), current: current, quiet: true)
        XCTAssertTrue(manager.showsUpdateScreen)
        XCTAssertEqual(manager.available?.version, AppVersion("0.3.8"))

        // Opening manually from Settings/Toast brings it back after dismissal.
        manager.dismissPrompt()
        XCTAssertFalse(manager.showsUpdateScreen)
        manager.presentPrompt()
        XCTAssertTrue(manager.showsUpdateScreen)
        XCTAssertTrue(manager.forcePromptWhileRunning)
    }

    func testPreStagedAppCleanupAndLookup() throws {
        let root = FileManager.default.temporaryDirectory.appendingPathComponent("updater-stage-test-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: root) }

        let oldDir = UpdateManager.stagedVersionDir(for: AppVersion("0.3.7")!, root: root).appendingPathComponent("new/Silica.app", isDirectory: true)
        let nextDir = UpdateManager.stagedVersionDir(for: AppVersion("0.3.9")!, root: root).appendingPathComponent("new/Silica.app", isDirectory: true)
        for (appURL, ver) in [(oldDir, "0.3.7"), (nextDir, "0.3.9")] {
            try FileManager.default.createDirectory(at: appURL.appendingPathComponent("Contents"), withIntermediateDirectories: true)
            let plist: [String: Any] = ["CFBundleIdentifier": "dev.betavk.launcher", "CFBundleShortVersionString": ver]
            let data = try PropertyListSerialization.data(fromPropertyList: plist, format: .xml, options: 0)
            try data.write(to: appURL.appendingPathComponent("Contents/Info.plist"))
        }

        XCTAssertNotNil(UpdateManager.stagedAppURL(for: AppVersion("0.3.9")!, root: root, bundleIdentifier: "dev.betavk.launcher"))
        UpdateManager.cleanupObsoleteStagedUpdates(current: AppVersion("0.3.8")!, keeping: AppVersion("0.3.9")!, root: root)
        XCTAssertNil(UpdateManager.stagedAppURL(for: AppVersion("0.3.7")!, root: root, bundleIdentifier: "dev.betavk.launcher"))
        XCTAssertNotNil(UpdateManager.stagedAppURL(for: AppVersion("0.3.9")!, root: root, bundleIdentifier: "dev.betavk.launcher"))
    }

    /// Runs the real mount, copy, check and swap steps on a signed disk image. Skipped unless SILICA_UPDATE_TEST_DMG
    /// (a signed Silica-x.y.z.dmg), SILICA_UPDATE_TEST_APP (an older Silica.app to replace) and SILICA_UPDATE_TEST_VERSION are set.
    func testSignedDiskImageReplacesAnOlderApp() throws {
        let env = ProcessInfo.processInfo.environment
        guard let dmgPath = env["SILICA_UPDATE_TEST_DMG"], let oldApp = env["SILICA_UPDATE_TEST_APP"], let versionText = env["SILICA_UPDATE_TEST_VERSION"] else {
            throw XCTSkip("set SILICA_UPDATE_TEST_DMG, SILICA_UPDATE_TEST_APP and SILICA_UPDATE_TEST_VERSION to run")
        }
        let dmg = URL(fileURLWithPath: dmgPath)
        let sig = try String(contentsOfFile: dmgPath + ".sig", encoding: .utf8)
        XCTAssertTrue(UpdateVerifier.isValid(file: dmg, signatureBase64: sig), "the image must verify against the built-in public key")

        let work = FileManager.default.temporaryDirectory.appendingPathComponent("updater-e2e-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: work, withIntermediateDirectories: true)
        // the install location is outside the work folder, which the swap script deletes when it is done
        let home = FileManager.default.temporaryDirectory.appendingPathComponent("updater-e2e-installed-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: home) }
        let installed = home.appendingPathComponent("Silica.app")
        try FileManager.default.createDirectory(at: home, withIntermediateDirectories: true)
        try ProcessRunner.run("/usr/bin/ditto", [oldApp, installed.path])
        let before = (NSDictionary(contentsOf: installed.appendingPathComponent("Contents/Info.plist"))?["CFBundleShortVersionString"] as? String) ?? ""
        XCTAssertNotEqual(before, versionText)

        let version = try XCTUnwrap(AppVersion(versionText))
        let fresh = try UpdateManager.extractApp(from: dmg, into: work, expecting: version, bundleIdentifier: "dev.betavk.launcher")
        let waiter = Process(); waiter.executableURL = URL(fileURLWithPath: "/usr/bin/true"); try waiter.run(); waiter.waitUntilExit()   // a process that has already exited
        try UpdateManager.handOver(newApp: fresh, replacing: installed, workDir: work, waitingFor: waiter.processIdentifier, reopen: false)

        let plist = installed.appendingPathComponent("Contents/Info.plist")
        for _ in 0..<50 {
            if (NSDictionary(contentsOf: plist)?["CFBundleShortVersionString"] as? String) == versionText { break }
            Thread.sleep(forTimeInterval: 0.1)
        }
        XCTAssertEqual(NSDictionary(contentsOf: plist)?["CFBundleShortVersionString"] as? String, versionText)
        XCTAssertFalse(FileManager.default.fileExists(atPath: installed.path + ".previous"), "the old copy is removed once the new one is in place")
        XCTAssertFalse(FileManager.default.fileExists(atPath: work.path), "the script cleans up its work folder")
    }
}
