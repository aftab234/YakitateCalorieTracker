package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity
import kotlin.math.abs
import kotlin.math.round

enum class MajorNutrientKey {
    KCAL,
    PROTEIN,
    CARBS,
    FAT,
    FIBER,
    SUGARS,
    SATURATED_FAT,
    SODIUM_MG
}

data class MajorNutrientsPer100g(
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sodiumMg: Double,
    val sugars: Double = 0.0,
    val saturatedFat: Double = 0.0,
    /** Nutrients that are genuinely known to be 0 (never flagged as missing). */
    val knownZeroKeys: Set<MajorNutrientKey> = emptySet()
)

data class ExtrapolatedField(
    val key: MajorNutrientKey,
    val currentValue: Double,
    val proposedValue: Double,
    val reasonEn: String,
    val reasonIt: String
)

data class ExtrapolationProposal(
    val fields: List<ExtrapolatedField>,
    val sourceLabelEn: String,
    val sourceLabelIt: String
)

/**
 * Estimates missing major nutrients per 100g (Calories, P/C/F, Fiber, Sodium) using:
 * 1) Atwater energy algebra when kcal or a single macro is missing,
 * 2) Nearest curated/verified pantry neighbor lookup for fiber & sodium, and
 * 3) Safe food-category baseline priors when no pantry neighbor matches.
 */
object NutrientExtrapolator {

    private val zeroFiberTerms = listOf(
        "chicken", "pollo", "beef", "manzo", "pork", "maiale", "turkey", "tacchino",
        "fish", "pesce", "salmon", "salmone", "tuna", "tonno", "trout", "trota",
        "persico", "merluzzo", "egg", "uova", "uovo", "oil", "olio", "butter", "burro",
        "milk", "latte", "cheese", "formaggio", "mozzarella", "parmigiano", "feta",
        "ricotta", "yogurt", "skyr", "water", "acqua", "espresso", "coffee", "caffè",
        "caffe", "sugar", "zucchero", "honey", "miele", "mortadella", "prosciutto",
        "bresaola", "salame", "ham", "bacon", "meat", "carne", "speck", "lonza",
        "salsiccia", "sausage", "shrimp", "gamber", "whey"
    )

    private val plantFiberOverrides = listOf(
        "integrale", "whole", "oat", "avena", "legum", "ceci", "lentil", "lenticchie",
        "dal", "fagioli", "pasta", "pane", "bread", "rice", "riso", "roti", "paratha",
        "chilla", "pitha", "pizza", "focaccia", "wrap", "kebab", "falafel", "hummus",
        "veg", "verdur", "spinac", "broccol", "carot", "zucc", "fruit", "frutt",
        "mela", "banana", "berry", "mirtill", "soy", "soia", "tofu", "palak", "curry",
        "masala", "sabzi", "bharta", "sformato", "minestr", "riso", "farro", "quinoa"
    )

    private val noSodiumTerms = listOf(
        "water", "acqua", "olio", "oil", "sugar", "zucchero", "honey", "miele",
        "apple", "mela", "banana", "orange", "arancia", "strawberry", "fragola",
        "espresso", "coffee", "caffè", "caffe", "tea", "tè", "matcha"
    )

    fun isZeroFiberFood(name: String, carbsPer100g: Double): Boolean {
        val lower = name.lowercase()
        val hasPlantOverride = plantFiberOverrides.any { it in lower }
        if (!hasPlantOverride && carbsPer100g < 1.5) return true
        val hasAnimalOrOilTerm = zeroFiberTerms.any { it in lower }
        return hasAnimalOrOilTerm && !hasPlantOverride
    }

