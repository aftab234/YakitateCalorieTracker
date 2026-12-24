package com.aftab234.yakitate.domain.nutrition

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

enum class NutrientCategory(val label: String) {
    HEART_FATS("Heart & Fats"),
    MINERALS("Electrolytes & Minerals"),
    VITAMINS("Vitamins"),
    OTHER("Other Health")
}

enum class NutrientUnit(val symbol: String) {
    G("g"),
    MG("mg"),
    UG("µg")
}

data class NutrientSpec(
    val key: String,
    val label: String,
    val unit: NutrientUnit,
    val category: NutrientCategory,
    val dailyReference: Double? = null,
    val isUpperLimit: Boolean = false,
    val aliases: List<String>,
    val offKey: String? = null
)

object NutrientCatalog {
    private val json = Json { ignoreUnknownKeys = true }

    val allSpecs: List<NutrientSpec> = listOf(
        // Heart & Fats
        NutrientSpec(
            key = "sugars_g",
            label = "Sugars",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 50.0,
            isUpperLimit = true,
            aliases = listOf("di cui zuccheri", "zuccheri", "total sugars", "of which sugars", "sugars", "sugar"),
            offKey = "sugars"
        ),
        NutrientSpec(
            key = "added_sugars_g",
            label = "Added Sugars",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 25.0,
            isUpperLimit = true,
            aliases = listOf("zuccheri aggiunti", "added sugars", "added sugar", "incl. added sugars"),
            offKey = "added-sugars"
        ),
        NutrientSpec(
            key = "saturated_fat_g",
            label = "Saturated Fat",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 20.0,
            isUpperLimit = true,
            aliases = listOf("di cui acidi grassi saturi", "acidi grassi saturi", "saturi", "saturated fat", "of which saturates", "saturates"),
            offKey = "saturated-fat"
        ),
        NutrientSpec(
            key = "trans_fat_g",
            label = "Trans Fat",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 2.0,
            isUpperLimit = true,
            aliases = listOf("acidi grassi trans", "grassi trans", "trans fat", "trans-fat"),
            offKey = "trans-fat"
        ),
        NutrientSpec(
            key = "monounsaturated_fat_g",
            label = "Monounsaturated Fat",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            aliases = listOf("acidi grassi monoinsaturi", "monoinsaturi", "monounsaturated fat", "monounsaturated"),
            offKey = "monounsaturated-fat"
        ),
        NutrientSpec(
            key = "polyunsaturated_fat_g",
            label = "Polyunsaturated Fat",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            aliases = listOf("acidi grassi polinsaturi", "polinsaturi", "polyunsaturated fat", "polyunsaturated"),
            offKey = "polyunsaturated-fat"
        ),
        NutrientSpec(
            key = "omega3_g",
            label = "Omega-3",
            unit = NutrientUnit.G,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 1.6,
            aliases = listOf("acidi grassi omega 3", "omega-3 fatty acids", "omega-3", "omega 3"),
            offKey = "omega-3-fat"
        ),
        NutrientSpec(
            key = "cholesterol_mg",
            label = "Cholesterol",
            unit = NutrientUnit.MG,
            category = NutrientCategory.HEART_FATS,
            dailyReference = 300.0,
            isUpperLimit = true,
            aliases = listOf("colesterolo", "cholesterol"),
            offKey = "cholesterol"
        ),

        // Electrolytes & Minerals (Sodium prominently tracked!)
        NutrientSpec(
            key = "sodium_mg",
            label = "Sodium",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 2300.0,
            isUpperLimit = true,
            aliases = listOf("sodio", "sodium", "na "),
            offKey = "sodium"
        ),
        NutrientSpec(
            key = "salt_g",
            label = "Salt",
            unit = NutrientUnit.G,
            category = NutrientCategory.MINERALS,
            dailyReference = 5.8,
            isUpperLimit = true,
            aliases = listOf("sale", "salt"),
            offKey = "salt"
        ),
        NutrientSpec(
            key = "potassium_mg",
            label = "Potassium",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 3500.0,
            aliases = listOf("potassio", "potassium"),
            offKey = "potassium"
        ),
        NutrientSpec(
            key = "calcium_mg",
            label = "Calcium",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 1000.0,
            aliases = listOf("calcio", "calcium"),
            offKey = "calcium"
        ),
        NutrientSpec(
            key = "iron_mg",
            label = "Iron",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 14.0,
            aliases = listOf("ferro", "iron"),
            offKey = "iron"
        ),
        NutrientSpec(
            key = "magnesium_mg",
            label = "Magnesium",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 375.0,
            aliases = listOf("magnesio", "magnesium"),
            offKey = "magnesium"
        ),
        NutrientSpec(
            key = "zinc_mg",
            label = "Zinc",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 10.0,
            aliases = listOf("zinco", "zinc"),
            offKey = "zinc"
        ),
        NutrientSpec(
            key = "phosphorus_mg",
            label = "Phosphorus",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 700.0,
            aliases = listOf("fosforo", "phosphorus"),
            offKey = "phosphorus"
        ),
        NutrientSpec(
            key = "iodine_ug",
            label = "Iodine",
            unit = NutrientUnit.UG,
            category = NutrientCategory.MINERALS,
            dailyReference = 150.0,
            aliases = listOf("iodio", "iodine"),
            offKey = "iodine"
        ),
        NutrientSpec(
            key = "selenium_ug",
            label = "Selenium",
            unit = NutrientUnit.UG,
            category = NutrientCategory.MINERALS,
            dailyReference = 55.0,
            aliases = listOf("selenio", "selenium"),
            offKey = "selenium"
        ),
        NutrientSpec(
            key = "copper_mg",
            label = "Copper",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 1.0,
            aliases = listOf("rame", "copper"),
            offKey = "copper"
        ),
        NutrientSpec(
            key = "manganese_mg",
            label = "Manganese",
            unit = NutrientUnit.MG,
            category = NutrientCategory.MINERALS,
            dailyReference = 2.0,
            aliases = listOf("manganese"),
            offKey = "manganese"
        ),

        // Vitamins (order B12 before B1 so alias scan matches B12 first!)
        NutrientSpec(
            key = "vitamin_b12_ug",
            label = "Vitamin B12",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 2.5,
            aliases = listOf("vitamina b12", "vitamina b-12", "vitamin b12", "vitamin b-12", "vit b12", "vit. b12", "cobalamin", "cianocobalamina"),
            offKey = "vitamin-b12"
        ),
        NutrientSpec(
            key = "vitamin_b1_mg",
            label = "Vitamin B1 (Thiamin)",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 1.1,
            aliases = listOf("vitamina b1", "vitamina b-1", "vitamin b1", "vitamin b-1", "vit b1", "vit. b1", "tiamina", "thiamin", "thiamine"),
            offKey = "vitamin-b1"
        ),
        NutrientSpec(
            key = "vitamin_b2_mg",
            label = "Vitamin B2 (Riboflavin)",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 1.4,
            aliases = listOf("vitamina b2", "vitamina b-2", "vitamin b2", "vitamin b-2", "vit b2", "vit. b2", "riboflavina", "riboflavin"),
            offKey = "vitamin-b2"
        ),
        NutrientSpec(
            key = "vitamin_b3_mg",
            label = "Vitamin B3 (Niacin)",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 16.0,
            aliases = listOf("vitamina b3", "vitamina pp", "vitamin b3", "vit b3", "vit. b3", "niacina", "niacin"),
            offKey = "vitamin-pp"
        ),
        NutrientSpec(
            key = "vitamin_b5_mg",
            label = "Vitamin B5 (Pantothenic)",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 6.0,
            aliases = listOf("vitamina b5", "vitamin b5", "vit b5", "vit. b5", "acido pantotenico", "pantothenic acid"),
            offKey = "pantothenic-acid"
        ),
        NutrientSpec(
            key = "vitamin_b6_mg",
            label = "Vitamin B6",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 1.4,
            aliases = listOf("vitamina b6", "vitamina b-6", "vitamin b6", "vitamin b-6", "vit b6", "vit. b6", "piridossina", "pyridoxine"),
            offKey = "vitamin-b6"
        ),
        NutrientSpec(
            key = "vitamin_b7_ug",
            label = "Biotin (B7)",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 50.0,
            aliases = listOf("vitamina b7", "vitamina b8", "vitamina h", "vitamin b7", "biotina", "biotin"),
            offKey = "biotin"
        ),
        NutrientSpec(
            key = "vitamin_b9_ug",
            label = "Folate (B9)",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 200.0,
            aliases = listOf("vitamina b9", "acido folico", "folati", "folato", "folic acid", "folate", "vitamin b9"),
            offKey = "vitamin-b9"
        ),
        NutrientSpec(
            key = "vitamin_a_ug",
            label = "Vitamin A",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 800.0,
            aliases = listOf("vitamina a", "vitamin a", "vit a", "vit. a", "retinolo", "retinol"),
            offKey = "vitamin-a"
        ),
        NutrientSpec(
            key = "vitamin_c_mg",
            label = "Vitamin C",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 80.0,
            aliases = listOf("vitamina c", "vitamin c", "vit c", "vit. c", "acido ascorbico", "ascorbic acid"),
            offKey = "vitamin-c"
        ),
        NutrientSpec(
            key = "vitamin_d_ug",
            label = "Vitamin D",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 15.0,
            aliases = listOf("vitamina d3", "vitamina d2", "vitamina d", "vitamin d3", "vitamin d2", "vitamin d", "vit d", "vit. d"),
            offKey = "vitamin-d"
        ),
        NutrientSpec(
            key = "vitamin_e_mg",
            label = "Vitamin E",
            unit = NutrientUnit.MG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 12.0,
            aliases = listOf("vitamina e", "vitamin e", "vit e", "vit. e", "tocoferolo"),
            offKey = "vitamin-e"
        ),
        NutrientSpec(
            key = "vitamin_k_ug",
            label = "Vitamin K",
            unit = NutrientUnit.UG,
            category = NutrientCategory.VITAMINS,
            dailyReference = 75.0,
            aliases = listOf("vitamina k2", "vitamina k1", "vitamina k", "vitamin k2", "vitamin k1", "vitamin k", "vit k", "vit. k"),
            offKey = "vitamin-k"
        ),

        // Other Health
        NutrientSpec(
            key = "caffeine_mg",
            label = "Caffeine",
            unit = NutrientUnit.MG,
            category = NutrientCategory.OTHER,
            dailyReference = 400.0,
            isUpperLimit = true,
            aliases = listOf("caffeina", "caffeine"),
            offKey = "caffeine"
        )
    )

