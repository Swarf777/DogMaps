import SwiftUI
import SwiftData

struct WalksView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.modelContext) private var context
    @Query(sort: \Walk.startedAt, order: .reverse) private var walks: [Walk]
    @State private var editing: Walk?

    var body: some View {
        NavigationStack {
            List {
                if walks.isEmpty {
                    Text("No walks yet. Tap \"Start walk\" on the map to record your route.").foregroundStyle(.secondary)
                }
                ForEach(walks) { walk in
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(walk.name.isEmpty ? "Walk" : walk.name).font(.headline)
                            Text("\(GeoUtils.formatDistance(walk.distanceMeters, imperial: AppSettings.imperialUnits)) · \(GeoUtils.formatDuration(walk.duration))" + (walk.isActive ? " · recording" : ""))
                                .font(.subheadline)
                            Text(walk.startedAt.formatted(date: .abbreviated, time: .shortened)).font(.caption).foregroundStyle(.secondary)
                            if !walk.notes.isEmpty { Text(walk.notes).font(.caption).lineLimit(2) }
                        }
                        Spacer()
                        Button {
                            appState.selectedWalkID = walk.uuid
                            if let first = walk.orderedCoordinates.first { appState.show(on: first) } else { appState.selectedTab = .map }
                        } label: { Image(systemName: "map") }
                        .buttonStyle(.borderless)
                        .accessibilityLabel("Show route on map")
                    }
                    .contentShape(Rectangle())
                    .onTapGesture { editing = walk }
                }
                .onDelete { idx in
                    for i in idx where !walks[i].isActive { context.delete(walks[i]) }
                    try? context.save()
                }
            }
            .navigationTitle("Walks · " + GeoUtils.formatDistance(walks.reduce(0) { $0 + $1.distanceMeters }, imperial: AppSettings.imperialUnits))
            .sheet(item: $editing) { walk in WalkEditor(walk: walk).presentationDetents([.medium]) }
        }
    }
}

private struct WalkEditor: View {
    @Bindable var walk: Walk
    @Environment(\.dismiss) private var dismiss
    @Environment(\.modelContext) private var context

    var body: some View {
        NavigationStack {
            Form {
                TextField("Name", text: $walk.name)
                TextField("Notes (how did it go?)", text: $walk.notes, axis: .vertical).lineLimit(3...8)
            }
            .navigationTitle("Walk details")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { try? context.save(); dismiss() } } }
        }
    }
}