    fun detectMissingMajorKeys(name: String, current: MajorNutrientsPer100g): Set<MajorNutrientKey> = buildSet {
        if (current.kcal <= 0.0 && (current.protein > 0.0 || current.carbs > 0.0 || current.fat > 0.0)) {
            add(MajorNutrientKey.KCAL)
        }
        val missingMacros = listOfNotNull(
            MajorNutrientKey.PROTEIN.takeIf { current.protein <= 0.0 },
            MajorNutrientKey.CARBS.takeIf { current.carbs <= 0.0 },
            MajorNutrientKey.FAT.takeIf { current.fat <= 0.0 }
        )
        if (current.kcal > 25.0 && missingMacros.size == 1) {
            val knownMacroKcal = current.protein * 4.0 + current.carbs * 4.0 + current.fat * 9.0
            if (current.kcal - knownMacroKcal >= 20.0) {
                add(missingMacros.first())
            }
        }
        if (current.fiber <= 0.0 && !isZeroFiberFood(name, current.carbs)) {
            add(MajorNutrientKey.FIBER)
        }
        if (current.sugars <= 0.0 && MajorNutrientKey.SUGARS !in current.knownZeroKeys && current.carbs >= 1.5) {
            add(MajorNutrientKey.SUGARS)
        }
        if (current.saturatedFat <= 0.0 && MajorNutrientKey.SATURATED_FAT !in current.knownZeroKeys && current.fat >= 0.8) {
            add(MajorNutrientKey.SATURATED_FAT)
        }
        val lower = name.lowercase()
        val plainNoSalt = noSodiumTerms.any { it in lower } && !plantFiberOverrides.any {
            it in lower && it in listOf("pizza", "focaccia", "pane", "bread", "curry", "pasta")
        }
        if (current.sodiumMg <= 0.0 && MajorNutrientKey.SODIUM_MG !in current.knownZeroKeys && current.kcal > 15.0 && !plainNoSalt) {
            add(MajorNutrientKey.SODIUM_MG)
        }
    }

