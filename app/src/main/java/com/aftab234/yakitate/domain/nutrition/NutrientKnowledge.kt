package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity

/** A day's (or a food's) amount of one nutrient, and how many entries don't say how much they have. */
data class NutrientTotal(
    val key: String,
    val amount: Double,
    val unknownEntries: Int,
    val totalEntries: Int
) {
    val isComplete: Boolean get() = unknownEntries == 0
    val isFullyUnknown: Boolean get() = totalEntries > 0 && unknownEntries == totalEntries
}

/**
 * Tells "0 g" from "nobody knows".
 *
 * Sugars, saturated fat and sodium are stored as plain numbers that default to 0, so a food whose
 * label was never read looks sugar-free. A 0 therefore counts as known only when
 *  - it was read or typed as 0, which is recorded as an explicit 0 in extraNutrientsJson, or
 *  - it follows from the macros: no carbs means no sugars, no fat means no saturated fat.
 * Everything saved before v1.11.0 has no such record, so its zeros honestly read as unknown.
 */
object NutrientKnowledge {
    const val KCAL = "kcal"
    const val PROTEIN = "protein_g"
    const val CARBS = "carbs_g"
    const val FAT = "fat_g"
    const val FIBER = "fiber_g"
    const val WATER = "water_ml"
    const val SUGARS = "sugars_g"
    const val SATURATED_FAT = "saturated_fat_g"
    const val SODIUM = "sodium_mg"
    const val SALT = "salt_g"
    const val CAFFEINE = "caffeine_mg"

    /** The three nutrients whose stored 0 may mean "not known". */
    val ambiguousZeroKeys: List<String> = listOf(SUGARS, SATURATED_FAT, SODIUM)

    private const val NEGLIGIBLE_G = 0.5

    /** How much of [key] this Diary entry has, or null when that isn't known. */
    fun amountOf(log: FoodLogEntity, key: String): Double? = amount(
        key = key, name = log.name,
        kcal = log.kcal, protein = log.protein, carbs = log.carbs, fat = log.fat, fiber = log.fiber,
        sugars = log.sugars, saturatedFat = log.saturatedFat, sodiumMg = log.sodiumMg, salt = log.salt,
        extras = NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson)
    )

    /** How much of [key] 100 g of this food has, or null when that isn't known. */
    fun amountPer100g(food: FoodItemEntity, key: String): Double? = amount(
        key = key, name = food.name,
        kcal = food.kcalPer100g, protein = food.proteinPer100g, carbs = food.carbsPer100g,
        fat = food.fatPer100g, fiber = food.fiberPer100g,
        sugars = food.sugarsPer100g, saturatedFat = food.saturatedFatPer100g,
        sodiumMg = food.sodiumMgPer100g, salt = food.saltPer100g,
        extras = NutrientCatalog.decodeNutrientMap(food.extraNutrientsJson)
    )

    fun total(logs: List<FoodLogEntity>, key: String): NutrientTotal {
        val amounts = logs.map { amountOf(it, key) }
        return NutrientTotal(
            key = key,
            amount = amounts.sumOf { it ?: 0.0 },
            unknownEntries = amounts.count { it == null },
            totalEntries = logs.size
        )
    }

    /** [extras] with an explicit 0 for each of [zeroKeys], so those zeros stay known. */
    fun withKnownZeros(extras: Map<String, Double>, zeroKeys: Set<String>): Map<String, Double> =
        (extras - ambiguousZeroKeys.toSet()) + zeroKeys.filter { it in ambiguousZeroKeys }.associateWith { 0.0 }

    /** The keys among sugars / saturated fat / sodium that were read as exactly 0 (null = not read). */
    fun readAsZero(sugars: Double?, saturatedFat: Double?, sodiumMg: Double?): Set<String> = buildSet {
        if (sugars == 0.0) add(SUGARS)
        if (saturatedFat == 0.0) add(SATURATED_FAT)
        if (sodiumMg == 0.0) add(SODIUM)
    }

    /** Adds up amounts, or null as soon as one of them isn't known: a partial sum would look like the whole. */
    fun sumIfAllKnown(amounts: List<Double?>): Double? =
        if (amounts.isEmpty() || amounts.any { it == null }) null else amounts.sumOf { it ?: 0.0 }

    /** [log] with these three amounts; null leaves one unknown, 0 records a real zero. */
    fun withAmounts(log: FoodLogEntity, sugars: Double?, saturatedFat: Double?, sodiumMg: Double?): FoodLogEntity = log.copy(
        sugars = sugars ?: 0.0,
        saturatedFat = saturatedFat ?: 0.0,
        sodiumMg = sodiumMg ?: 0.0,
        salt = NutrientCatalog.sodiumMgToSaltGrams(sodiumMg ?: 0.0),
        extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
            withKnownZeros(NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson), readAsZero(sugars, saturatedFat, sodiumMg))
        )
    )

    private fun amount(
        key: String,
        name: String,
        kcal: Double, protein: Double, carbs: Double, fat: Double, fiber: Double,
        sugars: Double, saturatedFat: Double, sodiumMg: Double, salt: Double,
        extras: Map<String, Double>
    ): Double? = when (key) {
        KCAL -> kcal
        PROTEIN -> protein
        CARBS -> carbs
        FAT -> fat
        FIBER -> fiber
        SUGARS -> known(sugars, explicitZero = SUGARS in extras, implied = carbs < NEGLIGIBLE_G)
        SATURATED_FAT -> known(saturatedFat, explicitZero = SATURATED_FAT in extras, implied = fat < NEGLIGIBLE_G)
        SODIUM -> sodium(sodiumMg, salt, extras)
        SALT -> sodium(sodiumMg, salt, extras)?.let { NutrientCatalog.sodiumMgToSaltGrams(it) }
        // Added sugars can't exceed total sugars, so no sugars means none added.
        "added_sugars_g" -> extras[key]
            ?: if (known(sugars, SUGARS in extras, carbs < NEGLIGIBLE_G)?.let { it < NEGLIGIBLE_G } == true) 0.0 else null
        // Labels don't list caffeine, so only something that usually has it counts as "not known".
        CAFFEINE -> extras[key] ?: if (usuallyHasCaffeine.containsMatchIn(name)) null else 0.0
        else -> extras[key]
    }

    private val usuallyHasCaffeine = Regex(
        """(?<!\p{L})(caff|coffee|espresso|cappuccin|macchiato|latte macchiato|mocha|t[eèé](?!\p{L})|tea(?!\p{L})|chai|matcha|cola(?!\p{L})|coke|pepsi|energy drink|red bull|monster|guaran|cioccolat|chocolat|cacao|cocoa|tiramis)""",
        RegexOption.IGNORE_CASE
    )

    private fun sodium(sodiumMg: Double, salt: Double, extras: Map<String, Double>): Double? = when {
        sodiumMg > 0.0 -> sodiumMg
        salt > 0.0 -> NutrientCatalog.saltGramsToSodiumMg(salt)
        SODIUM in extras -> 0.0
        else -> null
    }

    private fun known(value: Double, explicitZero: Boolean, implied: Boolean): Double? =
        if (value > 0.0 || explicitZero || implied) value.coerceAtLeast(0.0) else null
}
