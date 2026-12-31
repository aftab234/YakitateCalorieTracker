package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity

/** Builds the new rows for "Copy to…": one entry or a whole AI meal group, to any day, meal and time. */
object LogCopier {

    /**
     * Scales a diary entry's consumed amount and nutrients proportionally by [scale] while keeping
     * its `1×` serving definition ([FoodLogEntity.servingSizeGrams]) and [FoodLogEntity.unit] intact.
     * Explicit `0.0` keys in `extraNutrientsJson` stay `0.0` so known-zero nutrients remain known.
     */
    fun scaleLog(log: FoodLogEntity, scale: Double): FoodLogEntity {
        val factor = scale.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        if (kotlin.math.abs(factor - 1.0) < 1e-9) return log
        val extras = NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson)
        val scaledExtras = if (extras.isEmpty()) {
            log.extraNutrientsJson
        } else {
            NutrientCatalog.encodeNutrientMap(NutrientCatalog.scaleNutrientMap(extras, factor))
        }
        return log.copy(
            grams = log.grams * factor,
            kcal = log.kcal * factor,
            protein = log.protein * factor,
            carbs = log.carbs * factor,
            fat = log.fat * factor,
            fiber = log.fiber * factor,
            sugars = log.sugars * factor,
            saturatedFat = log.saturatedFat * factor,
            salt = log.salt * factor,
            sodiumMg = log.sodiumMg * factor,
            extraNutrientsJson = scaledExtras
        )
    }

    /**
     * Copies of [logs] on [dateIso] under [mealSlot] at [loggedAtEpochMs], optionally scaled by [scale].
     *
     * Each copy keeps its source (so a copied coffee still counts toward caffeine), minus any
     * half-way check mark, so the copy can be checked again. Copying several
     * entries keeps them together as one new group (titled [groupTitle] when given) with a fresh id,
     * so the copy and the original stay independent; a single copied entry stands alone.
     */
    fun copiesOf(
        logs: List<FoodLogEntity>,
        dateIso: String,
        mealSlot: String,
        loggedAtEpochMs: Long,
        groupTitle: String? = null,
        newGroupId: () -> String = { "grp_${java.util.UUID.randomUUID().toString().take(8)}" },
        scale: Double = 1.0
    ): List<FoodLogEntity> {
        if (logs.isEmpty()) return emptyList()
        val groupId = if (logs.size > 1) newGroupId() else null
        return logs.map { raw ->
            scaleLog(raw, scale).copy(
                id = 0,
                dateIso = dateIso,
                mealSlot = mealSlot,
                loggedAtEpochMs = loggedAtEpochMs,
                entryOrigin = HalfwayCheck.unmarkedOrigin(raw.entryOrigin),
                mealGroupId = groupId,
                mealGroupTitle = if (groupId != null) (groupTitle ?: raw.mealGroupTitle) else null
            )
        }
    }

    /**
     * Copies of a whole meal (everything under one meal slot) on [dateIso] under [mealSlot] at
     * [loggedAtEpochMs], optionally scaled by [scale]. Its layout is kept: each AI meal group comes
     * across as its own group with a fresh id, and separate entries stay separate.
     */
    fun copiesOfMeal(
        logs: List<FoodLogEntity>,
        dateIso: String,
        mealSlot: String,
        loggedAtEpochMs: Long,
        newGroupId: () -> String = { "grp_${java.util.UUID.randomUUID().toString().take(8)}" },
        scale: Double = 1.0
    ): List<FoodLogEntity> {
        val freshIds = logs
            .mapNotNull { it.mealGroupId?.takeIf(String::isNotBlank) }
            .distinct()
            .associateWith { newGroupId() }
        return logs.map { raw ->
            val groupId = raw.mealGroupId?.let { freshIds[it] }
            scaleLog(raw, scale).copy(
                id = 0,
                dateIso = dateIso,
                mealSlot = mealSlot,
                loggedAtEpochMs = loggedAtEpochMs,
                entryOrigin = HalfwayCheck.unmarkedOrigin(raw.entryOrigin),
                mealGroupId = groupId,
                mealGroupTitle = if (groupId != null) raw.mealGroupTitle else null
            )
        }
    }
}
