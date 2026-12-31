package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class NextMealPromptBuilderTest {

    private val goal = DailyGoalEntity(
        kcalTarget = 2000,
        proteinTarget = 120,
        carbsTarget = 220,
        fatTarget = 65,
        fiberTarget = 30,
        waterTargetMl = 2500
    )

    private val sampleLogs = listOf(
        FoodLogEntity(
            dateIso = "2026-12-31",
            mealSlot = "BREAKFAST",
            name = "Greek yogurt",
            grams = 170.0,
            kcal = 165.0,
            protein = 17.0,
            carbs = 7.0,
            fat = 7.0,
            sugars = 6.0,
            extraNutrientsJson = """{"sugars_g":6.0}"""
        ),
        FoodLogEntity(
            dateIso = "2026-12-31",
            mealSlot = "LUNCH",
            name = "Pasta al pomodoro",
            grams = 220.0,
            kcal = 380.0,
            protein = 13.0,
            carbs = 68.0,
            fat = 6.0
        )
    )

    @Test
    fun buildsConciseEnglishPromptWithCuisineAndHonestHeadroom() {
        val state = WellnessState.build(
            settings = WellnessSettings(
                limits = listOf(NutrientLimit("kcal", min = 1800.0, max = 2100.0)),
                avoid = setOf("nuts"),
                waterTrackingEnabled = true
            ),
            skills = listOf(
                AiSkillPlugin(id = "p1", name = "My Rules", instructions = "UNIQUE_RULE_TEXT_XYZ", updatedAtEpochMs = 1L)
            ),
            activeIds = setOf("p1"),
            kcalTarget = 2000,
            weightKg = 70.0
        )
        val prompt = NextMealPromptBuilder.buildPrompt(
            NextMealPromptInput(
                targetSlot = MealSlot.DINNER,
                nowTime = LocalTime.of(19, 45),
                logs = sampleLogs,
                goal = goal,
                wellness = state,
                waterMl = 1200,
                cuisine = NextMealCuisine.ITALIAN,
                note = "quick, high protein",
                includePluginRules = false,
                isItalian = false
            )
        )
        assertTrue(prompt.contains("Dinner"))
        assertTrue(prompt.contains("Italian"))
        assertTrue(prompt.contains("Greek yogurt (165 kcal)"))
        assertTrue(prompt.contains("Pasta al pomodoro (380 kcal)"))
        assertTrue(prompt.contains("Calories today: 545 / 2000 kcal (1455 kcal left"))
        assertTrue(prompt.contains("min 1255–max 1555"))
        assertTrue(prompt.contains("P 30/120g (90g left)"))
        // One log lacks sugars_g, so total sugars must be shown with honest `>=` prefix.
        assertTrue(prompt.contains("Sugars >=6"))
        assertTrue(prompt.contains("Water: 1200/2500 ml"))
        assertFalse("Caffeine should be omitted at 0 mg with no explicit limit", prompt.contains("Caffeine"))
        assertTrue(prompt.contains("Avoid: tree nuts"))
        assertTrue(prompt.contains("Note: quick, high protein"))
        assertTrue(prompt.contains("NOT what I ate"))
        assertTrue(prompt.contains("Total: <kcal> kcal"))
        assertFalse("Must never embed fake example calories in prompt", prompt.contains("240 kcal"))
        assertFalse("Must never embed fake example calories in prompt", prompt.contains("190 kcal"))
        assertFalse("Plugin rules must stay excluded by default", prompt.contains("UNIQUE_RULE_TEXT_XYZ"))
    }

    @Test
    fun overTargetPromptIsExplicitAndSummarizesOverflowCalories() {
        val manyLogs = (1..11).map { i ->
            FoodLogEntity(
                dateIso = "2026-12-31",
                mealSlot = if (i <= 5) "LUNCH" else "DINNER",
                name = "Dish $i",
                grams = 150.0,
                kcal = if (i == 1) 580.0 else 200.0,
                protein = 12.0,
                carbs = 25.0,
                fat = 8.0
            )
        }
        val state = WellnessState.build(
            settings = WellnessSettings(
                limits = listOf(NutrientLimit("kcal", min = 1800.0, max = 2000.0)),
                waterTrackingEnabled = true
            ),
            skills = emptyList(),
            activeIds = emptySet(),
            kcalTarget = 2000,
            weightKg = 70.0
        )
        val prompt = NextMealPromptBuilder.buildPrompt(
            NextMealPromptInput(
                targetSlot = MealSlot.SNACK,
                nowTime = LocalTime.of(21, 10),
                logs = manyLogs,
                goal = goal,
                wellness = state,
                waterMl = 1800,
                cuisine = NextMealCuisine.INDIAN,
                isItalian = false
            )
        )
        assertTrue(prompt.contains("Calories today: 2580 / 2000 kcal — ALREADY OVER TARGET by 580 kcal (0 kcal left)."))
        assertFalse(prompt.contains("Remaining: 580"))
        assertFalse(prompt.contains("min 0–max 0"))
        assertTrue(prompt.contains("skipping extra calories"))
        assertTrue(prompt.contains("Dish 1 (580 kcal)"))
        assertTrue(prompt.contains("+2 more (400 kcal)"))
        assertTrue(prompt.contains("P 132/120g (+12g over)"))
        assertFalse(prompt.contains("240 kcal"))
        val sys = NextMealPromptBuilder.systemInstructionsForApi(state)
        assertFalse(sys.contains("240 kcal"))
        assertFalse(sys.contains("190 kcal"))
    }

    @Test
    fun includesPluginRulesOnlyWhenRequestedAndRespectsWaterToggle() {
        val state = WellnessState.build(
            settings = WellnessSettings(waterTrackingEnabled = false),
            skills = listOf(
                AiSkillPlugin(id = "p1", name = "Indian Home", instructions = "Prefer dal and roti at dinner", updatedAtEpochMs = 1L)
            ),
            activeIds = setOf("p1"),
            kcalTarget = 2000,
            weightKg = 70.0
        )
        val prompt = NextMealPromptBuilder.buildPrompt(
            NextMealPromptInput(
                targetSlot = MealSlot.DINNER,
                nowTime = LocalTime.of(20, 15),
                logs = sampleLogs,
                goal = goal,
                wellness = state,
                waterMl = 0,
                cuisine = NextMealCuisine.INDIAN,
                includePluginRules = true,
                isItalian = true
            )
        )
        assertTrue(prompt.contains("Indiana"))
        assertTrue(prompt.contains("Prefer dal and roti at dinner"))
        assertFalse("Water line should be hidden when tracking is off", prompt.contains("Acqua:"))
    }
}
