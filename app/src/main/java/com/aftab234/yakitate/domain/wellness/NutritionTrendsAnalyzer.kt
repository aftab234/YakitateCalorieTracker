package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FoodLogEntity
import kotlin.math.roundToInt

data class TopContributor(
    val name: String,
    val totalValue: Double,
    val sharePercent: Double,
    val occurrences: Int
)

data class TrendsReport(
    val daysWindow: Int,
    val daysLogged: Int,
    val goalHitDays: Int,
    val proteinPerKg: Double?,
    val avgKcal: Double,
    val avgProtein: Double,
    val avgCarbs: Double,
    val avgFat: Double,
    val avgFiber: Double,
    val avgSodiumMg: Double,
    val topCalories: List<TopContributor>,
    val topSodium: List<TopContributor>,
    val topProtein: List<TopContributor>,
    val dailyBars: List<DailySummaryRow>
)

object NutritionTrendsAnalyzer {

    fun analyze(
        logsInWindow: List<FoodLogEntity>,
        summariesInWindow: List<DailySummaryRow>,
        goal: DailyGoalEntity,
        latestWeightKg: Double?,
        daysWindow: Int
    ): TrendsReport {
        val activeDays = summariesInWindow.filter { it.totalKcal > 0.0 || it.mealCount > 0 }
        val daysLogged = activeDays.size
        val denom = daysLogged.coerceAtLeast(1).toDouble()

        val avgKcal = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalKcal } / denom
        val avgProtein = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalProtein } / denom
        val avgCarbs = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalCarbs } / denom
        val avgFat = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalFat } / denom
        val avgFiber = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalFiber } / denom
        val avgSodiumMg = if (daysLogged == 0) 0.0 else activeDays.sumOf { it.totalSodiumMg } / denom

        val lowerBound = goal.kcalTarget * 0.85
        val upperBound = goal.kcalTarget * 1.15
        val goalHitDays = activeDays.count { it.totalKcal in lowerBound..upperBound }

        val proteinPerKg = if (latestWeightKg != null && latestWeightKg > 0.0 && daysLogged > 0) {
            ((avgProtein / latestWeightKg) * 100.0).roundToInt() / 100.0
        } else {
            null
        }

        val topCalories = rankContributors(logsInWindow) { it.kcal }
        val topSodium = rankContributors(logsInWindow) {
            if (it.sodiumMg > 0.0) it.sodiumMg else it.salt * 400.0
        }
        val topProtein = rankContributors(logsInWindow) { it.protein }

        return TrendsReport(
            daysWindow = daysWindow,
            daysLogged = daysLogged,
            goalHitDays = goalHitDays,
            proteinPerKg = proteinPerKg,
            avgKcal = avgKcal,
            avgProtein = avgProtein,
            avgCarbs = avgCarbs,
            avgFat = avgFat,
            avgFiber = avgFiber,
            avgSodiumMg = avgSodiumMg,
            topCalories = topCalories,
            topSodium = topSodium,
            topProtein = topProtein,
            dailyBars = summariesInWindow.sortedBy { it.dateIso }
        )
    }

    private inline fun rankContributors(
        logs: List<FoodLogEntity>,
        metric: (FoodLogEntity) -> Double
    ): List<TopContributor> {
        if (logs.isEmpty()) return emptyList()
        var grandTotal = 0.0
        val grouped = linkedMapOf<String, Pair<Double, Int>>()
        for (log in logs) {
            val value = metric(log).coerceAtLeast(0.0)
            if (value <= 0.0) continue
            grandTotal += value
            val cleanName = log.name.trim().ifBlank { "Food" }
            val prev = grouped[cleanName]
            grouped[cleanName] = if (prev == null) {
                value to 1
            } else {
                (prev.first + value) to (prev.second + 1)
            }
        }
        if (grandTotal <= 0.0) return emptyList()
        return grouped.entries
            .sortedByDescending { it.value.first }
            .take(5)
            .map { (name, pair) ->
                val share = ((pair.first / grandTotal) * 1000.0).roundToInt() / 10.0
                TopContributor(
                    name = name,
                    totalValue = pair.first,
                    sharePercent = share,
                    occurrences = pair.second
                )
            }
    }
}
