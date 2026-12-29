package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UsdaFoodDataClientTest {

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
    fun convertsTotalCarbsToEuAvailableCarbsAndMapsMicronutrients() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "foods": [
                        {
                          "fdcId": 123456,
                          "description": "Chickpeas, boiled",
                          "dataType": "SR Legacy",
                          "foodNutrients": [
                            { "nutrientNumber": "208", "unitName": "KCAL", "value": 164 },
                            { "nutrientNumber": "203", "unitName": "G", "value": 8.9 },
                            { "nutrientNumber": "204", "unitName": "G", "value": 2.6 },
                            { "nutrientNumber": "205", "unitName": "G", "value": 27.4 },
                            { "nutrientNumber": "291", "unitName": "G", "value": 7.6 },
                            { "nutrientNumber": "269", "unitName": "G", "value": 4.8 },
                            { "nutrientNumber": "606", "unitName": "G", "value": 0.3 },
                            { "nutrientNumber": "307", "unitName": "MG", "value": 7.0 },
                            { "nutrientNumber": "303", "unitName": "MG", "value": 2.9 }
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val client = UsdaFoodDataClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString().trimEnd('/')
        )
        val result = client.searchFoods("chickpeas", apiKey = "").getOrThrow()
        assertEquals(1, result.size)
        val food = result.first()
        assertEquals("USDA_LIVE", food.source)
        assertEquals("g", food.unit)
        // EU available carbs = 27.4 - 7.6 = 19.8
        assertEquals(19.8, food.carbsPer100g, 0.05)
        assertEquals(7.6, food.fiberPer100g, 0.05)
        assertEquals(4.8, food.sugarsPer100g, 0.05)
        assertEquals(0.3, food.saturatedFatPer100g, 0.05)
        assertEquals(7.0, food.sodiumMgPer100g, 0.05)
        val extras = NutrientCatalog.decodeNutrientMap(food.extraNutrientsJson)
        assertEquals(2.9, extras["iron_mg"]!!, 0.05)
        val req = server.takeRequest()
        assertTrue(req.path!!.contains("api_key=DEMO_KEY"))
    }

    @Test
    fun mapsLiquidServingUnitAndCaffeine() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "foods": [
                        {
                          "fdcId": 999,
                          "description": "Cold Brew Coffee",
                          "brandName": "TestBrew",
                          "servingSize": 240,
                          "servingSizeUnit": "ml",
                          "foodNutrients": [
                            { "nutrientNumber": "208", "unitName": "KCAL", "value": 5 },
                            { "nutrientNumber": "203", "unitName": "G", "value": 0.3 },
                            { "nutrientNumber": "204", "unitName": "G", "value": 0.0 },
                            { "nutrientNumber": "205", "unitName": "G", "value": 0.8 },
                            { "nutrientNumber": "262", "unitName": "MG", "value": 80.0 }
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                )
        )

        val client = UsdaFoodDataClient(
            httpClient = OkHttpClient(),
            baseUrl = server.url("/").toString().trimEnd('/')
        )
        val food = client.searchFoods("cold brew", apiKey = "MY_KEY").getOrThrow().single()
        assertNotNull(food)
        assertEquals("ml", food.unit)
        assertEquals("240 ml", food.servingLabel)
        val extras = NutrientCatalog.decodeNutrientMap(food.extraNutrientsJson)
        assertEquals(80.0, extras["caffeine_mg"]!!, 0.05)
        assertTrue(server.takeRequest().path!!.contains("api_key=MY_KEY"))
    }
}
