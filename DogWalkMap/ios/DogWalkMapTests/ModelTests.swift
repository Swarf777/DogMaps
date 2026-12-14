import XCTest
import SwiftData
@testable import DogWalkMap

@MainActor
final class ModelTests: XCTestCase {
    private func makeContext() throws -> ModelContext {
        let config = ModelConfiguration(isStoredInMemoryOnly: true)
        let container = try ModelContainer(for: Walk.self, WalkPoint.self, PlaceNote.self, DogContact.self, configurations: config)
        return ModelContext(container)
    }

    func testWalkPointsOrderAndCascadeDelete() throws {
        let ctx = try makeContext()
        let walk = Walk(name: "Morning loop")
        ctx.insert(walk)
        let t = Date()
        walk.points.append(WalkPoint(latitude: 46.002, longitude: -114, timestamp: t.addingTimeInterval(20)))
        walk.points.append(WalkPoint(latitude: 46.000, longitude: -114, timestamp: t))
        try ctx.save()

        XCTAssertEqual(walk.orderedCoordinates.first?.latitude, 46.000)
        XCTAssertTrue(walk.isActive)

        ctx.delete(walk)
        try ctx.save()
        XCTAssertEqual(try ctx.fetchCount(FetchDescriptor<WalkPoint>()), 0)
    }

    func testContactCategoryRoundTrip() throws {
        let ctx = try makeContext()
        let c = DogContact(name: "Rattlesnake Vet", category: .emergencyVet)
        ctx.insert(c)
        try ctx.save()
        let fetched = try ctx.fetch(FetchDescriptor<DogContact>()).first
        XCTAssertEqual(fetched?.category, .emergencyVet)
        XCTAssertNil(fetched?.coordinate)
    }
}
