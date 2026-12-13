package com.aftab234.yakitate.data.vision

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class MultiProviderPlateVisionClientTest {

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

    @Test
    fun parsesMarkdownFencedJsonAndFallsBackOn429() = runBlocking {
        // Provider 1 returns 429
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"rate_limited"}"""))
        // Provider 2 returns 200 with markdown-fenced JSON
        val completionBody = """
            {
              "choices": [
                {
                  "message": {
                    "content": "```json\n{\"items\":[{\"name\":\"Grilled Chicken Breast\",\"estimated_grams\":180,\"kcal_per_100g\":165,\"protein_per_100g\":31,\"carbs_per_100g\":0,\"fat_per_100g\":3.6},{\"name\":\"Basmati Rice\",\"estimated_grams\":200,\"kcal_per_100g\":130,\"protein_per_100g\":2.9,\"carbs_per_100g\":28.2,\"fat_per_100g\":0.3}]}\n```"
                  }
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(completionBody))

        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { cfg -> server.url("/${cfg.type.name}").toString() },
            base64Encoder = { bytes -> Base64.getEncoder().encodeToString(bytes) }
        )

        val configs = listOf(
            ProviderConfig(
                type = VisionProviderType.OPENROUTER,
                enabled = true,
                apiKey = "test-key-1",
                priority = 0
            ),
            ProviderConfig(
                type = VisionProviderType.GROQ,
                enabled = true,
                apiKey = "test-key-2",
                priority = 1
            )
        )

        val result = client.analyzePlateJpeg(byteArrayOf(1, 2, 3), configs)
        assertTrue(result.isSuccess)
        val plate = result.getOrThrow()
        assertEquals(VisionProviderType.GROQ, plate.providerUsed)
        assertEquals(2, plate.items.size)
        assertEquals("Grilled Chicken Breast", plate.items[0].name)
        assertEquals(180.0, plate.items[0].estimatedGrams, 0.01)
        assertEquals(1, plate.fallbackNotes.size)
        assertTrue(plate.fallbackNotes.first().contains("429"))
    }
}