    fun proposeOffline(
        name: String,
        current: MajorNutrientsPer100g,
        referenceFoods: List<FoodItemEntity> = emptyList()
    ): ExtrapolationProposal {
        val missing = detectMissingMajorKeys(name, current)
        if (missing.isEmpty()) {
            return ExtrapolationProposal(
                fields = emptyList(),
                sourceLabelEn = "No missing major nutrients",
                sourceLabelIt = "Nessun nutriente principale mancante"
            )
        }

        val fields = mutableListOf<ExtrapolatedField>()
        val neighbor = findBestReferenceNeighbor(name, referenceFoods)

        if (MajorNutrientKey.KCAL in missing) {
            val estKcal = round1(current.protein * 4.0 + current.carbs * 4.0 + current.fat * 9.0)
            if (estKcal > 0.0) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.KCAL,
                        currentValue = current.kcal,
                        proposedValue = estKcal,
                        reasonEn = "Atwater formula (4P + 4C + 9F)",
                        reasonIt = "Formula Atwater (4P + 4C + 9G)"
                    )
                )
            }
        }

        val knownKcal = current.protein * 4.0 + current.carbs * 4.0 + current.fat * 9.0
        val remKcal = (current.kcal - knownKcal).coerceAtLeast(0.0)
        if (MajorNutrientKey.PROTEIN in missing) {
            val g = round1(remKcal / 4.0)
            if (g > 0.0) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.PROTEIN,
                        currentValue = current.protein,
                        proposedValue = g,
                        reasonEn = "Atwater remainder from calories",
                        reasonIt = "Residuo Atwater dalle calorie"
                    )
                )
            }
        }
        if (MajorNutrientKey.CARBS in missing) {
            val g = round1(remKcal / 4.0)
            if (g > 0.0) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.CARBS,
                        currentValue = current.carbs,
                        proposedValue = g,
                        reasonEn = "Atwater remainder from calories",
                        reasonIt = "Residuo Atwater dalle calorie"
                    )
                )
            }
        }
        if (MajorNutrientKey.FAT in missing) {
            val g = round1(remKcal / 9.0)
            if (g > 0.0) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.FAT,
                        currentValue = current.fat,
                        proposedValue = g,
                        reasonEn = "Atwater remainder from calories",
                        reasonIt = "Residuo Atwater dalle calorie"
                    )
                )
            }
        }

        if (MajorNutrientKey.FIBER in missing) {
            val neighborFiber = neighbor?.fiberPer100g?.takeIf { it > 0.0 }
            if (neighborFiber != null && neighbor != null) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.FIBER,
                        currentValue = current.fiber,
                        proposedValue = round1(neighborFiber),
                        reasonEn = "Matched pantry item \"${neighbor.name}\"",
                        reasonIt = "Da dispensa: \"${neighbor.name}\""
                    )
                )
            } else {
                val (catFiber, catEn, catIt) = estimateFiberFromCategory(name, current.carbs)
                if (catFiber > 0.0) {
                    fields.add(
                        ExtrapolatedField(
                            key = MajorNutrientKey.FIBER,
                            currentValue = current.fiber,
                            proposedValue = round1(catFiber),
                            reasonEn = catEn,
                            reasonIt = catIt
                        )
                    )
                }
            }
        }

        if (MajorNutrientKey.SUGARS in missing) {
            val neighborSugars = neighbor?.sugarsPer100g?.takeIf { it > 0.0 }
            if (neighborSugars != null && neighbor != null) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.SUGARS,
                        currentValue = current.sugars,
                        proposedValue = round1(neighborSugars.coerceAtMost(current.carbs)),
                        reasonEn = "Matched pantry item \"${neighbor.name}\"",
                        reasonIt = "Da dispensa: \"${neighbor.name}\""
                    )
                )
            } else {
                val (catSug, catEn, catIt) = estimateSugarsFromCategory(name, current.carbs)
                if (catSug > 0.0) {
                    fields.add(
                        ExtrapolatedField(
                            key = MajorNutrientKey.SUGARS,
                            currentValue = current.sugars,
                            proposedValue = round1(catSug),
                            reasonEn = catEn,
                            reasonIt = catIt
                        )
                    )
                }
            }
        }

        if (MajorNutrientKey.SATURATED_FAT in missing) {
            val neighborSat = neighbor?.saturatedFatPer100g?.takeIf { it > 0.0 }
            if (neighborSat != null && neighbor != null) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.SATURATED_FAT,
                        currentValue = current.saturatedFat,
                        proposedValue = round1(neighborSat.coerceAtMost(current.fat)),
                        reasonEn = "Matched pantry item \"${neighbor.name}\"",
                        reasonIt = "Da dispensa: \"${neighbor.name}\""
                    )
                )
            } else {
                val (catSat, catEn, catIt) = estimateSaturatedFatFromCategory(name, current.fat)
                if (catSat > 0.0) {
                    fields.add(
                        ExtrapolatedField(
                            key = MajorNutrientKey.SATURATED_FAT,
                            currentValue = current.saturatedFat,
                            proposedValue = round1(catSat),
                            reasonEn = catEn,
                            reasonIt = catIt
                        )
                    )
                }
            }
        }

        if (MajorNutrientKey.SODIUM_MG in missing) {
            val neighborNa = neighbor?.let {
                when {
                    it.sodiumMgPer100g > 0.0 -> it.sodiumMgPer100g
                    it.saltPer100g > 0.0 -> NutrientCatalog.saltGramsToSodiumMg(it.saltPer100g)
                    else -> null
                }
            }
            if (neighborNa != null && neighborNa > 0.0 && neighbor != null) {
                fields.add(
                    ExtrapolatedField(
                        key = MajorNutrientKey.SODIUM_MG,
                        currentValue = current.sodiumMg,
                        proposedValue = round(neighborNa),
                        reasonEn = "Matched pantry item \"${neighbor.name}\"",
                        reasonIt = "Da dispensa: \"${neighbor.name}\""
                    )
                )
            } else {
                val (catNa, catEn, catIt) = estimateSodiumFromCategory(name)
                if (catNa > 0.0) {
                    fields.add(
                        ExtrapolatedField(
                            key = MajorNutrientKey.SODIUM_MG,
                            currentValue = current.sodiumMg,
                            proposedValue = round(catNa),
                            reasonEn = catEn,
                            reasonIt = catIt
                        )
                    )
                }
            }
        }

        return ExtrapolationProposal(
            fields = fields,
            sourceLabelEn = if (neighbor != null) "Offline Atwater + Pantry Match" else "Offline Atwater + Food Category",
            sourceLabelIt = if (neighbor != null) "Atwater + Dispensa offline" else "Atwater + Categoria cibo"
        )
    }

    fun applySelected(
        current: MajorNutrientsPer100g,
        selectedFields: List<ExtrapolatedField>
    ): MajorNutrientsPer100g {
        var out = current
        selectedFields.forEach { field ->
            out = when (field.key) {
                MajorNutrientKey.KCAL -> out.copy(kcal = field.proposedValue.coerceAtLeast(0.0))
                MajorNutrientKey.PROTEIN -> out.copy(protein = field.proposedValue.coerceAtLeast(0.0))
                MajorNutrientKey.CARBS -> out.copy(carbs = field.proposedValue.coerceAtLeast(0.0))
                MajorNutrientKey.FAT -> out.copy(fat = field.proposedValue.coerceAtLeast(0.0))
                MajorNutrientKey.FIBER -> out.copy(fiber = field.proposedValue.coerceAtLeast(0.0))
                MajorNutrientKey.SUGARS -> out.copy(
                    sugars = field.proposedValue.coerceAtLeast(0.0),
                    knownZeroKeys = if (field.proposedValue == 0.0) out.knownZeroKeys + MajorNutrientKey.SUGARS else out.knownZeroKeys - MajorNutrientKey.SUGARS
                )
                MajorNutrientKey.SATURATED_FAT -> out.copy(
                    saturatedFat = field.proposedValue.coerceAtLeast(0.0),
                    knownZeroKeys = if (field.proposedValue == 0.0) out.knownZeroKeys + MajorNutrientKey.SATURATED_FAT else out.knownZeroKeys - MajorNutrientKey.SATURATED_FAT
                )
                MajorNutrientKey.SODIUM_MG -> out.copy(
                    sodiumMg = field.proposedValue.coerceAtLeast(0.0),
                    knownZeroKeys = if (field.proposedValue == 0.0) out.knownZeroKeys + MajorNutrientKey.SODIUM_MG else out.knownZeroKeys - MajorNutrientKey.SODIUM_MG
                )
            }
        }
        return out
    }

    private fun findBestReferenceNeighbor(
        name: String,
        referenceFoods: List<FoodItemEntity>
    ): FoodItemEntity? {
        val normQuery = normalize(name)
        if (normQuery.isBlank() || referenceFoods.isEmpty()) return null
        val qTokens = tokens(normQuery)
        if (qTokens.isEmpty()) return null

        var bestFood: FoodItemEntity? = null
        var bestScore = 0.0
        for (food in referenceFoods) {
            if (food.fiberPer100g <= 0.0 && food.sodiumMgPer100g <= 0.0 && food.saltPer100g <= 0.0) continue
            val normCand = normalize(food.name)
            val cTokens = tokens(normCand)
            if (cTokens.isEmpty()) continue

            val score = when {
                normCand == normQuery -> 1.0
                normCand.contains(normQuery) || normQuery.contains(normCand) -> {
                    val shorter = minOf(normCand.length, normQuery.length).toDouble()
                    val longer = maxOf(normCand.length, normQuery.length).toDouble().coerceAtLeast(1.0)
                    0.72 + 0.2 * (shorter / longer)
                }
                else -> {
                    val inter = qTokens.intersect(cTokens).size
                    if (inter == 0) 0.0 else (2.0 * inter) / (qTokens.size + cTokens.size).toDouble()
                }
            }
            if (score >= 0.50 && score > bestScore + 1e-6) {
                bestScore = score
                bestFood = food
            }
        }
        return bestFood
    }

    private fun estimateFiberFromCategory(name: String, carbs: Double): Triple<Double, String, String> {
        val l = name.lowercase()
        return when {
            listOf("integrale", "whole", "oat", "avena", "segale", "rye", "farro", "quinoa", "bran", "crusca").any { it in l } ->
                Triple(6.5, "Whole-grain baseline (~6.5 g/100g)", "Media cereali integrali (~6.5 g/100g)")
            listOf("legum", "ceci", "lentil", "lenticchie", "dal", "fagioli", "bean", "falafel", "hummus", "chilla").any { it in l } ->
                Triple(6.0, "Legume / pulse baseline (~6.0 g/100g)", "Media legumi (~6.0 g/100g)")
            listOf("broccol", "verza", "spinac", "carot", "zucc", "insalat", "salad", "veg", "verdur", "melanzan").any { it in l } ->
                Triple(2.8, "Vegetable baseline (~2.8 g/100g)", "Media verdure (~2.8 g/100g)")
            listOf("fruit", "frutt", "mela", "apple", "banana", "berry", "pera", "pear").any { it in l } ->
                Triple(2.4, "Fruit baseline (~2.4 g/100g)", "Media frutta (~2.4 g/100g)")
            listOf("pane", "bread", "pasta", "pizza", "focaccia", "piadina", "roti", "pitha", "tortellin", "tagliatell", "cornetto", "brioche").any { it in l } ->
                Triple(2.5, "Bread / pasta / bakery baseline (~2.5 g/100g)", "Media pane / pasta / forno (~2.5 g/100g)")
            carbs >= 12.0 ->
                Triple((carbs * 0.08).coerceIn(1.2, 4.5), "Estimated ~8% of carbs for mixed carb food", "Stima ~8% dei carboidrati")
            carbs >= 2.0 ->
                Triple(1.2, "Light mixed-dish fiber baseline (~1.2 g/100g)", "Stima base piatto misto (~1.2 g/100g)")
            else -> Triple(0.0, "", "")
        }
    }

    private fun estimateSodiumFromCategory(name: String): Triple<Double, String, String> {
        val l = name.lowercase()
        return when {
            listOf("cheese", "formaggio", "feta", "parmigiano", "mozzarella", "prosciutto", "mortadella", "salame", "speck", "bacon").any { it in l } ->
                Triple(650.0, "Cheese / cured meat baseline (~650 mg/100g)", "Media formaggi / salumi (~650 mg/100g)")
            listOf("pizza", "focaccia", "pane", "bread", "brezel", "pretzel", "piadina", "kebab", "gyros", "shawarma", "burger").any { it in l } ->
                Triple(450.0, "Baked / street-food baseline (~450 mg/100g)", "Media forno / street-food (~450 mg/100g)")
            else ->
                Triple(280.0, "Standard seasoned meal baseline (~280 mg/100g)", "Media pasto condito (~280 mg/100g)")
        }
    }

    private fun estimateSugarsFromCategory(name: String, carbs: Double): Triple<Double, String, String> {
        val l = name.lowercase()
        val ratio = when {
            listOf("fruit", "frutt", "mela", "apple", "banana", "arancia", "orange", "berry", "mirtill", "pera", "mango", "juice", "succo", "spremuta", "miele", "honey", "marmellat", "jam").any { it in l } ->
                0.75 to ("Fruit / juice sugar baseline (~75% of carbs)" to "Media zuccheri frutta / succo (~75% dei carb)")
            listOf("milk", "latte", "yogurt", "skyr", "kefir", "lassi", "chaas", "cappuccino").any { it in l } ->
                0.90 to ("Dairy lactose baseline (~90% of carbs)" to "Media lattosio latticini (~90% dei carb)")
            listOf("biscott", "cookie", "cornetto", "brioche", "croissant", "torta", "cake", "dolce", "sweet", "gelato", "ice cream", "cioccolat", "chocolate", "muffin", "barretta", "muesli", "granola", "cola", "soda", "succo", "dessert", "kheer", "gulab", "mithai", "halwa", "laddu", "jalebi").any { it in l } ->
                0.30 to ("Pastry / sweet baseline (~30% of carbs)" to "Media dolci / biscotti (~30% dei carb)")
            listOf("pane", "bread", "pasta", "riso", "rice", "farro", "quinoa", "avena", "oat", "roti", "chapati", "naan", "paratha", "idli", "dosa", "poha", "patat", "potato").any { it in l } ->
                0.04 to ("Staple grain / starch baseline (~4% of carbs)" to "Media cereali / amidi (~4% dei carb)")
            else ->
                0.15 to ("Mixed dish sugar baseline (~15% of carbs)" to "Stima base piatto misto (~15% dei carb)")
        }
        val est = (carbs * ratio.first).coerceIn(0.0, carbs)
        return Triple(est, ratio.second.first, ratio.second.second)
    }

    private fun estimateSaturatedFatFromCategory(name: String, fat: Double): Triple<Double, String, String> {
        val l = name.lowercase()
        val ratio = when {
            listOf("cheese", "formaggio", "mozzarella", "parmigiano", "ricotta", "mascarpone", "feta", "burro", "butter", "ghee", "panna", "cream", "milk", "latte", "yogurt", "paneer", "coconut", "cocco", "palm", "cioccolat", "chocolate").any { it in l } ->
                0.60 to ("Dairy / butter / coconut baseline (~60% of fat)" to "Media latticini / burro / cocco (~60% dei grassi)")
            listOf("beef", "manzo", "pork", "maiale", "salsiccia", "sausage", "bacon", "salame", "prosciutto", "mortadella", "speck", "mutton", "lamb", "agnello", "chicken", "pollo", "egg", "uov", "meat", "carne").any { it in l } ->
                0.35 to ("Meat / egg baseline (~35% of fat)" to "Media carne / uova (~35% dei grassi)")
            listOf("oil", "olio", "olive", "oliva", "avocado", "noci", "walnut", "mandorl", "almond", "arachid", "peanut", "nut", "semi", "seed", "hummus", "tahini", "salmone", "salmon", "tonno", "tuna", "fish", "pesce").any { it in l } ->
                0.14 to ("Unsaturated oil / nut / fish baseline (~14% of fat)" to "Media olio / frutta secca / pesce (~14% dei grassi)")
            else ->
                0.28 to ("Mixed dish sat. fat baseline (~28% of fat)" to "Stima base piatto misto (~28% dei grassi)")
        }
        val est = (fat * ratio.first).coerceIn(0.0, fat)
        return Triple(est, ratio.second.first, ratio.second.second)
    }

    private fun normalize(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""[^a-z0-9àèéìòù\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun tokens(normalized: String): Set<String> =
        normalized.split(" ").asSequence().map { it.trim() }.filter { it.length > 1 }.toSet()

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
}
