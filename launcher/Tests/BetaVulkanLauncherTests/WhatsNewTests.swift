import XCTest
@testable import BetaVulkanLauncher

final class WhatsNewTests: XCTestCase {
    func testShownOnceToSomeoneWhoUpdated() {
        let v = WhatsNew.version
        XCTAssertTrue(WhatsNew.shouldShow(current: v, seen: nil, freshInstall: false))        // updated from a version that never recorded it
        XCTAssertTrue(WhatsNew.shouldShow(current: v, seen: "0.0.1", freshInstall: false))
        XCTAssertFalse(WhatsNew.shouldShow(current: v, seen: v, freshInstall: false))         // already closed
        XCTAssertFalse(WhatsNew.shouldShow(current: v, seen: nil, freshInstall: true))        // first install
        XCTAssertFalse(WhatsNew.shouldShow(current: "dev", seen: nil, freshInstall: false))   // another build than the notes are for
    }
}
