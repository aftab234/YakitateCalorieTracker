package com.aftab234.yakitate.domain.nutrition

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionTargetCalculatorTest {

    @Test
    fun maleSteadyFatLossComputesMifflinStJeorAndMacros() {
        // Male, 25y, 175 cm, 80 kg -> 72 kg, Moderate (1.55), Steady (-550)
        // BMR = 10*80 + 6.25*175 - 5*25 + 5 = 800 + 1093.75 - 125 + 5 = 1773.75 -> 1774
        // TDEE = 1773.75 * 1.55 = 2749.3125 -> 2749
        // Target = round((2749 - 550) / 10) * 10 = 2200 kcal
        val result = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.MALE,
                ageYears = 25,
                heightCm = 175.0,
                currentWeightKg = 80.0,
                goalWeightKg = 72.0,
                activityLevel = ActivityLevel.MODERATE,
                pace = GoalPace.STEADY,
                macroStyle = MacroStyle.BALANCED
            )
        )

        assertNotNull(result)
        result!!
        assertEquals(1774, result.bmrKcal)
        assertEquals(2749, result.tdeeKcal)
        assertEquals(2200, result.targetKcal)
        assertEquals(GoalDirection.LOSE, result.direction)
        assertFalse(result.hitSafetyFloor)
        assertEquals(26.1, result.currentBmi, 0.05)
        assertEquals(23.5, result.goalBmi, 0.05)
        assertTrue((result.estimatedWeeksToGoal ?: 0) in 14..18)
        // Protein reference weight = min(80, 72) = 72 kg -> 72 * 1.8 = 130 g
        assertEquals(130, result.proteinG)
        assertTrue(result.fiberG in 25..45)
        assertTrue(result.waterMl in 1500..4000)
        assertEquals(0, result.waterMl % 250)

        val atwaterSum = result.proteinG * 4 + result.carbsG * 4 + result.fatG * 9
        assertTrue("Expected Atwater macro sum ($atwaterSum) close to ${result.targetKcal}", abs(atwaterSum - result.targetKcal) <= 15)
    }

    @Test
    fun femaleMaintenanceUsesFemaleConstantAndNullWeeks() {
        // Female, 28y, 165 cm, 60 kg -> 60 kg, Light (1.375)
        // BMR = 10*60 + 6.25*165 - 5*28 - 161 = 600 + 1031.25 - 140 - 161 = 1330.25 -> 1330
        val result = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 28,
                heightCm = 165.0,
                currentWeightKg = 60.0,
                goalWeightKg = 60.2,
                activityLevel = ActivityLevel.LIGHT,
                pace = GoalPace.STEADY,
                macroStyle = MacroStyle.BALANCED
            )
        )

        assertNotNull(result)
        result!!
        assertEquals(1330, result.bmrKcal)
        assertEquals(1829, result.tdeeKcal)
        assertEquals(1830, result.targetKcal)
        assertEquals(GoalDirection.MAINTAIN, result.direction)
        assertNull(result.estimatedWeeksToGoal)
        assertFalse(result.hitSafetyFloor)
    }

    @Test
    fun safetyFloorClampsLowCalorieLossForMaleAndFemale() {
        val smallMale = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.MALE,
                ageYears = 45,
                heightCm = 162.0,
                currentWeightKg = 55.0,
                goalWeightKg = 50.0,
                activityLevel = ActivityLevel.SEDENTARY,
                pace = GoalPace.FOCUSED
            )
        )!!
        assertTrue(smallMale.hitSafetyFloor)
        assertEquals(1500, smallMale.targetKcal)

        val smallFemale = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 40,
                heightCm = 155.0,
                currentWeightKg = 50.0,
                goalWeightKg = 47.0,
                activityLevel = ActivityLevel.SEDENTARY,
                pace = GoalPace.FOCUSED
            )
        )!!
        assertTrue(smallFemale.hitSafetyFloor)
        assertEquals(1200, smallFemale.targetKcal)
    }

    @Test
    fun leanGainAddsControlledSurplusAndPositiveWeeks() {
        val gain = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.MALE,
                ageYears = 22,
                heightCm = 178.0,
                currentWeightKg = 64.0,
                goalWeightKg = 70.0,
                activityLevel = ActivityLevel.MODERATE,
                pace = GoalPace.STEADY,
                macroStyle = MacroStyle.BALANCED
            )
        )!!

        assertEquals(GoalDirection.GAIN, gain.direction)
        assertTrue(gain.targetKcal > gain.tdeeKcal)
        assertEquals(gain.tdeeKcal + 400, gain.targetKcal - (gain.targetKcal - (gain.tdeeKcal + 400)).coerceIn(-5, 5))
        assertTrue((gain.estimatedWeeksToGoal ?: 0) > 10)
    }

    @Test
    fun macroStylesShiftProteinAndFatConsistentWithTargetCalories() {
        val baseInput = TargetCalculatorInput(
            sex = BiologicalSex.MALE,
            ageYears = 30,
            heightCm = 178.0,
            currentWeightKg = 78.0,
            goalWeightKg = 78.0,
            activityLevel = ActivityLevel.MODERATE
        )
        val balanced = NutritionTargetCalculator.calculateOrNull(baseInput.copy(macroStyle = MacroStyle.BALANCED))!!
        val highProtein = NutritionTargetCalculator.calculateOrNull(baseInput.copy(macroStyle = MacroStyle.HIGH_PROTEIN))!!
        val lowerCarb = NutritionTargetCalculator.calculateOrNull(baseInput.copy(macroStyle = MacroStyle.LOWER_CARB))!!

        assertTrue(highProtein.proteinG > balanced.proteinG)
        assertTrue(lowerCarb.fatG > balanced.fatG)
        assertTrue(lowerCarb.carbsG < balanced.carbsG)

        listOf(balanced, highProtein, lowerCarb).forEach {
            val kcal = it.proteinG * 4 + it.carbsG * 4 + it.fatG * 9
            assertTrue(abs(kcal - it.targetKcal) <= 15)
        }
    }

    @Test
    fun fiberAndWaterStayWithinClinicalBounds() {
        val heavyAthlete = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.MALE,
                ageYears = 24,
                heightCm = 195.0,
                currentWeightKg = 115.0,
                goalWeightKg = 115.0,
                activityLevel = ActivityLevel.ATHLETE
            )
        )!!
        assertEquals(45, heavyAthlete.fiberG)
        assertEquals(4000, heavyAthlete.waterMl)

        val lightSedentary = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 55,
                heightCm = 152.0,
                currentWeightKg = 42.0,
                goalWeightKg = 42.0,
                activityLevel = ActivityLevel.SEDENTARY
            )
        )!!
        assertEquals(25, lightSedentary.fiberG)
        assertEquals(1500, lightSedentary.waterMl)
    }

    @Test
    fun invalidMeasurementsReturnNull() {
        val valid = TargetCalculatorInput(
            sex = BiologicalSex.MALE,
            ageYears = 25,
            heightCm = 175.0,
            currentWeightKg = 70.0,
            goalWeightKg = 68.0,
            activityLevel = ActivityLevel.LIGHT
        )
        assertNull(NutritionTargetCalculator.calculateOrNull(valid.copy(ageYears = 10)))
        assertNull(NutritionTargetCalculator.calculateOrNull(valid.copy(heightCm = 80.0)))
        assertNull(NutritionTargetCalculator.calculateOrNull(valid.copy(currentWeightKg = 20.0)))
        assertNull(NutritionTargetCalculator.calculateOrNull(valid.copy(goalWeightKg = 400.0)))
    }

    @Test
    fun activeBurnAndStepTargetsScaleWithActivityAndFatLossGoal() {
        fun calc(level: ActivityLevel, goalKg: Double) = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = BiologicalSex.FEMALE,
                ageYears = 30,
                heightCm = 165.0,
                currentWeightKg = 70.0,
                goalWeightKg = goalKg,
                activityLevel = level,
                pace = GoalPace.STEADY,
                macroStyle = MacroStyle.BALANCED
            )
        )!!

        val sedentaryMaintain = calc(ActivityLevel.SEDENTARY, 70.0)
        assertEquals(250, sedentaryMaintain.activeBurnTargetKcal)
        assertEquals(6000, sedentaryMaintain.dailyStepsTarget)

        val moderateLose = calc(ActivityLevel.MODERATE, 62.0)
        assertEquals(GoalDirection.LOSE, moderateLose.direction)
        assertEquals(500, moderateLose.activeBurnTargetKcal)
        assertEquals(9000, moderateLose.dailyStepsTarget)

        val burns = ActivityLevel.entries.map { calc(it, 70.0).activeBurnTargetKcal }
        assertEquals(burns.sorted(), burns)
        assertTrue(burns.all { it in 200..900 })
    }

    @Test
    fun withoutSexTheFormulaSitsInTheMiddleAndUsesTheHigherFloor() {
        fun calc(sex: BiologicalSex, weight: Double = 70.0, goal: Double = 70.0) = NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(sex, ageYears = 30, heightCm = 170.0, currentWeightKg = weight, goalWeightKg = goal, activityLevel = ActivityLevel.SEDENTARY)
        )!!
        val middle = (calc(BiologicalSex.MALE).bmrKcal + calc(BiologicalSex.FEMALE).bmrKcal) / 2.0
        assertEquals(middle, calc(BiologicalSex.UNSPECIFIED).bmrKcal.toDouble(), 1.0)
        val lowest = calc(BiologicalSex.UNSPECIFIED, weight = 55.0, goal = 45.0)
        assertTrue(lowest.hitSafetyFloor)
        assertEquals(1500, lowest.targetKcal)
    }
}
