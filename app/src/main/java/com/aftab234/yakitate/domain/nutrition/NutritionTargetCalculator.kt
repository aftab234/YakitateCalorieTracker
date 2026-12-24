package com.aftab234.yakitate.domain.nutrition

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

enum class BiologicalSex {
    MALE,
    FEMALE,

    /** Not given: the formula uses the middle of the two offsets and the higher calorie floor. */
    UNSPECIFIED
}

enum class ActivityLevel(val multiplier: Double, val waterBonusMl: Int) {
    SEDENTARY(1.2, 0),
    LIGHT(1.375, 150),
    MODERATE(1.55, 300),
    VERY_ACTIVE(1.725, 450),
    ATHLETE(1.9, 500)
}

enum class GoalPace(
    val weeklyKg: Double,
    val lossKcalDelta: Int,
    val gainKcalDelta: Int
) {
    GENTLE(0.25, -275, 250),
    STEADY(0.50, -550, 400),
    FOCUSED(0.75, -825, 500)
}

enum class MacroStyle {
    BALANCED,
    HIGH_PROTEIN,
    LOWER_CARB
}

enum class GoalDirection {
    LOSE,
    MAINTAIN,
    GAIN
}

data class TargetCalculatorInput(
    val sex: BiologicalSex,
    val ageYears: Int,
    val heightCm: Double,
    val currentWeightKg: Double,
    val goalWeightKg: Double,
    val activityLevel: ActivityLevel,
    val pace: GoalPace = GoalPace.STEADY,
    val macroStyle: MacroStyle = MacroStyle.BALANCED
)

data class CalculatedTargets(
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val waterMl: Int,
    val currentBmi: Double,
    val goalBmi: Double,
    val estimatedWeeksToGoal: Int?,
    val direction: GoalDirection,
    val hitSafetyFloor: Boolean,
    val activeBurnTargetKcal: Int = 400,
    val dailyStepsTarget: Int = 8000
)

/**
 * Calorie & nutrient targets from published formulas: a starting point, not medical advice.
 *
 * Uses:
 * - Mifflin-St Jeor (1990) resting metabolic rate (BMR)
 * - Activity multipliers for total daily energy expenditure (TDEE)
 * - The app's lowest targets: 1,500 kcal (male or not given) and 1,200 kcal (female)
 * - ISSN protein guidelines, WHO/EFSA fat ranges, and Atwater carb remainder
 * - IOM/EFSA 14 g per 1,000 kcal fiber & 35 ml/kg + activity hydration baseline
 */
object NutritionTargetCalculator {

    private const val MALE_SAFETY_FLOOR_KCAL = 1500
    private const val FEMALE_SAFETY_FLOOR_KCAL = 1200
    private const val KCAL_PER_KG_BODY_WEIGHT = 7700.0

