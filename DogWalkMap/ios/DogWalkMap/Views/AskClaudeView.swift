import SwiftUI
import SwiftData
import CoreLocation

@Observable
final class AskClaudeModel {
    var messages: [ChatMessage] = []
    var loading = false
    var error: String?
    var areaLabel = ""
    var client = ClaudeClient()

    @MainActor
    func send(_ question: String, center: CLLocationCoordinate2D?) async {
        let q = question.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty, !loading else { return }
        messages.append(ChatMessage(role: .user, text: q))
        error = nil
        loading = true
        defer { loading = false }
        // Keep recent history to bound cost; the API requires the first message to be from the user.
        var history = Array(messages.suffix(12))
        while let first = history.first, first.role != .user { history.removeFirst() }
        let area = AreaContext(label: areaLabel.isEmpty ? nil : areaLabel, latitude: center?.latitude, longitude: center?.longitude)
        do {
            let reply = try await client.send(apiKey: AppSettings.apiKey, model: AppSettings.model,
                                              messages: history, area: area, useWebSearch: AppSettings.useWebSearch)
            messages.append(reply)
        } catch {
            self.error = error.localizedDescription
            messages.removeLast() // let the user retry the same question
        }
    }
}

struct AskClaudeView: View {
    @Environment(AppState.self) private var appState
    @Environment(\.modelContext) private var context
    @State private var model = AskClaudeModel()
    @State private var input = ""
    @State private var showSettings = false
    @State private var savedIDs: Set<UUID> = []
    @State private var hasKey = !AppSettings.apiKey.isEmpty
    @State private var pendingQuestion: String?

    private let suggestions = [
        "Where are the best off-leash dog parks near here?",
        "Which trails nearby allow dogs, and what are the leash rules?",
        "What 24-hour emergency vets are closest?",
        "Any seasonal hazards for dogs in this area right now?",
        "Dog-friendly patios or breweries around here?",
    ]

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                TextField("Area (defaults to the map center)", text: $model.areaLabel)
                    .textFieldStyle(.roundedBorder)
                    .padding([.horizontal, .top])
                if !hasKey {
                    Button("Add your Claude API key in Settings to start") { showSettings = true }
                        .padding(.top, 6)
                }
                if model.loading { ProgressView().padding(.top, 6) }

                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 10) {
                            if model.messages.isEmpty { emptyState }
                            ForEach(Array(model.messages.enumerated()), id: \.element.id) { index, m in
                                bubble(m, index: index).id(m.id)
                            }
                        }
                        .padding()
                    }
                    .onChange(of: model.messages.count) {
                        if let last = model.messages.last { withAnimation { proxy.scrollTo(last.id, anchor: .bottom) } }
                    }
                }

                if let error = model.error {
                    Text(error).font(.footnote).foregroundStyle(.red).padding(.horizontal)
                }
                HStack(alignment: .bottom) {
                    TextField("Ask about dog parks, vets, trails...", text: $input, axis: .vertical)
                        .lineLimit(1...4)
                        .textFieldStyle(.roundedBorder)
                    Button {
                        let q = input; input = ""
                        ask(q)
                    } label: { Image(systemName: "paperplane.fill").font(.title3) }
                    .disabled(input.trimmingCharacters(in: .whitespaces).isEmpty || model.loading)
                    .accessibilityLabel("Send")
                }
                .padding()
            }
            .navigationTitle("Ask Claude")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if !model.messages.isEmpty {
                        Button { model.messages.removeAll(); model.error = nil } label: { Image(systemName: "trash") }
                            .accessibilityLabel("Clear conversation")
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showSettings = true } label: { Image(systemName: "gearshape") }.accessibilityLabel("Settings")
                }
            }
            .sheet(isPresented: $showSettings, onDismiss: { hasKey = !AppSettings.apiKey.isEmpty }) {
                NavigationStack { SettingsView() }
            }
            .task(id: appState.mapCenter?.latitude) { await fillAreaLabel() }
            .alert("Send to Claude?", isPresented: Binding(get: { pendingQuestion != nil }, set: { if !$0 { pendingQuestion = nil } })) {
                Button("Allow") {
                    AppSettings.aiConsent = true
                    if let q = pendingQuestion { pendingQuestion = nil; send(q) }
                }
                Button("Not now", role: .cancel) { pendingQuestion = nil }
            } message: {
                Text("To answer, DogWalk Map sends your question, the area name and the map-center coordinates to Anthropic's Claude API, using your API key. Your walks, notes and contacts are not sent.")
            }
        }
    }

    /// Ask once for permission before anything is sent to Anthropic.
    private func ask(_ q: String) {
        if AppSettings.aiConsent { send(q) } else { pendingQuestion = q }
    }

    private func send(_ q: String) {
        Task { await model.send(q, center: appState.mapCenter) }
    }

    private var emptyState: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Try asking:").font(.subheadline.bold())
            ForEach(suggestions, id: \.self) { s in
                Button(s) { ask(s) }
                    .buttonStyle(.bordered)
                    .multilineTextAlignment(.leading)
            }
            Text("Your question, the area name and map coordinates are sent to Anthropic's Claude API. Answers can be wrong or out of date - confirm with the business or a vet.")
                .font(.caption).foregroundStyle(.secondary)
        }
    }

    @ViewBuilder
    private func bubble(_ m: ChatMessage, index: Int) -> some View {
        let mine = m.role == .user
        HStack {
            if mine { Spacer(minLength: 40) }
            VStack(alignment: .leading, spacing: 6) {
                Text(LocalizedStringKey(m.text)) // renders Claude's markdown (bold, lists, links)
                    .textSelection(.enabled)
                if !m.sources.isEmpty {
                    Text("Sources").font(.caption.bold())
                    ForEach(m.sources.prefix(6), id: \.self) { src in
                        Link(src.title, destination: src.url).font(.caption).lineLimit(1)
                    }
                }
                if !mine {
                    Button(savedIDs.contains(m.id) ? "Saved to notes" : "Save as note at map center") {
                        saveAsNote(m, index: index)
                    }
                    .font(.caption)
                    .disabled(savedIDs.contains(m.id) || appState.mapCenter == nil)
                }
            }
            .padding(12)
            .background(mine ? Color.accentColor.opacity(0.18) : Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 14))
            if !mine { Spacer(minLength: 40) }
        }
    }

    private func saveAsNote(_ m: ChatMessage, index: Int) {
        guard let c = appState.mapCenter else { return }
        let question = index > 0 ? model.messages[index - 1].text : "Claude answer"
        context.insert(PlaceNote(title: "Claude: " + String(question.prefix(50)), body: m.text, latitude: c.latitude, longitude: c.longitude))
        try? context.save()
        savedIDs.insert(m.id)
    }

    private func fillAreaLabel() async {
        guard model.areaLabel.isEmpty, let c = appState.mapCenter else { return }
        let placemarks = try? await CLGeocoder().reverseGeocodeLocation(CLLocation(latitude: c.latitude, longitude: c.longitude))
        if let p = placemarks?.first {
            let parts = [p.subLocality ?? p.locality, p.administrativeArea].compactMap { $0 }
            if !parts.isEmpty, model.areaLabel.isEmpty { model.areaLabel = parts.joined(separator: ", ") }
        }
    }
}
