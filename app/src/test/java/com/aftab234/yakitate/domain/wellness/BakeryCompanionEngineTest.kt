package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BakeryCompanionEngineTest {

    @Test
    fun computeStreaksCalculatesCurrentAndBestStreaksProperly() {
        val today = LocalDate.of(2026, 12, 13)
        val dates = listOf(
            "2026-12-13",
            "2026-12-12",
            "2026-12-11",
            "2026-12-08",
            "2026-12-07",
            "2026-12-06",
            "2026-12-05"
        )
        val stats = BakeryCompanionEngine.computeStreaks(dates, today = today)
        assertEquals(3, stats.currentStreak)
        assertEquals(4, stats.bestStreak)
        assertEquals(7, stats.totalLoggedDays)

        assertTrue(CompanionOutfit.CHRISTMAS.isUnlocked(0))
        assertTrue(CompanionOutfit.BOLOGNA_AUTUMN.isUnlocked(stats.totalLoggedDays))
        assertTrue(CompanionOutfit.MATCHA_SPRING.isUnlocked(stats.totalLoggedDays))
        assertFalse(CompanionOutfit.STARLIGHT.isUnlocked(stats.totalLoggedDays))
    }

    @Test
    fun evaluateDailyCompanionRewardsHighProteinAndBalancedCalories() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28, waterTargetMl = 2000)
        val streak = StreakStats(currentStreak = 5, bestStreak = 5, totalLoggedDays = 5)

        val status = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 1950.0,
            totalProtein = 145.0,
            totalFiber = 28.0,
            totalSodiumMg = 1600.0,
            waterMl = 2000,
            goal = goal,
            streak = streak
        )
        assertTrue("Expected high score, got ${status.balanceScore}", status.balanceScore >= 90)
        assertEquals("Golden Crust!", status.moodTitle)
        assertTrue(status.badgeLabel.contains("5d"))
    }

    @Test
    fun computeInsightsComputesAveragesGoalHitsAndBestDay() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28)
        val rows = listOf(
            DailySummaryRow("2026-12-11", 1980.0, 140.0, 210.0, 62.0, 30.0, 1700.0, 4),
            DailySummaryRow("2026-12-12", 1400.0, 70.0, 180.0, 45.0, 15.0, 2600.0, 3),
            DailySummaryRow("2026-12-13", 2050.0, 130.0, 225.0, 66.0, 26.0, 1900.0, 4)
        )

        val insights = BakeryCompanionEngine.computeInsights(rows, goal)
        assertEquals(3, insights.daysLogged)
        assertEquals(2, insights.goalHitDays)
        assertEquals("2026-12-11", insights.bestDayIso)
        assertTrue(insights.tips.isNotEmpty())
    }

    @Test
    fun evaluateDailyCompanionShowsHydrationStartedWhenOnlyWaterLogged() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28, waterTargetMl = 2000)
        val streak = StreakStats(currentStreak = 0, bestStreak = 189, totalLoggedDays = 189)

        val status = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 0.0,
            totalProtein = 0.0,
            totalFiber = 0.0,
            totalSodiumMg = 0.0,
            waterMl = 250,
            goal = goal,
            streak = streak
        )
        assertEquals(0, status.balanceScore)
        assertEquals("Hydration Started!", status.moodTitle)
        assertTrue(status.badgeLabel.contains("Hydrating"))
        assertTrue(status.message.contains("250 ml"))
    }

    @Test
    fun evaluateDailyCompanionSupportsItalianLocalization() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28, waterTargetMl = 2000)
        val streak = StreakStats(currentStreak = 4, bestStreak = 4, totalLoggedDays = 4)

        val readyIt = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 0.0,
            totalProtein = 0.0,
            totalFiber = 0.0,
            totalSodiumMg = 0.0,
            waterMl = 0,
            goal = goal,
            streak = streak,
            isItalian = true
        )
        assertEquals("Forno in riscaldamento", readyIt.moodTitle)
        assertTrue(readyIt.badgeLabel.startsWith("Pronto"))

        val scoredIt = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 1950.0,
            totalProtein = 145.0,
            totalFiber = 28.0,
            totalSodiumMg = 1600.0,
            waterMl = 2000,
            goal = goal,
            streak = streak,
            isItalian = true
        )
        assertEquals("Crosta Dorata!", scoredIt.moodTitle)
        assertTrue(scoredIt.badgeLabel.startsWith("Punteggio"))
    }

    @Test
    fun streakFreezesEarnAndBridgeMissedSingleDay() {
        val today = LocalDate.of(2026, 12, 14)
        // Log 7 consecutive days (Dec 6 .. Dec 12) -> earns 1 freeze, skip Dec 13, log Dec 14
        val dates = listOf(
            "2026-12-06",
            "2026-12-07",
            "2026-12-08",
            "2026-12-09",
            "2026-12-10",
            "2026-12-11",
            "2026-12-12",
            "2026-12-14"
        )
        val stats = BakeryCompanionEngine.computeStreaks(dates, today = today)
        assertEquals(8, stats.totalLoggedDays)
        assertEquals(8, stats.currentStreak)
        assertEquals(8, stats.bestStreak)
        assertEquals(0, stats.availableFreezes)
        assertTrue("Expected Dec 13 to be bridged by freeze", "2026-12-13" in stats.frozenDatesIso)
        assertEquals(7, stats.last7Days.size)
        val dec13Cell = stats.last7Days.first { it.dateIso == "2026-12-13" }
        assertEquals(DayFlameState.FROZEN, dec13Cell.state)
        val dec14Cell = stats.last7Days.first { it.dateIso == "2026-12-14" }
        assertEquals(DayFlameState.LOGGED, dec14Cell.state)
    }

    @Test
    fun hiddenNumbersMeanNoAmountsScoresOrVerdictsOnEating() {
        listOf(300.0, 2000.0, 4000.0).forEach { kcal ->
            listOf(true, false).forEach { italian ->
                val status = BakeryCompanionEngine.evaluateDailyCompanion(
                    totalKcal = kcal, totalProtein = 20.0, totalFiber = 5.0, totalSodiumMg = 3000.0, waterMl = 1500,
                    goal = DailyGoalEntity(), streak = StreakStats(0, 0, 0), isItalian = italian, hideNumbers = true
                )
                val text = status.moodTitle + status.message + status.badgeLabel
                assertTrue(text, text.none { it.isDigit() })
            }
        }
    }

    @Test
    fun newYearOutfitUnlockedAndWaterTrackingCanBeDisabled() {
        assertTrue(CompanionOutfit.NEW_YEAR.isUnlocked(0))
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28, waterTargetMl = 2500)
        val streak = StreakStats(currentStreak = 3, bestStreak = 3, totalLoggedDays = 3)
        val status = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 1950.0,
            totalProtein = 145.0,
            totalFiber = 28.0,
            totalSodiumMg = 1600.0,
            waterMl = 0,
            goal = goal,
            streak = streak,
            waterTrackingEnabled = false
        )
        // With water tracking disabled, 0 ml water must not drag score down or prompt hydration
        assertTrue("Expected high score without water penalty, got ${status.balanceScore}", status.balanceScore >= 90)
        assertFalse(status.moodTitle.contains("Hydrat", ignoreCase = true))
    }

    @Test
    fun calorieRangeDailyTargetToMaxGivesFullCalorieAccuracy() {
        val goal = DailyGoalEntity(kcalTarget = 2000, proteinTarget = 140, fiberTarget = 28, waterTargetMl = 2000)
        val streak = StreakStats(currentStreak = 4, bestStreak = 4, totalLoggedDays = 4)
        val status = BakeryCompanionEngine.evaluateDailyCompanion(
            totalKcal = 1700.0,
            totalProtein = 140.0,
            totalFiber = 28.0,
            totalSodiumMg = 1500.0,
            waterMl = 2000,
            goal = goal,
            streak = streak,
            calorieMinKcal = 1640
        )
        assertEquals(100, status.balanceScore)
        assertEquals("Golden Crust!", status.moodTitle)
    }
}
