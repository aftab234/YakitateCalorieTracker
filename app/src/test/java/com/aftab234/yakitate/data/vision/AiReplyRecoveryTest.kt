package com.aftab234.yakitate.data.vision

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class AiReplyRecoveryTest {

    private val parser = MultiProviderPlateVisionClient(base64Encoder = { "" })
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    private fun item(name: String, grams: Int, kcal: Int) =
        """{"name":"$name","estimated_grams":$grams,"kcal_per_100g":$kcal,"protein_per_100g":10,"carbs_per_100g":5,"fat_per_100g":2,"sodium_mg_per_100g":"0"}"""

    @Test
    fun recoversAnItemWhoseClosingBraceIsMissing() {
        // Like the Llama 4 Scout reply in the half-way check: the last item never closes its object.
        val reply = """{"items":[ ${item("Chicken breast", 350, 165)}, ${item("Rice", 200, 130).dropLast(1)}]}"""
        val items = parser.parseItemsJson(reply)
        assertEquals(listOf("Chicken breast", "Rice"), items.map { it.name })
        assertEquals(130.0, items[1].kcalPer100g, 0.01)
    }

    @Test
    fun recoversExtraBracketTrailingCommaAndCutOffReply() {
        val extraBracket = """{"items":[ ${item("Doner", 75, 140)}]]}"""
        assertEquals(listOf("Doner"), parser.parseItemsJson(extraBracket).map { it.name })

        val trailingComma = """{"items":[ ${item("Salad", 120, 20)}, ]}"""
        assertEquals(listOf("Salad"), parser.parseItemsJson(trailingComma).map { it.name })

        // Cut off half-way through the third item: the two complete ones are kept.
        val cutOff = """{"items":[ ${item("A", 100, 100)}, ${item("B", 50, 200)}, {"name":"C","estimated_gr"""
        assertEquals(listOf("A", "B"), parser.parseItemsJson(cutOff).map { it.name })
    }

    @Test
    fun anExtraClosingBraceDoesNotLoseTheItemsAfterIt() {
        val reply = """{"items":[ ${item("A", 100, 100)}}, ${item("B", 50, 200)}]}"""
        assertEquals(listOf("A", "B"), parser.parseItemsJson(reply).map { it.name })
    }

    @Test
    fun aReplyWithNoItemsStillFails() {
        val failed = runCatching { parser.parseItemsJson("""{"items":[ {"note":"blurry" """) }
        assertTrue(failed.isFailure)
    }

    @Test
    fun repairLeavesBracketsInsideStringsAlone() {
        assertEquals("""{"name":"Rice [boiled] {plain}"}""", LenientJson.repair("""{"name":"Rice [boiled] {plain}""""))
        assertEquals("""{"a":[1,2]}""", LenientJson.repair("""{"a":[1,2,"""))
    }

    @Test
    fun retriesATemporary503OnceThenUsesTheAnswer() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(503)
                .setBody("""{"error":{"message":"content safety screening is temporarily unavailable"}}""")
        )
        val body = """{"choices":[{"message":{"content":"{\"items\":[${item("Toast", 40, 260).replace("\"", "\\\"")}]}"}}]}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))
        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { server.url("/v1").toString() },
            base64Encoder = { Base64.getEncoder().encodeToString(it) },
            transientRetryDelayMs = 0
        )
        val configs = listOf(ProviderConfig(type = VisionProviderType.OPENROUTER, enabled = true, apiKey = "k", priority = 0))
        val result = client.analyzePlateJpeg(byteArrayOf(1, 2, 3), configs)
        assertTrue(result.exceptionOrNull()?.message, result.isSuccess)
        assertEquals("Toast", result.getOrThrow().items.single().name)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun aRejectedKeyIsNotRetried() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"bad key"}"""))
        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { server.url("/v1").toString() },
            base64Encoder = { Base64.getEncoder().encodeToString(it) },
            transientRetryDelayMs = 0
        )
        val configs = listOf(ProviderConfig(type = VisionProviderType.OPENROUTER, enabled = true, apiKey = "k", priority = 0))
        assertTrue(client.analyzePlateJpeg(byteArrayOf(1), configs).isFailure)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun summarizesTheScreenshotErrorInPlainWords() {
        val raw = "All configured vision providers failed:\n" +
            "Cloudflare Workers AI (@cf/meta/llama-4-scout-17b-16e-instruct): Invalid JSON from @cf/meta/llama-4-scout-17b-16e-instruct: " +
            "Unexpected JSON token at offset 1778: Expected end of the object or comma at path: \$ JSON input: .....\"0\"}]} | Reply: \"{...\"\n" +
            "OpenRouter (:free) (openrouter/free): HTTP 503: {\"error\":{\"message\":\"Provider returned error\",\"code\":503}}"
        assertEquals(
            "No AI provider could answer:\n" +
                "• Cloudflare Workers AI: its answer couldn't be read\n" +
                "• OpenRouter (:free): temporarily unavailable\n" +
                "Try again in a moment.",
            AiErrorSummary.summarize(raw, isItalian = false)
        )
        val it = AiErrorSummary.summarize(raw, isItalian = true)
        assertTrue(it.startsWith("Nessun provider AI ha risposto:"))
        assertTrue(it.endsWith("Riprova tra poco."))
    }

    @Test
    fun summaryKeepsShortMessagesAndExplainsKeyProblems() {
        assertEquals("Could not read the photo", AiErrorSummary.summarize("Could not read the photo", false))
        val keyError = AiErrorSummary.summarize(
            "All configured AI providers failed:\nGroq (llama): HTTP 401: {\"error\":\"invalid_api_key\"}",
            isItalian = false
        )
        assertEquals("No AI provider could answer:\n• Groq: API key rejected, check it in Settings", keyError)
        assertFalse(keyError.contains("Try again"))
        assertTrue(
            AiErrorSummary.summarize("No BYOK Vision API provider is enabled and configured in Settings.", false)
                .contains("Add your own AI key in Settings")
        )
    }
}
