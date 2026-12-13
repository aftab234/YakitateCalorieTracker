package com.aftab234.yakitate.data.exporter

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import org.junit.Assert.assertTrue
import org.junit.Test

class YakitateExporterTest {

    @Test
    fun buildMealHistoryCsvFormatsRfc4180RowsWithAllMacrosAndSodium() {
        val logs = listOf(
            FoodLogEntity(
                dateIso = "2026-12-13",
                mealSlot = "LUNCH",
                name = "Feta al forno, olive nere \"Mensa\"",
                grams = 115.0,
                kcal = 295.5,
                protein = 14.5,
                carbs = 4.5,
                fat = 24.0,
                fiber = 0.5,
                sugars = 1.2,
                saturatedFat = 15.0,
                salt = 2.5,
                sodiumMg = 1000.0,
                entryOrigin = "CURATED"
            )
        )

        val csv = YakitateExporter.buildMealHistoryCsv(logs)
        val lines = csv.trim().lines()
        assertTrue(lines.size == 2)
        assertTrue(lines[0].startsWith("date,meal_slot,name,grams,kcal,protein_g"))
        assertTrue(lines[1].contains("\"Feta al forno, olive nere \"\"Mensa\"\"\""))
        assertTrue(lines[1].contains("295.50"))
        assertTrue(lines[1].contains("1000.00"))
    }

    @Test
    fun buildFullBackupJsonIncludesGoalsLogsWaterWeightPantryAndRecipes() {
        val json = YakitateExporter.buildFullBackupJson(
            goal = DailyGoalEntity(kcalTarget = 2100, waterTargetMl = 2500, targetWeightKg = 68.5),
            logs = listOf(
                FoodLogEntity(
                    dateIso = "2026-12-13",
                    mealSlot = "BREAKFAST",
                    name = "Cappuccino",
                    grams = 150.0,
                    kcal = 72.0,
                    protein = 3.8,
                    carbs = 6.3,
                    fat = 3.5
                )
            ),
            waterLogs = listOf(WaterLogEntity("2026-12-13", 1250)),
            weightEntries = listOf(WeightEntryEntity("2026-12-13", 69.2, "Morning")),
            userFoods = listOf(
                FoodItemEntity(
                    name = "Homemade Dal",
                    kcalPer100g = 110.0,
                    proteinPer100g = 6.0,
                    carbsPer100g = 18.0,
                    fatPer100g = 1.5,
                    source = "MANUAL",
                    isVerifiedPantry = true
                )
            ),
            recipes = listOf(
                RecipeWithIngredients(
                    recipe = RecipeEntity(id = 1, name = "Quick Lunch", servings = 1.0, totalCookedGrams = 200.0),
                    ingredients = listOf(
                        RecipeIngredientEntity(
                            recipeId = 1,
                            ingredientName = "Red Lentils",
                            grams = 200.0,
                            kcalPer100g = 110.0,
                            proteinPer100g = 7.0,
                            carbsPer100g = 18.0,
                            fatPer100g = 1.0
                        )
                    )
                )
            ),
            exportedAtEpochMs = 1797192000000L
        )

        assertTrue(json.contains("\"kcalTarget\": 2100"))
        assertTrue(json.contains("\"waterTargetMl\": 2500"))
        assertTrue(json.contains("\"targetWeightKg\": 68.5"))
        assertTrue(json.contains("\"name\": \"Cappuccino\""))
        assertTrue(json.contains("\"totalMl\": 1250"))
        assertTrue(json.contains("\"weightKg\": 69.2"))
        assertTrue(json.contains("\"name\": \"Homemade Dal\""))
        assertTrue(json.contains("\"name\": \"Quick Lunch\""))
    }
}