    val byKey: Map<String, NutrientSpec> = allSpecs.associateBy { it.key }

    // Extra tracked keys (excludes fields already promoted to top-level Entity columns)
    val dedicatedColumnKeys = setOf("sugars_g", "saturated_fat_g", "salt_g", "sodium_mg")
    val micronutrientSpecs: List<NutrientSpec> = allSpecs.filter { it.key !in dedicatedColumnKeys }

    fun saltGramsToSodiumMg(saltGrams: Double): Double = saltGrams * 400.0

    fun sodiumMgToSaltGrams(sodiumMg: Double): Double = sodiumMg / 400.0

    /**
     * Sodium in mg from a value given as grams (an AI's "sodium" field). More than 40 g of sodium
     * (per 100 g or per portion) is impossible (pure salt is 39.3 g sodium per 100 g), so such a
     * value was already in mg and is not multiplied by 1000 again.
     */
    fun sodiumGramsFieldToMg(value: Double): Double = if (value > 40.0) value else value * 1_000.0

    /** Salt in grams from a value given as grams: above 100 g it can only have been mg. */
    fun saltGramsFieldToGrams(value: Double): Double = if (value > 100.0) value / 1_000.0 else value

    fun convertUnit(value: Double, from: NutrientUnit, to: NutrientUnit): Double {
        if (from == to) return value
        val inGrams = when (from) {
            NutrientUnit.G -> value
            NutrientUnit.MG -> value / 1_000.0
            NutrientUnit.UG -> value / 1_000_000.0
        }
        return when (to) {
            NutrientUnit.G -> inGrams
            NutrientUnit.MG -> inGrams * 1_000.0
            NutrientUnit.UG -> inGrams * 1_000_000.0
        }
    }

