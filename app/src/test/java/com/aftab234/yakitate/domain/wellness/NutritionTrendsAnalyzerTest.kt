package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FoodLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTrendsAnalyzerTest {

    @Test
    fun computesProteinPerKgAndTopContributorsAcrossCaloriesSodiumProtein() {
        val logs = listOf(
            FoodLogEntity(dateIso = "2026-12-12", mealSlot = "LUNCH", name = "Kebab Box", grams = 400.0, kcal = 720.0, protein = 45.0, carbs = 50.0, fat = 35.0, fiber = 4.0, sodiumMg = 1600.0),
            FoodLogEntity(dateIso = "2026-12-13", mealSlot = "LUNCH", name = "Kebab Box", grams = 400.0, kcal = 720.0, protein = 45.0, carbs = 50.0, fat = 35.0, fiber = 4.0, sodiumMg = 1600.0),
            FoodLogEntity(dateIso = "2026-12-13", mealSlot = "DINNER", name = "Greek Yogurt 0%", grams = 300.0, kcal = 180.0, protein = 30.0, carbs = 12.0, fat = 0.5, fiber = 0.0, sodiumMg = 120.0),
            FoodLogEntity(dateIso = "2026-12-14", mealSlot = "BREAKFAST", name = "Besan Chilla", grams = 200.0, kcal = 370.0, protein = 21.0, carbs = 44.0, fat = 11.0, fiber = 9.0, sodiumMg = 400.0)
        )
        val summaries = listOf(
            DailySummaryRow("2026-12-12", 720.0, 45.0, 50.0, 35.0, 4.0, 1600.0, 1),
            DailySummaryRow("2026-12-13", 900.0, 75.0, 62.0, 35.5, 4.0, 1720.0, 2),
            DailySummaryRow("2026-12-14", 370.0, 21.0, 44.0, 11.0, 9.0, 400.0, 1)
        )
        val report = NutritionTrendsAnalyzer.analyze(
            logsInWindow = logs,
            summariesInWindow = summaries,
            goal = DailyGoalEntity(kcalTarget = 900),
            latestWeightKg = 70.0,
            daysWindow = 7
        )

        assertEquals(3, report.daysLogged)
        assertEquals(1, report.goalHitDays) // 900 in 900 +/- 15%
        assertEquals("Kebab Box", report.topCalories.first().name)
        assertEquals(2, report.topCalories.first().occurrences)
        assertEquals("Kebab Box", report.topSodium.first().name)
        assertTrue(report.topSodium.first().sharePercent > 80.0)
        // avgProtein = (45 + 75 + 21) / 3 = 47 g; 47 / 70 = 0.67 g/kg
        assertEquals(0.67, report.proteinPerKg ?: 0.0, 0.02)

        val noWeightReport = NutritionTrendsAnalyzer.analyze(logs, summaries, DailyGoalEntity(), null, 7)
        assertNull(noWeightReport.proteinPerKg)
    }
}
