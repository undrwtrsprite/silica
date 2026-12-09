import XCTest
@testable import BetaVulkanLauncher

@MainActor
final class TelemetryTests: XCTestCase {
    func testParseChipBrandSupportsBaseProMaxUltraAndFutureGenerations() {
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M1"), "M1")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M1 Pro"), "M1 Pro")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M1 Max"), "M1 Max")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M1 Ultra"), "M1 Ultra")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M2 Pro"), "M2 Pro")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M3 Max"), "M3 Max")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M3 Ultra"), "M3 Ultra")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M4 Max"), "M4 Max")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M5"), "M5")
        XCTAssertEqual(Telemetry.parseChipBrand("Apple M6 Max"), "M6 Max")
        XCTAssertEqual(Telemetry.parseChipBrand("apple m4 pro"), "M4 Pro")

        XCTAssertNil(Telemetry.parseChipBrand("Apple Virtual Platform"))
        XCTAssertNil(Telemetry.parseChipBrand("Apple Paravirtual device"))
        XCTAssertNil(Telemetry.parseChipBrand("MacBook Pro (14-inch, Nov 2023)"))
        XCTAssertNil(Telemetry.parseChipBrand("Intel(R) Core(TM) i9-9980HK CPU @ 2.40GHz"))
        XCTAssertNil(Telemetry.parseChipBrand(""))
    }

    func testMapPlatformNameCoversKnownAppleSiliconSocs() {
        XCTAssertEqual(Telemetry.mapPlatformName("t8103"), "M1")
        XCTAssertEqual(Telemetry.mapPlatformName("t6000"), "M1 Pro")
        XCTAssertEqual(Telemetry.mapPlatformName("t6001"), "M1 Max")
        XCTAssertEqual(Telemetry.mapPlatformName("t6002"), "M1 Ultra")
        XCTAssertEqual(Telemetry.mapPlatformName("t8112"), "M2")
        XCTAssertEqual(Telemetry.mapPlatformName("t6020"), "M2 Pro")
        XCTAssertEqual(Telemetry.mapPlatformName("t6021"), "M2 Max")
        XCTAssertEqual(Telemetry.mapPlatformName("t6022"), "M2 Ultra")
        XCTAssertEqual(Telemetry.mapPlatformName("t8122"), "M3")
        XCTAssertEqual(Telemetry.mapPlatformName("t6030"), "M3 Pro")
        XCTAssertEqual(Telemetry.mapPlatformName("t6031"), "M3 Max")
        XCTAssertEqual(Telemetry.mapPlatformName("t6034"), "M3 Max")
        XCTAssertEqual(Telemetry.mapPlatformName("t6032"), "M3 Ultra")
        XCTAssertEqual(Telemetry.mapPlatformName("t8132"), "M4")
        XCTAssertEqual(Telemetry.mapPlatformName("t6040"), "M4 Pro")
        XCTAssertEqual(Telemetry.mapPlatformName("t6041"), "M4 Max")
        XCTAssertEqual(Telemetry.mapPlatformName("t8142"), "M5")
        XCTAssertNil(Telemetry.mapPlatformName("unknown"))
    }

    func testDetectChipFamilyReturnsConcreteChipOnHostMac() {
        let detected = Telemetry.detectChipFamily()
        XCTAssertFalse(detected.isEmpty)
        XCTAssertNotEqual(detected, "Apple Silicon")
    }
}
