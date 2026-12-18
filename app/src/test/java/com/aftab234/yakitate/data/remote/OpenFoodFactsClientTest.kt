package com.aftab234.yakitate.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class OpenFoodFactsClientTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun normalizesPerServingOnlyOnlineProductToPer100g() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": 1,
                      "product": {
                        "product_name": "Biscuit Pack 60g",
                        "brands": "TestBrand",
                        "nutrition_data_per": "serving",
                        "serving_size": "1 pack (60 g)",
                        "nutriments": {
                          "energy-kcal_serving": 240,
                          "energy-kcal_value": 240,
                          "proteins_serving": 6.0,
                          "carbohydrates_serving": 36.0,
                          "fat_serving": 7.5,
                          "fiber_serving": 2.4,
                          "salt_serving": 0.6
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = OpenFoodFactsClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString().trimEnd('/')
        )
        val food = client.fetchProduct("8001234567890").getOrNull()
        assertNotNull(food)
        assertEquals(60.0, food!!.servingSizeGrams, 0.01)
        assertEquals(400.0, food.kcalPer100g, 0.01)
        assertEquals(10.0, food.proteinPer100g, 0.01)
        assertEquals(60.0, food.carbsPer100g, 0.01)
        assertEquals(12.5, food.fatPer100g, 0.01)
        assertEquals(4.0, food.fiberPer100g, 0.01)
        assertEquals(1.0, food.saltPer100g, 0.01)
    }

    @Test
    fun rescuesMalformedOffProductWhereServingWasCopiedInto100g() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": 1,
                      "product": {
                        "product_name": "Snack 60g",
                        "nutrition_data_per": "serving",
                        "serving_quantity": 60,
                        "serving_size": "60g",
                        "nutriments": {
                          "energy-kcal_100g": 240,
                          "energy-kcal_serving": 240,
                          "proteins_100g": 9,
                          "proteins_serving": 9,
                          "carbohydrates_100g": 30,
                          "carbohydrates_serving": 30,
                          "fat_100g": 9,
                          "fat_serving": 9
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = OpenFoodFactsClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString().trimEnd('/')
        )
        val food = client.fetchProduct("8009999999999").getOrNull()
        assertNotNull(food)
        assertEquals(400.0, food!!.kcalPer100g, 0.01)
        assertEquals(15.0, food.proteinPer100g, 0.01)
        assertEquals(50.0, food.carbsPer100g, 0.01)
        assertEquals(15.0, food.fatPer100g, 0.01)
    }

    @Test
    fun usesCanonical100gFieldsWhenAvailableOnline() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "status": 1,
                      "product": {
                        "product_name": "Brioche 60g",
                        "nutrition_data_per": "100g",
                        "serving_quantity": 60,
                        "serving_size": "60g",
                        "nutriments": {
                          "energy-kcal_100g": 400,
                          "energy-kcal_serving": 240,
                          "proteins_100g": 8.0,
                          "proteins_serving": 4.8,
                          "carbohydrates_100g": 52.0,
                          "fat_100g": 18.0
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = OpenFoodFactsClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString().trimEnd('/')
        )
        val food = client.fetchProduct("8001111111111").getOrNull()
        assertNotNull(food)
        assertEquals(60.0, food!!.servingSizeGrams, 0.01)
        assertEquals(400.0, food.kcalPer100g, 0.01)
        assertEquals(8.0, food.proteinPer100g, 0.01)
        assertEquals(52.0, food.carbsPer100g, 0.01)
        assertEquals(18.0, food.fatPer100g, 0.01)
    }

    private fun productBody(extraFields: String): String = """
        {
          "status": 1,
          "product": {
            "product_name": "Test Product",
            "brands": "TestBrand",
            $extraFields
            "nutriments": {
              "energy-kcal_100g": 480,
              "proteins_100g": 7.0,
              "carbohydrates_100g": 62.0,
              "fat_100g": 22.0
            }
          }
        }
    """.trimIndent()

    private fun clientFor(server: MockWebServer) = OpenFoodFactsClient(
        httpClient = OkHttpClient(),
        baseUrl = server.url("/").toString().trimEnd('/')
    )

    @Test
    fun multipackQuantityUsesOnePieceAsDefaultServing() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(productBody(""""quantity": "6 x 35 g",""")))

        val food = clientFor(server).fetchProduct("8001234567891").getOrNull()
        assertNotNull(food)
        assertEquals(35.0, food!!.servingSizeGrams, 0.01)
        assertEquals("1 × 35 g", food.servingLabel)
        // Per-100g values must not be rescaled by a pack-derived serving.
        assertEquals(480.0, food.kcalPer100g, 0.01)
        assertEquals(22.0, food.fatPer100g, 0.01)
    }

    @Test
    fun singleServePackQuantityBecomesDefaultServing() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(productBody(""""product_quantity": 125, "quantity": "125 g","""))
        )

        val food = clientFor(server).fetchProduct("8001234567892").getOrNull()
        assertNotNull(food)
        assertEquals(125.0, food!!.servingSizeGrams, 0.01)
        assertEquals("125 g", food.servingLabel)
        assertEquals(480.0, food.kcalPer100g, 0.01)
    }

    @Test
    fun bulkPackKeeps100gDefaultServing() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody(productBody(""""product_quantity": 1000, "quantity": "1 kg","""))
        )

        val food = clientFor(server).fetchProduct("8001234567893").getOrNull()
        assertNotNull(food)
        assertEquals(100.0, food!!.servingSizeGrams, 0.01)
        assertEquals(480.0, food.kcalPer100g, 0.01)
    }
}
