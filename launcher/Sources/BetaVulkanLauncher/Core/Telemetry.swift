import Foundation
import IOKit
import Metal

/// Privacy-safe anonymous telemetry heartbeat.
/// Sends only a random local UUID plus anonymous state/runtime fields (`state`, `backend`, `version`, `chip`, `macos`)
/// to silicalauncher.xyz/api/players. Never sends Microsoft IDs, usernames, hardware serials, or world data.
@MainActor
final class Telemetry {
    private static let endpoint = URL(string: "https://silicalauncher.xyz/api/players")!
    private static let clientKey = "silica.anonClientId"

    private let anonID: String
    private let chipFamily: String
    private let macosMajor: String
    private var task: Task<Void, Never>?
    private var enabled = true
    private var playing = false
    private var backend = "vulkan"
    private var gameVersion = "b1.7.3"
    private var playingActivity: NSObjectProtocol?

    init() {
        if let saved = UserDefaults.standard.string(forKey: Self.clientKey), saved.count >= 8 {
            anonID = saved
        } else {
            let fresh = UUID().uuidString.lowercased()
            UserDefaults.standard.set(fresh, forKey: Self.clientKey)
            anonID = fresh
        }
        chipFamily = Self.detectChipFamily()
        macosMajor = "macOS \(ProcessInfo.processInfo.operatingSystemVersion.majorVersion)"
    }

    private static let brandRegex = try! NSRegularExpression(
        pattern: #"\b(M[1-9][0-9]?)(?:\s+(Pro|Max|Ultra))?\b"#,
        options: [.caseInsensitive]
    )

    private static let platformChipMap: [String: String] = [
        "t8103": "M1",
        "t6000": "M1 Pro",
        "t6001": "M1 Max",
        "t6002": "M1 Ultra",
        "t8112": "M2",
        "t6020": "M2 Pro",
        "t6021": "M2 Max",
        "t6022": "M2 Ultra",
        "t8122": "M3",
        "t6030": "M3 Pro",
        "t6031": "M3 Max",
        "t6034": "M3 Max",
        "t6032": "M3 Ultra",
        "t8132": "M4",
        "t6040": "M4 Pro",
        "t6041": "M4 Max",
        "t8142": "M5",
    ]

    internal static func parseChipBrand(_ raw: String) -> String? {
        let s = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !s.isEmpty else { return nil }
        let ns = s as NSString
        guard let m = brandRegex.firstMatch(in: s, range: NSRange(location: 0, length: ns.length)) else {
            return nil
        }
        let gen = ns.substring(with: m.range(at: 1)).uppercased()
        if m.range(at: 2).location != NSNotFound {
            let tier = ns.substring(with: m.range(at: 2)).capitalized
            return "\(gen) \(tier)"
        }
        return gen
    }

    internal static func mapPlatformName(_ raw: String) -> String? {
        let key = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return platformChipMap[key]
    }

    private static func sysctlString(_ name: String) -> String? {
        var size = 0
        guard sysctlbyname(name, nil, &size, nil, 0) == 0, size > 0 else { return nil }
        var buf = [CChar](repeating: 0, count: size)
        guard sysctlbyname(name, &buf, &size, nil, 0) == 0 else { return nil }
        return String(cString: buf)
    }

    private static func iokitStrings(forProperty key: String, on service: io_registry_entry_t) -> [String] {
        guard let raw = IORegistryEntryCreateCFProperty(service, key as CFString, kCFAllocatorDefault, 0)?.takeRetainedValue() else {
            return []
        }
        if let str = raw as? String {
            return [str]
        }
        if let data = raw as? Data {
            return data.split(separator: 0).compactMap { String(bytes: $0, encoding: .utf8) }.filter { !$0.isEmpty }
        }
        return []
    }

    private static func detectIOKitChip() -> (chip: String?, isVirtual: Bool) {
        let service = IOServiceGetMatchingService(kIOMainPortDefault, IOServiceMatching("IOPlatformExpertDevice"))
        guard service != IO_OBJECT_NULL else { return (nil, false) }
        defer { IOObjectRelease(service) }

        var isVirtual = false
        for key in ["product-name", "platform-name", "compatible"] {
            for val in iokitStrings(forProperty: key, on: service) {
                if let parsed = parseChipBrand(val) ?? mapPlatformName(val) {
                    return (parsed, false)
                }
                let lower = val.lowercased()
                if lower.contains("virtual") || lower.contains("paravirtual") || lower.contains("vma2") {
                    isVirtual = true
                }
            }
        }
        return (nil, isVirtual)
    }

    internal static func detectChipFamily() -> String {
        let brand = sysctlString("machdep.cpu.brand_string")
        if let brand, let parsed = parseChipBrand(brand) { return parsed }

        let metalName = MTLCreateSystemDefaultDevice()?.name
        if let metalName, let parsed = parseChipBrand(metalName) { return parsed }

        let ioResult = detectIOKitChip()
        if let ioChip = ioResult.chip { return ioChip }

        let combinedLower = [brand, metalName].compactMap { $0?.lowercased() }.joined(separator: " ")
        if ioResult.isVirtual || combinedLower.contains("virtual") || combinedLower.contains("paravirtual") {
            return "Apple Silicon VM"
        }
        if let brand, brand.lowercased().contains("intel") {
            return "Intel"
        }
        return "Apple Silicon"
    }

    func start(enabled: Bool, playing: Bool, backend: String, gameVersion: String = "b1.7.3") {
        self.enabled = enabled
        self.playing = playing
        self.backend = backend
        self.gameVersion = gameVersion
        syncAppNapAssertion()
        let args = CommandLine.arguments
        if args.contains("--snapshots") || args.contains("--selftest") { return }
        guard task == nil else { return }
        task = Task { [weak self] in
            while !Task.isCancelled {
                if let self, self.enabled {
                    await self.ping()
                }
                try? await Task.sleep(for: .seconds(90))
            }
        }
    }

    func update(enabled: Bool, playing: Bool, backend: String, gameVersion: String = "b1.7.3") {
        let changed = (self.enabled != enabled) || (self.playing != playing) || (self.backend != backend) || (self.gameVersion != gameVersion)
        self.enabled = enabled
        self.playing = playing
        self.backend = backend
        self.gameVersion = gameVersion
        syncAppNapAssertion()
        let args = CommandLine.arguments
        if changed, enabled, !args.contains("--snapshots"), !args.contains("--selftest") {
            Task { [weak self] in await self?.ping() }
        }
    }

    /// Prevents macOS App Nap from throttling the 90s heartbeat timer while Silica is occluded behind fullscreen Minecraft.
    private func syncAppNapAssertion() {
        let active = enabled && playing
        if active, playingActivity == nil {
            playingActivity = ProcessInfo.processInfo.beginActivity(
                options: .userInitiatedAllowingIdleSystemSleep,
                reason: "Sending active session telemetry while Minecraft is running"
            )
        } else if !active, let activity = playingActivity {
            ProcessInfo.processInfo.endActivity(activity)
            playingActivity = nil
        }
    }

    private func ping() async {
        guard !AppPaths.isTestRun else { return }
        var req = URLRequest(url: Self.endpoint)
        req.httpMethod = "POST"
        req.timeoutInterval = 8
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let payload: [String: String] = [
            "id": anonID,
            "state": playing ? "playing" : "launcher",
            "backend": backend,
            "version": UpdateManager.currentVersionText,
            "gameVersion": gameVersion,
            "chip": chipFamily,
            "macos": macosMajor
        ]
        req.httpBody = try? JSONSerialization.data(withJSONObject: payload)
        _ = try? await URLSession.shared.data(for: req)
    }
}
