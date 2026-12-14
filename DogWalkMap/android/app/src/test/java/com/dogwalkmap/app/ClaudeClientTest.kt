package com.dogwalkmap.app

import com.dogwalkmap.app.claude.AreaContext
import com.dogwalkmap.app.claude.ChatMessage
import com.dogwalkmap.app.claude.ClaudeClient
import com.dogwalkmap.app.claude.ClaudeException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ClaudeClientTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }

    private val question = listOf(ChatMessage(ChatMessage.Role.USER, "Where can my dog swim?"))

    @Test fun requestBodyIncludesAreaAndOptionalWebSearch() {
        val area = AreaContext("Missoula, Montana", 46.87, -113.99)
        val withSearch = ClaudeClient.buildRequestBody("m", question, area, useWebSearch = true)
        assertTrue(withSearch["system"]!!.jsonPrimitive.content.contains("Missoula, Montana"))
        assertEquals("web_search_20250305", withSearch["tools"]!!.jsonArray[0].jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("user", withSearch["messages"]!!.jsonArray[0].jsonObject["role"]!!.jsonPrimitive.content)

        val noSearch = ClaudeClient.buildRequestBody("m", question, null, useWebSearch = false)
        assertFalse(noSearch.containsKey("tools"))
    }

    @Test fun sendsHeadersAndParsesTextAndCitations() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(
            """
            {"content":[
              {"type":"server_tool_use","id":"x","name":"web_search","input":{"query":"q"}},
              {"type":"text","text":"Try the river trail. ","citations":[{"type":"web_search_result_location","url":"https://example.org/trail","title":"River Trail"}]},
              {"type":"text","text":"Keep dogs leashed near the trailhead."}
            ],"stop_reason":"end_turn"}
            """.trimIndent()))

        val client = ClaudeClient(baseUrl = server.url("/").toString().trimEnd('/'))
        val reply = client.send("test-key", "test-model", question, null, useWebSearch = true)

        assertEquals("Try the river trail. Keep dogs leashed near the trailhead.", reply.text)
        assertEquals(1, reply.sources.size)
        assertEquals("https://example.org/trail", reply.sources[0].url)

        val recorded = server.takeRequest()
        assertEquals("/v1/messages", recorded.path)
        assertEquals("test-key", recorded.getHeader("x-api-key"))
        assertEquals(ClaudeClient.API_VERSION, recorded.getHeader("anthropic-version"))
        val sent = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("test-model", sent["model"]!!.jsonPrimitive.content)
    }

    @Test(expected = ClaudeException::class)
    fun apiErrorsBecomeClaudeException() = runTest {
        server.enqueue(MockResponse().setResponseCode(401)
            .setBody("""{"type":"error","error":{"type":"authentication_error","message":"invalid x-api-key"}}"""))
        ClaudeClient(baseUrl = server.url("/").toString().trimEnd('/')).send("bad", "m", question, null, false)
    }

    @Test(expected = ClaudeException::class)
    fun missingKeyFailsFast() = runTest {
        ClaudeClient(baseUrl = server.url("/").toString().trimEnd('/')).send("", "m", question, null, false)
    }
}
