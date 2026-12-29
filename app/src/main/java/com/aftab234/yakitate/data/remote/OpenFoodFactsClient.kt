package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.FoodFlags
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

enum class OffRegion(val countryTag: String?, val labelEn: String, val labelIt: String) {
    ITALY("italy", "OFF Italy", "OFF Italia"),
    INDIA("india", "OFF India", "OFF India"),
    GLOBAL(null, "OFF Global", "OFF Globale")
}

@Serializable
private data class OffSearchResponseDto(
    val products: List<OffProductDto> = emptyList()
)

@Serializable
private data class OffResponseDto(
    val status: Int = 0,
    val product: OffProductDto? = null
)

@Serializable
private data class OffProductDto(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_it") val productNameIt: String? = null,
    val brands: String? = null,
    @SerialName("nutrition_data_per") val nutritionDataPer: String? = null,
    @SerialName("serving_quantity") val servingQuantity: Double? = null,
    @SerialName("serving_size") val servingSize: String? = null,
    @SerialName("product_quantity") val productQuantity: Double? = null,
    val quantity: String? = null,
    val nutriments: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap(),
    @SerialName("allergens_tags") val allergensTags: List<String>? = null,
    @SerialName("traces_tags") val tracesTags: List<String>? = null,
    @SerialName("labels_tags") val labelsTags: List<String>? = null,
    @SerialName("ingredients_tags") val ingredientsTags: List<String>? = null
)

/**
 * An Open Food Facts *_value in its *_unit, expressed like the *_100g fields: grams for masses,
 * as-is for energy. Null for units that aren't a mass (%, IU), which can't be converted.
 */
internal fun offValueInBaseUnit(value: Double, unit: String?): Double? =
    when (unit?.trim()?.lowercase()) {
        null, "", "g", "kcal", "kj" -> value
        "mg" -> value / 1_000.0
        "µg", "μg", "mcg", "ug" -> value / 1_000_000.0
        "kg" -> value * 1_000.0
        else -> null
    }

