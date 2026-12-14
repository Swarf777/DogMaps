import SwiftUI
import SwiftData

struct NotesView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.modelContext) private var context
    @Query(sort: \PlaceNote.createdAt, order: .reverse) private var notes: [PlaceNote]
    @State private var sheet: NoteSheet?

    var body: some View {
        NavigationStack {
            List {
                if notes.isEmpty {
                    Text("No notes yet. Move the map so the + is over a spot and tap the pin button - a water fountain, a muddy trail, a friendly neighbor dog.")
                        .foregroundStyle(.secondary)
                }
                ForEach(notes) { note in
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(note.title).font(.headline)
                            if !note.body.isEmpty { Text(note.body).font(.subheadline).lineLimit(3) }
                            Text(note.createdAt.formatted(date: .abbreviated, time: .omitted)).font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button { appState.show(on: note.coordinate) } label: { Image(systemName: "map") }
                            .buttonStyle(.borderless)
                            .accessibilityLabel("Show on map")
                    }
                    .contentShape(Rectangle())
                    .onTapGesture { sheet = .edit(note) }
                }
                .onDelete { idx in
                    idx.map { notes[$0] }.forEach(context.delete)
                    try? context.save()
                }
            }
            .navigationTitle("Place notes")
            .sheet(item: $sheet) { NoteEditor(sheet: $0).presentationDetents([.medium, .large]) }
        }
    }
}
