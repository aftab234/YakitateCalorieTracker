package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.WorkoutLogEntity
import kotlin.math.roundToInt

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class DailyActivitySnapshot(
    val dateIso: String,
    val steps: Long = 0L,
    val activeKcal: Double = 0.0
)

/**
 * Pure JVM helper for Health Connect activity calculations, workout mapping,
 * and optional eat-back calorie adjustment.
 */
object HealthConnectMapper {

    fun effectiveCalorieTarget(
        baseKcalTarget: Int,
        activeBurnedKcal: Double,
        eatBackEnabled: Boolean
    ): Int {
        if (!eatBackEnabled || !activeBurnedKcal.isFinite() || activeBurnedKcal <= 0.0) {
            return baseKcalTarget
        }
        val extra = activeBurnedKcal.roundToInt().coerceIn(0, 2000)
        return baseKcalTarget + extra
    }

    /**
     * Combines Health Connect active calories (which already include Mi Fitness / Health Connect
     * exercise sessions) with non-Health-Connect workouts (`MANUAL`, `EXTERNAL_IMPORT`) without
     * double-counting synced Health Connect sessions.
     */
    fun resolveDisplayedBurnedKcal(
        hcActiveKcal: Double,
        dateWorkouts: List<WorkoutLogEntity>
    ): Double {
        val hcSafe = if (hcActiveKcal.isFinite() && hcActiveKcal > 0.0) hcActiveKcal else 0.0
        val (hcWorkouts, nonHcWorkouts) = dateWorkouts.partition { it.source == "HEALTH_CONNECT" }
        val hcWorkoutSum = hcWorkouts.sumOf {
            if (it.caloriesBurned.isFinite() && it.caloriesBurned > 0.0) it.caloriesBurned else 0.0
        }
        val nonHcWorkoutSum = nonHcWorkouts.sumOf {
            if (it.caloriesBurned.isFinite() && it.caloriesBurned > 0.0) it.caloriesBurned else 0.0
        }
        return maxOf(hcSafe, hcWorkoutSum) + nonHcWorkoutSum
    }

    /**
     * Combines Health Connect daily steps with non-Health-Connect workout steps without
     * double-counting steps already aggregated by Health Connect.
     */
    fun resolveDisplayedSteps(
        hcSteps: Long,
        dateWorkouts: List<WorkoutLogEntity>
    ): Long {
        val safeHcSteps = hcSteps.coerceAtLeast(0L)
        val (hcWorkouts, nonHcWorkouts) = dateWorkouts.partition { it.source == "HEALTH_CONNECT" }
        val hcWorkoutSteps = hcWorkouts.sumOf { it.steps.coerceAtLeast(0).toLong() }
        val nonHcWorkoutSteps = nonHcWorkouts.sumOf { it.steps.coerceAtLeast(0).toLong() }
        return maxOf(safeHcSteps, hcWorkoutSteps) + nonHcWorkoutSteps
    }

    /**
     * Maps common Health Connect `ExerciseSessionRecord.EXERCISE_TYPE_*` integers
     * without requiring Android framework classes inside unit tests.
     */
    fun mapExerciseTypeLabel(exerciseType: Int, isItalian: Boolean): String = when (exerciseType) {
        79 -> if (isItalian) "Camminata" else "Walking"
        56 -> if (isItalian) "Corsa" else "Running"
        8, 9 -> if (isItalian) "Ciclismo" else "Cycling"
        80, 81 -> if (isItalian) "Pesi / Forza" else "Strength Training"
        83 -> if (isItalian) "Yoga" else "Yoga"
        74, 75 -> if (isItalian) "Nuoto" else "Swimming"
        37 -> if (isItalian) "Trekking" else "Hiking"
        36 -> if (isItalian) "HIIT" else "HIIT"
        64, 65 -> if (isItalian) "Calcio" else "Football / Soccer"
        5 -> if (isItalian) "Basket" else "Basketball"
        76 -> if (isItalian) "Tennis" else "Tennis"
        20 -> if (isItalian) "Ellittica" else "Elliptical"
        55 -> if (isItalian) "Vogatore" else "Rowing"
        else -> if (isItalian) "Allenamento" else "Workout"
    }
}
