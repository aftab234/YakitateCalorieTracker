package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity

/** Turns a food's per-100 g values into a Diary entry for a given amount. */
object FoodLogBuilder {

    fun fromFood(
        food: FoodItemEntity,
        grams: Double,
        dateIso: String,
        mealSlot: String,
        origin: String,
        loggedAtEpochMs: Long
    ): FoodLogEntity {
        val ratio = grams.coerceAtLeast(0.0) / 100.0
        val sodiumMgPer100g = when {
            food.sodiumMgPer100g > 0.0 -> food.sodiumMgPer100g
            food.saltPer100g > 0.0 -> NutrientCatalog.saltGramsToSodiumMg(food.saltPer100g)
            else -> 0.0
        }
        val saltPer100g = when {
            food.saltPer100g > 0.0 -> food.saltPer100g
            food.sodiumMgPer100g > 0.0 -> NutrientCatalog.sodiumMgToSaltGrams(food.sodiumMgPer100g)
            else -> 0.0
        }
        val extraJson = NutrientCatalog.encodeNutrientMap(
            NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(food.extraNutrientsJson), ratio)
        )
        val resolvedUnit = if (food.unit.equals(MeasurementUnit.ML, ignoreCase = true)) {
            MeasurementUnit.ML
        } else {
            MeasurementUnit.inferFromLabelOrName(food.servingLabel, food.name, mealSlot, origin)
        }
        val baseServing = food.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
        return FoodLogEntity(
            dateIso = dateIso,
            mealSlot = mealSlot,
            foodItemId = food.id.takeIf { it > 0L },
            name = EntryRenamer.loggedFoodName(food.name, food.brand),
            grams = grams,
            kcal = food.kcalPer100g * ratio,
            protein = food.proteinPer100g * ratio,
            carbs = food.carbsPer100g * ratio,
            fat = food.fatPer100g * ratio,
            fiber = food.fiberPer100g * ratio,
            sugars = food.sugarsPer100g * ratio,
            saturatedFat = food.saturatedFatPer100g * ratio,
            salt = saltPer100g * ratio,
            sodiumMg = sodiumMgPer100g * ratio,
            extraNutrientsJson = extraJson,
            loggedAtEpochMs = loggedAtEpochMs,
            entryOrigin = origin,
            unit = resolvedUnit,
            servingSizeGrams = baseServing
        )
    }

    /**
     * [log] recalculated from [food]'s (re-verified) values: same entry, day, meal, time, group and
     * source; amount [grams] (its own amount unless given).
     */
    fun recalculated(log: FoodLogEntity, food: FoodItemEntity, grams: Double = log.grams): FoodLogEntity =
        fromFood(food, grams, log.dateIso, log.mealSlot, log.entryOrigin, log.loggedAtEpochMs).copy(
            id = log.id,
            mealGroupId = log.mealGroupId,
            mealGroupTitle = log.mealGroupTitle,
            unit = if (food.unit.equals(MeasurementUnit.ML, ignoreCase = true)) MeasurementUnit.ML else log.unit,
            servingSizeGrams = food.servingSizeGrams.takeIf { it > 0.0 } ?: log.servingSizeGrams
        )
}
