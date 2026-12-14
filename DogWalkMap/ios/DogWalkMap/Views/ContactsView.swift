import SwiftUI
import SwiftData

struct ContactsView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.modelContext) private var context
    @Environment(\.openURL) private var openURL
    @Query(sort: \DogContact.name) private var contacts: [DogContact]
    @State private var filter: ContactCategory?
    @State private var showingNew = false

    private var usedCategories: [ContactCategory] {
        ContactCategory.allCases.filter { cat in contacts.contains { $0.category == cat } }
    }

    private var grouped: [(ContactCategory, [DogContact])] {
        usedCategories
            .filter { filter == nil || $0 == filter }
            .map { cat in (cat, contacts.filter { $0.category == cat }) }
    }

    var body: some View {
        NavigationStack {
            List {
                if contacts.isEmpty {
                    Text("Save your vet, emergency vet, groomer, boarding kennel, sitter and walker here - with your own notes on each.")
                        .foregroundStyle(.secondary)
                }
                if usedCategories.count > 1 {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack {
                            chip("All", selected: filter == nil) { filter = nil }
                            ForEach(usedCategories) { cat in chip(cat.label, selected: filter == cat) { filter = cat } }
                        }
                    }
                    .listRowInsets(EdgeInsets(top: 6, leading: 12, bottom: 6, trailing: 12))
                }
                ForEach(grouped, id: \.0) { group in
                    let items = group.1
                    Section(group.0.label) {
                        ForEach(items) { c in
                            NavigationLink { ContactEditView(contact: c) } label: { row(c) }
                                .swipeActions(edge: .leading) {
                                    if !c.phone.isEmpty {
                                        Button { call(c.phone) } label: { Label("Call", systemImage: "phone.fill") }.tint(.green)
                                    }
                                    if let coord = c.coordinate {
                                        Button { appState.show(on: coord) } label: { Label("Map", systemImage: "map") }.tint(.blue)
                                    }
                                }
                        }
                        .onDelete { idx in
                            idx.map { items[$0] }.forEach(context.delete)
                            try? context.save()
                        }
                    }
                }
            }
            .navigationTitle("Dog contacts")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    Button { showingNew = true } label: { Image(systemName: "plus") }.accessibilityLabel("Add contact")
                }
            }
            .sheet(isPresented: $showingNew) {
                NavigationStack { ContactEditView(contact: nil) }
            }
        }
    }

    private func row(_ c: DogContact) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack {
                Image(systemName: c.category.symbol).foregroundStyle(.tint)
                Text(c.name).font(.headline)
                if c.rating > 0 { Text(String(repeating: "★", count: c.rating)).font(.caption).foregroundStyle(.orange) }
            }
            if !c.phone.isEmpty { Text(c.phone).font(.subheadline) }
            if !c.address.isEmpty { Text(c.address).font(.caption).foregroundStyle(.secondary).lineLimit(1) }
            if !c.personalNotes.isEmpty { Text(c.personalNotes).font(.caption).lineLimit(2) }
        }
    }

    private func chip(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(title, action: action)
            .buttonStyle(.bordered)
            .tint(selected ? Color.accentColor : Color.gray)
            .controlSize(.small)
    }

    private func call(_ phone: String) {
        let digits = phone.filter { "0123456789+".contains($0) }
        if let url = URL(string: "tel:\(digits)") { openURL(url) }
    }
}
