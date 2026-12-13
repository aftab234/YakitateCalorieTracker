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

    @Test
    fun parsesBareArrayAndFoodsWrapperWithTotalMacros() {
        val client = MultiProviderPlateVisionClient(base64Encoder = { "" })

        val bareArray = client.parseItemsJson(
            """[{"food": "Paneer Tikka", "grams": "160g", "calories": 320, "protein": 24, "carbs": 12, "fat": 20}]"""
        )
        assertEquals(1, bareArray.size)
        assertEquals("Paneer Tikka", bareArray[0].name)
        assertEquals(160.0, bareArray[0].estimatedGrams, 0.01)
        assertEquals(200.0, bareArray[0].kcalPer100g, 0.01)
        assertEquals(15.0, bareArray[0].proteinPer100g, 0.01)

        val foodsWrapper = client.parseItemsJson(
            """{"foods":[{"dish":"Masala Chai","weight_g":200,"kcal_per_100g":55,"protein_per_100g":2,"carbs_per_100g":7,"fat_per_100g":2}]}"""
        )
        assertEquals(1, foodsWrapper.size)
        assertEquals("Masala Chai", foodsWrapper[0].name)
        assertEquals(200.0, foodsWrapper[0].estimatedGrams, 0.01)
    }

    @Test
    fun surfacesRoutedModelAndRawReplyPreviewOnEmptyItems() = runBlocking {
        val completionBody = """
            {
              "model": "qwen/qwen3-vl-8b-instruct",
              "choices": [
                {
                  "message": {
                    "content": "{\"items\":[]}"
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
                apiKey = "test-key",
                model = "openrouter/free",
                priority = 0
            )
        )

        val result = client.analyzePlateJpeg(byteArrayOf(1, 2, 3), configs)
        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(msg.contains("qwen/qwen3-vl-8b-instruct"))
        assertTrue(msg.contains("{\"items\":[]}"))
    }

    @Test
    fun everyProviderHasPresetsContainingItsDefaultModel() {
        VisionProviderType.entries.forEach { provider ->
            assertTrue("Missing presets for ${provider.name}", provider.presetModels.isNotEmpty())
            assertTrue(
                "${provider.name} defaultModel ${provider.defaultModel} missing from presetModels",
                provider.presetModels.any { it.id == provider.defaultModel }
            )
        }
    }

    @Test
    fun analyzeMealDescriptionParsesItemsAndFallsBackOn429() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"rate_limited"}"""))
        val completionBody = """
            {
              "model": "@cf/meta/llama-4-scout-17b-16e-instruct",
              "choices": [
                {
                  "message": {
                    "content": "{\"items\":[{\"name\":\"Chitou Pitha\",\"estimated_grams\":140,\"kcal_per_100g\":180,\"protein_per_100g\":4.2,\"carbs_per_100g\":36,\"fat_per_100g\":1.8},{\"name\":\"Chicken Curry\",\"estimated_grams\":220,\"kcal_per_100g\":145,\"protein_per_100g\":14,\"carbs_per_100g\":4.5,\"fat_per_100g\":7.8}]}"
                  }
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(completionBody))

        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { cfg -> server.url("/${cfg.type.name}").toString() },
            base64Encoder = { "" }
        )

        val configs = listOf(
            ProviderConfig(
                type = VisionProviderType.OPENROUTER,
                enabled = true,
                apiKey = "test-key-1",
                priority = 0
            ),
            ProviderConfig(
                type = VisionProviderType.CLOUDFLARE_WORKERS_AI,
                enabled = true,
                apiKey = "test-key-2",
                accountId = "acct-123",
                priority = 1
            )
        )

        val result = client.analyzeMealDescription("2 chitou pitha and 1 bowl chicken curry", configs)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(VisionProviderType.CLOUDFLARE_WORKERS_AI, parsed.providerUsed)
        assertEquals("@cf/meta/llama-4-scout-17b-16e-instruct", parsed.modelUsed)
        assertEquals(2, parsed.items.size)
        assertEquals("Chitou Pitha", parsed.items[0].name)
        assertEquals(1, parsed.fallbackNotes.size)
        assertTrue(parsed.fallbackNotes.first().contains("429"))
    }
}
