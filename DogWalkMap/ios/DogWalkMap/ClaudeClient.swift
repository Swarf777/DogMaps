import Foundation

struct ChatMessage: Identifiable, Equatable {
    enum Role: String { case user, assistant }
    let id = UUID()
    let role: Role
    let text: String
    var sources: [Source] = []
}

struct Source: Equatable, Hashable {
    let title: String
    let url: URL
}

/// Where the user is asking about, so Claude can answer locally.
struct AreaContext {
    var label: String?
    var latitude: Double?
    var longitude: Double?
}

enum ClaudeError: LocalizedError {
    case missingKey
    case api(status: Int, message: String)
    case emptyAnswer
    case badResponse

    var errorDescription: String? {
        switch self {
        case .missingKey: "Add your Claude API key in Settings first."
        case .api(let status, let message): "Claude API error \(status): \(message)"
        case .emptyAnswer: "Claude returned an empty answer. Try rephrasing the question."
        case .badResponse: "Couldn't read Claude's response."
        }
    }
}

/// Minimal client for the Claude Messages API (https://docs.claude.com/en/api/messages).
/// Requests go directly from the phone to api.anthropic.com with the user's own key.
struct ClaudeClient {
    static let apiVersion = "2023-06-01"
    var session: URLSession = .shared
    var baseURL = URL(string: "https://api.anthropic.com")!

    static func systemPrompt(area: AreaContext?) -> String {
        var s = """
        You are a helpful assistant inside DogWalk Map, a mobile app for dog owners. \
        Focus on dog-centric information: dog parks and off-leash rules, leash laws, trails that allow dogs, \
        dog-friendly businesses, veterinarians and emergency vets, groomers, boarding, sitters and walkers, \
        local hazards for dogs (wildlife, toxic plants, algae blooms, heat, ice melt), and dog-related regulations. \
        Be concise and practical for someone reading on a phone. When you name a business, include its address \
        or phone number if you know it, and say when details should be confirmed directly with the business. \
        For urgent medical problems, tell the user to contact a veterinarian or emergency animal hospital right away.
        """
        if let area, area.label != nil || area.latitude != nil {
            s += "\n\nThe user is asking about this area: "
            if let label = area.label { s += label }
            if let lat = area.latitude, let lon = area.longitude {
                s += String(format: " (map center %.5f, %.5f)", lat, lon)
            }
            s += ". Assume questions refer to this area unless the user says otherwise."
        }
        return s
    }

    static func requestBody(model: String, messages: [ChatMessage], area: AreaContext?, useWebSearch: Bool, maxTokens: Int = 1500) -> [String: Any] {
        var body: [String: Any] = [
            "model": model,
            "max_tokens": maxTokens,
            "system": systemPrompt(area: area),
            "messages": messages.map { ["role": $0.role.rawValue, "content": $0.text] },
        ]
        if useWebSearch {
            body["tools"] = [["type": "web_search_20250305", "name": "web_search", "max_uses": 5]]
        }
        return body
    }

    /// Joins all text blocks and collects web citations.
    static func parse(_ data: Data) throws -> ChatMessage {
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else { throw ClaudeError.badResponse }
        let content = root["content"] as? [[String: Any]] ?? []
        var text = ""
        var sources: [Source] = []
        for block in content where block["type"] as? String == "text" {
            text += block["text"] as? String ?? ""
            for cite in block["citations"] as? [[String: Any]] ?? [] {
                guard let urlString = cite["url"] as? String, let url = URL(string: urlString) else { continue }
                if !sources.contains(where: { $0.url == url }) {
                    sources.append(Source(title: cite["title"] as? String ?? urlString, url: url))
                }
            }
        }
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw ClaudeError.emptyAnswer }
        return ChatMessage(role: .assistant, text: trimmed, sources: sources)
    }

    func send(apiKey: String, model: String, messages: [ChatMessage], area: AreaContext?, useWebSearch: Bool) async throws -> ChatMessage {
        guard !apiKey.isEmpty else { throw ClaudeError.missingKey }
        var request = URLRequest(url: baseURL.appendingPathComponent("v1/messages"))
        request.httpMethod = "POST"
        request.timeoutInterval = 120
        request.setValue(apiKey, forHTTPHeaderField: "x-api-key")
        request.setValue(Self.apiVersion, forHTTPHeaderField: "anthropic-version")
        request.setValue("application/json", forHTTPHeaderField: "content-type")
        request.httpBody = try JSONSerialization.data(withJSONObject: Self.requestBody(
            model: model, messages: messages, area: area, useWebSearch: useWebSearch))

        let (data, response) = try await session.data(for: request)
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(status) else {
            let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
            let message = (obj?["error"] as? [String: Any])?["message"] as? String
                ?? String(data: data.prefix(300), encoding: .utf8) ?? "Unknown error"
            throw ClaudeError.api(status: status, message: message)
        }
        return try Self.parse(data)
    }
}
