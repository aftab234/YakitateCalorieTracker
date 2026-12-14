package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryMealPlannerTest {

    private val sampleFoods = listOf(
        FoodItemEntity(id = 1, name = "Yogurt greco 0% grassi", brand = "Latticini", kcalPer100g = 58.0, proteinPer100g = 10.0, carbsPer100g = 4.0, fatPer100g = 0.2),
        FoodItemEntity(id = 2, name = "Skyr naturale", brand = "Latticini", kcalPer100g = 62.0, proteinPer100g = 11.0, carbsPer100g = 4.0, fatPer100g = 0.2),
        FoodItemEntity(id = 3, name = "Cornetto / Brioche Integrale al Miele (Bar / Forno)", brand = "Bakery • Sweet Pastries & Cafe", kcalPer100g = 378.0, proteinPer100g = 8.0, carbsPer100g = 49.0, fatPer100g = 16.5, fiberPer100g = 4.6),
        FoodItemEntity(id = 4, name = "Cappuccino (bar)", brand = "Bar Italia", kcalPer100g = 46.0, proteinPer100g = 2.6, carbsPer100g = 3.9, fatPer100g = 2.3, servingSizeGrams = 180.0),
        FoodItemEntity(id = 5, name = "Matcha Latte (Chinese/Asian Tea Shop, Whole Milk)", brand = "Bologna Drinks", kcalPer100g = 64.0, proteinPer100g = 2.8, carbsPer100g = 6.2, fatPer100g = 3.0, servingSizeGrams = 250.0),
        FoodItemEntity(id = 6, name = "Aperol Spritz (Bologna Aperitivo)", brand = "Bologna Drinks", kcalPer100g = 90.0, proteinPer100g = 0.0, carbsPer100g = 10.0, fatPer100g = 0.0, servingSizeGrams = 200.0),
        FoodItemEntity(id = 7, name = "Birra Artigianale IPA (Bologna)", brand = "Bologna Drinks", kcalPer100g = 48.0, proteinPer100g = 0.4, carbsPer100g = 3.8, fatPer100g = 0.0, servingSizeGrams = 330.0),
        FoodItemEntity(id = 8, name = "Banana", brand = "Frutta", kcalPer100g = 89.0, proteinPer100g = 1.1, carbsPer100g = 22.8, fatPer100g = 0.3, fiberPer100g = 2.6),
        FoodItemEntity(id = 9, name = "Mela", brand = "Frutta", kcalPer100g = 52.0, proteinPer100g = 0.3, carbsPer100g = 13.8, fatPer100g = 0.2, fiberPer100g = 2.4),
        FoodItemEntity(id = 10, name = "Mandorle sgusciate", brand = "Frutta secca", kcalPer100g = 579.0, proteinPer100g = 21.2, carbsPer100g = 21.6, fatPer100g = 49.9, fiberPer100g = 12.5),
        // Non-Mensa Italian / Bologna lunch & dinner items
        FoodItemEntity(id = 11, name = "Petto di pollo (grigliato)", brand = "Whole Food", kcalPer100g = 151.0, proteinPer100g = 29.0, carbsPer100g = 0.0, fatPer100g = 3.2),
        FoodItemEntity(id = 12, name = "Salmone fresco", brand = "Whole Food", kcalPer100g = 208.0, proteinPer100g = 20.0, carbsPer100g = 0.0, fatPer100g = 13.0),
        FoodItemEntity(id = 13, name = "Pasta di semola (cotta)", brand = "Dispensa Italia", kcalPer100g = 131.0, proteinPer100g = 4.8, carbsPer100g = 25.0, fatPer100g = 0.8, fiberPer100g = 1.5),
        FoodItemEntity(id = 14, name = "Tagliatelle al Ragù Bolognese", brand = "Bologna", kcalPer100g = 165.0, proteinPer100g = 8.2, carbsPer100g = 19.0, fatPer100g = 6.1, fiberPer100g = 1.6),
        FoodItemEntity(id = 15, name = "Insalata mista / Lattuga", brand = "Verdura", kcalPer100g = 18.0, proteinPer100g = 1.3, carbsPer100g = 2.4, fatPer100g = 0.2, fiberPer100g = 2.2),
        FoodItemEntity(id = 16, name = "Zucchine", brand = "Verdura", kcalPer100g = 17.0, proteinPer100g = 1.2, carbsPer100g = 3.1, fatPer100g = 0.3, fiberPer100g = 2.3),
        // Indian items
        FoodItemEntity(id = 17, name = "Besan Chilla", brand = "North Indian", kcalPer100g = 185.0, proteinPer100g = 10.5, carbsPer100g = 22.0, fatPer100g = 5.5, fiberPer100g = 4.5),
        FoodItemEntity(id = 18, name = "Masala Chai", brand = "Indian", kcalPer100g = 42.0, proteinPer100g = 1.4, carbsPer100g = 5.5, fatPer100g = 1.6, servingSizeGrams = 180.0),
        FoodItemEntity(id = 19, name = "Palak Paneer", brand = "Indian", kcalPer100g = 165.0, proteinPer100g = 9.5, carbsPer100g = 6.0, fatPer100g = 11.5, fiberPer100g = 2.5),
        FoodItemEntity(id = 20, name = "Basmati Rice Cooked", brand = "Indian", kcalPer100g = 130.0, proteinPer100g = 2.7, carbsPer100g = 28.0, fatPer100g = 0.3, fiberPer100g = 0.4),
        FoodItemEntity(id = 21, name = "Sabzi Mixed Veg", brand = "Odia", kcalPer100g = 75.0, proteinPer100g = 2.5, carbsPer100g = 10.0, fatPer100g = 2.5, fiberPer100g = 3.5),
        // Mensa UniBo items (MUST NOT appear in auto-planned meals)
        FoodItemEntity(id = 22, name = "Filetto di trota alla mugnaia (Mensa UniBo)", brand = "Bologna Canteens • Secondi Piatti", kcalPer100g = 155.0, proteinPer100g = 21.0, carbsPer100g = 1.0, fatPer100g = 7.5),
        FoodItemEntity(id = 23, name = "Risotto funghi e piselli (Mensa UniBo)", brand = "Bologna Canteens • Primi Piatti", kcalPer100g = 145.0, proteinPer100g = 4.5, carbsPer100g = 25.0, fatPer100g = 3.0, fiberPer100g = 2.0),
        FoodItemEntity(id = 24, name = "Pane integrale (Mensa UniBo)", brand = "Bologna Canteens • Extra", kcalPer100g = 250.0, proteinPer100g = 8.3, carbsPer100g = 45.0, fatPer100g = 3.3, fiberPer100g = 6.7),
        // Bakery breads that MUST NEVER appear as Lunch/Dinner mains
        FoodItemEntity(id = 25, name = "Baguette / Filone Rustico (Lidl / Coop / Forno)", brand = "Bakery • Breads & Rolls", kcalPer100g = 272.0, proteinPer100g = 9.0, carbsPer100g = 54.0, fatPer100g = 1.6, fiberPer100g = 3.2),
        FoodItemEntity(id = 26, name = "Brezel / Pretzel Salato (Lidl Forno)", brand = "Bakery • Breads & Rolls", kcalPer100g = 288.0, proteinPer100g = 9.5, carbsPer100g = 56.0, fatPer100g = 2.8, fiberPer100g = 2.6)
    )

    @Test
    fun excludesMensaAndBakeryBreadMainsFromAutoPlannedMeals() {
        val bolognaPlan = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1850.0,
            remainingProtein = 130.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ITALIAN_BOLOGNA,
            seed = 0,
            includeIndian = false
        )
        assertTrue(bolognaPlan.isNotEmpty())
        val mainMeals = bolognaPlan.filter { it.slot == MealSlot.LUNCH || it.slot == MealSlot.DINNER }
        assertTrue(mainMeals.isNotEmpty())
        mainMeals.forEach { meal ->
            val names = meal.items.map { it.food.name.lowercase() }
            assertFalse("Baguette must not appear in Lunch/Dinner: $names", names.any { "baguette" in it })
            assertFalse("Brezel must not appear in Lunch/Dinner: $names", names.any { "brezel" in it })
        }

        val allItemsAcrossModes = (bolognaPlan +
            PantryMealPlanner.generateMultiDayPlan(3, DailyGoalEntity(), sampleFoods, PlannerCuisine.ALL, seed = 1).flatMap { it.meals }
            ).flatMap { it.items }

        assertTrue(
            "Mensa items must be excluded from auto-shuffles (use dedicated Mensa Tray Builder)",
            allItemsAcrossModes.none { PantryMealPlanner.isMensaFood(it.food) }
        )
    }

    @Test
    fun todayLeftIncludesBreakfastWhenUnloggedAndSkipsWhenLogged() {
        val unloggedPlan = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1850.0,
            remainingProtein = 130.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 0,
            loggedSlots = emptySet(),
            includeIndian = true
        )
        assertTrue("Today Left must include Breakfast when not logged yet", unloggedPlan.any { it.slot == MealSlot.BREAKFAST })
        assertTrue(unloggedPlan.any { it.slot == MealSlot.LUNCH })
        assertTrue(unloggedPlan.any { it.slot == MealSlot.DINNER })

        val afterBreakfastPlan = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1400.0,
            remainingProtein = 100.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 0,
            loggedSlots = setOf(MealSlot.BREAKFAST),
            includeIndian = true
        )
        assertFalse(afterBreakfastPlan.any { it.slot == MealSlot.BREAKFAST })
        assertTrue(afterBreakfastPlan.any { it.slot == MealSlot.LUNCH })
        assertTrue(afterBreakfastPlan.any { it.slot == MealSlot.DINNER })
    }

    @Test
    fun includeIndianFalseExcludesAllIndianDishesAcrossPlanner() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28)
        val remaining = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1900.0,
            remainingProtein = 130.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 1,
            includeIndian = false
        )
        val breakfasts = PantryMealPlanner.suggestBreakfastIdeas(
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 1,
            count = 4,
            includeIndian = false
        )
        val week = PantryMealPlanner.generateMultiDayPlan(
            days = 7,
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.HIGH_PROTEIN,
            seed = 0,
            includeIndian = false
        ).flatMap { it.meals }

        val allPlannedFoods = (remaining + breakfasts + week).flatMap { it.items }.map { it.food }
        assertTrue(allPlannedFoods.isNotEmpty())
        assertTrue(
            "Expected zero Indian dishes when includeIndian=false",
            allPlannedFoods.none { PantryMealPlanner.isIndianFood(it) }
        )
    }

    @Test
    fun breakfastNeverUsesEveningAlcoholOrDuplicateYogurts() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 130, fiberTarget = 28)
        val allBreakfasts = (0..5).flatMap { s ->
            PantryMealPlanner.suggestBreakfastIdeas(
                goal = goal,
                foods = sampleFoods,
                cuisine = PlannerCuisine.ALL,
                seed = s,
                count = 4,
                includeIndian = true
            )
        }
        assertTrue(allBreakfasts.isNotEmpty())
        allBreakfasts.forEach { meal ->
            assertTrue(meal.slot == MealSlot.BREAKFAST)
            val names = meal.items.map { it.food.name.lowercase() }
            assertFalse("Spritz must never appear in breakfast: $names", names.any { "spritz" in it })
            assertFalse("Birra must never appear in breakfast: $names", names.any { "birra" in it })
            val yogurtCount = names.count { "yogurt" in it || "skyr" in it }
            assertTrue("Breakfast must never contain duplicate yogurts: $names", yogurtCount <= 1)
        }
    }

    @Test
    fun excludedIngredientsFiltersOutMatchingFoodsAcrossPlanner() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 130, fiberTarget = 28)
        val remaining = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1850.0,
            remainingProtein = 130.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 0,
            excludedIngredients = setOf("salmone", "paneer", "almond", "mandorle")
        )
        val week = PantryMealPlanner.generateMultiDayPlan(
            days = 3,
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 0,
            excludedIngredients = setOf("salmone", "paneer", "mandorle")
        ).flatMap { it.meals }

        val allNames = (remaining + week).flatMap { it.items }.map { it.food.name.lowercase() }
        assertTrue(allNames.isNotEmpty())
        assertFalse(allNames.any { "salmone" in it })
        assertFalse(allNames.any { "paneer" in it })
        assertFalse(allNames.any { "mandorle" in it })
    }

    @Test
    fun halfHalfSidesPairsTwoVegSidesAndBeveragesSlotDoesNotBreak4MealBudget() {
        val plan = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1850.0,
            remainingProtein = 130.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.HIGH_PROTEIN,
            seed = 0,
            loggedSlots = setOf(MealSlot.BEVERAGES),
            includeIndian = false,
            halfHalfSides = true
        )
        assertTrue("Expected 4 food slots cleanly ignoring BEVERAGES", plan.none { it.slot == MealSlot.BEVERAGES })
        assertTrue(plan.any { it.slot == MealSlot.LUNCH })
        val lunchVegs = plan.first { it.slot == MealSlot.LUNCH }.items.filter { it.food.brand == "Verdura" }
        assertEquals("Expected 2 half-and-half veg sides in Lunch", 2, lunchVegs.size)
        assertTrue(lunchVegs[0].food.id != lunchVegs[1].food.id)
    }
}
