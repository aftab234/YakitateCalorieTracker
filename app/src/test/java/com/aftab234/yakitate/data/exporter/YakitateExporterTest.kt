package com.aftab234.yakitate.data.exporter

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun buildFullBackupJsonAndParseFullBackupJsonRoundTripsWorkoutsAndWellnessData() {
        val json = YakitateExporter.buildFullBackupJson(
            goal = DailyGoalEntity(kcalTarget = 2250, waterTargetMl = 2600, targetWeightKg = 67.0),
            logs = listOf(
                FoodLogEntity(
                    dateIso = "2026-12-14",
                    mealSlot = "LUNCH",
                    name = "Penne al ragu",
                    grams = 250.0,
                    kcal = 380.0,
                    protein = 16.0,
                    carbs = 52.0,
                    fat = 11.0
                )
            ),
            waterLogs = listOf(WaterLogEntity("2026-12-14", 1500)),
            weightEntries = listOf(WeightEntryEntity("2026-12-14", 68.1, "Post run")),
            userFoods = listOf(
                FoodItemEntity(
                    name = "Custom Dal",
                    kcalPer100g = 115.0,
                    proteinPer100g = 6.5,
                    carbsPer100g = 19.0,
                    fatPer100g = 1.4,
                    source = "MANUAL",
                    isVerifiedPantry = true
                )
            ),
            recipes = listOf(
                RecipeWithIngredients(
                    recipe = RecipeEntity(id = 1, name = "Lunch Bowl", servings = 1.0, totalCookedGrams = 300.0),
                    ingredients = listOf(
                        RecipeIngredientEntity(
                            recipeId = 1,
                            ingredientName = "Chickpeas",
                            grams = 150.0,
                            kcalPer100g = 164.0,
                            proteinPer100g = 8.9,
                            carbsPer100g = 27.4,
                            fatPer100g = 2.6
                        )
                    )
                )
            ),
            workouts = listOf(
                WorkoutLogEntity(
                    dateIso = "2026-12-14",
                    startEpochMs = 1797240000000L,
                    workoutType = "Running",
                    durationMinutes = 35.0,
                    caloriesBurned = 340.0,
                    steps = 5100,
                    distanceKm = 5.2,
                    source = "MANUAL",
                    externalKey = "manual:1797240000000:Running"
                )
            ),
            exportedAtEpochMs = 1797245000000L
        )

        val parsed = YakitateExporter.parseFullBackupJson(json)
        assertNotNull(parsed.goal)
        assertEquals(2250, parsed.goal?.kcalTarget)
        assertEquals(1, parsed.logs.size)
        assertEquals("Penne al ragu", parsed.logs.first().name)
        assertEquals(1, parsed.waterLogs.size)
        assertEquals(1500, parsed.waterLogs.first().totalMl)
        assertEquals(1, parsed.weightEntries.size)
        assertEquals(68.1, parsed.weightEntries.first().weightKg, 0.001)
        assertEquals(1, parsed.pantryFoods.size)
        assertEquals("Custom Dal", parsed.pantryFoods.first().name)
        assertEquals(1, parsed.recipes.size)
        assertEquals("Lunch Bowl", parsed.recipes.first().first.name)
        assertEquals(1, parsed.workouts.size)
        assertEquals("Running", parsed.workouts.first().workoutType)
        assertEquals(35.0, parsed.workouts.first().durationMinutes, 0.001)
        assertEquals(340.0, parsed.workouts.first().caloriesBurned, 0.001)
        assertEquals(5100, parsed.workouts.first().steps)
    }

    @Test
    fun parseFullBackupJsonRemainsCompatibleWithV1BackupsWithoutWorkouts() {
        val v1Json = """
            {
              "app": "Yakitate Calorie Tracker",
              "versionName": "1.7.0",
              "exportedAtEpochMs": 1797192000000,
              "goals": {
                "kcalTarget": 2000,
                "proteinTarget": 130,
                "carbsTarget": 220,
                "fatTarget": 65,
                "fiberTarget": 30,
                "waterTargetMl": 2200,
                "fastingTargetHours": 16,
                "targetWeightKg": 70.0
              },
              "mealLogs": [
                {
                  "dateIso": "2026-12-12",
                  "mealSlot": "BREAKFAST",
                  "name": "Cappuccino",
                  "grams": 150.0,
                  "kcal": 72.0,
                  "protein": 3.8,
                  "carbs": 6.3,
                  "fat": 3.5,
                  "fiber": 0.0,
                  "sugars": 6.0,
                  "saturatedFat": 2.1,
                  "salt": 0.1,
                  "sodiumMg": 40.0,
                  "extraNutrientsJson": "{}",
                  "loggedAtEpochMs": 1797150000000,
                  "entryOrigin": "CURATED"
                }
              ],
              "waterLogs": [],
              "weightEntries": [],
              "pantryFoods": [],
              "recipes": []
            }
        """.trimIndent()

        val parsed = YakitateExporter.parseFullBackupJson(v1Json)
        assertEquals(2000, parsed.goal.kcalTarget)
        assertEquals(1, parsed.logs.size)
        assertEquals("Cappuccino", parsed.logs.first().name)
        assertTrue(parsed.workouts.isEmpty())
    }

    @Test
    fun roundTripsUnitAndServingSizeGrams() {
        val json = YakitateExporter.buildFullBackupJson(
            goal = DailyGoalEntity(kcalTarget = 2000),
            logs = listOf(
                FoodLogEntity(
                    dateIso = "2026-12-29",
                    mealSlot = "BREAKFAST",
                    name = "Latte intero",
                    grams = 250.0,
                    servingSizeGrams = 200.0,
                    unit = "ml",
                    kcal = 160.0,
                    protein = 8.2,
                    carbs = 12.2,
                    fat = 9.0
                )
            ),
            waterLogs = emptyList(),
            weightEntries = emptyList(),
            userFoods = listOf(
                FoodItemEntity(
                    name = "Latte intero",
                    kcalPer100g = 64.0,
                    proteinPer100g = 3.3,
                    carbsPer100g = 4.9,
                    fatPer100g = 3.6,
                    servingSizeGrams = 200.0,
                    unit = "ml",
                    source = "MANUAL"
                )
            ),
            recipes = emptyList(),
            exportedAtEpochMs = 1798500000000L
        )
        val parsed = YakitateExporter.parseFullBackupJson(json)
        val log = parsed.logs.single()
        assertEquals("ml", log.unit)
        assertEquals(200.0, log.servingSizeGrams, 0.01)
        assertEquals(250.0, log.grams, 0.01)
        assertEquals("ml", parsed.pantryFoods.single().unit)
    }
}
