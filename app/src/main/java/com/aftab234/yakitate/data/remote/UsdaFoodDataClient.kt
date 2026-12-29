package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@Serializable
private data class UsdaSearchResponse(
    val foods: List<UsdaFoodDto> = emptyList()
)

@Serializable
private data class UsdaFoodDto(
    val fdcId: Long = 0L,
    val description: String = "",
    val brandOwner: String? = null,
    val brandName: String? = null,
    val dataType: String? = null,
    val gtinUpc: String? = null,
    val servingSize: Double? = null,
    val servingSizeUnit: String? = null,
    val foodNutrients: List<UsdaNutrientDto> = emptyList()
)

@Serializable
private data class UsdaNutrientDto(
    val nutrientNumber: String? = null,
    val nutrientName: String? = null,
    val unitName: String? = null,
    val value: Double? = null
)

/**
 * USDA FoodData Central client (CC0 public domain whole foods + branded database).
 *
 * Normalizes US "Total Carbohydrate" (which includes fiber) into EU available carbs
 * (`max(0, totalCarbs - fiber)`) so macros match Italian labels and Atwater checks.
 */
class UsdaFoodDataClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val baseUrl: String = "https://api.nal.usda.gov"
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val DEFAULT_DEMO_KEY = "DEMO_KEY"
    }

    suspend fun searchFoods(
        query: String,
        apiKey: String = DEFAULT_DEMO_KEY,
        pageSize: Int = 20
    ): Result<List<FoodItemEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@runCatching emptyList()
            val effectiveKey = apiKey.trim().ifBlank { DEFAULT_DEMO_KEY }
            val encodedQuery = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
            val encodedKey = URLEncoder.encode(effectiveKey, Charsets.UTF_8.name())
            val dataTypes = URLEncoder.encode("Foundation,SR Legacy,Branded", Charsets.UTF_8.name())
            val url = "$baseUrl/fdc/v1/foods/search?query=$encodedQuery&dataType=$dataTypes&pageSize=${pageSize.coerceIn(1, 50)}&api_key=$encodedKey"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "YakitateCalorieTracker/1.12")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 429) error("USDA rate limit reached. Add a free data.gov API key in Settings.")
                if (!response.isSuccessful) error("USDA FoodData HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val parsed = json.decodeFromString<UsdaSearchResponse>(body)
                parsed.foods.mapNotNull(::mapFoodToEntity)
            }
        }
    }

    private fun mapFoodToEntity(dto: UsdaFoodDto): FoodItemEntity? {
        val cleanName = dto.description.trim()
        if (cleanName.isEmpty()) return null

        val byNum = dto.foodNutrients
            .filter { !it.nutrientNumber.isNullOrBlank() && it.value != null }
            .associateBy { it.nutrientNumber!!.trim() }

        fun nVal(num: String): Double? = byNum[num]?.value?.takeIf { it >= 0.0 }
        fun nInUnit(num: String, target: NutrientUnit): Double? {
            val n = byNum[num] ?: return null
            val v = n.value?.takeIf { it >= 0.0 } ?: return null
            val srcUnit = when (n.unitName?.trim()?.lowercase()) {
                "g" -> NutrientUnit.G
                "mg" -> NutrientUnit.MG
                "µg", "μg", "ug", "mcg" -> NutrientUnit.UG
                else -> return null
            }
            return NutrientCatalog.convertUnit(v, srcUnit, target)
        }

        val kcal = nVal("208") ?: nVal("957") ?: nVal("958")
            ?: nVal("268")?.let { it / 4.184 }
            ?: 0.0
        val protein = nVal("203") ?: 0.0
        val fat = nVal("204") ?: 0.0
        val totalCarbs = nVal("205") ?: 0.0
        val fiber = nVal("291") ?: 0.0
        // Convert US total carbohydrate -> EU available carbohydrate (excluding fiber)
        val carbsEu = (totalCarbs - fiber).coerceAtLeast(0.0)
        if (kcal <= 0.0 && protein <= 0.0 && carbsEu <= 0.0 && fat <= 0.0) return null

        val sugarsRead = nVal("269") ?: nVal("2000")
        val satFatRead = nVal("606")
        val sodiumMgRead = nInUnit("307", NutrientUnit.MG)
        val sodiumMg = sodiumMgRead ?: 0.0
        val salt = NutrientCatalog.sodiumMgToSaltGrams(sodiumMg)

        val extra = linkedMapOf<String, Double>()
        nInUnit("262", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["caffeine_mg"] = it }
        nInUnit("301", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["calcium_mg"] = it }
        nInUnit("303", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["iron_mg"] = it }
        nInUnit("304", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["magnesium_mg"] = it }
        nInUnit("306", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["potassium_mg"] = it }
        nInUnit("309", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["zinc_mg"] = it }
        nInUnit("320", NutrientUnit.UG)?.takeIf { it > 0.0 }?.let { extra["vitamin_a_ug"] = it }
        nInUnit("328", NutrientUnit.UG)?.takeIf { it > 0.0 }?.let { extra["vitamin_d_ug"] = it }
        nInUnit("401", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["vitamin_c_mg"] = it }
        nInUnit("418", NutrientUnit.UG)?.takeIf { it > 0.0 }?.let { extra["vitamin_b12_ug"] = it }
        nInUnit("417", NutrientUnit.UG)?.takeIf { it > 0.0 }?.let { extra["folate_ug"] = it }
        nInUnit("601", NutrientUnit.MG)?.takeIf { it > 0.0 }?.let { extra["cholesterol_mg"] = it }

        val unit = if (!dto.servingSizeUnit.isNullOrBlank()) {
            MeasurementUnit.normalize(dto.servingSizeUnit)
        } else {
            MeasurementUnit.inferFromLabelOrName(name = cleanName)
        }
        val servingG = dto.servingSize?.takeIf { it > 0.0 } ?: 100.0
        val servingLabel = "${if (servingG % 1.0 == 0.0) servingG.toInt().toString() else String.format("%.1f", servingG)} $unit"
        val brand = listOfNotNull(
            dto.brandName?.takeIf { it.isNotBlank() },
            dto.brandOwner?.takeIf { it.isNotBlank() },
            dto.dataType?.takeIf { it.isNotBlank() }?.let { "USDA $it" }
        ).firstOrNull() ?: "USDA FoodData"

        return FoodItemEntity(
            barcode = dto.gtinUpc?.trim()?.takeIf { it.length >= 8 },
            name = cleanName,
            brand = brand,
            kcalPer100g = kcal,
            proteinPer100g = protein,
            carbsPer100g = carbsEu,
            fatPer100g = fat,
            fiberPer100g = fiber,
            sugarsPer100g = sugarsRead ?: 0.0,
            saturatedFatPer100g = satFatRead ?: 0.0,
            saltPer100g = salt,
            sodiumMgPer100g = sodiumMg,
            extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                NutrientKnowledge.withKnownZeros(
                    extra,
                    NutrientKnowledge.readAsZero(sugarsRead, satFatRead, sodiumMgRead)
                )
            ),
            servingSizeGrams = servingG,
            servingLabel = servingLabel,
            unit = unit,
            source = "USDA_LIVE",
            isVerifiedPantry = false,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }
}
