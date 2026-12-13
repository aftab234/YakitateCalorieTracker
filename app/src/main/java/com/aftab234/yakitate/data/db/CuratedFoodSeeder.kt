package com.aftab234.yakitate.data.db

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class CuratedFoodDto(
    val name: String,
    val brand: String = "",
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val servingG: Double = 100.0,
    val servingLabel: String = "100 g"
)

class CuratedFoodSeeder(
    private val context: Context,
    private val dao: YakitateDao
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun seedIfEmpty() = withContext(Dispatchers.IO) {
        if (dao.countAllFoods() > 0) return@withContext

        val raw = context.assets.open("curated_foods.json").bufferedReader().use { it.readText() }
        val items = json.decodeFromString<List<CuratedFoodDto>>(raw)
        val now = System.currentTimeMillis()
        val entities = items.map { dto ->
            FoodItemEntity(
                barcode = null,
                name = dto.name,
                brand = dto.brand,
                kcalPer100g = dto.kcal,
                proteinPer100g = dto.protein,
                carbsPer100g = dto.carbs,
                fatPer100g = dto.fat,
                fiberPer100g = dto.fiber,
                servingSizeGrams = dto.servingG,
                servingLabel = dto.servingLabel,
                source = "CURATED",
                isVerifiedPantry = false,
                updatedAtEpochMs = now
            )
        }
        dao.insertFoodsIgnore(entities)
    }
}
