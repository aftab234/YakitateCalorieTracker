package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryMealPlannerTest {

    private val sampleFoods = listOf(
        FoodItemEntity(id = 1, name = "Greek Yogurt 0%", brand = "Conad", kcalPer100g = 58.0, proteinPer100g = 10.0, carbsPer100g = 4.0, fatPer100g = 0.2),
        FoodItemEntity(id = 2, name = "Cornetto Integrale", brand = "Bakery & Cafe", kcalPer100g = 360.0, proteinPer100g = 7.0, carbsPer100g = 48.0, fatPer100g = 15.0, fiberPer100g = 4.0),
        FoodItemEntity(id = 3, name = "Filetto di Trota", brand = "Bologna Canteens • Secondi", kcalPer100g = 155.0, proteinPer100g = 21.0, carbsPer100g = 1.0, fatPer100g = 7.5),
        FoodItemEntity(id = 4, name = "Risotto Funghi e Piselli", brand = "Bologna Canteens • Primi", kcalPer100g = 145.0, proteinPer100g = 4.5, carbsPer100g = 25.0, fatPer100g = 3.0, fiberPer100g = 2.0),
        FoodItemEntity(id = 5, name = "Broccoli al Vapore", brand = "Bologna Canteens • Contorni", kcalPer100g = 38.0, proteinPer100g = 3.0, carbsPer100g = 5.0, fatPer100g = 0.5, fiberPer100g = 3.2),
        FoodItemEntity(id = 6, name = "Besan Chilla", brand = "North Indian", kcalPer100g = 185.0, proteinPer100g = 10.5, carbsPer100g = 22.0, fatPer100g = 5.5, fiberPer100g = 4.5),
        FoodItemEntity(id = 7, name = "Palak Paneer", brand = "Indian", kcalPer100g = 165.0, proteinPer100g = 9.5, carbsPer100g = 6.0, fatPer100g = 11.5, fiberPer100g = 2.5),
        FoodItemEntity(id = 8, name = "Basmati Rice Cooked", brand = "Indian", kcalPer100g = 130.0, proteinPer100g = 2.7, carbsPer100g = 28.0, fatPer100g = 0.3, fiberPer100g = 0.4),
        FoodItemEntity(id = 9, name = "Sabzi Mixed Veg", brand = "Odia", kcalPer100g = 75.0, proteinPer100g = 2.5, carbsPer100g = 10.0, fatPer100g = 2.5, fiberPer100g = 3.5),
        FoodItemEntity(id = 10, name = "Pane Integrale", brand = "Bologna Canteens • Extra", kcalPer100g = 250.0, proteinPer100g = 8.3, carbsPer100g = 45.0, fatPer100g = 3.3, fiberPer100g = 6.7)
    )

    @Test
    fun suggestsBalancedMealsForRemainingCalorieBudget() {
        val medium = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 750.0,
            remainingProtein = 45.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.ALL,
            seed = 0
        )
        assertTrue(medium.isNotEmpty())
        val total = medium.sumOf { it.totalKcal }
        assertTrue("Expected total around 750 kcal, got $total", total in 350.0..1200.0)

        val large = PantryMealPlanner.suggestForRemainingBudget(
            remainingKcal = 1400.0,
            remainingProtein = 90.0,
            foods = sampleFoods,
            cuisine = PlannerCuisine.HIGH_PROTEIN,
            seed = 2
        )
        assertTrue(large.size >= 2)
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
}
