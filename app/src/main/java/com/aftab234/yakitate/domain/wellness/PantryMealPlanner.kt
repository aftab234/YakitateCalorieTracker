package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlannerCuisine {
    ALL,
    BOLOGNA_MENSA,
    INDIAN_KITCHEN,
    HIGH_PROTEIN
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

    private val BAKERY_BREAD_KEYWORDS = listOf(
        "baguette", "filone", "brezel", "pretzel", "laugenstange", "pan bauletto",
        "ciabatta", "rosetta", "michetta", "pane ", "panino", "grissini", "taralli"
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
        "ayran", "sharbat", "chai", "bubble", "espresso", "juice"
    )

    fun suggestForRemainingBudget(
        remainingKcal: Double,
        remainingProtein: Double,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0
    ): List<PlannedMeal> {
        val pool = filterByCuisine(foods, cuisine).filter { it.kcalPer100g > 5.0 }
        if (pool.isEmpty()) return emptyList()

        val budgetKcal = remainingKcal.coerceAtLeast(180.0)
        val proteinTarget = remainingProtein.coerceAtLeast(15.0)

        if (budgetKcal <= 420.0) {
            return listOfNotNull(
                buildSnackOrLightMeal(
                    slot = MealSlot.SNACK,
                    budgetKcal = budgetKcal,
                    proteinBias = proteinTarget,
                    pool = pool,
                    seed = seed
                )
            )
        }

        if (budgetKcal <= 950.0) {
            val main = buildBalancedPlate(
                slot = MealSlot.DINNER,
                budgetKcal = budgetKcal * 0.78,
                pool = pool,
                fallbackAll = foods,
                seed = seed
            )
            val side = buildSnackOrLightMeal(
                slot = MealSlot.SNACK,
                budgetKcal = budgetKcal * 0.22,
                proteinBias = proteinTarget * 0.25,
                pool = pool,
                seed = seed + 1
            )
            return listOfNotNull(main, side)
        }

        val lunch = buildBalancedPlate(
            slot = MealSlot.LUNCH,
            budgetKcal = budgetKcal * 0.45,
            pool = pool,
            fallbackAll = foods,
            seed = seed
        )
        val dinner = buildBalancedPlate(
            slot = MealSlot.DINNER,
            budgetKcal = budgetKcal * 0.40,
            pool = pool,
            fallbackAll = foods,
            seed = seed + 3
        )
        val snack = buildSnackOrLightMeal(
            slot = MealSlot.SNACK,
            budgetKcal = budgetKcal * 0.15,
            proteinBias = proteinTarget * 0.2,
            pool = pool,
            seed = seed + 5
        )
        return listOfNotNull(lunch, dinner, snack)
    }

    fun suggestBreakfastIdeas(
        goal: DailyGoalEntity,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0,
        count: Int = 3
    ): List<PlannedMeal> {
        val pool = filterByCuisine(foods, cuisine).filter { it.kcalPer100g > 1.0 }
        if (pool.isEmpty()) return emptyList()
        val budgetKcal = (goal.kcalTarget * 0.22).coerceIn(300.0, 650.0)
        return (0 until count.coerceIn(1, 5)).mapNotNull { idx ->
            buildBreakfast(budgetKcal, pool, foods, seed + idx * 2)
        }.distinctBy { it.title }
    }

    fun generateMultiDayPlan(
        days: Int,
        goal: DailyGoalEntity,
        foods: List<FoodItemEntity>,
        cuisine: PlannerCuisine = PlannerCuisine.ALL,
        seed: Int = 0
    ): List<PlannedDay> {
        val pool = filterByCuisine(foods, cuisine).filter { it.kcalPer100g > 5.0 }
        if (pool.isEmpty()) return emptyList()

        val targetKcal = goal.kcalTarget.coerceIn(1100, 4500).toDouble()
        val numDays = days.coerceIn(1, 14)

        return (1..numDays).map { dayIdx ->
            val offset = seed + (dayIdx - 1) * 5
            val breakfast = buildBreakfast(targetKcal * 0.22, pool, foods, offset)
            val lunch = buildBalancedPlate(MealSlot.LUNCH, targetKcal * 0.35, pool, foods, offset + 1)
            val dinner = buildBalancedPlate(MealSlot.DINNER, targetKcal * 0.30, pool, foods, offset + 2)
            val snack = buildSnackOrLightMeal(
                slot = MealSlot.SNACK,
                budgetKcal = targetKcal * 0.13,
                proteinBias = goal.proteinTarget * 0.18,
                pool = pool,
                seed = offset + 4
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

    private fun isSweetPastry(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return "sweet pastries" in b || SWEET_PASTRY_KEYWORDS.any { it in n }
    }

    private fun isBakeryBreadOrPastry(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return b.startsWith("bakery") ||
            "bologna canteens • extra" in b ||
            isSweetPastry(food) ||
            BAKERY_BREAD_KEYWORDS.any { it in n }
    }

    private fun isDrink(food: FoodItemEntity): Boolean {
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if ("drink" in b) return true
        return DRINK_KEYWORDS.any { it in n } && food.kcalPer100g <= 120.0
    }

    private fun isYogurt(food: FoodItemEntity): Boolean =
        "yogurt" in food.name.lowercase()

    private fun isSavoryMainProtein(food: FoodItemEntity): Boolean {
        if (isBakeryBreadOrPastry(food) || isDrink(food) || isYogurt(food)) return false
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        if ("contorni" in b || "primi" in b) return false
        if ("secondi" in b || "kebab" in b || "middle eastern" in b || "greek" in b) {
            return food.proteinPer100g >= 6.0
        }
        val proteinShare = if (food.kcalPer100g > 0.0) (food.proteinPer100g * 4.0) / food.kcalPer100g else 0.0
        if ("pitha" in n || "luchi" in n || "rice" in n || "roti" in n) return false
        return food.proteinPer100g >= 10.0 || (proteinShare >= 0.22 && food.proteinPer100g >= 7.0)
    }

    private fun isSavoryCarbBase(food: FoodItemEntity): Boolean {
        if (isDrink(food) || isSweetPastry(food) || isYogurt(food)) return false
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        // Never treat Lidl/forno standalone loaves/pretzels/breadsticks/taralli as main lunch pasta/grain base
        if ("bakery • breads" in b || "baguette" in n || "brezel" in n || "pretzel" in n ||
            "grissini" in n || "taralli" in n || "pan bauletto" in n || "laugenstange" in n
        ) {
            return false
        }
        return "primi" in b ||
            n.contains("pasta") || n.contains("penne") || n.contains("spaghetti") ||
            n.contains("rigatoni") || n.contains("farfalle") || n.contains("fusilli") ||
            n.contains("maccheroni") || n.contains("gnocchi") || n.contains("ravioli") ||
            n.contains("cannelloni") || n.contains("risotto") || n.contains("farrotto") ||
            n.contains("lasagn") || n.contains("tagliatelle") || n.contains("tortellin") ||
            n.contains("roti") || n.contains("paratha") || n.contains("rice") ||
            n.contains("riso") || n.contains("biryani") || n.contains("chilla") ||
            n.contains("poha") || n.contains("khichuri") || n.contains("pita") ||
            n.contains("piadina") || n.contains("tigella") || n.contains("pane integrale") ||
            n.contains("pane bianco")
    }

    private fun isVegSide(food: FoodItemEntity): Boolean {
        if (isBakeryBreadOrPastry(food) || isDrink(food) || isYogurt(food)) return false
        val n = food.name.lowercase()
        val b = food.brand.lowercase()
        return "contorni" in b ||
            "insalata" in n || "broccol" in n || "carot" in n || "fagiolin" in n ||
            "spinac" in n || "zucch" in n || "cavolfior" in n || "melanzan" in n ||
            "finocch" in n || "radicch" in n || "verza" in n || "rape" in n ||
            "pisell" in n || "caponata" in n || "sabzi" in n || "dalma" in n ||
            "bhaja" in n || "santula" in n || "chokha" in n || "tabbouleh" in n ||
            "fattoush" in n || "horiatiki" in n ||
            (food.fiberPer100g >= 2.2 && food.kcalPer100g <= 145.0)
    }

    private fun filterByCuisine(foods: List<FoodItemEntity>, cuisine: PlannerCuisine): List<FoodItemEntity> {
        val primary = when (cuisine) {
            PlannerCuisine.ALL -> foods
            PlannerCuisine.BOLOGNA_MENSA -> foods.filter {
                val b = it.brand.lowercase()
                "bologna canteens" in b ||
                    b == "bologna" ||
                    b == "bologna drinks" ||
                    "greek" in b ||
                    "middle eastern" in b ||
                    "asian bologna" in b
            }
            PlannerCuisine.INDIAN_KITCHEN -> foods.filter {
                val b = it.brand.lowercase()
                val n = it.name.lowercase()
                "odia" in b || "bengali" in b || "bihari" in b || "indian" in b ||
                    "dal" in n || "paneer" in n || "chilla" in n || "roti" in n || "sabzi" in n
            }
            PlannerCuisine.HIGH_PROTEIN -> foods.filter {
                isSavoryMainProtein(it) || isYogurt(it) || isVegSide(it) || isSavoryCarbBase(it)
            }
        }
        return if (primary.size >= 6) primary else foods
    }

    private fun buildBreakfast(
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        fallbackAll: List<FoodItemEntity>,
        seed: Int
    ): PlannedMeal? {
        val sourceFoods = (pool + fallbackAll.filter {
            "bakery • sweet" in it.brand.lowercase() ||
                it.brand == "Bologna" ||
                it.brand == "Bar Italia"
        }).distinctBy { it.id }

        val breakfastFoods = sourceFoods.filter {
            if (isDrink(it)) return@filter false
            val hay = "${it.name} ${it.brand}".lowercase()
            "cornetto" in hay || "brioche" in hay || "plumcake" in hay || "muffin" in hay ||
                "pain au chocolat" in hay || "yogurt" in hay || "chilla" in hay || "idli" in hay ||
                "dosa" in hay || "poha" in hay || "paratha" in hay || "oats" in hay || "egg" in hay ||
                "toast" in hay || "sattu" in hay || "pane integrale" in hay || "focaccia" in hay
        }.ifEmpty { pool.filter { !isDrink(it) }.ifEmpty { pool } }

        val drinksOrYogurt = (pool + fallbackAll.filter {
            val b = it.brand.lowercase()
            val n = it.name.lowercase()
            b == "bologna drinks" || b == "bar italia" || "cappuccino" in n || "chai" in n || "matcha" in n || "spremuta" in n
        }).distinctBy { it.id }.filter {
            isDrink(it) || isYogurt(it)
        }.ifEmpty { fallbackAll.filter { isDrink(it) || isYogurt(it) } }

        val anchor = breakfastFoods[abs(seed) % breakfastFoods.size]
        val pairCandidates = drinksOrYogurt.filter { it.id != anchor.id }
        val second = pairCandidates.getOrNull(abs(seed + 1) % pairCandidates.size.coerceAtLeast(1))

        val portions = if (second != null) {
            val isSecDrink = isDrink(second)
            val secondShare = if (isSecDrink) 0.28 else 0.35
            val secMin = if (isSecDrink) (second.servingSizeGrams.takeIf { it > 0.0 } ?: 150.0).coerceIn(100.0, 180.0) else 120.0
            val secMax = if (isSecDrink) (second.servingSizeGrams.takeIf { it > 0.0 } ?: 250.0).coerceIn(180.0, 350.0) else 220.0
            listOfNotNull(
                fitPortion(anchor, budgetKcal * (1.0 - secondShare), minG = 60.0, maxG = 240.0),
                fitPortion(second, budgetKcal * secondShare, minG = secMin, maxG = secMax)
            )
        } else {
            listOfNotNull(fitPortion(anchor, budgetKcal, minG = 60.0, maxG = 280.0))
        }
        return assembleMeal(MealSlot.BREAKFAST, portions)
    }

    private fun buildBalancedPlate(
        slot: MealSlot,
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        fallbackAll: List<FoodItemEntity>,
        seed: Int
    ): PlannedMeal? {
        val proteinAnchors = pool.filter(::isSavoryMainProtein)
            .ifEmpty { fallbackAll.filter(::isSavoryMainProtein) }
            .ifEmpty { pool.filter { !isBakeryBreadOrPastry(it) && !isDrink(it) } }
            .ifEmpty { pool }

        val carbBases = pool.filter(::isSavoryCarbBase)
            .ifEmpty { fallbackAll.filter(::isSavoryCarbBase) }
            .ifEmpty { pool.filter { !isDrink(it) && !isSweetPastry(it) } }
            .ifEmpty { pool }

        val vegSides = pool.filter(::isVegSide)
            .ifEmpty { fallbackAll.filter(::isVegSide) }
            .ifEmpty { pool.filter { !isBakeryBreadOrPastry(it) && !isDrink(it) } }
            .ifEmpty { pool }

        val main = proteinAnchors[abs(seed) % proteinAnchors.size]
        val base = carbBases.filter { it.id != main.id }.ifEmpty { carbBases }
            .let { list -> list[abs(seed + 2) % list.size] }
        val veg = vegSides.filter { it.id != main.id && it.id != base.id }.ifEmpty { vegSides }
            .let { list -> list[abs(seed + 4) % list.size] }

        val items = listOfNotNull(
            fitPortion(main, budgetKcal * 0.44, minG = 100.0, maxG = 280.0),
            fitPortion(base, budgetKcal * 0.38, minG = 80.0, maxG = 260.0),
            fitPortion(veg, budgetKcal * 0.18, minG = 90.0, maxG = 220.0)
        ).distinctBy { it.food.id }

        return assembleMeal(slot, items)
    }

    private fun buildSnackOrLightMeal(
        slot: MealSlot,
        budgetKcal: Double,
        proteinBias: Double,
        pool: List<FoodItemEntity>,
        seed: Int
    ): PlannedMeal? {
        val nonDinnerMains = pool.filter {
            isYogurt(it) || isDrink(it) || "bakery • sweet" in it.brand.lowercase() ||
                it.kcalPer100g in 40.0..280.0
        }.ifEmpty { pool }

        val ranked = if (proteinBias >= 12.0) {
            nonDinnerMains
                .filter { !isSweetPastry(it) }
                .ifEmpty { nonDinnerMains }
                .sortedByDescending { it.proteinPer100g / (it.kcalPer100g.coerceAtLeast(30.0) / 100.0) }
                .take((nonDinnerMains.size / 3).coerceAtLeast(6))
        } else {
            nonDinnerMains
        }
        val pick = ranked[abs(seed) % ranked.size]
        val portion = fitPortion(pick, budgetKcal, minG = 40.0, maxG = 250.0) ?: return null
        return assembleMeal(slot, listOf(portion))
    }

    private fun fitPortion(
        food: FoodItemEntity,
        targetKcal: Double,
        minG: Double,
        maxG: Double
    ): PlannedFoodPortion? {
        if (food.kcalPer100g <= 1.0) return null
        val idealG = (targetKcal / food.kcalPer100g) * 100.0
        val roundedG = (((idealG.coerceIn(minG, maxG)) / 10.0).roundToInt() * 10.0).coerceAtLeast(20.0)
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
