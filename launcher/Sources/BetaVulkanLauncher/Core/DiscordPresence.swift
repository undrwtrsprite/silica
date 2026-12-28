import Foundation

/// "In the launcher" on Discord, while the Discord Status mod is on and no game is running (the game reports for itself). Talks to the Discord app
/// on this Mac over its local socket; nothing else is sent.
final class DiscordPresence: @unchecked Sendable {
    private let queue = DispatchQueue(label: "silica.discord")
    private var socketFD: Int32 = -1
    private var version = ""
    private let started = Int(Date().timeIntervalSince1970)
    static let appID = "1586846174894231735"   // public; the same as hooks/.../Discord.java

    /// `versionID` is the instance that is selected, such as b1.7.3; nil shows nothing.
    func set(versionID: String?) {
        queue.async { [self] in
            guard let versionID else { disconnect(); return }
            if versionID != version { disconnect() }
            version = versionID
            if socketFD < 0 { connectAndShow() }
        }
    }

    /// "Minecraft Beta 1.7.3"; the same wording as hooks/.../Discord.java.
    static func title(_ id: String) -> String {
        if id.hasPrefix("b") { return "Minecraft Beta " + id.dropFirst() }
        if id.hasPrefix("a") { return "Minecraft Alpha " + id.dropFirst() }
        if id.hasPrefix("inf-") { return "Minecraft Infdev " + id.dropFirst(4) }
        return "Minecraft " + id
    }

    private func disconnect() {
        if socketFD >= 0 { Darwin.close(socketFD) }   // closing clears the status
        socketFD = -1
    }

    private func connectAndShow() {
        let dir = ProcessInfo.processInfo.environment["TMPDIR"] ?? "/tmp/"
        for i in 0..<10 {
            let path = (dir as NSString).appendingPathComponent("discord-ipc-\(i)")
            guard FileManager.default.fileExists(atPath: path) else { continue }
            let fd = socket(AF_UNIX, SOCK_STREAM, 0)
            guard fd >= 0 else { return }
            var address = sockaddr_un()
            address.sun_family = sa_family_t(AF_UNIX)
            let bytes = Array(path.utf8)
            guard bytes.count < MemoryLayout.size(ofValue: address.sun_path) else { Darwin.close(fd); return }
            withUnsafeMutableBytes(of: &address.sun_path) { $0.copyBytes(from: bytes) }
            let ok = withUnsafePointer(to: &address) {
                $0.withMemoryRebound(to: sockaddr.self, capacity: 1) { connect(fd, $0, socklen_t(MemoryLayout<sockaddr_un>.size)) }
            }
            guard ok == 0 else { Darwin.close(fd); continue }
            var one: Int32 = 1
            setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, &one, socklen_t(MemoryLayout<Int32>.size))
            var timeout = timeval(tv_sec: 3, tv_usec: 0)
            setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &timeout, socklen_t(MemoryLayout<timeval>.size))
            socketFD = fd
            guard send(0, ["v": 1, "client_id": Self.appID]), receive(),
                  send(1, Self.activity(pid: ProcessInfo.processInfo.processIdentifier, started: started, versionID: version)), receive()
            else { disconnect(); return }
            return
        }
    }

    static func activity(pid: Int32, started: Int, versionID: String) -> [String: Any] {
        ["cmd": "SET_ACTIVITY", "nonce": UUID().uuidString,
         "args": ["pid": Int(pid), "activity": [
            "details": title(versionID),
            "state": "In the launcher",
            "timestamps": ["start": started],
            "buttons": [["label": "Silica website", "url": "https://silicalauncher.xyz"]],
         ] as [String: Any]] as [String: Any]]
    }

    private func send(_ op: UInt32, _ object: [String: Any]) -> Bool {
        guard let body = try? JSONSerialization.data(withJSONObject: object) else { return false }
        var frame = Data()
        for v in [op.littleEndian, UInt32(body.count).littleEndian] { withUnsafeBytes(of: v) { frame.append(contentsOf: $0) } }
        frame.append(body)
        return frame.withUnsafeBytes { write(socketFD, $0.baseAddress, $0.count) == $0.count }
    }

    private func receive() -> Bool {
        func read(_ n: Int) -> [UInt8]? {
            var out = [UInt8](repeating: 0, count: n)
            var got = 0
            while got < n {
                let r = out.withUnsafeMutableBytes { Darwin.read(socketFD, $0.baseAddress! + got, n - got) }
                if r <= 0 { return nil }
                got += r
            }
            return out
        }
        guard let head = read(8) else { return false }
        let length = head[4...].reversed().reduce(0) { $0 << 8 | Int($1) }
        return length >= 0 && length <= 65_536 && read(length) != nil
    }
}
