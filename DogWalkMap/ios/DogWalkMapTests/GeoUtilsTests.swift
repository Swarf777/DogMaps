import XCTest
import CoreLocation
@testable import DogWalkMap

final class GeoUtilsTests: XCTestCase {
    func testZeroDistance() {
        let p = CLLocationCoordinate2D(latitude: 46.87, longitude: -113.99)
        XCTAssertEqual(GeoUtils.distanceMeters(p, p), 0, accuracy: 1e-9)
    }

    func testOneDegreeLatitude() {
        let a = CLLocationCoordinate2D(latitude: 46, longitude: -114)
        let b = CLLocationCoordinate2D(latitude: 47, longitude: -114)
        XCTAssertEqual(GeoUtils.distanceMeters(a, b), 111_195, accuracy: 50)
    }

    func testPathLength() {
        let pts = [46.0, 46.001, 46.002].map { CLLocationCoordinate2D(latitude: $0, longitude: -114) }
        XCTAssertEqual(GeoUtils.pathLength(pts), GeoUtils.distanceMeters(pts[0], pts[2]), accuracy: 0.01)
    }

    func testFormatting() {
        XCTAssertEqual(GeoUtils.formatDistance(1609.344, imperial: true), "1.00 mi")
        XCTAssertEqual(GeoUtils.formatDistance(2500, imperial: false), "2.50 km")
        XCTAssertEqual(GeoUtils.formatDuration(307), "5:07")
        XCTAssertEqual(GeoUtils.formatDuration(3605), "1:00:05")
    }
}
