package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog

enum class CoffeeCategory(
    val id: String,
    val titleEn: String,
    val titleIt: String,
    val shortEn: String,
    val shortIt: String,
    val badgeColorHex: Long
) {
    CAFFE_GRANI("CAFFE_GRANI", "Coffee Beans", "Caffè in grani", "Beans", "Grani", 0xFF6D4C41),
    DECAFFEINATO("DECAFFEINATO", "Decaf", "Decaffeinato", "Decaf", "Decaf", 0xFF5D4037),
    ORZO("ORZO", "Barley (Orzo)", "Orzo", "Orzo", "Orzo", 0xFF8D6E63),
    GINSENG("GINSENG", "Ginseng", "Ginseng", "Ginseng", "Ginseng", 0xFFC67C2E),
    CIOCCOLATE("CIOCCOLATE", "Hot Chocolate", "Cioccolate", "Cocoa", "Cioccolata", 0xFF4E342E),
    ALTRE_BEVANDE("ALTRE_BEVANDE", "Other Drinks", "Altre Bevande", "Other", "Altre", 0xFF2E7D32);

    fun localizedTitle(isItalian: Boolean): String = if (isItalian) titleIt else titleEn
    fun localizedShort(isItalian: Boolean): String = if (isItalian) shortIt else shortEn

    companion object {
        fun fromId(id: String?): CoffeeCategory? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

enum class SugarLevel(
    val kcalAdded: Double,
    val carbsAdded: Double,
    val sugarsAdded: Double,
    val labelEn: String,
    val labelIt: String
) {
    NONE(0.0, 0.0, 0.0, "No sugar (0)", "Amaro (0)"),
    HALF(10.0, 2.5, 2.5, "Light (+10 kcal)", "Poco (+10 kcal)"),
    STANDARD(20.0, 5.0, 5.0, "Medium (+20 kcal)", "Medio (+20 kcal)"),
    SWEET(30.0, 7.5, 7.5, "Sweet (+30 kcal)", "Dolce (+30 kcal)");

    fun localizedLabel(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

data class CoffeeDrinkSpec(
    val id: String,
    val code: String,
    val category: CoffeeCategory,
    val name: String,
    val composition: String,
    val servingMl: Double,
    val baseKcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val sugars: Double,
    val caffeineMg: Double
) {
    /** Estimates: nearly all the fat in these drinks is milk or cocoa fat, and the salt comes with the milk. */
    val saturatedFat: Double get() = fat * 0.62
    val sodiumMg: Double get() = protein * 13.0

    fun kcalWithSugar(sugarLevel: SugarLevel): Double = baseKcal + sugarLevel.kcalAdded
}

data class CoffeeDailySummary(
    val totalCaffeineMg: Double,
    val totalCups: Int,
    val countsByCategory: Map<CoffeeCategory, Int>
)

object CoffeeCaffeineCatalog {
    const val DAILY_CAFFEINE_LIMIT_MG = 400.0

    val drinks: List<CoffeeDrinkSpec> = listOf(
        // Caffè in grani (11–20)
        CoffeeDrinkSpec("bean_11", "11", CoffeeCategory.CAFFE_GRANI, "Caffè espresso corto", "Caffè", 40.0, 3.0, 0.1, 0.5, 0.0, 0.0, 68.0),
        CoffeeDrinkSpec("bean_12", "12", CoffeeCategory.CAFFE_GRANI, "Caffè espresso lungo", "Caffè", 70.0, 4.0, 0.1, 0.6, 0.0, 0.0, 75.0),
        CoffeeDrinkSpec("bean_13", "13", CoffeeCategory.CAFFE_GRANI, "Caffè espresso macchiato", "Caffè + latte", 60.0, 18.0, 0.9, 1.4, 0.9, 1.2, 65.0),
        CoffeeDrinkSpec("bean_14", "14", CoffeeCategory.CAFFE_GRANI, "Cappuccino", "Caffè + latte", 130.0, 68.0, 3.2, 5.5, 3.5, 5.0, 65.0),
        CoffeeDrinkSpec("bean_15", "15", CoffeeCategory.CAFFE_GRANI, "Caffè macchiato con cioccolato", "Caffè + latte + cioccolato", 80.0, 48.0, 1.5, 6.2, 1.8, 5.2, 68.0),
        CoffeeDrinkSpec("bean_16", "16", CoffeeCategory.CAFFE_GRANI, "Cappciocc", "Caffè + latte + cioccolato", 140.0, 98.0, 3.4, 12.0, 3.9, 10.5, 70.0),
        CoffeeDrinkSpec("bean_17", "17", CoffeeCategory.CAFFE_GRANI, "Caffè espresso corto \"Goloso\"", "Caffè + cioccolato", 55.0, 35.0, 0.8, 5.0, 1.2, 4.2, 72.0),
        CoffeeDrinkSpec("bean_18", "18", CoffeeCategory.CAFFE_GRANI, "Caffè espresso lungo \"Goloso\"", "Caffè + cioccolato", 85.0, 42.0, 1.0, 6.0, 1.4, 5.0, 78.0),
        CoffeeDrinkSpec("bean_19", "19", CoffeeCategory.CAFFE_GRANI, "Caffè macchiato \"Goloso\"", "Caffè + latte + cioccolato", 95.0, 65.0, 1.8, 8.5, 2.4, 7.2, 72.0),
        CoffeeDrinkSpec("bean_20", "20", CoffeeCategory.CAFFE_GRANI, "Cappuccino \"Goloso\"", "Caffè + latte + cioccolato", 150.0, 112.0, 3.8, 13.8, 4.4, 11.8, 72.0),

        // Decaffeinato (51–56)
        CoffeeDrinkSpec("decaf_51", "51", CoffeeCategory.DECAFFEINATO, "Caffè espresso (Decaf)", "Decaffeinato", 40.0, 3.0, 0.1, 0.5, 0.0, 0.0, 3.0),
        CoffeeDrinkSpec("decaf_52", "52", CoffeeCategory.DECAFFEINATO, "Caffè lungo (Decaf)", "Decaffeinato", 70.0, 4.0, 0.1, 0.6, 0.0, 0.0, 4.0),
        CoffeeDrinkSpec("decaf_53", "53", CoffeeCategory.DECAFFEINATO, "Caffè macchiato (Decaf)", "Decaf + latte", 60.0, 18.0, 0.9, 1.4, 0.9, 1.2, 3.0),
        CoffeeDrinkSpec("decaf_54", "54", CoffeeCategory.DECAFFEINATO, "Cappuccino (Decaf)", "Decaf + latte", 130.0, 68.0, 3.2, 5.5, 3.5, 5.0, 3.0),
        CoffeeDrinkSpec("decaf_55", "55", CoffeeCategory.DECAFFEINATO, "Caffè macchiato con cacao (Decaf)", "Decaf + latte + cacao", 80.0, 48.0, 1.5, 6.2, 1.8, 5.2, 6.0),
        CoffeeDrinkSpec("decaf_56", "56", CoffeeCategory.DECAFFEINATO, "Cappuccino con cacao (Decaf)", "Decaf + latte + cacao", 140.0, 98.0, 3.4, 12.0, 3.9, 10.5, 8.0),

        // Orzo (41–46)
        CoffeeDrinkSpec("orzo_41", "41", CoffeeCategory.ORZO, "Orzo corto", "Orzo", 45.0, 10.0, 0.2, 2.2, 0.0, 0.3, 0.0),
        CoffeeDrinkSpec("orzo_42", "42", CoffeeCategory.ORZO, "Orzo lungo", "Orzo", 80.0, 15.0, 0.3, 3.4, 0.0, 0.4, 0.0),
        CoffeeDrinkSpec("orzo_43", "43", CoffeeCategory.ORZO, "Orzo macchiato", "Orzo + latte", 70.0, 28.0, 1.0, 4.0, 0.9, 1.5, 0.0),
        CoffeeDrinkSpec("orzo_44", "44", CoffeeCategory.ORZO, "Orzo cappuccino", "Orzo + latte", 135.0, 76.0, 3.3, 8.2, 3.4, 5.4, 0.0),
        CoffeeDrinkSpec("orzo_45", "45", CoffeeCategory.ORZO, "Orzo macchiato con cioccolato", "Orzo + latte + cioccolato", 85.0, 55.0, 1.6, 8.5, 1.7, 5.6, 3.0),
        CoffeeDrinkSpec("orzo_46", "46", CoffeeCategory.ORZO, "Orzo cappciocc", "Orzo + latte + cioccolato", 145.0, 105.0, 3.5, 14.2, 3.8, 10.8, 5.0),

        // Ginseng (same 6 variants)
        CoffeeDrinkSpec("ginseng_1", "G1", CoffeeCategory.GINSENG, "Ginseng corto", "Ginseng", 50.0, 35.0, 0.8, 6.2, 0.8, 4.8, 25.0),
        CoffeeDrinkSpec("ginseng_2", "G2", CoffeeCategory.GINSENG, "Ginseng lungo", "Ginseng", 85.0, 48.0, 1.0, 8.5, 1.1, 6.5, 30.0),
        CoffeeDrinkSpec("ginseng_3", "G3", CoffeeCategory.GINSENG, "Ginseng macchiato", "Ginseng + latte", 75.0, 55.0, 1.6, 8.8, 1.5, 6.8, 28.0),
        CoffeeDrinkSpec("ginseng_4", "G4", CoffeeCategory.GINSENG, "Ginseng cappuccino", "Ginseng + latte", 140.0, 95.0, 3.6, 12.2, 3.6, 9.4, 30.0),
        CoffeeDrinkSpec("ginseng_5", "G5", CoffeeCategory.GINSENG, "Ginseng macchiato con cioccolato", "Ginseng + latte + cioccolato", 90.0, 78.0, 2.0, 12.6, 2.2, 10.0, 32.0),
        CoffeeDrinkSpec("ginseng_6", "G6", CoffeeCategory.GINSENG, "Ginseng cappciocc", "Ginseng + latte + cioccolato", 150.0, 122.0, 4.0, 17.4, 4.1, 14.0, 35.0),

        // Cioccolate (38–39)
        CoffeeDrinkSpec("choc_38", "38", CoffeeCategory.CIOCCOLATE, "Cioccolata", "Cioccolato", 130.0, 125.0, 3.2, 19.5, 3.6, 16.0, 8.0),
        CoffeeDrinkSpec("choc_39", "39", CoffeeCategory.CIOCCOLATE, "Ciolat", "Cioccolato + latte", 135.0, 112.0, 3.6, 16.5, 3.4, 14.0, 6.0),

        // Altre Bevande (37, 47)
        CoffeeDrinkSpec("other_37", "37", CoffeeCategory.ALTRE_BEVANDE, "Latte caldo", "Latte", 130.0, 64.0, 4.2, 6.2, 2.4, 6.2, 0.0),
        CoffeeDrinkSpec("other_47", "47", CoffeeCategory.ALTRE_BEVANDE, "Tè al limone", "Tè al limone", 140.0, 52.0, 0.0, 13.0, 0.0, 12.0, 20.0)
    )

    fun drinksForCategory(category: CoffeeCategory): List<CoffeeDrinkSpec> =
        drinks.filter { it.category == category }

    fun findById(id: String): CoffeeDrinkSpec? =
        drinks.firstOrNull { it.id == id }

    fun summarizeTodayCoffeeLogs(logs: List<FoodLogEntity>): CoffeeDailySummary {
        var caffeineTotal = 0.0
        var totalCups = 0
        val counts = linkedMapOf<CoffeeCategory, Int>()

        for (log in logs) {
            val extra = NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson)
            val caf = extra["caffeine_mg"] ?: 0.0
            if (caf > 0.0) {
                caffeineTotal += caf
            }
            if (log.entryOrigin.startsWith("COFFEE:")) {
                val catId = log.entryOrigin.removePrefix("COFFEE:")
                val cat = CoffeeCategory.fromId(catId)
                totalCups += 1
                if (cat != null) {
                    counts[cat] = (counts[cat] ?: 0) + 1
                }
            } else if (caf > 0.0) {
                totalCups += 1
                val inferred = CaffeineEstimator.estimate(log.name, log.grams, log.unit)?.category
                if (inferred != null) {
                    counts[inferred] = (counts[inferred] ?: 0) + 1
                }
            }
        }
        return CoffeeDailySummary(
            totalCaffeineMg = caffeineTotal,
            totalCups = totalCups,
            countsByCategory = counts
        )
    }
}
