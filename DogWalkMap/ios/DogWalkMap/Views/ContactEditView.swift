import SwiftUI
import SwiftData
import MapKit

/// Edits an existing contact, or creates a new one when `contact` is nil.
struct ContactEditView: View {
    let contact: DogContact?
    @Environment(AppState.self) private var appState
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL

    @State private var name = ""
    @State private var category: ContactCategory = .vet
    @State private var phone = ""
    @State private var email = ""
    @State private var website = ""
    @State private var address = ""
    @State private var hours = ""
    @State private var personalNotes = ""
    @State private var rating = 0
    @State private var latitude: Double?
    @State private var longitude: Double?
    @State private var loaded = false

    var body: some View {
        Form {
            Section {
                TextField("Name", text: $name)
                Picker("Type", selection: $category) {
                    ForEach(ContactCategory.allCases) { Label($0.label, systemImage: $0.symbol).tag($0) }
                }
            }
            Section("Contact") {
                TextField("Phone", text: $phone).keyboardType(.phonePad).textContentType(.telephoneNumber)
                TextField("Email", text: $email).keyboardType(.emailAddress).textInputAutocapitalization(.never)
                TextField("Website", text: $website).keyboardType(.URL).textInputAutocapitalization(.never)
                TextField("Address", text: $address, axis: .vertical).textContentType(.fullStreetAddress)
                TextField("Hours", text: $hours)
            }
            Section("My notes") {
                TextField("Prices, staff, how my dog did...", text: $personalNotes, axis: .vertical).lineLimit(4...12)
                HStack {
                    Text("My rating")
                    Spacer()
                    ForEach(1...5, id: \.self) { n in
                        Image(systemName: n <= rating ? "star.fill" : "star")
                            .foregroundStyle(.orange)
                            .onTapGesture { rating = (rating == n ? 0 : n) }
                    }
                }
            }
            Section("Map pin") {
                if let latitude, let longitude {
                    Text(String(format: "%.5f, %.5f", latitude, longitude)).font(.caption)
                    Button("Remove pin", role: .destructive) { self.latitude = nil; self.longitude = nil }
                } else {
                    Text("No pin").foregroundStyle(.secondary)
                }
                Button("Pin at current map center") {
                    if let c = appState.mapCenter { latitude = c.latitude; longitude = c.longitude }
                }
                .disabled(appState.mapCenter == nil)
            }
            if contact != nil {
                Section {
                    if !phone.isEmpty { Button { call() } label: { Label("Call", systemImage: "phone.fill") } }
                    if latitude != nil || !address.isEmpty { Button { directions() } label: { Label("Directions", systemImage: "arrow.triangle.turn.up.right.diamond.fill") } }
                    if !website.isEmpty { Button { openWebsite() } label: { Label("Website", systemImage: "safari") } }
                    Button("Delete contact", role: .destructive) {
                        if let contact { context.delete(contact); try? context.save() }
                        dismiss()
                    }
                }
            }
        }
        .navigationTitle(contact == nil ? "New contact" : "Edit contact")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if contact == nil {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("Save", action: save).disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .onAppear(perform: load)
    }

    private func load() {
        guard !loaded else { return }
        loaded = true
        guard let c = contact else { return }
        name = c.name; category = c.category; phone = c.phone; email = c.email
        website = c.website; address = c.address; hours = c.hours
        personalNotes = c.personalNotes; rating = c.rating
        latitude = c.latitude; longitude = c.longitude
    }

    private func save() {
        let c = contact ?? DogContact()
        if contact == nil { context.insert(c) }
        c.name = name.trimmingCharacters(in: .whitespaces)
        c.category = category
        c.phone = phone; c.email = email; c.website = website
        c.address = address; c.hours = hours
        c.personalNotes = personalNotes; c.rating = rating
        c.latitude = latitude; c.longitude = longitude
        c.updatedAt = Date()
        try? context.save()
        dismiss()
    }

    private func call() {
        let digits = phone.filter { "0123456789+".contains($0) }
        if let url = URL(string: "tel:\(digits)") { openURL(url) }
    }

    private func directions() {
        if let latitude, let longitude {
            let item = MKMapItem(placemark: MKPlacemark(coordinate: .init(latitude: latitude, longitude: longitude)))
            item.name = name
            item.openInMaps(launchOptions: [MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeDriving])
        } else if let q = address.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed),
                  let url = URL(string: "https://maps.apple.com/?daddr=\(q)") {
            openURL(url)
        }
    }

    private func openWebsite() {
        let s = website.hasPrefix("http") ? website : "https://\(website)"
        if let url = URL(string: s) { openURL(url) }
    }
}