private val offServingGramsRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(?:g|ml)\b""", RegexOption.IGNORE_CASE)
private val offMultipackRegex = Regex("""\b\d+\s*[x×*]\s*(\d+(?:[.,]\d+)?)\s*(g|ml)\b""", RegexOption.IGNORE_CASE)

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
                "?fields=product_name,product_name_it,brands,nutriments,nutrition_data_per,serving_quantity,serving_size,product_quantity,quantity," +
                "allergens_tags,traces_tags,labels_tags,ingredients_tags"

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
                mapProductToEntity(product, cleanCode)
            }
        }
    }

    suspend fun searchProducts(
        query: String,
        region: OffRegion = OffRegion.ITALY,
        pageSize: Int = 20
    ): Result<List<FoodItemEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@runCatching emptyList()
            val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            val fields = "code,product_name,product_name_it,brands,nutriments,nutrition_data_per,serving_quantity,serving_size,product_quantity,quantity,allergens_tags,traces_tags,labels_tags,ingredients_tags"
            val regionParam = region.countryTag?.let {
                "&tagtype_0=countries&tag_contains_0=contains&tag_0=$it"
            }.orEmpty()
            val url = "$baseUrl/cgi/search.pl?search_terms=$encoded&search_simple=1&action=process&json=1&page_size=${pageSize.coerceIn(1, 50)}&fields=$fields$regionParam"
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "YakitateCalorieTracker/1.12 (https://github.com/aftab234/YakitateCalorieTracker)"
                )
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Open Food Facts HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val parsed = json.decodeFromString<OffSearchResponseDto>(body)
                parsed.products.mapNotNull { product ->
                    val name = product.productNameIt?.takeIf { it.isNotBlank() }
                        ?: product.productName?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    if (name.isBlank()) return@mapNotNull null
                    val entity = mapProductToEntity(product, product.code?.trim()?.takeIf { it.isNotEmpty() })
                    if (entity.kcalPer100g <= 0.0 && entity.proteinPer100g <= 0.0 &&
                        entity.carbsPer100g <= 0.0 && entity.fatPer100g <= 0.0
                    ) {
                        null
                    } else {
                        entity
                    }
                }
            }
        }
    }

    private fun mapProductToEntity(product: OffProductDto, cleanCode: String?): FoodItemEntity {
                val name = product.productNameIt?.takeIf { it.isNotBlank() }
                    ?: product.productName?.takeIf { it.isNotBlank() }
                    ?: "Product ${cleanCode.orEmpty()}"

                val explicitServingPair = product.servingSize?.let { MeasurementUnit.parseQuantityToAmountAndUnit(it) }
                val explicitServingG = product.servingQuantity?.takeIf { it > 0.0 }
                    ?: explicitServingPair?.first
                    ?: product.servingSize?.let { raw ->
                        offServingGramsRegex.find(raw)?.groupValues?.getOrNull(1)
                            ?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it > 0.0 }
                    }
                val multipackMatch = product.quantity?.let { raw -> offMultipackRegex.find(raw) }
                val quantityServingPair = product.quantity?.let { MeasurementUnit.parseQuantityToAmountAndUnit(it) }
                val quantityServingG = if (explicitServingG == null) {
                    val multipackUnit = multipackMatch?.groupValues?.getOrNull(1)
                        ?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 1.0..1000.0 }
                    val singlePackQty = product.productQuantity?.takeIf { it in 10.0..400.0 }
                        ?: quantityServingPair?.first?.takeIf { it in 10.0..400.0 }
                        ?: product.quantity?.let { raw ->
                            offServingGramsRegex.find(raw)?.groupValues?.getOrNull(1)
                                ?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 10.0..400.0 }
                        }
                    multipackUnit ?: singlePackQty
                } else {
                    null
                }
                val servingG = explicitServingG ?: quantityServingG ?: 100.0
                val inferredUnit = explicitServingPair?.second
                    ?: multipackMatch?.groupValues?.getOrNull(2)?.let { MeasurementUnit.normalize(it) }
                    ?: quantityServingPair?.second
                    ?: MeasurementUnit.inferFromLabelOrName(
                        servingLabel = product.servingSize ?: product.quantity,
                        name = name
                    )
                val servingLabel = product.servingSize?.takeIf { it.isNotBlank() }
                    ?: if (explicitServingG == null && quantityServingG != null && multipackMatch != null) {
                        // "6 x 35 g" -> one piece of the multipack
                        "1 × ${multipackMatch.groupValues[1]} ${multipackMatch.groupValues[2].lowercase()}"
                    } else {
                        null
                    }
                    ?: product.quantity?.takeIf { explicitServingG == null && quantityServingG != null && it.isNotBlank() }
                    ?: "${servingG.toInt()} $inferredUnit"

                val isServingData = product.nutritionDataPer.equals("serving", ignoreCase = true)
                val hasNon100Serving = explicitServingG != null && kotlin.math.abs(explicitServingG - 100.0) > 1.0
                val nutriments = product.nutriments
                fun num(key: String): Double? {
                    val el = nutriments[key] ?: return null
                    return el.toString().trim('"').toDoubleOrNull()
                }
                fun per100g(baseKey: String, allowValueFallback: Boolean = true): Double? {
                    val v100 = num("${baseKey}_100g")
                    val vServing = num("${baseKey}_serving")
                    val scalingBasis = explicitServingG ?: servingG
                    if (v100 != null) {
                        // Rescue malformed OFF entries where per-serving values were duplicated verbatim into *_100g
                        if (isServingData && hasNon100Serving && vServing != null && vServing > 0.0 &&
                            kotlin.math.abs(v100 - vServing) < 0.01
                        ) {
                            val rescued = vServing * (100.0 / scalingBasis)
                            // Only when the result is possible per 100 g; otherwise the value was per 100 g.
                            val maxPer100g = when (baseKey) {
                                "energy-kcal" -> 905.0
                                "energy-kj", "energy" -> 3_800.0
                                else -> 100.0
                            }
                            return if (rescued <= maxPer100g) rescued else v100
                        }
                        return v100
                    }
                    if (explicitServingG != null && vServing != null) {
                        return vServing * (100.0 / explicitServingG)
                    }
                    if (allowValueFallback) {
                        // *_value is in the product's own unit (*_unit, e.g. sodium in mg), unlike the
                        // gram-based *_100g / *_serving fields: convert, or 43.6 mg becomes 43.6 g.
                        val unit = nutriments["${baseKey}_unit"]?.toString()?.trim('"')
                        num("${baseKey}_value")?.let { raw ->
                            val v = offValueInBaseUnit(raw, unit) ?: return null
                            return if (isServingData && explicitServingG != null) {
                                v * (100.0 / explicitServingG)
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
                val sugarsRead = per100g("sugars")
                val satFatRead = per100g("saturated-fat")
                val sugars = sugarsRead ?: 0.0
                val satFat = satFatRead ?: 0.0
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
                if ("caffeine_mg" !in extraNutrients) {
                    CaffeineEstimator.estimate(name, 100.0, inferredUnit)?.let {
                        // Only persist estimated caffeine per 100g if the product is unambiguously caffeinated drink
                        if (inferredUnit == MeasurementUnit.ML && it.caffeineMg > 0.0 && servingG > 0.0) {
                            extraNutrients["caffeine_mg"] = it.caffeineMg * (100.0 / servingG)
                        }
                    }
                }

                return FoodItemEntity(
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
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                        NutrientKnowledge.withKnownZeros(
                            extraNutrients,
                            NutrientKnowledge.readAsZero(sugarsRead, satFatRead, sodiumMg.takeIf { sodiumMgRaw != null || saltRaw != null })
                        )
                    ),
                    tags = FoodFlags.fromOpenFoodFacts(
                        allergens = product.allergensTags.orEmpty(),
                        traces = product.tracesTags.orEmpty(),
                        labels = product.labelsTags.orEmpty(),
                        ingredients = product.ingredientsTags.orEmpty()
                    ),
                    servingSizeGrams = servingG,
                    servingLabel = servingLabel,
                    unit = inferredUnit,
                    source = "OFF_LIVE",
                    isVerifiedPantry = false,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
    }
}
