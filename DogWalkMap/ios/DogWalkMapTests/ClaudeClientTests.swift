import XCTest
@testable import DogWalkMap

/// Intercepts URLSession requests so tests never touch the network.
final class StubProtocol: URLProtocol {
    static var handler: ((URLRequest) -> (Int, Data))?
    static var lastRequest: URLRequest?
    static var lastBody: Data?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func startLoading() {
        Self.lastRequest = request
        // URLSession moves httpBody into a stream for protocol handlers.
        if let stream = request.httpBodyStream {
            stream.open(); defer { stream.close() }
            var data = Data(); var buf = [UInt8](repeating: 0, count: 4096)
            while stream.hasBytesAvailable { let n = stream.read(&buf, maxLength: buf.count); if n <= 0 { break }; data.append(buf, count: n) }
            Self.lastBody = data
        } else { Self.lastBody = request.httpBody }
        let (status, data) = Self.handler?(request) ?? (500, Data())
        let resp = HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!
        client?.urlProtocol(self, didReceive: resp, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }
    override func stopLoading() {}
}

final class ClaudeClientTests: XCTestCase {
    private var client: ClaudeClient!
    private let question = [ChatMessage(role: .user, text: "Where can my dog swim?")]

    override func setUp() {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubProtocol.self]
        client = ClaudeClient(session: URLSession(configuration: config))
    }

    func testRequestBodyIncludesAreaAndOptionalSearch() {
        let area = AreaContext(label: "Missoula, Montana", latitude: 46.87, longitude: -113.99)
        let body = ClaudeClient.requestBody(model: "m", messages: question, area: area, useWebSearch: true)
        XCTAssertTrue((body["system"] as? String)?.contains("Missoula, Montana") == true)
        let tools = body["tools"] as? [[String: Any]]
        XCTAssertEqual(tools?.first?["type"] as? String, "web_search_20250305")
        XCTAssertNil(ClaudeClient.requestBody(model: "m", messages: question, area: nil, useWebSearch: false)["tools"])
    }

    func testSendParsesTextAndCitations() async throws {
        StubProtocol.handler = { _ in
            (200, Data("""
            {"content":[
              {"type":"server_tool_use","id":"x","name":"web_search","input":{"query":"q"}},
              {"type":"text","text":"Try the river trail. ","citations":[{"type":"web_search_result_location","url":"https://example.org/trail","title":"River Trail"}]},
              {"type":"text","text":"Keep dogs leashed near the trailhead."}
            ],"stop_reason":"end_turn"}
            """.utf8))
        }
        let reply = try await client.send(apiKey: "test-key", model: "test-model", messages: question, area: nil, useWebSearch: true)
        XCTAssertEqual(reply.text, "Try the river trail. Keep dogs leashed near the trailhead.")
        XCTAssertEqual(reply.sources.first?.url.absoluteString, "https://example.org/trail")

        let req = try XCTUnwrap(StubProtocol.lastRequest)
        XCTAssertEqual(req.url?.path, "/v1/messages")
        XCTAssertEqual(req.value(forHTTPHeaderField: "x-api-key"), "test-key")
        XCTAssertEqual(req.value(forHTTPHeaderField: "anthropic-version"), ClaudeClient.apiVersion)
        let sent = try JSONSerialization.jsonObject(with: XCTUnwrap(StubProtocol.lastBody)) as? [String: Any]
        XCTAssertEqual(sent?["model"] as? String, "test-model")
    }

    func testApiErrorSurfacesMessage() async {
        StubProtocol.handler = { _ in
            (401, Data(#"{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"#.utf8))
        }
        do {
            _ = try await client.send(apiKey: "bad", model: "m", messages: question, area: nil, useWebSearch: false)
            XCTFail("expected error")
        } catch {
            XCTAssertTrue(error.localizedDescription.contains("invalid x-api-key"))
        }
    }

    func testMissingKeyFailsFast() async {
        do {
            _ = try await client.send(apiKey: "", model: "m", messages: question, area: nil, useWebSearch: false)
            XCTFail("expected error")
        } catch let e as ClaudeError {
            if case .missingKey = e {} else { XCTFail("wrong error \(e)") }
        } catch { XCTFail("wrong error \(error)") }
    }
}
