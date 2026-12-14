import Foundation
import CoreLocation
import Observation
import SwiftData

/// Owns CLLocationManager: shows the user on the map and records walk points into SwiftData.
/// Uses "When In Use" permission plus the `location` background mode, so recording continues with the
/// screen locked (iOS shows the blue location indicator) without asking for "Always" access.
@Observable
final class WalkRecorder: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var context: ModelContext?

    private(set) var authorization: CLAuthorizationStatus = .notDetermined
    private(set) var lastLocation: CLLocation?
    private(set) var activeWalk: Walk?

    /// Ignore fixes worse than this and steps shorter than minStep to reduce GPS jitter.
    private let maxAccuracy: CLLocationAccuracy = 35
    private let minStep: CLLocationDistance = 3

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        manager.activityType = .fitness
        authorization = manager.authorizationStatus
    }

    var isRecording: Bool { activeWalk != nil }

    func requestPermission() {
        if manager.authorizationStatus == .notDetermined {
            manager.requestWhenInUseAuthorization()
        } else {
            manager.startUpdatingLocation()
        }
    }

    /// Re-attaches to a walk that was still recording when the app was killed.
    func resumeIfNeeded(context: ModelContext) {
        self.context = context
        guard activeWalk == nil else { return }
        let descriptor = FetchDescriptor<Walk>(predicate: #Predicate { $0.endedAt == nil })
        if let walk = try? context.fetch(descriptor).first {
            activeWalk = walk
            beginBackgroundUpdates()
        }
    }

    func startWalk(context: ModelContext) {
        self.context = context
        guard activeWalk == nil else { return }
        let walk = Walk(name: "Walk " + Date().formatted(date: .abbreviated, time: .shortened))
        context.insert(walk)
        try? context.save()
        activeWalk = walk
        beginBackgroundUpdates()
    }

    func stopWalk() {
        guard let walk = activeWalk else { return }
        walk.endedAt = Date()
        try? context?.save()
        activeWalk = nil
        manager.allowsBackgroundLocationUpdates = false
        manager.showsBackgroundLocationIndicator = false
        manager.distanceFilter = kCLDistanceFilterNone
    }

    private func beginBackgroundUpdates() {
        manager.allowsBackgroundLocationUpdates = true
        manager.showsBackgroundLocationIndicator = true
        manager.pausesLocationUpdatesAutomatically = false
        manager.distanceFilter = minStep
        manager.startUpdatingLocation()
    }

    // MARK: CLLocationManagerDelegate

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        authorization = manager.authorizationStatus
        if authorization == .authorizedWhenInUse || authorization == .authorizedAlways {
            manager.startUpdatingLocation()
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        for loc in locations where loc.horizontalAccuracy >= 0 && loc.horizontalAccuracy <= maxAccuracy {
            defer { lastLocation = loc }
            guard let walk = activeWalk else { continue }
            let lastPoint = walk.points.max(by: { $0.timestamp < $1.timestamp })
            var step = 0.0
            if let lastPoint {
                step = GeoUtils.distanceMeters(lastPoint.coordinate, loc.coordinate)
                if step < minStep { continue }
            }
            let point = WalkPoint(latitude: loc.coordinate.latitude, longitude: loc.coordinate.longitude, timestamp: loc.timestamp)
            walk.points.append(point)
            walk.distanceMeters += step
        }
        if activeWalk != nil { try? context?.save() }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        // Transient errors (e.g. no fix yet) are expected; keep listening.
    }
}
