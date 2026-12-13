package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

@Serializable
private data class OffResponseDto(
    val status: Int = 0,
    val product: OffProductDto? = null
)

@Serializable
private data class OffProductDto(
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_it") val productNameIt: String? = null,
    val brands: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    val nutriments: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()
)

class OpenFoodFactsClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = "https://world.openfoodfacts.org"
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchProduct(barcode: String): Result<FoodItemEntity?> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanCode = barcode.trim()
            if (cleanCode.isEmpty()) return@runCatching null

            val url = "$baseUrl/api/v2/product/$cleanCode.json" +
                "?fields=product_name,product_name_it,brands,nutriments,serving_quantity,serving_size"

            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "YakitateCalorieTracker/1.0 (https://github.com/aftab234/YakitateCalorieTracker)"
                )
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) return@runCatching null
                if (!response.isSuccessful) {
                    error("Open Food Facts HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching null

                val parsed = json.decodeFromString<OffResponseDto>(body)
                if (parsed.status != 1 || parsed.product == null) {
                    return@runCatching null
                }

                val product = parsed.product
                val name = product.productNameIt?.takeIf { it.isNotBlank() }
                    ?: product.productName?.takeIf { it.isNotBlank() }
                    ?: "Product $cleanCode"

                val nutriments = product.nutriments
                fun num(key: String): Double? {
                    val el = nutriments[key] ?: return null
                    return el.toString().trim('"').toDoubleOrNull()
                }

                val kcal = num("energy-kcal_100g")
                    ?: num("energy-kcal_value")
                    ?: num("energy-kj_100g")?.let { it / 4.184 }
                    ?: num("energy_100g")?.let { if (it > 950.0) it / 4.184 else it }
                    ?: 0.0

                val protein = num("proteins_100g") ?: 0.0
                val carbs = num("carbohydrates_100g") ?: 0.0
                val fat = num("fat_100g") ?: 0.0
                val fiber = num("fiber_100g") ?: 0.0
                val sugars = num("sugars_100g") ?: 0.0
                val satFat = num("saturated-fat_100g") ?: 0.0
                val sodiumMgRaw = num("sodium_100g")?.let { it * 1000.0 }
                val saltRaw = num("salt_100g")
                val salt = saltRaw ?: sodiumMgRaw?.let { NutrientCatalog.sodiumMgToSaltGrams(it) } ?: 0.0
                val sodiumMg = sodiumMgRaw ?: NutrientCatalog.saltGramsToSodiumMg(salt)

                val extraNutrients = linkedMapOf<String, Double>()
                for (spec in NutrientCatalog.micronutrientSpecs) {
                    val offKey = spec.offKey ?: continue
                    val rawG = num("${offKey}_100g") ?: continue
                    if (rawG > 0.0) {
                        extraNutrients[spec.key] = NutrientCatalog.convertUnit(rawG, NutrientUnit.G, spec.unit)
                    }
                }

                val servingG = product.servingQuantity?.takeIf { it > 0.0 } ?: 100.0
                val servingLabel = product.servingSize?.takeIf { it.isNotBlank() }
                    ?: "${servingG.toInt()} g"

                FoodItemEntity(
                    barcode = cleanCode,
                    name = name,
                    brand = product.brands.orEmpty(),
                    kcalPer100g = kcal,
                    proteinPer100g = protein,
                    carbsPer100g = carbs,
                    fatPer100g = fat,
                    fiberPer100g = fiber,
                    sugarsPer100g = sugars,
                    saturatedFatPer100g = satFat,
                    saltPer100g = salt,
                    sodiumMgPer100g = sodiumMg,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(extraNutrients),
                    servingSizeGrams = servingG,
                    servingLabel = servingLabel,
                    source = "OFF_LIVE",
                    isVerifiedPantry = false,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            }
        }
    }
}
