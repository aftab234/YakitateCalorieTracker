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
            seed = seed
        )
        val dinner = buildBalancedPlate(
            slot = MealSlot.DINNER,
            budgetKcal = budgetKcal * 0.40,
            pool = pool,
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
            val breakfast = buildBreakfast(targetKcal * 0.22, pool, offset)
            val lunch = buildBalancedPlate(MealSlot.LUNCH, targetKcal * 0.35, pool, offset + 1)
            val dinner = buildBalancedPlate(MealSlot.DINNER, targetKcal * 0.30, pool, offset + 2)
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

    private fun filterByCuisine(foods: List<FoodItemEntity>, cuisine: PlannerCuisine): List<FoodItemEntity> {
        val primary = when (cuisine) {
            PlannerCuisine.ALL -> foods
            PlannerCuisine.BOLOGNA_MENSA -> foods.filter {
                val hay = "${it.brand} ${it.name}".lowercase()
                "bologna" in hay || "mensa" in hay || "unibo" in hay || "bakery" in hay || "lidl" in hay || "coop" in hay
            }
            PlannerCuisine.INDIAN_KITCHEN -> foods.filter {
                val hay = "${it.brand} ${it.name}".lowercase()
                "odia" in hay || "bengali" in hay || "bihari" in hay || "indian" in hay ||
                    "dal" in hay || "paneer" in hay || "chilla" in hay || "roti" in hay || "pitha" in hay
            }
            PlannerCuisine.HIGH_PROTEIN -> foods.filter {
                it.proteinPer100g >= 9.0 || (it.kcalPer100g > 0 && (it.proteinPer100g * 4.0 / it.kcalPer100g) >= 0.22)
            }
        }
        return if (primary.size >= 6) primary else foods
    }

    private fun buildBreakfast(budgetKcal: Double, pool: List<FoodItemEntity>, seed: Int): PlannedMeal? {
        val candidates = pool.filter {
            val hay = "${it.name} ${it.brand}".lowercase()
            "yogurt" in hay || "cornetto" in hay || "caffe" in hay || "caffè" in hay ||
                "cappuccino" in hay || "matcha" in hay || "chilla" in hay || "idli" in hay ||
                "dosa" in hay || "poha" in hay || "oats" in hay || "egg" in hay || "plumcake" in hay ||
                "pane " in hay || "toast" in hay
        }.ifEmpty { pool }

        val anchor = candidates[abs(seed) % candidates.size]
        val secondCandidates = candidates.filter { it.id != anchor.id }.ifEmpty { pool.filter { it.id != anchor.id } }
        val second = secondCandidates.getOrNull(abs(seed + 1) % secondCandidates.size.coerceAtLeast(1))

        val portions = if (second != null) {
            listOfNotNull(
                fitPortion(anchor, budgetKcal * 0.62, minG = 60.0, maxG = 260.0),
                fitPortion(second, budgetKcal * 0.38, minG = 50.0, maxG = 250.0)
            )
        } else {
            listOfNotNull(fitPortion(anchor, budgetKcal, minG = 60.0, maxG = 300.0))
        }
        return assembleMeal(MealSlot.BREAKFAST, portions)
    }

    private fun buildBalancedPlate(
        slot: MealSlot,
        budgetKcal: Double,
        pool: List<FoodItemEntity>,
        seed: Int
    ): PlannedMeal? {
        val proteinAnchors = pool.filter {
            it.proteinPer100g >= 8.0 &&
                "yogurt" !in it.name.lowercase() &&
                "tea" !in it.name.lowercase() &&
                "latte" !in it.name.lowercase()
        }.ifEmpty { pool }

        val carbsOrPrimi = pool.filter {
            val hay = "${it.brand} ${it.name}".lowercase()
            "primi" in hay || "risotto" in hay || "pasta" in hay || "penne" in hay || "spaghetti" in hay ||
                "roti" in hay || "rice" in hay || "pitha" in hay || "pane " in hay || it.carbsPer100g >= 18.0
        }.ifEmpty { pool }

        val vegSides = pool.filter {
            val hay = "${it.brand} ${it.name}".lowercase()
            "contorni" in hay || "salad" in hay || "insalata" in hay || "broccol" in hay ||
                "carot" in hay || "spinac" in hay || "zucch" in hay || "sabzi" in hay || "dalma" in hay ||
                (it.fiberPer100g >= 2.2 && it.kcalPer100g <= 140.0)
        }.ifEmpty { pool }

        val main = proteinAnchors[abs(seed) % proteinAnchors.size]
        val base = carbsOrPrimi.filter { it.id != main.id }.ifEmpty { carbsOrPrimi }
            .let { list -> list[abs(seed + 2) % list.size] }
        val veg = vegSides.filter { it.id != main.id && it.id != base.id }.ifEmpty { vegSides }
            .let { list -> list[abs(seed + 4) % list.size] }

        val items = listOfNotNull(
            fitPortion(main, budgetKcal * 0.45, minG = 90.0, maxG = 280.0),
            fitPortion(base, budgetKcal * 0.37, minG = 70.0, maxG = 260.0),
            fitPortion(veg, budgetKcal * 0.18, minG = 80.0, maxG = 220.0)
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
        val ranked = if (proteinBias >= 12.0) {
            pool.sortedByDescending { it.proteinPer100g / (it.kcalPer100g.coerceAtLeast(30.0) / 100.0) }
                .take((pool.size / 3).coerceAtLeast(8))
        } else {
            pool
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
