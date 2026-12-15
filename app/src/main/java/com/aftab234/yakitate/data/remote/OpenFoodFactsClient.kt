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
    @SerialName("nutrition_data_per") val nutritionDataPer: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    val nutriments: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()
)

private val offServingGramsRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:g|ml)\b""", RegexOption.IGNORE_CASE)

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
                "?fields=product_name,product_name_it,brands,nutriments,nutrition_data_per,serving_quantity,serving_size"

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

                val servingG = product.servingQuantity?.takeIf { it > 0.0 }
                    ?: product.servingSize?.let { raw ->
                        offServingGramsRegex.find(raw)?.groupValues?.getOrNull(1)
                            ?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0.0 }
                    }
                    ?: 100.0
                val servingLabel = product.servingSize?.takeIf { it.isNotBlank() }
                    ?: "${servingG.toInt()} g"

                val isServingData = product.nutritionDataPer.equals("serving", ignoreCase = true)
                val hasNon100Serving = servingG > 0.0 && kotlin.math.abs(servingG - 100.0) > 1.0
                val nutriments = product.nutriments
                fun num(key: String): Double? {
                    val el = nutriments[key] ?: return null
                    return el.toString().trim('"').toDoubleOrNull()
                }
                fun per100g(baseKey: String, allowValueFallback: Boolean = true): Double? {
                    val v100 = num("${baseKey}_100g")
                    val vServing = num("${baseKey}_serving")
                    if (v100 != null) {
                        // Rescue malformed OFF entries where per-serving values were duplicated verbatim into *_100g
                        if (isServingData && hasNon100Serving && vServing != null && vServing > 0.0 &&
                            kotlin.math.abs(v100 - vServing) < 0.01
                        ) {
                            return vServing * (100.0 / servingG)
                        }
                        return v100
                    }
                    if (servingG > 0.0 && vServing != null) {
                        return vServing * (100.0 / servingG)
                    }
                    if (allowValueFallback) {
                        num("${baseKey}_value")?.let { v ->
                            return if (isServingData && servingG > 0.0) {
                                v * (100.0 / servingG)
                            } else {
                                v
                            }
                        }
                    }
                    return null
                }

                val kcal = per100g("energy-kcal", allowValueFallback = false)
                    ?: per100g("energy-kj", allowValueFallback = false)?.let { it / 4.184 }
                    ?: per100g("energy", allowValueFallback = false)?.let { if (it > 950.0) it / 4.184 else it }
                    ?: per100g("energy-kcal", allowValueFallback = true)
                    ?: 0.0

                val protein = per100g("proteins") ?: 0.0
                val carbs = per100g("carbohydrates") ?: 0.0
                val fat = per100g("fat") ?: 0.0
                val fiber = per100g("fiber") ?: 0.0
                val sugars = per100g("sugars") ?: 0.0
                val satFat = per100g("saturated-fat") ?: 0.0
                val sodiumMgRaw = per100g("sodium")?.let { it * 1000.0 }
                val saltRaw = per100g("salt")
                val salt = saltRaw ?: sodiumMgRaw?.let { NutrientCatalog.sodiumMgToSaltGrams(it) } ?: 0.0
                val sodiumMg = sodiumMgRaw ?: NutrientCatalog.saltGramsToSodiumMg(salt)

                val extraNutrients = linkedMapOf<String, Double>()
                for (spec in NutrientCatalog.micronutrientSpecs) {
                    val offKey = spec.offKey ?: continue
                    val rawG = per100g(offKey) ?: continue
                    if (rawG > 0.0) {
                        extraNutrients[spec.key] = NutrientCatalog.convertUnit(rawG, NutrientUnit.G, spec.unit)
                    }
                }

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
