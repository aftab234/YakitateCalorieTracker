package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryMealPlannerTest {

    private val sampleFoods = listOf(
        FoodItemEntity(id = 1, name = "Greek Yogurt 0%", brand = "Latticini", kcalPer100g = 58.0, proteinPer100g = 10.0, carbsPer100g = 4.0, fatPer100g = 0.2),
        FoodItemEntity(id = 2, name = "Cornetto / Brioche Integrale al Miele (Bar / Forno)", brand = "Bakery • Sweet Pastries & Cafe", kcalPer100g = 378.0, proteinPer100g = 8.0, carbsPer100g = 49.0, fatPer100g = 16.5, fiberPer100g = 4.6),
        FoodItemEntity(id = 3, name = "Filetto di trota alla mugnaia (Mensa UniBo)", brand = "Bologna Canteens • Secondi Piatti", kcalPer100g = 155.0, proteinPer100g = 21.0, carbsPer100g = 1.0, fatPer100g = 7.5),
        FoodItemEntity(id = 4, name = "Risotto funghi e piselli (Mensa UniBo)", brand = "Bologna Canteens • Primi Piatti", kcalPer100g = 145.0, proteinPer100g = 4.5, carbsPer100g = 25.0, fatPer100g = 3.0, fiberPer100g = 2.0),
        FoodItemEntity(id = 5, name = "Broccoli al vapore (Mensa UniBo)", brand = "Bologna Canteens • Contorni", kcalPer100g = 38.0, proteinPer100g = 3.0, carbsPer100g = 5.0, fatPer100g = 0.5, fiberPer100g = 3.2),
        FoodItemEntity(id = 6, name = "Besan Chilla", brand = "North Indian", kcalPer100g = 185.0, proteinPer100g = 10.5, carbsPer100g = 22.0, fatPer100g = 5.5, fiberPer100g = 4.5),
        FoodItemEntity(id = 7, name = "Palak Paneer", brand = "Indian", kcalPer100g = 165.0, proteinPer100g = 9.5, carbsPer100g = 6.0, fatPer100g = 11.5, fiberPer100g = 2.5),
        FoodItemEntity(id = 8, name = "Basmati Rice Cooked", brand = "Indian", kcalPer100g = 130.0, proteinPer100g = 2.7, carbsPer100g = 28.0, fatPer100g = 0.3, fiberPer100g = 0.4),
        FoodItemEntity(id = 9, name = "Sabzi Mixed Veg", brand = "Odia", kcalPer100g = 75.0, proteinPer100g = 2.5, carbsPer100g = 10.0, fatPer100g = 2.5, fiberPer100g = 3.5),
        FoodItemEntity(id = 10, name = "Pane integrale (Mensa UniBo)", brand = "Bologna Canteens • Extra", kcalPer100g = 250.0, proteinPer100g = 8.3, carbsPer100g = 45.0, fatPer100g = 3.3, fiberPer100g = 6.7),
        // Bakery breads/pretzels that MUST NEVER appear as Lunch/Dinner mains
        FoodItemEntity(id = 11, name = "Baguette / Filone Rustico (Lidl / Coop / Forno)", brand = "Bakery • Breads & Rolls", kcalPer100g = 272.0, proteinPer100g = 9.0, carbsPer100g = 54.0, fatPer100g = 1.6, fiberPer100g = 3.2),
        FoodItemEntity(id = 12, name = "Brezel / Pretzel Salato (Lidl Forno)", brand = "Bakery • Breads & Rolls", kcalPer100g = 288.0, proteinPer100g = 9.5, carbsPer100g = 56.0, fatPer100g = 2.8, fiberPer100g = 2.6),
        FoodItemEntity(id = 13, name = "Caponata di verdure (Mensa UniBo)", brand = "Bologna Canteens • Contorni", kcalPer100g = 85.0, proteinPer100g = 1.8, carbsPer100g = 10.0, fatPer100g = 4.2, fiberPer100g = 3.4),
        FoodItemEntity(id = 14, name = "Cappuccino (Bologna Bar)", brand = "Bologna Drinks", kcalPer100g = 46.0, proteinPer100g = 2.6, carbsPer100g = 3.9, fatPer100g = 2.3)
    )

    @Test
    fun suggestsBalancedMealsForRemainingCalorieBudgetWithoutBakeryBreadMains() {
        val bolognaPlan = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1640.0,
            remainingProtein = 120.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.BOLOGNA_MENSA,
            seed = 0
        )
        assertTrue(bolognaPlan.isNotEmpty())
        val mainMeals = bolognaPlan.filter { it.slot == MealSlot.LUNCH || it.slot == MealSlot.DINNER }
        assertTrue(mainMeals.isNotEmpty())
        mainMeals.forEach { meal ->
            val itemNames = meal.items.map { it.food.name.lowercase() }
            assertFalse("Baguette must not appear in Lunch/Dinner: $itemNames", itemNames.any { "baguette" in it })
            assertFalse("Brezel must not appear in Lunch/Dinner: $itemNames", itemNames.any { "brezel" in it })
            assertTrue("Expected savory protein in ${meal.title}", meal.totalProtein >= 20.0)
        }

        val highProt = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1400.0,
            remainingProtein = 90.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.HIGH_PROTEIN,
            seed = 2
        )
        assertTrue(highProt.size >= 2)
    }

    @Test
    fun generates7DayPlanRespectingGoalCount() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 30)
        val plan = PantryMealPlanner.generateMultiDayPlan(
            days = 7,
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 1
        )
        assertTrue(plan.size == 7)
        plan.forEach { day ->
            assertTrue(day.meals.size == 4)
            assertFalse(day.totalKcal <= 0.0)
            assertTrue(day.totalProtein > 30.0)
        }
    }

    @Test
    fun suggestsBreakfastIdeasWithCappuccinoAndRegionalOptions() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 130, fiberTarget = 28)

        val bolognaBreakfast = PantryMealPlanner.suggestBreakfastIdeas(
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.BOLOGNA_MENSA,
            seed = 0,
            count = 3
        )
        assertTrue(bolognaBreakfast.isNotEmpty())
        bolognaBreakfast.forEach { meal ->
            assertTrue(meal.slot == MealSlot.BREAKFAST)
            assertTrue(meal.items.isNotEmpty())
            assertTrue(meal.totalKcal > 0.0)
        }
        assertTrue(
            bolognaBreakfast.any { meal ->
                meal.items.any {
                    val n = it.food.name.lowercase()
                    "cornetto" in n || "brioche" in n || "cappuccino" in n || "yogurt" in n
                }
            }
        )

        val indianBreakfast = PantryMealPlanner.suggestBreakfastIdeas(
            goal = goal,
            foods = sampleFoods,
            cuisine = PlannerCuisine.INDIAN_KITCHEN,
            seed = 0,
            count = 3
        )
        assertTrue(indianBreakfast.isNotEmpty())
        indianBreakfast.forEach { meal ->
            assertTrue(meal.slot == MealSlot.BREAKFAST)
            assertTrue(meal.totalKcal > 0.0)
        }
    }
}
