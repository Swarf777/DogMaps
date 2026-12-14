import Foundation
import CoreLocation

enum GeoUtils {
    static let earthRadius = 6_371_000.0

    /// Great-circle distance in meters (haversine).
    static func distanceMeters(_ a: CLLocationCoordinate2D, _ b: CLLocationCoordinate2D) -> Double {
        let dLat = (b.latitude - a.latitude) * .pi / 180
        let dLon = (b.longitude - a.longitude) * .pi / 180
        let h = pow(sin(dLat / 2), 2) +
            cos(a.latitude * .pi / 180) * cos(b.latitude * .pi / 180) * pow(sin(dLon / 2), 2)
        return 2 * earthRadius * asin(sqrt(h))
    }

    static func pathLength(_ coords: [CLLocationCoordinate2D]) -> Double {
        zip(coords, coords.dropFirst()).reduce(0) { $0 + distanceMeters($1.0, $1.1) }
    }

    static func formatDistance(_ meters: Double, imperial: Bool) -> String {
        imperial ? String(format: "%.2f mi", meters / 1609.344) : String(format: "%.2f km", meters / 1000)
    }

    static func formatDuration(_ seconds: TimeInterval) -> String {
        let t = Int(seconds)
        let h = t / 3600, m = (t % 3600) / 60, s = t % 60
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
    }
}
