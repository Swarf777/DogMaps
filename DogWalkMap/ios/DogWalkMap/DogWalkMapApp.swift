import SwiftUI
import SwiftData

@main
struct DogWalkMapApp: App {
    @State private var appState = AppState()
    @State private var recorder = WalkRecorder()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(appState)
                .environment(recorder)
        }
        // All data lives in an on-device SQLite store managed by SwiftData.
        .modelContainer(for: [Walk.self, WalkPoint.self, PlaceNote.self, DogContact.self])
    }
}
