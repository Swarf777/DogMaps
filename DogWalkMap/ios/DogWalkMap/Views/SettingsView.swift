import SwiftUI

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var apiKey = AppSettings.apiKey
    @State private var model = AppSettings.model
    @State private var webSearch = AppSettings.useWebSearch
    @State private var imperial = AppSettings.imperialUnits

    var body: some View {
        Form {
            Section {
                SecureField("Claude API key", text: $apiKey)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                Link("Get an API key from the Claude Console", destination: URL(string: "https://console.anthropic.com/settings/keys")!)
                TextField("Model", text: $model)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                Toggle("Let Claude search the web for current local info (extra cost per search)", isOn: $webSearch)
            } header: { Text("Claude") } footer: {
                Text("The key is stored in this iPhone's Keychain and is sent only to api.anthropic.com. Usage is billed to your Anthropic account.")
            }
            Section {
                Toggle("Use miles (off = kilometers)", isOn: $imperial)
            } header: { Text("Display") } footer: {
                Text("Walks, notes and contacts are stored only on this device. Deleting the app deletes them.")
            }
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            ToolbarItem(placement: .confirmationAction) {
                Button("Save") {
                    AppSettings.apiKey = apiKey
                    AppSettings.model = model
                    AppSettings.useWebSearch = webSearch
                    AppSettings.imperialUnits = imperial
                    dismiss()
                }
            }
        }
    }
}
