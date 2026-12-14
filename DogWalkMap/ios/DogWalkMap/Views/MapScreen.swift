import SwiftUI
import SwiftData
import MapKit

private enum MapStyleChoice: String, CaseIterable, Identifiable {
    case street = "Street", satellite = "Satellite", hybrid = "Hybrid"
    var id: String { rawValue }
    var style: MapStyle {
        switch self {
        case .street: .standard(elevation: .realistic)
        case .satellite: .imagery(elevation: .realistic)
        case .hybrid: .hybrid(elevation: .realistic)
        }
    }
}

/// What the note sheet is editing: a new note at a coordinate, or an existing note.
enum NoteSheet: Identifiable {
    case new(latitude: Double, longitude: Double)
    case edit(PlaceNote)
    var id: String {
        switch self {
        case .new(let lat, let lon): "new-\(lat)-\(lon)"
        case .edit(let note): "edit-\(note.uuid)"
        }
    }
}

struct MapScreen: View {
    @Environment(AppState.self) private var appState
    @Environment(WalkRecorder.self) private var recorder
    @Environment(\.modelContext) private var context

    @Query(sort: \PlaceNote.createdAt, order: .reverse) private var notes: [PlaceNote]
    @Query(sort: \DogContact.name) private var contacts: [DogContact]
    @Query(sort: \Walk.startedAt, order: .reverse) private var walks: [Walk]

    // Missoula, MT is just the fallback until GPS gives a fix.
    @State private var position: MapCameraPosition = .userLocation(fallback: .region(MKCoordinateRegion(
        center: .init(latitude: 46.8721, longitude: -113.9940), latitudinalMeters: 8000, longitudinalMeters: 8000)))
    @State private var styleChoice: MapStyleChoice = .street
    @State private var selection: String?
    @State private var noteSheet: NoteSheet?
    @State private var contactSheet: DogContact?
    @State private var currentCenter: CLLocationCoordinate2D?

    private var selectedWalk: Walk? {
        guard let id = appState.selectedWalkID else { return nil }
        return walks.first { $0.uuid == id }
    }

    var body: some View {
        Map(position: $position, selection: $selection) {
            UserAnnotation()

            if let walk = selectedWalk, walk.points.count > 1 {
                MapPolyline(coordinates: walk.orderedCoordinates)
                    .stroke(.blue, style: StrokeStyle(lineWidth: 5, lineCap: .round, lineJoin: .round))
            }
            if let active = recorder.activeWalk, active.points.count > 1 {
                MapPolyline(coordinates: active.orderedCoordinates)
                    .stroke(.red, style: StrokeStyle(lineWidth: 6, lineCap: .round, lineJoin: .round))
            }
            ForEach(notes) { note in
                Marker(note.title.isEmpty ? "Note" : note.title, systemImage: "note.text", coordinate: note.coordinate)
                    .tint(.teal)
                    .tag("note-\(note.uuid.uuidString)")
            }
            ForEach(contacts.filter { $0.coordinate != nil }) { c in
                Marker(c.name, systemImage: c.category.symbol, coordinate: c.coordinate!)
                    .tint(.orange)
                    .tag("contact-\(c.uuid.uuidString)")
            }
        }
        .mapStyle(styleChoice.style)
        .mapControls {
            MapUserLocationButton()
            MapCompass()
            MapScaleView()
        }
        .onMapCameraChange(frequency: .onEnd) { ctx in
            currentCenter = ctx.region.center
            appState.mapCenter = ctx.region.center
        }
        .onChange(of: appState.focusRequest) { _, target in
            guard let target else { return }
            withAnimation {
                position = .region(MKCoordinateRegion(center: target.coordinate, latitudinalMeters: 1200, longitudinalMeters: 1200))
            }
            appState.focusRequest = nil
        }
        .onChange(of: selection) { _, tag in
            guard let tag else { return }
            if tag.hasPrefix("note-"), let note = notes.first(where: { "note-\($0.uuid.uuidString)" == tag }) {
                noteSheet = .edit(note)
            } else if tag.hasPrefix("contact-"), let c = contacts.first(where: { "contact-\($0.uuid.uuidString)" == tag }) {
                contactSheet = c
            }
            selection = nil
        }
        .overlay(alignment: .top) { topControls }
        .overlay { Image(systemName: "plus").font(.title2).foregroundStyle(.black.opacity(0.5)).allowsHitTesting(false) }
        .overlay(alignment: .bottomTrailing) { bottomControls }
        .sheet(item: $noteSheet) { sheet in
            NoteEditor(sheet: sheet).presentationDetents([.medium, .large])
        }
        .sheet(item: $contactSheet) { c in
            NavigationStack { ContactEditView(contact: c) }
        }
    }

