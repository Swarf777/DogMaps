import Foundation
import Observation
import CoreLocation

enum AppTab: Hashable { case map, walks, notes, contacts, ask }

/// A request for the map to fly to a coordinate. Has an id so asking twice for the same spot still fires.
struct FocusTarget: Equatable {
    let id = UUID()
    let latitude: Double
    let longitude: Double
    var coordinate: CLLocationCoordinate2D { .init(latitude: latitude, longitude: longitude) }
}

/// UI state shared between tabs.
@Observable
final class AppState {
    var selectedTab: AppTab = .map
    /// Center of the map when the camera last stopped; "Ask Claude" uses it as the area.
    var mapCenter: CLLocationCoordinate2D?
    /// Other tabs set this to make the map fly to a place.
    var focusRequest: FocusTarget?
    var selectedWalkID: UUID?

    func show(on coordinate: CLLocationCoordinate2D) {
        focusRequest = FocusTarget(latitude: coordinate.latitude, longitude: coordinate.longitude)
        selectedTab = .map
    }
}

/// Non-secret settings in UserDefaults; the API key lives in the Keychain.
enum AppSettings {
    static let defaultModel = "claude-sonnet-5-5"
    private static let d = UserDefaults.standard

    static var model: String {
        get { d.string(forKey: "model").flatMap { $0.isEmpty ? nil : $0 } ?? defaultModel }
        set { d.set(newValue.trimmingCharacters(in: .whitespaces), forKey: "model") }
    }
    static var useWebSearch: Bool {
        get { d.bool(forKey: "webSearch") }
        set { d.set(newValue, forKey: "webSearch") }
    }
    static var imperialUnits: Bool {
        get { d.object(forKey: "imperial") as? Bool ?? true }
        set { d.set(newValue, forKey: "imperial") }
    }
    /// User agreed that questions + area are sent to Anthropic. Required before the first request.
    static var aiConsent: Bool {
        get { d.bool(forKey: "aiConsent") }
        set { d.set(newValue, forKey: "aiConsent") }
    }
    static var apiKey: String {
        get { Keychain.read("claude_api_key") ?? "" }
        set { Keychain.write("claude_api_key", value: newValue.trimmingCharacters(in: .whitespacesAndNewlines)) }
    }
}