    fun decodeNutrientMap(rawJson: String?): Map<String, Double> {
        val text = rawJson?.trim().orEmpty()
        if (text.isEmpty() || text == "{}" || text == "null") return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, Double>>(text)
                .filterValues { it.isFinite() && it >= 0.0 }
        }.getOrDefault(emptyMap())
    }

    fun encodeNutrientMap(map: Map<String, Double>): String {
        // A 0 is kept only for sugars, saturated fat and sodium, where it means "really none" (see
        // [NutrientKnowledge]); without it, those columns' 0 means "not known".
        val clean = map.filter { (key, v) -> v.isFinite() && (v > 0.0 || (v == 0.0 && key in dedicatedColumnKeys)) }
        if (clean.isEmpty()) return "{}"
        return json.encodeToString(clean)
    }

    fun scaleNutrientMap(map: Map<String, Double>, factor: Double): Map<String, Double> {
        if (map.isEmpty() || factor <= 0.0) return emptyMap()
        return map.mapValues { (_, v) -> v * factor }
    }

    fun mergeNutrientMaps(maps: List<Map<String, Double>>): Map<String, Double> {
        if (maps.isEmpty()) return emptyMap()
        val totals = linkedMapOf<String, Double>()
        for (m in maps) {
            for ((k, v) in m) {
                if (v.isFinite() && v > 0.0) {
                    totals[k] = (totals[k] ?: 0.0) + v
                }
            }
        }
        return totals
    }

    fun formatAmount(value: Double, unit: NutrientUnit): String {
        val formatted = when {
            value >= 100.0 -> value.roundToInt().toString()
            value >= 10.0 -> String.format("%.1f", value)
            value >= 1.0 -> String.format("%.1f", value)
            else -> String.format("%.2f", value)
        }
        return "$formatted ${unit.symbol}"
    }
}