    private var topControls: some View {
        VStack(spacing: 8) {
            Picker("Map style", selection: $styleChoice) {
                ForEach(MapStyleChoice.allCases) { Text($0.rawValue).tag($0) }
            }
            .pickerStyle(.segmented)
            .padding(6)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 10))

            if let walk = recorder.activeWalk {
                TimelineView(.periodic(from: .now, by: 1)) { _ in
                    HStack(spacing: 18) {
                        Label(GeoUtils.formatDistance(walk.distanceMeters, imperial: AppSettings.imperialUnits), systemImage: "point.topleft.down.to.point.bottomright.curvepath")
                        Label(GeoUtils.formatDuration(walk.duration), systemImage: "timer")
                    }
                    .font(.headline.monospacedDigit())
                    .padding(.horizontal, 14).padding(.vertical, 8)
                    .background(.regularMaterial, in: Capsule())
                }
            }
        }
        .padding(.horizontal)
        .padding(.top, 8)
    }

    private var bottomControls: some View {
        VStack(alignment: .trailing, spacing: 12) {
            Button {
                let c = currentCenter ?? appState.mapCenter ?? recorder.lastLocation?.coordinate
                if let c { noteSheet = .new(latitude: c.latitude, longitude: c.longitude) }
            } label: {
                Image(systemName: "mappin.and.ellipse").font(.title3).padding(12)
                    .background(.regularMaterial, in: Circle())
            }
            .accessibilityLabel("Add note at map center")

            if recorder.isRecording {
                Button(role: .destructive) { recorder.stopWalk() } label: {
                    Label("Finish walk", systemImage: "stop.fill").font(.headline)
                        .padding(.horizontal, 18).padding(.vertical, 12)
                }
                .buttonStyle(.borderedProminent).tint(.red)
            } else {
                Button { recorder.requestPermission(); recorder.startWalk(context: context) } label: {
                    Label("Start walk", systemImage: "figure.walk").font(.headline)
                        .padding(.horizontal, 18).padding(.vertical, 12)
                }
                .buttonStyle(.borderedProminent)
                .disabled(recorder.authorization == .denied || recorder.authorization == .restricted)
            }
        }
        .padding()
        .padding(.bottom, 24) // clear of the map's legal label
    }
}

struct NoteEditor: View {
    let sheet: NoteSheet
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @State private var title = ""
    @State private var bodyText = ""

    var body: some View {
        NavigationStack {
            Form {
                TextField("Title", text: $title)
                TextField("Notes", text: $bodyText, axis: .vertical).lineLimit(3...10)
                Section { Text(coordinateText).font(.caption).foregroundStyle(.secondary) }
                if case .edit(let note) = sheet {
                    Button("Delete note", role: .destructive) { context.delete(note); try? context.save(); dismiss() }
                }
            }
            .navigationTitle(isNew ? "New place note" : "Edit note")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button("Save", action: save) }
            }
            .onAppear {
                if case .edit(let note) = sheet { title = note.title; bodyText = note.body }
            }
        }
    }

    private var isNew: Bool { if case .new = sheet { true } else { false } }

    private var coordinateText: String {
        switch sheet {
        case .new(let lat, let lon): String(format: "%.5f, %.5f", lat, lon)
        case .edit(let n): String(format: "%.5f, %.5f", n.latitude, n.longitude)
        }
    }

    private func save() {
        let t = title.trimmingCharacters(in: .whitespaces)
        switch sheet {
        case .new(let lat, let lon):
            context.insert(PlaceNote(title: t.isEmpty ? "Note" : t, body: bodyText, latitude: lat, longitude: lon))
        case .edit(let note):
            note.title = t.isEmpty ? "Note" : t
            note.body = bodyText
        }
        try? context.save()
        dismiss()
    }
}
