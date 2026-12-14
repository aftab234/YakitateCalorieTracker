package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.WorkoutLogEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthConnectMapperTest {

    @Test
    fun effectiveCalorieTargetAddsBurnedOnlyWhenEnabledAndClampsExtra() {
        assertEquals(2000, HealthConnectMapper.effectiveCalorieTarget(2000, 450.0, eatBackEnabled = false))
        assertEquals(2450, HealthConnectMapper.effectiveCalorieTarget(2000, 450.4, eatBackEnabled = true))
        assertEquals(2451, HealthConnectMapper.effectiveCalorieTarget(2000, 450.6, eatBackEnabled = true))
        assertEquals(4000, HealthConnectMapper.effectiveCalorieTarget(2000, 3500.0, eatBackEnabled = true))
        assertEquals(2000, HealthConnectMapper.effectiveCalorieTarget(2000, -100.0, eatBackEnabled = true))
    }

    @Test
    fun resolveDisplayedBurnedKcalPreventsDoubleCountingHealthConnectWorkouts() {
        val mixedWorkouts = listOf(
            WorkoutLogEntity(
                dateIso = "2026-12-14",
                startEpochMs = 1000L,
                workoutType = "Running",
                durationMinutes = 30.0,
                caloriesBurned = 310.0,
                source = "HEALTH_CONNECT",
                externalKey = "hc:1"
            ),
            WorkoutLogEntity(
                dateIso = "2026-12-14",
                startEpochMs = 2000L,
                workoutType = "Cycling",
                durationMinutes = 20.0,
                caloriesBurned = 140.0,
                source = "MANUAL",
                externalKey = "manual:2"
            )
        )

        // Mi Fitness / HC active calories (420) already cover HC Running (310); non-HC manual Cycling (140) stacks on top.
        assertEquals(560.0, HealthConnectMapper.resolveDisplayedBurnedKcal(420.0, mixedWorkouts), 0.001)

        // HC-only workout does not double-count against higher HC daily active calories (600 > 310 -> 600).
        assertEquals(600.0, HealthConnectMapper.resolveDisplayedBurnedKcal(600.0, listOf(mixedWorkouts.first())), 0.001)

        // Falls back cleanly when HC active calories are 0.
        assertEquals(450.0, HealthConnectMapper.resolveDisplayedBurnedKcal(0.0, mixedWorkouts), 0.001)

        // External CSV-imported workout stacks alongside manual and maxOf(hcSafe, hcWorkoutSum).
        val withExternal = mixedWorkouts + WorkoutLogEntity(
            dateIso = "2026-12-14",
            startEpochMs = 3000L,
            workoutType = "Swimming",
            durationMinutes = 25.0,
            caloriesBurned = 100.0,
            source = "EXTERNAL_IMPORT",
            externalKey = "ext:3"
        )
        assertEquals(550.0, HealthConnectMapper.resolveDisplayedBurnedKcal(200.0, withExternal), 0.001)
    }

    @Test
    fun resolveDisplayedStepsAddsNonHealthConnectStepsWithoutDoubleCounting() {
        val workouts = listOf(
            WorkoutLogEntity(
                dateIso = "2026-12-14",
                startEpochMs = 1000L,
                workoutType = "Running",
                durationMinutes = 30.0,
                caloriesBurned = 310.0,
                steps = 2000,
                source = "HEALTH_CONNECT",
                externalKey = "hc:1"
            ),
            WorkoutLogEntity(
                dateIso = "2026-12-14",
                startEpochMs = 2000L,
                workoutType = "Walking",
                durationMinutes = 20.0,
                caloriesBurned = 90.0,
                steps = 1500,
                source = "MANUAL",
                externalKey = "manual:2"
            )
        )

        assertEquals(7500L, HealthConnectMapper.resolveDisplayedSteps(6000L, workouts))
        assertEquals(3500L, HealthConnectMapper.resolveDisplayedSteps(0L, workouts))
    }

    @Test
    fun effectiveCalorieTargetMatchesHomeGaugeWithBurnedExerciseBonus() {
        val base = 1640
        val burned = 754.0
        val effective = HealthConnectMapper.effectiveCalorieTarget(base, burned, eatBackEnabled = true)
        assertEquals(2394, effective)
        assertEquals(754, effective - base)
        assertEquals(1640, HealthConnectMapper.effectiveCalorieTarget(base, burned, eatBackEnabled = false))
    }

    @Test
    fun mapExerciseTypeLabelSupportsEnglishAndItalian() {
        assertEquals("Walking", HealthConnectMapper.mapExerciseTypeLabel(79, isItalian = false))
        assertEquals("Camminata", HealthConnectMapper.mapExerciseTypeLabel(79, isItalian = true))
        assertEquals("Running", HealthConnectMapper.mapExerciseTypeLabel(56, isItalian = false))
        assertEquals("Corsa", HealthConnectMapper.mapExerciseTypeLabel(56, isItalian = true))
        assertEquals("Cycling", HealthConnectMapper.mapExerciseTypeLabel(8, isItalian = false))
        assertEquals("Ciclismo", HealthConnectMapper.mapExerciseTypeLabel(8, isItalian = true))
        assertEquals("Strength Training", HealthConnectMapper.mapExerciseTypeLabel(80, isItalian = false))
        assertEquals("Pesi / Forza", HealthConnectMapper.mapExerciseTypeLabel(80, isItalian = true))
        assertEquals("Yoga", HealthConnectMapper.mapExerciseTypeLabel(83, isItalian = false))
        assertEquals("Yoga", HealthConnectMapper.mapExerciseTypeLabel(83, isItalian = true))
        assertEquals("Workout", HealthConnectMapper.mapExerciseTypeLabel(999, isItalian = false))
        assertEquals("Allenamento", HealthConnectMapper.mapExerciseTypeLabel(999, isItalian = true))
    }
}
