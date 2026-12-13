package com.aftab234.yakitate.data.importer

import android.content.Context
import android.net.Uri
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.YakitateDao
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

data class BitePalImportResult(
    val importedLogs: Int,
    val skippedDuplicates: Int,
    val skippedMalformed: Int,
    val addedPantryFoods: Int
)

class BitePalImporter(
    private val context: Context,
    private val dao: YakitateDao
) {
    suspend fun importFromUri(uri: Uri): BitePalImportResult = withContext(Dispatchers.IO) {
        val parseSummary = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitePalCsvParser.parse(stream)
        } ?: error("Unable to open selected CSV file")

        val existingOrigins = dao.getBitePalEntryOrigins().toHashSet()
        val existingFoodKeys = dao.getAllFoodNames()
            .map { normalizeName(it) }
            .toHashSet()

        val newLogs = ArrayList<FoodLogEntity>(parseSummary.entries.size)
        val newPantryFoods = ArrayList<FoodItemEntity>()
        var duplicates = 0

        for (entry in parseSummary.entries) {
            val originKey = BitePalCsvParser.originKey(entry.dishId)
            if (!existingOrigins.add(originKey)) {
                duplicates++
                continue
            }

            newLogs += FoodLogEntity(
                dateIso = entry.dateIso,
                mealSlot = entry.mealSlot.name,
                foodItemId = null,
                name = entry.title,
                grams = entry.totalGrams,
                kcal = entry.calories,
                protein = entry.proteinsG,
                carbs = entry.carbsG,
                fat = entry.fatsG,
                fiber = entry.fiberG,
                sugars = entry.sugarsG,
                saturatedFat = entry.saturatedFatG,
                salt = entry.saltG,
                sodiumMg = entry.sodiumMg,
                extraNutrientsJson = NutrientCatalog.encodeNutrientMap(entry.extraNutrients),
                loggedAtEpochMs = entry.loggedAtEpochMs,
                entryOrigin = originKey
            )

            // Save uniquely named packaged LABEL items into the local Pantry for quick reuse.
            if (entry.logType == "LABEL" && entry.calories > 0.0 && entry.totalGrams > 0.0) {
                val key = normalizeName(entry.title)
                if (key.isNotEmpty() && existingFoodKeys.add(key)) {
                    val factor = 100.0 / entry.totalGrams
                    newPantryFoods += FoodItemEntity(
                        name = entry.title,
                        brand = entry.brand.ifBlank { "External Import" },
                        kcalPer100g = round1(entry.calories * factor),
                        proteinPer100g = round1(entry.proteinsG * factor),
                        carbsPer100g = round1(entry.carbsG * factor),
                        fatPer100g = round1(entry.fatsG * factor),
                        fiberPer100g = round1(entry.fiberG * factor),
                        sugarsPer100g = round1(entry.sugarsG * factor),
                        saturatedFatPer100g = round1(entry.saturatedFatG * factor),
                        saltPer100g = round1(entry.saltG * factor),
                        sodiumMgPer100g = round1(entry.sodiumMg * factor),
                        extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                            NutrientCatalog.scaleNutrientMap(entry.extraNutrients, factor)
                        ),
                        servingSizeGrams = round1(entry.totalGrams),
                        servingLabel = "${entry.totalGrams.roundToInt()} g",
                        source = "EXTERNAL_IMPORT",
                        isVerifiedPantry = false
                    )
                }
            }
        }

        if (newLogs.isNotEmpty()) {
            newLogs.chunked(250).forEach { batch ->
                dao.insertLogs(batch)
            }
        }
        if (newPantryFoods.isNotEmpty()) {
            dao.insertFoodsIgnore(newPantryFoods)
        }

        BitePalImportResult(
            importedLogs = newLogs.size,
            skippedDuplicates = duplicates,
            skippedMalformed = parseSummary.skippedMalformedRows,
            addedPantryFoods = newPantryFoods.size
        )
    }

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase(Locale.US)

    private fun round1(value: Double): Double =
        (value * 10.0).roundToInt() / 10.0
}
