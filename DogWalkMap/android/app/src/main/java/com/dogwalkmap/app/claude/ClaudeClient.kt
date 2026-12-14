package com.dogwalkmap.app.claude

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

data class ChatMessage(val role: Role, val text: String, val sources: List<Source> = emptyList()) {
    enum class Role(val api: String) { USER("user"), ASSISTANT("assistant") }
}

data class Source(val title: String, val url: String)

/** Where the user is asking about. Shared with Claude so answers are local. */
data class AreaContext(val label: String?, val latitude: Double?, val longitude: Double?)

class ClaudeException(message: String) : Exception(message)

/**
 * Minimal client for the Claude Messages API (https://docs.claude.com/en/api/messages).
 * Calls go straight from the phone to api.anthropic.com using the key the user entered in Settings.
 */
class ClaudeClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = "https://api.anthropic.com",
) {
    companion object {
        const val API_VERSION = "2023-06-01"
        const val DEFAULT_MODEL = "claude-sonnet-5-5"
        private val json = Json { ignoreUnknownKeys = true }

        fun systemPrompt(area: AreaContext?): String = buildString {
            append(
                "You are a helpful assistant inside DogWalk Map, a mobile app for dog owners. " +
                    "Focus on dog-centric information: dog parks and off-leash rules, leash laws, trails that allow dogs, " +
                    "dog-friendly businesses, veterinarians and emergency vets, groomers, boarding, sitters and walkers, " +
                    "local hazards for dogs (wildlife, toxic plants, algae blooms, heat, ice melt), and dog-related regulations. " +
                    "Be concise and practical for someone reading on a phone. When you name a business, include its address " +
                    "or phone number if you know it, and say when details should be confirmed directly with the business. " +
                    "For urgent medical problems, tell the user to contact a veterinarian or emergency animal hospital right away."
            )
            if (area != null && (area.label != null || area.latitude != null)) {
                append("\n\nThe user is asking about this area: ")
                area.label?.let { append(it) }
                if (area.latitude != null && area.longitude != null) {
                    append(" (map center %.5f, %.5f)".format(area.latitude, area.longitude))
                }
                append(". Assume questions refer to this area unless the user says otherwise.")
            }
        }

        fun buildRequestBody(
            model: String,
            messages: List<ChatMessage>,
            area: AreaContext?,
            useWebSearch: Boolean,
            maxTokens: Int = 1500,
        ): JsonObject = buildJsonObject {
            put("model", model)
            put("max_tokens", maxTokens)
            put("system", systemPrompt(area))
            putJsonArray("messages") {
                messages.forEach { m ->
                    addJsonObject {
                        put("role", m.role.api)
                        put("content", m.text)
                    }
                }
            }
            if (useWebSearch) {
                putJsonArray("tools") {
                    addJsonObject {
                        put("type", "web_search_20250305")
                        put("name", "web_search")
                        put("max_uses", 5)
                    }
                }
            }
        }

        /** Joins all text blocks and collects any web citations. */
        fun parseResponse(body: String): ChatMessage {
            val root = json.parseToJsonElement(body).jsonObject
            root["error"]?.let { err ->
                val msg = err.jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: "Unknown error"
                throw ClaudeException(msg)
            }
            val content = root["content"]?.jsonArray ?: JsonArray(emptyList())
            val text = StringBuilder()
            val sources = LinkedHashMap<String, Source>()
            for (block in content) {
                val obj = block.jsonObject
                if (obj["type"]?.jsonPrimitive?.contentOrNull != "text") continue
                text.append(obj["text"]?.jsonPrimitive?.contentOrNull.orEmpty())
                obj["citations"]?.let { cites ->
                    if (cites is JsonArray) for (c in cites) {
                        val co = c.jsonObject
                        val url = co["url"]?.jsonPrimitive?.contentOrNull ?: continue
                        val title = co["title"]?.jsonPrimitive?.contentOrNull ?: url
                        sources.putIfAbsent(url, Source(title, url))
                    }
                }
            }
            if (text.isBlank()) throw ClaudeException("Claude returned an empty answer. Try rephrasing the question.")
            return ChatMessage(ChatMessage.Role.ASSISTANT, text.toString().trim(), sources.values.toList())
        }
    }

    suspend fun send(
        apiKey: String,
        model: String,
        messages: List<ChatMessage>,
        area: AreaContext?,
        useWebSearch: Boolean,
    ): ChatMessage = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw ClaudeException("Add your Claude API key in Settings first.")
        val body = buildRequestBody(model, messages, area, useWebSearch).toString()
        val request = Request.Builder()
            .url("$baseUrl/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", API_VERSION)
            .header("content-type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val detail = runCatching { parseResponse(text) }.exceptionOrNull()?.message ?: text.take(300)
                throw ClaudeException("Claude API error ${resp.code}: $detail")
            }
            parseResponse(text)
        }
    }
}
