package com.aftab234.yakitate.data.vision

import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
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

    @Test
    fun parsesFiberAndSodiumFieldsAndExtrapolatesViaAi() = runBlocking {
        val jsonBody = """
            {
              "model": "google/gemma-4-31b-it:free",
              "choices": [
                {
                  "message": {
                    "content": "{\"items\":[{\"name\":\"Oatmeal\",\"estimated_grams\":100,\"kcal_per_100g\":370,\"protein_per_100g\":13,\"carbs_per_100g\":62,\"fat_per_100g\":7,\"fiber_per_100g\":10.2,\"sodium_mg_per_100g\":12}]}"
                  }
                }
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(jsonBody))

        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { cfg -> server.url("/${cfg.type.name}").toString() },
            base64Encoder = { "" }
        )
        val parsed = client.parseItemsJson(
            """{"items":[{"name":"Whole Wheat Bread","estimated_grams":60,"kcal":150,"protein":5,"carbs":27,"fat":2,"fiber":4.2,"salt":0.72}]}"""
        )
        assertEquals(1, parsed.size)
        assertEquals(7.0, parsed[0].fiberPer100g, 0.01)
        assertEquals(480.0, parsed[0].sodiumMgPer100g, 0.5)

        val cfg = listOf(ProviderConfig(VisionProviderType.OPENROUTER, enabled = true, apiKey = "k"))
        val res = client.extrapolateMissingWithAi(
            foodName = "Oatmeal",
            current = MajorNutrientsPer100g(370.0, 13.0, 62.0, 7.0, 0.0, 0.0),
            missingKeys = setOf(MajorNutrientKey.FIBER, MajorNutrientKey.SODIUM_MG),
            configs = cfg
        )
        assertTrue(res.isSuccess)
        val fields = res.getOrThrow().fields
        assertEquals(10.2, fields.first { it.key == MajorNutrientKey.FIBER }.proposedValue, 0.01)
        assertEquals(12.0, fields.first { it.key == MajorNutrientKey.SODIUM_MG }.proposedValue, 0.01)
    }

    @Test
    fun analyzePlateJpegCombinesUserNoteAndSupportsDualCrossCheckAndDishInference() = runBlocking {
        // 1. Single-call Photo + Note combined prompt check
        val photoBody = """
            {
              "choices": [
                {"message": {"content": "{\"items\":[{\"name\":\"Odia Dalma\",\"estimated_grams\":300,\"kcal_per_100g\":90,\"protein_per_100g\":4.5,\"carbs_per_100g\":12,\"fat_per_100g\":2.5}]}"}}
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(photoBody))

        val client = MultiProviderPlateVisionClient(
            httpClient = OkHttpClient(),
            endpointOverride = { cfg -> server.url("/${cfg.type.name}").toString() },
            base64Encoder = { "abc" }
        )
        val cfg = listOf(ProviderConfig(VisionProviderType.GROQ, enabled = true, apiKey = "k"))

        val combined = client.analyzePlateJpeg(byteArrayOf(1, 2), cfg, userNote = "homemade odia dalma", dualCrossCheck = false)
        assertTrue(combined.isSuccess)
        assertEquals("homemade odia dalma", combined.getOrThrow().userNote)
        val recordedCombinedReq = server.takeRequest().body.readUtf8()
        assertTrue(recordedCombinedReq.contains("homemade odia dalma"))

        // 2. Separate Dual Cross-Check (2 calls: Photo + Text)
        server.enqueue(MockResponse().setResponseCode(200).setBody(photoBody))
        val textBody = """
            {
              "choices": [
                {"message": {"content": "{\"items\":[{\"name\":\"Odia Dalma\",\"estimated_grams\":250,\"kcal_per_100g\":95,\"protein_per_100g\":4.5,\"carbs_per_100g\":13,\"fat_per_100g\":2.6}]}"}}
              ]
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(textBody))

        val dual = client.analyzePlateJpeg(byteArrayOf(1, 2), cfg, userNote = "bowl of dalma", dualCrossCheck = true)
        assertTrue(dual.isSuccess)
        val dualRes = dual.getOrThrow()
        assertEquals(270.0, dualRes.items.first().totalKcal, 0.5)
        assertTrue(dualRes.crossCheckResult != null)
        assertEquals(250.0, dualRes.crossCheckResult!!.items.first().estimatedGrams, 0.01)

        // 3. AI Dish Inference from scanned ingredients
        server.enqueue(MockResponse().setResponseCode(200).setBody(photoBody))
        val guesses = client.inferDishFromIngredients("toor dal, pumpkin, potato, brinjal", cfg)
        assertTrue(guesses.isSuccess)
        assertEquals("Odia Dalma", guesses.getOrThrow().first().dishName)
        assertTrue(guesses.getOrThrow().first().isAiGuess)
    }

    @Test
    fun unwrapsItemsNestedInsideOuterArrayAndParsesSugarsAndSatFat() {
        val client = MultiProviderPlateVisionClient(base64Encoder = { "" })
        // Cloudflare Llama 4 Scout sometimes wraps the {"items": [...]} object in an outer array.
        val items = client.parseItemsJson(
            "```json\n[ { \"items\": [ { \"name\": \"Biscotti\", \"estimated_grams\": 40, \"kcal_per_100g\": 450, " +
                "\"protein_per_100g\": 8, \"carbs_per_100g\": 68, \"fat_per_100g\": 16, " +
                "\"sugars_per_100g\": 25, \"saturated_fat_per_100g\": 7 }, " +
                "{ \"name\": \"Milk\", \"estimated_grams\": 200, \"kcal\": 92, \"sugars\": 9.6, \"sat_fat\": 2.2 } ] } ]\n```"
        )

        assertEquals(2, items.size)
        assertEquals("Biscotti", items[0].name)
        assertEquals(25.0, items[0].sugarsPer100g, 0.01)
        assertEquals(7.0, items[0].saturatedFatPer100g, 0.01)
        assertEquals(10.0, items[0].totalSugars, 0.01)
        assertEquals(2.8, items[0].totalSaturatedFat, 0.01)
        // Totals-only fields are converted to per-100g.
        assertEquals("Milk", items[1].name)
        assertEquals(4.8, items[1].sugarsPer100g, 0.01)
        assertEquals(1.1, items[1].saturatedFatPer100g, 0.01)
        assertEquals(9.6, items[1].totalSugars, 0.01)
    }

    @Test
    fun keepsFoodItemThatAlsoListsIngredients() {
        val client = MultiProviderPlateVisionClient(base64Encoder = { "" })
        val items = client.parseItemsJson(
            """{"items":[{"name":"Pizza Margherita","estimated_grams":300,"kcal_per_100g":250,"protein_per_100g":11,""" +
                """"carbs_per_100g":33,"fat_per_100g":9,"ingredients":["dough","tomato","mozzarella"]}]}"""
        )

        assertEquals(1, items.size)
        assertEquals("Pizza Margherita", items[0].name)
        assertEquals(300.0, items[0].estimatedGrams, 0.01)
    }

    @Test
    fun fallsBackToReasoningTextWhenReasoningModelLeavesContentEmpty() = runBlocking {
        val completionBody = """
            {
              "model": "z-ai/glm-5.3:free",
              "choices": [
                {
                  "message": {
                    "content": "",
                    "reasoning": "The user ate toast. {\"items\":[{\"name\":\"Toast\",\"estimated_grams\":60,\"kcal_per_100g\":265,\"protein_per_100g\":9,\"carbs_per_100g\":49,\"fat_per_100g\":3.2}]}"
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
            ProviderConfig(type = VisionProviderType.OPENROUTER, enabled = true, apiKey = "test-key", priority = 0)
        )

        val result = client.analyzeMealDescription("2 slices of toast", configs)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(1, parsed.items.size)
        assertEquals("Toast", parsed.items[0].name)
        assertEquals(60.0, parsed.items[0].estimatedGrams, 0.01)
    }
}
