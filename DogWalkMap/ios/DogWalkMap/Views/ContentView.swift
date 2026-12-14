import SwiftUI
import SwiftData

struct ContentView: View {
    @Environment(AppState.self) private var appState
    @Environment(WalkRecorder.self) private var recorder
    @Environment(\.modelContext) private var context

    var body: some View {
        @Bindable var appState = appState
        TabView(selection: $appState.selectedTab) {
            MapScreen()
                .tabItem { Label("Map", systemImage: "map") }.tag(AppTab.map)
            WalksView()
                .tabItem { Label("Walks", systemImage: "figure.walk") }.tag(AppTab.walks)
            NotesView()
                .tabItem { Label("Notes", systemImage: "mappin.and.ellipse") }.tag(AppTab.notes)
            ContactsView()
                .tabItem { Label("Contacts", systemImage: "person.crop.rectangle.stack") }.tag(AppTab.contacts)
            AskClaudeView()
                .tabItem { Label("Ask Claude", systemImage: "pawprint") }.tag(AppTab.ask)
        }
        .task {
            recorder.requestPermission()
            recorder.resumeIfNeeded(context: context)
        }
    }
}
