import Foundation
import SwiftData
import CoreLocation

/// One recorded dog walk.
@Model
final class Walk {
    var uuid: UUID = UUID()
    var name: String = ""
    var startedAt: Date = Date()
    var endedAt: Date?
    var distanceMeters: Double = 0
    var notes: String = ""
    @Relationship(deleteRule: .cascade, inverse: \WalkPoint.walk)
    var points: [WalkPoint] = []

    init(name: String = "", startedAt: Date = Date()) {
        self.name = name
        self.startedAt = startedAt
    }

    var isActive: Bool { endedAt == nil }
    var duration: TimeInterval { (endedAt ?? Date()).timeIntervalSince(startedAt) }
    var orderedCoordinates: [CLLocationCoordinate2D] {
        points.sorted { $0.timestamp < $1.timestamp }.map(\.coordinate)
    }
}

/// A GPS fix belonging to a walk.
@Model
final class WalkPoint {
    var latitude: Double
    var longitude: Double
    var timestamp: Date
    var walk: Walk?

    init(latitude: Double, longitude: Double, timestamp: Date = Date()) {
        self.latitude = latitude
        self.longitude = longitude
        self.timestamp = timestamp
    }

    var coordinate: CLLocationCoordinate2D { .init(latitude: latitude, longitude: longitude) }
}

/// A personal note pinned to a spot on the map.
@Model
final class PlaceNote {
    var uuid: UUID = UUID()
    var title: String
    var body: String
    var latitude: Double
    var longitude: Double
    var createdAt: Date = Date()

    init(title: String, body: String = "", latitude: Double, longitude: Double) {
        self.title = title
        self.body = body
        self.latitude = latitude
        self.longitude = longitude
    }

    var coordinate: CLLocationCoordinate2D { .init(latitude: latitude, longitude: longitude) }
}

enum ContactCategory: String, CaseIterable, Identifiable, Codable {
    case vet, emergencyVet, groomer, boarding, sitter, walker, daycare, trainer, petStore, dogPark, other
    var id: String { rawValue }
    var label: String {
        switch self {
        case .vet: "Veterinarian"
        case .emergencyVet: "Emergency vet"
        case .groomer: "Groomer"
        case .boarding: "Boarding / kennel"
        case .sitter: "Pet sitter"
        case .walker: "Dog walker"
        case .daycare: "Daycare"
        case .trainer: "Trainer"
        case .petStore: "Pet store"
        case .dogPark: "Dog park"
        case .other: "Other"
        }
    }
    var symbol: String {
        switch self {
        case .vet, .emergencyVet: "cross.case.fill"
        case .groomer: "scissors"
        case .boarding, .daycare: "house.fill"
        case .sitter, .walker: "figure.walk"
        case .trainer: "graduationcap.fill"
        case .petStore: "cart.fill"
        case .dogPark: "tree.fill"
        case .other: "pawprint.fill"
        }
    }
}

/// A dog-related business or person, with the owner's private notes.
@Model
final class DogContact {
    var uuid: UUID = UUID()
    var name: String = ""
    /// Stored as a string so new categories never break existing data.
    var categoryRaw: String = ContactCategory.other.rawValue
    var phone: String = ""
    var email: String = ""
    var website: String = ""
    var address: String = ""
    var hours: String = ""
    var personalNotes: String = ""
    var rating: Int = 0
    var latitude: Double?
    var longitude: Double?
    var updatedAt: Date = Date()

    init(name: String = "", category: ContactCategory = .other) {
        self.name = name
        self.categoryRaw = category.rawValue
    }

    var category: ContactCategory {
        get { ContactCategory(rawValue: categoryRaw) ?? .other }
        set { categoryRaw = newValue.rawValue }
    }

    var coordinate: CLLocationCoordinate2D? {
        guard let latitude, let longitude else { return nil }
        return .init(latitude: latitude, longitude: longitude)
    }
}
