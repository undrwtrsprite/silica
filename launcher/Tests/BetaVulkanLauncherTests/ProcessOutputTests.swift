import XCTest
@testable import BetaVulkanLauncher

final class ProcessOutputTests: XCTestCase {
    /// More stderr than a pipe holds (64 KB) while stdout is still open used to deadlock the runner.
    func testLargeStderrDoesNotDeadlock() {
        let done = expectation(description: "tool finished")
        DispatchQueue.global().async {
            let out = try? ProcessRunner.run("/bin/sh", ["-c", "head -c 400000 /dev/zero >&2; echo ok"])
            XCTAssertEqual(out, "ok\n")
            done.fulfill()
        }
        wait(for: [done], timeout: 10)
    }

    /// A character split between two pipe reads must survive, and a last line without a newline must not be lost.
    func testLineBufferKeepsSplitCharactersAndLastLine() {
        let buffer = LineBuffer()
        let bytes = Array("caf\u{e9}\nlast words".utf8)
        buffer.append(Data(bytes[0..<4]))   // ends in the middle of é
        buffer.append(Data(bytes[4...]))
        XCTAssertEqual(buffer.drain(), ["caf\u{e9}"])
        XCTAssertEqual(buffer.drain(final: true), ["last words"])
        XCTAssertEqual(buffer.drain(final: true), [])
    }
}