    fun calculateOrNull(input: TargetCalculatorInput): CalculatedTargets? {
        if (input.ageYears !in 14..100) return null
        if (!input.heightCm.isFinite() || input.heightCm !in 100.0..250.0) return null
        if (!input.currentWeightKg.isFinite() || input.currentWeightKg !in 30.0..300.0) return null
        if (!input.goalWeightKg.isFinite() || input.goalWeightKg !in 30.0..300.0) return null

        val sexOffset = when (input.sex) {
            BiologicalSex.MALE -> 5.0
            BiologicalSex.FEMALE -> -161.0
            BiologicalSex.UNSPECIFIED -> -78.0
        }
        val rawBmr = 10.0 * input.currentWeightKg + 6.25 * input.heightCm - 5.0 * input.ageYears + sexOffset
        val bmrKcal = round(rawBmr).toInt().coerceAtLeast(800)
        val tdeeKcal = round(rawBmr * input.activityLevel.multiplier).toInt().coerceAtLeast(bmrKcal)

        val diffKg = input.goalWeightKg - input.currentWeightKg
        val direction = when {
            diffKg < -0.5 -> GoalDirection.LOSE
            diffKg > 0.5 -> GoalDirection.GAIN
            else -> GoalDirection.MAINTAIN
        }

        val dailyDelta = when (direction) {
            GoalDirection.LOSE -> input.pace.lossKcalDelta
            GoalDirection.MAINTAIN -> 0
            GoalDirection.GAIN -> input.pace.gainKcalDelta
        }

        val safetyFloor = if (input.sex == BiologicalSex.FEMALE) FEMALE_SAFETY_FLOOR_KCAL else MALE_SAFETY_FLOOR_KCAL
        val rawTarget = tdeeKcal + dailyDelta
        val hitSafetyFloor = rawTarget < safetyFloor
        val targetKcal = if (hitSafetyFloor) {
            safetyFloor
        } else {
            (round(rawTarget / 10.0) * 10.0).toInt().coerceAtLeast(safetyFloor)
        }

        val estimatedWeeksToGoal = if (direction == GoalDirection.MAINTAIN) {
            null
        } else {
            val effectiveDailyDelta = abs(tdeeKcal - targetKcal)
            if (effectiveDailyDelta >= 50) {
                val effectiveWeeklyKg = (effectiveDailyDelta * 7.0) / KCAL_PER_KG_BODY_WEIGHT
                ceil(abs(diffKg) / effectiveWeeklyKg).toInt().coerceAtLeast(1)
            } else {
                null
            }
        }

        val referenceWeightKg = if (direction == GoalDirection.LOSE) {
            min(input.currentWeightKg, input.goalWeightKg).coerceAtLeast(40.0)
        } else {
            input.currentWeightKg
        }

        val baseProteinPerKg = when (direction) {
            GoalDirection.LOSE -> 1.8
            GoalDirection.MAINTAIN -> 1.5
            GoalDirection.GAIN -> 1.7
        }
        val styleProteinBonus = when (input.macroStyle) {
            MacroStyle.BALANCED -> 0.0
            MacroStyle.HIGH_PROTEIN -> 0.25
            MacroStyle.LOWER_CARB -> 0.15
        }
        val minProteinG = max(50, round(0.8 * referenceWeightKg).toInt())
        val maxProteinG = floor((targetKcal * 0.40) / 4.0).toInt().coerceAtLeast(minProteinG)
        val proteinG = round(referenceWeightKg * (baseProteinPerKg + styleProteinBonus))
            .toInt()
            .coerceIn(minProteinG, maxProteinG)

        val fatShare = when (input.macroStyle) {
            MacroStyle.BALANCED -> 0.28
            MacroStyle.HIGH_PROTEIN -> 0.25
            MacroStyle.LOWER_CARB -> 0.35
        }
        val rawFatG = round((targetKcal * fatShare) / 9.0).toInt()
        val minFatG = max(35, round(0.7 * referenceWeightKg).toInt())
        val remainingAfterProteinKcal = (targetKcal - proteinG * 4).coerceAtLeast(0)
        val preferredFatCapG = ((remainingAfterProteinKcal - 200).coerceAtLeast(0)) / 9
        val absoluteFatCapG = remainingAfterProteinKcal / 9
        val fatCapG = max(preferredFatCapG, min(minFatG, absoluteFatCapG))
        val fatG = max(minFatG, rawFatG).coerceAtMost(fatCapG)

        val carbsG = max(0, round((targetKcal - proteinG * 4.0 - fatG * 9.0) / 4.0).toInt())
        val fiberG = round((targetKcal / 1000.0) * 14.0).toInt().coerceIn(25, 45)
        val waterMl = (round((input.currentWeightKg * 35.0 + input.activityLevel.waterBonusMl) / 250.0).toInt() * 250)
            .coerceIn(1500, 4000)

        val heightM = input.heightCm / 100.0
        val currentBmi = round((input.currentWeightKg / heightM.pow(2)) * 10.0) / 10.0
        val goalBmi = round((input.goalWeightKg / heightM.pow(2)) * 10.0) / 10.0

        // WHO / ACSM guidelines: ~250-350 kcal/d active burn for general health, 450-600+ kcal/d for fat loss/active
        val baseBurnKcal = when (input.activityLevel) {
            ActivityLevel.SEDENTARY -> 250
            ActivityLevel.LIGHT -> 350
            ActivityLevel.MODERATE -> 450
            ActivityLevel.VERY_ACTIVE -> 600
            ActivityLevel.ATHLETE -> 750
        }
        val activeBurnTargetKcal = (baseBurnKcal + if (direction == GoalDirection.LOSE) 50 else 0)
            .coerceIn(200, 900)
        val dailyStepsTarget = when (input.activityLevel) {
            ActivityLevel.SEDENTARY -> 6000
            ActivityLevel.LIGHT -> 7500
            ActivityLevel.MODERATE -> 9000
            ActivityLevel.VERY_ACTIVE -> 11000
            ActivityLevel.ATHLETE -> 13000
        }

        return CalculatedTargets(
            bmrKcal = bmrKcal,
            tdeeKcal = tdeeKcal,
            targetKcal = targetKcal,
            proteinG = proteinG,
            carbsG = carbsG,
            fatG = fatG,
            fiberG = fiberG,
            waterMl = waterMl,
            currentBmi = currentBmi,
            goalBmi = goalBmi,
            estimatedWeeksToGoal = estimatedWeeksToGoal,
            direction = direction,
            hitSafetyFloor = hitSafetyFloor,
            activeBurnTargetKcal = activeBurnTargetKcal,
            dailyStepsTarget = dailyStepsTarget
        )
    }
}
