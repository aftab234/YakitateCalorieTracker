package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlannerCuisine {
    ALL,
    ITALIAN_BOLOGNA,
    INDIAN_KITCHEN,
    HIGH_PROTEIN
}

private enum class MealCulture {
    ITALIAN,
    INDIAN
}

data class PlannedFoodPortion(
    val food: FoodItemEntity,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double
)

data class PlannedMeal(
    val slot: MealSlot,
    val title: String,
    val items: List<PlannedFoodPortion>,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double,
    val totalFiber: Double
)

data class PlannedDay(
    val dayIndex: Int,
    val meals: List<PlannedMeal>,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double,
    val totalFiber: Double
)

object PantryMealPlanner {

    private val PLANNED_SLOTS = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACK)

    private val BAKERY_BREAD_KEYWORDS = listOf(
        "baguette", "filone", "brezel", "pretzel", "laugenstange", "pan bauletto",
        "ciabatta", "rosetta", "michetta", "grissini", "taralli"
    )

    private val SWEET_PASTRY_KEYWORDS = listOf(
        "cornetto", "brioche", "pain au chocolat", "saccottino", "girella", "treccia",
        "sfoglia alla mela", "strudel", "ventaglio", "prussiana", "bombolone", "krapfen",
        "ciambella", "donut", "muffin", "cookie", "brownie", "cinnamon", "pastel",
        "sfogliatella", "cannolo", "crostata", "torta", "tiramis", "bign", "plumcake",
        "biscotti", "cantucci", "raviola", "gelato", "baklava", "mishti", "rosogolla",
        "sandesh", "chhena poda", "rasabali", "thekua", "pitha"
    )

    private val DRINK_KEYWORDS = listOf(
        "latte", "tea", "tè", "caffè", "caffe", "cappuccino", "americano", "macchiato",
        "marocchino", "ginseng", "spritz", "birra", "pignoletto", "lambrusco", "spremuta",
        "ayran", "sharbat", "chai", "bubble", "espresso", "juice", "lassi"
    )

    private val EVENING_OR_ALCOHOL_KEYWORDS = listOf(
        "spritz", "birra", "pignoletto", "lambrusco", "vino", "prosecco", "negroni",
        "aperol", "campari", "cocktail", "boba", "bubble", "yakult", "beer", "wine"
    )

    private val INDIAN_BRAND_HINTS = listOf(
        "indian", "odia", "bengali", "bihari", "north indian", "south indian"
    )

    private val INDIAN_NAME_HINTS = listOf(
        "chilla", "poha", "idli", "dosa", "paratha", "dal", "paneer", "sabzi",
        "roti", "chapati", "biryani", "rajma", "chole", "sattu", "ghugni", "pitha",
        "masala chai", "lassi", "litti", "chokha", "dalma", "santula", "bhaja",
        "sambar", "upma", "daliya", "khichdi", "khichuri", "tikka", "tandoori",
        "bhuna", "dahi", "raita", "keema", "kadhi", "dhuska", "thekua", "pakora",
        "bhatura", "bhature", "curry", "aloo "
    )

    fun isMensaFood(food: FoodItemEntity): Boolean {
        val b = food.brand.lowercase()
        val n = food.name.lowercase()
        return "bologna canteens" in b || "(mensa unibo)" in n
    }

    fun isIndianFood(food: FoodItemEntity): Boolean {
        val b = food.brand.lowercase()
        val n = food.name.lowercase()
        if (INDIAN_BRAND_HINTS.any { it in b }) return true
        return INDIAN_NAME_HINTS.any { it in n }
    }

    fun suggestForRemainingBudget(
        remainingKcal: Double,
        remainingProtein: Double,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0,
        loggedSlots: Set<MealSlot> = emptySet(),
        includeIndian: Boolean = true,
        excludedIngredients: Set<String> = emptySet(),
        halfHalfSides: Boolean = false
    ): List<PlannedMeal> {
        val basePool = buildSafePool(foods, includeIndian, excludedIngredients)
        if (basePool.isEmpty()) return emptyList()

        val activeCuisine = normalizeCuisine(cuisine, includeIndian)
        val budgetKcal = remainingKcal.coerceAtLeast(180.0)
        val proteinBias = remainingProtein.coerceAtLeast(15.0)
        val unlogged = PLANNED_SLOTS.filter { it !in loggedSlots }

        if (budgetKcal <= 420.0 || unlogged == listOf(MealSlot.SNACK) || unlogged.isEmpty()) {
            val culture = pickCulture(activeCuisine, includeIndian, seed)
            return listOfNotNull(buildSnack(budgetKcal, proteinBias, basePool, culture, activeCuisine, seed))
        }

        if (budgetKcal <= 920.0) {
            if (MealSlot.BREAKFAST in unlogged && budgetKcal <= 620.0) {
                val culture = pickCulture(activeCuisine, includeIndian, seed)
                return listOfNotNull(buildBreakfast(budgetKcal, basePool, culture, activeCuisine, seed))
            }
            val unloggedMains = unlogged.filter { it != MealSlot.SNACK }
            if (unloggedMains.size == 1 && (MealSlot.SNACK !in unlogged || budgetKcal <= 620.0)) {
                val onlySlot = unloggedMains.first()
                val culture = pickCulture(activeCuisine, includeIndian, seed)
                val meal = if (onlySlot == MealSlot.BREAKFAST) {
                    buildBreakfast(budgetKcal, basePool, culture, activeCuisine, seed)
                } else {
                    buildMainPlate(onlySlot, budgetKcal, basePool, culture, activeCuisine, seed, halfHalfSides)
                }
                return listOfNotNull(meal)
            }
            val mainSlot = unloggedMains.firstOrNull() ?: MealSlot.DINNER
            val mainCulture = pickCulture(activeCuisine, includeIndian, seed)
            val mainWeight = if (MealSlot.SNACK in unlogged) 0.76 else 1.0
            val mainMeal = if (mainSlot == MealSlot.BREAKFAST) {
                buildBreakfast(budgetKcal * mainWeight, basePool, mainCulture, activeCuisine, seed)
            } else {
                buildMainPlate(mainSlot, budgetKcal * mainWeight, basePool, mainCulture, activeCuisine, seed, halfHalfSides)
            }
            val snackMeal = if (MealSlot.SNACK in unlogged) {
                val snackCulture = pickCulture(activeCuisine, includeIndian, seed + 1)
                buildSnack(budgetKcal * 0.24, proteinBias * 0.25, basePool, snackCulture, activeCuisine, seed + 1)
            } else {
                null
            }
            return listOfNotNull(mainMeal, snackMeal)
        }

        val slotWeights = mapOf(
            MealSlot.BREAKFAST to 22.0,
            MealSlot.LUNCH to 35.0,
            MealSlot.DINNER to 30.0,
            MealSlot.SNACK to 13.0
        )
        val activeSlots = unlogged.ifEmpty { listOf(MealSlot.LUNCH, MealSlot.DINNER, MealSlot.SNACK) }
        val totalWeight = activeSlots.sumOf { slotWeights[it] ?: 25.0 }.coerceAtLeast(1.0)

        return activeSlots.mapIndexedNotNull { idx, slot ->
            val share = (slotWeights[slot] ?: 25.0) / totalWeight
            val slotBudget = budgetKcal * share
            val culture = pickCulture(activeCuisine, includeIndian, seed + idx)
            when (slot) {
                MealSlot.BREAKFAST -> buildBreakfast(slotBudget, basePool, culture, activeCuisine, seed + idx)
                MealSlot.LUNCH -> buildMainPlate(MealSlot.LUNCH, slotBudget, basePool, culture, activeCuisine, seed + idx, halfHalfSides)
                MealSlot.DINNER -> buildMainPlate(MealSlot.DINNER, slotBudget, basePool, culture, activeCuisine, seed + idx, halfHalfSides)
                MealSlot.SNACK -> buildSnack(slotBudget, proteinBias * share, basePool, culture, activeCuisine, seed + idx)
                MealSlot.BEVERAGES -> null
            }
        }
    }

    fun suggestBreakfastIdeas(
        goal: DailyGoalEntity,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0,
        count: Int = 3,
        includeIndian: Boolean = true,
        excludedIngredients: Set<String> = emptySet()
    ): List<PlannedMeal> {
        val basePool = buildSafePool(foods, includeIndian, excludedIngredients)
        if (basePool.isEmpty()) return emptyList()
        val activeCuisine = normalizeCuisine(cuisine, includeIndian)
        val budgetKcal = (goal.kcalTarget * 0.22).coerceIn(300.0, 650.0)
        return (0 until count.coerceIn(1, 5)).mapNotNull { idx ->
            val culture = pickCulture(activeCuisine, includeIndian, seed + idx)
            buildBreakfast(budgetKcal, basePool, culture, activeCuisine, seed + idx)
        }.distinctBy { it.title }
    }

    fun generateMultiDayPlan(
        days: Int,
        goal: DailyGoalEntity,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0,
        includeIndian: Boolean = true,
        excludedIngredients: Set<String> = emptySet(),
        halfHalfSides: Boolean = false
    ): List<PlannedDay> {
        val basePool = buildSafePool(foods, includeIndian, excludedIngredients)
        if (basePool.isEmpty()) return emptyList()

        val activeCuisine = normalizeCuisine(cuisine, includeIndian)
        val targetKcal = goal.kcalTarget.coerceIn(1100, 4500).toDouble()
        val numDays = days.coerceIn(1, 14)

        return (1..numDays).map { dayIdx ->
            val offset = seed + (dayIdx - 1) * 5
            val breakfast = buildBreakfast(
                targetKcal * 0.22,
                basePool,
                pickCulture(activeCuisine, includeIndian, offset),
                activeCuisine,
                offset
            )
            val lunch = buildMainPlate(
                MealSlot.LUNCH,
                targetKcal * 0.35,
                basePool,
                pickCulture(activeCuisine, includeIndian, offset + 1),
                activeCuisine,
                offset + 1,
                halfHalfSides
            )
            val dinner = buildMainPlate(
                MealSlot.DINNER,
                targetKcal * 0.30,
                basePool,
                pickCulture(activeCuisine, includeIndian, offset + 2),
                activeCuisine,
                offset + 2,
                halfHalfSides
            )
            val snack = buildSnack(
                targetKcal * 0.13,
                goal.proteinTarget * 0.18,
                basePool,
                pickCulture(activeCuisine, includeIndian, offset + 3),
                activeCuisine,
                offset + 3
            )
            val meals = listOfNotNull(breakfast, lunch, dinner, snack)
            PlannedDay(
                dayIndex = dayIdx,
                meals = meals,
                totalKcal = meals.sumOf { it.totalKcal },
                totalProtein = meals.sumOf { it.totalProtein },
                totalCarbs = meals.sumOf { it.totalCarbs },
                totalFat = meals.sumOf { it.totalFat },
                totalFiber = meals.sumOf { it.totalFiber }
            )
        }
    }

    private fun buildSafePool(
        foods: List<FoodItemEntity>,
        includeIndian: Boolean,
        excludedIngredients: Set<String>
    ): List<FoodItemEntity> {
        val cleanExcluded = excludedIngredients.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return foods.filter {
            !isMensaFood(it) &&
                (includeIndian || !isIndianFood(it)) &&
                it.kcalPer100g > 1.0 &&
                !isCondimentOrRawPrep(it) &&
                (cleanExcluded.isEmpty() || "${it.name} ${it.brand}".lowercase().let { hay ->
                    cleanExcluded.none { kw -> kw in hay }
                })
        }
    }

    private fun normalizeCuisine(cuisine: PlannerCuisine, includeIndian: Boolean): PlannerCuisine =
        if (!includeIndian && cuisine == PlannerCuisine.INDIAN_KITCHEN) PlannerCuisine.ITALIAN_BOLOGNA else cuisine

    private fun pickCulture(cuisine: PlannerCuisine, includeIndian: Boolean, step: Int): MealCulture = when (cuisine) {
        PlannerCuisine.ITALIAN_BOLOGNA -> MealCulture.ITALIAN
        PlannerCuisine.INDIAN_KITCHEN -> if (includeIndian) MealCulture.INDIAN else MealCulture.ITALIAN
        PlannerCuisine.ALL,
        PlannerCuisine.HIGH_PROTEIN -> if (!includeIndian) {
            MealCulture.ITALIAN
        } else if (abs(step) % 2 == 0) {
            MealCulture.ITALIAN
        } else {
            MealCulture.INDIAN
        }
    }

    private fun isCondimentOrRawPrep(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if ("crudo)" in n || "cruda)" in n || "secche" in n || "passata" in n || "pesto" in n) return true
        if (n == "burro" || n.startsWith("olio")) return true
        return b == "dispensa" && food.kcalPer100g > 700.0
    }

    private fun isEveningOrAlcoholDrink(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        return EVENING_OR_ALCOHOL_KEYWORDS.any { it in n }
    }

    private fun isDrink(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if (isEveningOrAlcoholDrink(food)) return true
        if ("drink" in b || b == "bar italia" && ("cappuccino" in n || "espresso" in n || "caff" in n)) return true
        return DRINK_KEYWORDS.any { it in n } && food.kcalPer100g <= 140.0
    }

    private fun isMorningDrink(food: FoodItemEntity): Boolean =
        isDrink(food) && !isEveningOrAlcoholDrink(food)

    private fun isSweetPastry(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return "sweet pastries" in b || SWEET_PASTRY_KEYWORDS.any { it in n }
    }

    private fun isBakeryBread(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return "bakery • breads" in b ||
            n.startsWith("pane ") ||
            n.startsWith("panino") ||
            BAKERY_BREAD_KEYWORDS.any { it in n }
    }

    private fun isYogurt(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        return "yogurt" in n || "skyr" in n || "dahi" in n
    }

    private fun isFruit(food: FoodItemEntity): Boolean {
        if (isSweetPastry(food) || isDrink(food)) return false
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return b == "frutta" ||
            "banana" in n || "mela" in n || "arancia" in n ||
            "fragol" in n || "mirtill" in n || "apple" in n || "mango" in n
    }

    private fun isNuts(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return b == "frutta secca" || "mandorl" in n || "noci" in n || "almond" in n || "walnut" in n
    }

    private fun isBolognaPrimoOrStreetMain(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if (isIndianFood(food) || isDrink(food) || isSweetPastry(food) || isYogurt(food)) return false
        if (b == "bologna") {
            return "tortellin" in n || "tagliatelle" in n || "lasagn" in n || "gramigna" in n ||
                "tortelloni" in n || "passatelli" in n || "piadina" in n || "tigella" in n
        }
        return "pasta" in n || "risotto" in n || "gnocchi" in n || "ravioli" in n ||
            "poke" in n || "ramen" in n || "kebab" in n || "shawarma" in n || "gyros" in n
    }

    private fun isItalianProteinMain(food: FoodItemEntity): Boolean {
        if (isIndianFood(food) || isDrink(food) || isSweetPastry(food) || isBakeryBread(food) || isYogurt(food) || isFruit(food)) {
            return false
        }
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if (b == "verdura") return false
        if ("greek" in b || "middle eastern" in b || "salumi" in b) return food.proteinPer100g >= 7.0
        if ("cotoletta" in n || "uova" in n || "albume" in n || "pollo" in n || "tacchino" in n ||
            "salmone" in n || "merluzzo" in n || "orata" in n || "gamberi" in n || "manzo" in n ||
            "tonno" in n || "mozzarella" in n || "ricotta" in n || "fiocchi" in n ||
            "lenticchie" in n || "ceci" in n || "fagioli" in n || "tofu" in n
        ) {
            return food.proteinPer100g >= 6.0
        }
        val proteinShare = if (food.kcalPer100g > 0.0) (food.proteinPer100g * 4.0) / food.kcalPer100g else 0.0
        return food.proteinPer100g >= 11.0 && proteinShare >= 0.22
    }

    private fun isItalianCarbBase(food: FoodItemEntity): Boolean {
        if (isIndianFood(food) || isDrink(food) || isSweetPastry(food) || isYogurt(food) || isFruit(food)) return false
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if (isBakeryBread(food) && "pane integrale" !in n && "pane bianco" !in n && "pane comune" !in n && "focaccia" !in n) {
            return false
        }
        return "dispensa italia" in b || "pasta" in n || "riso" in n || "gnocchi" in n ||
            "piadina" in n || "tigella" in n || "patate" in n || "focaccia" in n ||
            "pane integrale" in n || "pane comune" in n || "pane bianco" in n
    }

    private fun isItalianVegSide(food: FoodItemEntity): Boolean {
        if (isIndianFood(food) || isBakeryBread(food) || isSweetPastry(food) || isDrink(food) || isYogurt(food) || isFruit(food)) {
            return false
        }
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return b == "verdura" || "insalata" in n || "broccol" in n || "zucchin" in n ||
            "spinac" in n || "pomodor" in n || "carot" in n || "peperon" in n ||
            "funghi" in n || "tabbouleh" in n || "fattoush" in n || "horiatiki" in n ||
            "caponata" in n || (food.fiberPer100g >= 2.2 && food.kcalPer100g <= 120.0 && food.proteinPer100g < 8.0)
    }

    private fun isIndianSavoryProtein(food: FoodItemEntity): Boolean {
        if (!isIndianFood(food) || isDrink(food) || isSweetPastry(food) || isYogurt(food)) return false
        val n = food.name.lowercase()
        if ("rice" in n || "roti" in n || "chapati" in n || "paratha" in n || "poha" in n ||
            "sabzi" in n || "bhaja" in n || "santula" in n || "chokha" in n || "bhujia" in n
        ) {
            return false
        }
        return "dal" in n || "paneer" in n || "rajma" in n || "chole" in n ||
            "chicken" in n || "egg" in n || "fish" in n || "mutton" in n ||
            "soya" in n || "ghugni" in n || "kadhi" in n || "dalma" in n || food.proteinPer100g >= 7.0
    }

    private fun isIndianCarbBase(food: FoodItemEntity): Boolean {
        if (!isIndianFood(food) || isDrink(food) || isSweetPastry(food)) return false
        val n = food.name.lowercase()
        return "rice" in n || "roti" in n || "chapati" in n || "paratha" in n ||
            "litti" in n || "pitha" in n || "biryani" in n || "khich" in n || "poha" in n
    }

    private fun isIndianVegSide(food: FoodItemEntity): Boolean {
        if (!isIndianFood(food) || isDrink(food) || isSweetPastry(food)) return false
        val n = food.name.lowercase()
        return "sabzi" in n || "santula" in n || "bhaja" in n || "chokha" in n ||
            "bhujia" in n || "aloo " in n || "dalma" in n || "raita" in n || "chutney" in n
    }

    private fun buildBreakfast(
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        culture: MealCulture,
        cuisine: PlannerCuisine,
        seed: Int
    ): PlannedMeal? = when (culture) {
        MealCulture.INDIAN -> {
            val indianPool = pool.filter(::isIndianFood)
            if (indianPool.isNotEmpty()) {
                buildIndianBreakfast(budgetKcal, pool, indianPool, cuisine, seed)
            } else {
                buildItalianBreakfast(budgetKcal, pool, cuisine, seed)
            }
        }
        MealCulture.ITALIAN -> buildItalianBreakfast(budgetKcal, pool, cuisine, seed)
    }

    private fun buildItalianBreakfast(
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        cuisine: PlannerCuisine,
        seed: Int
    ): PlannedMeal? {
        val itPool = pool.filter { !isIndianFood(it) }
        val morningDrinks = itPool.filter(::isMorningDrink)
        val pastries = itPool.filter {
            val n = it.name.lowercase()
            isSweetPastry(it) || "fette biscottate" in n
        }
        val yogurts = itPool.filter { isYogurt(it) && !isDrink(it) }
        val fruits = itPool.filter(::isFruit)
        val nuts = itPool.filter(::isNuts)
        val savoryItems = itPool.filter {
            val n = it.name.lowercase()
            !isDrink(it) && ("toast" in n || "caprese" in n || "uova" in n || "albume" in n || "ricotta" in n || "pane integrale" in n)
        }

        val pattern = when {
            cuisine == PlannerCuisine.HIGH_PROTEIN -> if (abs(seed) % 2 == 0) 1 else 2
            else -> abs(seed) % 3
        }

        val portions: List<PlannedFoodPortion> = when {
            // 0: Classic Bar Italia (Cornetto / Brioche / Pain au chocolat + Cappuccino / Matcha Latte / Spremuta)
            pattern == 0 && pastries.isNotEmpty() -> {
                val pastry = pastries[abs(seed) % pastries.size]
                val drink = morningDrinks.filter { it.id != pastry.id }.let { list ->
                    list.getOrNull(abs(seed + 1) % list.size.coerceAtLeast(1))
                }
                if (drink != null) {
                    listOfNotNull(
                        fitPortion(pastry, budgetKcal * 0.72, minG = 55.0, maxG = 140.0),
                        fitDrinkPortion(drink, budgetKcal * 0.28)
                    )
                } else {
                    listOfNotNull(fitPortion(pastry, budgetKcal, minG = 60.0, maxG = 180.0))
                }
            }
            // 1: High-Protein / Light Greek Yogurt + Fruit (+ Nuts if budget allows)
            pattern == 1 && yogurts.isNotEmpty() && fruits.isNotEmpty() -> {
                val yog = yogurts[abs(seed) % yogurts.size]
                val fruit = fruits.filter { it.id != yog.id }.let { it[abs(seed + 1) % it.size] }
                val nut = nuts.firstOrNull { it.id != yog.id && it.id != fruit.id }
                if (nut != null && budgetKcal >= 320.0) {
                    listOfNotNull(
                        fitPortion(yog, budgetKcal * 0.45, minG = 125.0, maxG = 250.0),
                        fitPortion(fruit, budgetKcal * 0.30, minG = 100.0, maxG = 180.0),
                        fitPortion(nut, budgetKcal * 0.25, minG = 15.0, maxG = 35.0)
                    )
                } else {
                    listOfNotNull(
                        fitPortion(yog, budgetKcal * 0.60, minG = 125.0, maxG = 280.0),
                        fitPortion(fruit, budgetKcal * 0.40, minG = 100.0, maxG = 220.0)
                    )
                }
            }
            // 2: Savory Cafe / Eggs / Toast + Morning Drink
            else -> {
                val anchor = savoryItems.ifEmpty { yogurts }.ifEmpty { pastries }
                    .let { list -> list.getOrNull(abs(seed) % list.size.coerceAtLeast(1)) }
                    ?: return null
                val drink = morningDrinks.filter { it.id != anchor.id }.let { list ->
                    list.getOrNull(abs(seed + 1) % list.size.coerceAtLeast(1))
                }
                val sideFruit = if (isYogurt(anchor)) fruits.firstOrNull { it.id != anchor.id } else null
                when {
                    sideFruit != null -> listOfNotNull(
                        fitPortion(anchor, budgetKcal * 0.62, minG = 125.0, maxG = 260.0),
                        fitPortion(sideFruit, budgetKcal * 0.38, minG = 100.0, maxG = 200.0)
                    )
                    drink != null -> listOfNotNull(
                        fitPortion(anchor, budgetKcal * 0.72, minG = 70.0, maxG = 240.0),
                        fitDrinkPortion(drink, budgetKcal * 0.28)
                    )
                    else -> listOfNotNull(fitPortion(anchor, budgetKcal, minG = 80.0, maxG = 260.0))
                }
            }
        }
        return assembleMeal(MealSlot.BREAKFAST, portions)
    }

    private fun buildIndianBreakfast(
        budgetKcal: Double,
        fullPool: List<FoodItemEntity>,
        indianPool: List<FoodItemEntity>,
        cuisine: PlannerCuisine,
        seed: Int
    ): PlannedMeal? {
        val indianBreakfastFoods = indianPool.filter {
            if (isDrink(it)) return@filter false
            val n = it.name.lowercase()
            "chilla" in n || "poha" in n || "idli" in n || "dosa" in n || "paratha" in n ||
                "daliya" in n || "upma" in n || "chura dahi" in n || "sattu" in n || "pitha" in n
        }.ifEmpty {
            indianPool.filter { !isDrink(it) && !isIndianVegSide(it) }
        }.ifEmpty { indianPool.filter { !isDrink(it) } }

        val rankedAnchors = if (cuisine == PlannerCuisine.HIGH_PROTEIN) {
            indianBreakfastFoods.sortedByDescending { it.proteinPer100g }
                .take((indianBreakfastFoods.size / 2).coerceAtLeast(3))
        } else {
            indianBreakfastFoods
        }
        val anchor = rankedAnchors.getOrNull(abs(seed) % rankedAnchors.size.coerceAtLeast(1)) ?: return null

        val indianMorningDrinks = fullPool.filter {
            isMorningDrink(it) && (isIndianFood(it) || "espresso" in it.name.lowercase() || "tè" in it.name.lowercase())
        }
        val plainDahiOrYogurt = if ("dahi" !in anchor.name.lowercase()) {
            fullPool.filter { isYogurt(it) && !isDrink(it) }
        } else {
            emptyList()
        }

        val pair = indianMorningDrinks.firstOrNull { it.id != anchor.id }
            ?: plainDahiOrYogurt.firstOrNull { it.id != anchor.id }

        val portions = if (pair != null && isMorningDrink(pair)) {
            listOfNotNull(
                fitPortion(anchor, budgetKcal * 0.78, minG = 90.0, maxG = 260.0),
                fitDrinkPortion(pair, budgetKcal * 0.22)
            )
        } else if (pair != null) {
            listOfNotNull(
                fitPortion(anchor, budgetKcal * 0.72, minG = 90.0, maxG = 250.0),
                fitPortion(pair, budgetKcal * 0.28, minG = 80.0, maxG = 160.0)
            )
        } else {
            listOfNotNull(fitPortion(anchor, budgetKcal, minG = 100.0, maxG = 280.0))
        }
        return assembleMeal(MealSlot.BREAKFAST, portions)
    }

    private fun buildMainPlate(
        slot: MealSlot,
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        culture: MealCulture,
        cuisine: PlannerCuisine,
        seed: Int,
        halfHalfSides: Boolean = false
    ): PlannedMeal? = when (culture) {
        MealCulture.INDIAN -> {
            val indianPool = pool.filter(::isIndianFood)
            if (indianPool.isNotEmpty()) {
                buildIndianMainPlate(slot, budgetKcal, indianPool, cuisine, seed, halfHalfSides)
            } else {
                buildItalianMainPlate(slot, budgetKcal, pool, cuisine, seed, halfHalfSides)
            }
        }
        MealCulture.ITALIAN -> buildItalianMainPlate(slot, budgetKcal, pool, cuisine, seed, halfHalfSides)
    }

    private fun pickVegSidePortions(
        vegPool: List<FoodItemEntity>,
        excludeIds: Set<Long>,
        vegBudgetKcal: Double,
        halfHalfSides: Boolean,
        seed: Int,
        fullMinG: Double,
        fullMaxG: Double
    ): List<PlannedFoodPortion> {
        val available = vegPool.filter { it.id !in excludeIds }
        if (available.isEmpty()) return emptyList()
        val firstIdx = abs(seed) % available.size
        val veg1 = available[firstIdx]
        if (!halfHalfSides || available.size < 2) {
            return listOfNotNull(fitPortion(veg1, vegBudgetKcal, minG = fullMinG, maxG = fullMaxG))
        }
        val secondCandidates = available.filter { it.id != veg1.id }
        val veg2 = secondCandidates[abs(seed + 1) % secondCandidates.size]
        val halfMinG = (fullMinG * 0.5).coerceAtLeast(45.0)
        val halfMaxG = (fullMaxG * 0.5).coerceAtLeast(80.0)
        return listOfNotNull(
            fitPortion(veg1, vegBudgetKcal * 0.5, minG = halfMinG, maxG = halfMaxG),
            fitPortion(veg2, vegBudgetKcal * 0.5, minG = halfMinG, maxG = halfMaxG)
        )
    }

    private fun buildItalianMainPlate(
        slot: MealSlot,
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        cuisine: PlannerCuisine,
        seed: Int,
        halfHalfSides: Boolean = false
    ): PlannedMeal? {
        val itPool = pool.filter { !isIndianFood(it) }
        val vegSides = itPool.filter(::isItalianVegSide)
        val bolognaPrimi = itPool.filter(::isBolognaPrimoOrStreetMain)
        val usePrimoPattern = cuisine != PlannerCuisine.HIGH_PROTEIN &&
            bolognaPrimi.isNotEmpty() &&
            abs(seed) % 2 == 1

        if (usePrimoPattern) {
            val primo = bolognaPrimi[abs(seed) % bolognaPrimi.size]
            val vegItems = pickVegSidePortions(
                vegPool = vegSides,
                excludeIds = setOf(primo.id),
                vegBudgetKcal = budgetKcal * 0.18,
                halfHalfSides = halfHalfSides,
                seed = seed + 1,
                fullMinG = 90.0,
                fullMaxG = 220.0
            )
            val items = if (vegItems.isNotEmpty()) {
                listOfNotNull(fitPortion(primo, budgetKcal * 0.82, minG = 140.0, maxG = 340.0)) + vegItems
            } else {
                listOfNotNull(fitPortion(primo, budgetKcal, minG = 160.0, maxG = 360.0))
            }
            return assembleMeal(slot, items)
        }

        val proteins = itPool.filter(::isItalianProteinMain)
            .ifEmpty { itPool.filter { !isDrink(it) && !isSweetPastry(it) && !isFruit(it) && !isItalianVegSide(it) } }
        val carbs = itPool.filter(::isItalianCarbBase)
            .ifEmpty { itPool.filter { !isDrink(it) && !isSweetPastry(it) } }

        val main = proteins.getOrNull(abs(seed) % proteins.size.coerceAtLeast(1)) ?: return null
        val base = carbs.filter { it.id != main.id }
            .let { list -> list.getOrNull(abs(seed + 1) % list.size.coerceAtLeast(1)) }
        val usedIds = setOfNotNull(main.id, base?.id)
        val availVegCount = vegSides.count { it.id !in usedIds }

        val items = when {
            base != null && availVegCount > 0 -> {
                val vegItems = pickVegSidePortions(
                    vegPool = vegSides,
                    excludeIds = usedIds,
                    vegBudgetKcal = budgetKcal * 0.18,
                    halfHalfSides = halfHalfSides,
                    seed = seed + 2,
                    fullMinG = 90.0,
                    fullMaxG = 220.0
                )
                listOfNotNull(
                    fitPortion(main, budgetKcal * 0.44, minG = 100.0, maxG = 260.0),
                    fitPortion(base, budgetKcal * 0.38, minG = 70.0, maxG = 240.0)
                ) + vegItems
            }
            base != null -> listOfNotNull(
                fitPortion(main, budgetKcal * 0.54, minG = 100.0, maxG = 280.0),
                fitPortion(base, budgetKcal * 0.46, minG = 80.0, maxG = 260.0)
            )
            availVegCount > 0 -> {
                val vegItems = pickVegSidePortions(
                    vegPool = vegSides,
                    excludeIds = setOf(main.id),
                    vegBudgetKcal = budgetKcal * 0.22,
                    halfHalfSides = halfHalfSides,
                    seed = seed + 2,
                    fullMinG = 100.0,
                    fullMaxG = 240.0
                )
                listOfNotNull(fitPortion(main, budgetKcal * 0.78, minG = 120.0, maxG = 300.0)) + vegItems
            }
            else -> listOfNotNull(fitPortion(main, budgetKcal, minG = 120.0, maxG = 340.0))
        }.distinctBy { it.food.id }

        return assembleMeal(slot, items)
    }

    private fun buildIndianMainPlate(
        slot: MealSlot,
        budgetKcal: Double,
        indianPool: List<FoodItemEntity>,
        cuisine: PlannerCuisine,
        seed: Int,
        halfHalfSides: Boolean = false
    ): PlannedMeal? {
        val proteins = indianPool.filter(::isIndianSavoryProtein)
            .let { list ->
                if (cuisine == PlannerCuisine.HIGH_PROTEIN) list.sortedByDescending { it.proteinPer100g } else list
            }
            .ifEmpty { indianPool.filter { !isDrink(it) && !isSweetPastry(it) } }
        val bases = indianPool.filter(::isIndianCarbBase)
            .ifEmpty { indianPool.filter { !isDrink(it) && !isSweetPastry(it) } }
        val vegSides = indianPool.filter(::isIndianVegSide)

        val main = proteins.getOrNull(abs(seed) % proteins.size.coerceAtLeast(1)) ?: return null
        val base = bases.filter { it.id != main.id }
            .let { list -> list.getOrNull(abs(seed + 1) % list.size.coerceAtLeast(1)) }
        val usedIds = setOfNotNull(main.id, base?.id)
        val availVegCount = vegSides.count { it.id !in usedIds }

        val items = when {
            base != null && availVegCount > 0 -> {
                val vegItems = pickVegSidePortions(
                    vegPool = vegSides,
                    excludeIds = usedIds,
                    vegBudgetKcal = budgetKcal * 0.20,
                    halfHalfSides = halfHalfSides,
                    seed = seed + 2,
                    fullMinG = 80.0,
                    fullMaxG = 200.0
                )
                listOfNotNull(
                    fitPortion(main, budgetKcal * 0.44, minG = 120.0, maxG = 280.0),
                    fitPortion(base, budgetKcal * 0.36, minG = 80.0, maxG = 260.0)
                ) + vegItems
            }
            base != null -> listOfNotNull(
                fitPortion(main, budgetKcal * 0.55, minG = 120.0, maxG = 300.0),
                fitPortion(base, budgetKcal * 0.45, minG = 90.0, maxG = 260.0)
            )
            else -> listOfNotNull(fitPortion(main, budgetKcal, minG = 140.0, maxG = 340.0))
        }.distinctBy { it.food.id }

        return assembleMeal(slot, items)
    }

    private fun buildSnack(
        budgetKcal: Double,
        proteinBias: Double,
        pool: List<FoodItemEntity>,
        culture: MealCulture,
        cuisine: PlannerCuisine,
        seed: Int
    ): PlannedMeal? {
        val scoped = when (culture) {
            MealCulture.INDIAN -> pool.filter(::isIndianFood).ifEmpty { pool }
            MealCulture.ITALIAN -> pool.filter { !isIndianFood(it) }.ifEmpty { pool }
        }
        val yogurts = scoped.filter { isYogurt(it) && !isDrink(it) }
        val fruits = pool.filter { !isIndianFood(it) && isFruit(it) }
        val nuts = pool.filter { !isIndianFood(it) && isNuts(it) }

        if (culture == MealCulture.ITALIAN) {
            if ((cuisine == PlannerCuisine.HIGH_PROTEIN || proteinBias >= 12.0) && yogurts.isNotEmpty()) {
                val yog = yogurts[abs(seed) % yogurts.size]
                val fruit = fruits.firstOrNull { it.id != yog.id }
                val items = if (fruit != null) {
                    listOfNotNull(
                        fitPortion(yog, budgetKcal * 0.62, minG = 125.0, maxG = 220.0),
                        fitPortion(fruit, budgetKcal * 0.38, minG = 90.0, maxG = 180.0)
                    )
                } else {
                    listOfNotNull(fitPortion(yog, budgetKcal, minG = 125.0, maxG = 250.0))
                }
                return assembleMeal(MealSlot.SNACK, items)
            }
            if (fruits.isNotEmpty() && nuts.isNotEmpty() && abs(seed) % 2 == 0) {
                val fruit = fruits[abs(seed) % fruits.size]
                val nut = nuts[abs(seed + 1) % nuts.size]
                return assembleMeal(
                    MealSlot.SNACK,
                    listOfNotNull(
                        fitPortion(fruit, budgetKcal * 0.45, minG = 100.0, maxG = 200.0),
                        fitPortion(nut, budgetKcal * 0.55, minG = 15.0, maxG = 35.0)
                    )
                )
            }
        }

        val candidates = scoped.filter {
            !isEveningOrAlcoholDrink(it) &&
                (isYogurt(it) || isFruit(it) || isNuts(it) || isMorningDrink(it) ||
                    (it.kcalPer100g in 60.0..340.0 && !isItalianProteinMain(it)))
        }.ifEmpty { scoped.filter { !isEveningOrAlcoholDrink(it) } }.ifEmpty { scoped }

        val pick = candidates[abs(seed) % candidates.size]
        val portion = if (isDrink(pick)) {
            fitDrinkPortion(pick, budgetKcal)
        } else {
            fitPortion(pick, budgetKcal, minG = 40.0, maxG = 220.0)
        } ?: return null
        return assembleMeal(MealSlot.SNACK, listOf(portion))
    }

    private fun fitDrinkPortion(food: FoodItemEntity, targetKcal: Double): PlannedFoodPortion? {
        val defaultServ = food.servingSizeGrams.takeIf { it > 0.0 } ?: 200.0
        val minG = defaultServ.coerceIn(100.0, 180.0)
        val maxG = (defaultServ * 1.25).coerceIn(180.0, 320.0)
        return fitPortion(food, targetKcal, minG = minG, maxG = maxG)
    }

    private fun fitPortion(
        food: FoodItemEntity,
        targetKcal: Double,
        minG: Double,
        maxG: Double
    ): PlannedFoodPortion? {
        if (food.kcalPer100g <= 1.0) return null
        val idealG = (targetKcal / food.kcalPer100g) * 100.0
        val roundedG = (((idealG.coerceIn(minG, maxG)) / 10.0).roundToInt() * 10.0).coerceAtLeast(15.0)
        val ratio = roundedG / 100.0
        return PlannedFoodPortion(
            food = food,
            grams = roundedG,
            kcal = food.kcalPer100g * ratio,
            protein = food.proteinPer100g * ratio,
            carbs = food.carbsPer100g * ratio,
            fat = food.fatPer100g * ratio,
            fiber = food.fiberPer100g * ratio
        )
    }

    private fun assembleMeal(slot: MealSlot, items: List<PlannedFoodPortion>): PlannedMeal? {
        if (items.isEmpty()) return null
        val title = items.joinToString(" + ") { it.food.name.substringBefore(" (") }
        return PlannedMeal(
            slot = slot,
            title = title,
            items = items,
            totalKcal = items.sumOf { it.kcal },
            totalProtein = items.sumOf { it.protein },
            totalCarbs = items.sumOf { it.carbs },
            totalFat = items.sumOf { it.fat },
            totalFiber = items.sumOf { it.fiber }
        )
    }
}
