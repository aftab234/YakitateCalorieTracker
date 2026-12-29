package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanLimitsTest {

    private fun list(name: String, vararg limits: String) =
        LimitSource(name, isPersonal = false, limits = limits.map { LimitExpression.parse(it)!! })

    private fun mine(name: String, vararg limits: String) = list(name, *limits).copy(isPersonal = true, tier = LimitTier.OWN_LIMITS)

    private fun log(sodium: Double = 0.0, carbs: Double = 30.0, sugars: Double = 0.0) = FoodLogEntity(
        dateIso = "2026-12-24", mealSlot = "LUNCH", name = "Dish", grams = 100.0, kcal = 200.0, protein = 20.0,
        carbs = carbs, fat = 8.0, sugars = sugars, sodiumMg = sodium
    )

    @Test
    fun readsMaximumsMinimumsRangesPercentagesAndPerKg() {
        assertEquals(NutrientLimit("sodium_mg", max = 2000.0), LimitExpression.parse("sodium_mg <= 2000"))
        assertEquals(NutrientLimit("fiber_g", min = 25.0), LimitExpression.parse("fiber_g >= 25"))
        assertEquals(NutrientLimit("protein_g", min = 90.0, max = 100.0), LimitExpression.parse("protein_g 90-100"))
        assertEquals(LimitBasis.PERCENT_KCAL, LimitExpression.parse("saturated_fat_g <= 10%")!!.basis)
        assertEquals(LimitBasis.PER_KG, LimitExpression.parse("protein_g >= 1,2/kg")!!.basis)
        assertEquals(1.2, LimitExpression.parse("protein_g >= 1,2/kg")!!.min!!, 0.0001)
        assertNull(LimitExpression.parse("happiness >= 10"))
        assertNull(LimitExpression.parse("sodium_mg about 2000"))
        assertEquals(2, LimitExpression.parseList("fiber_g >= 25; nonsense; water_ml >= 1500").size)
    }

    @Test
    fun theStricterOfTwoPluginsWins() {
        val stack = LimitStacker.stack(
            listOf(list("A", "sodium_mg <= 2300", "fiber_g >= 25"), list("B", "sodium_mg <= 2000", "fiber_g >= 30")), 2000, 70.0
        )
        assertEquals(2000.0, stack["sodium_mg"]!!.max!!, 0.0)
        assertEquals("B", stack["sodium_mg"]!!.maxFrom)
        assertEquals(30.0, stack["fiber_g"]!!.min!!, 0.0)
    }

    @Test
    fun thePersonalLimitWinsButSaysWhenAPluginIsStricter() {
        val looser = LimitStacker.stack(listOf(mine("me", "sodium_mg <= 2300"), list("Lower salt", "sodium_mg <= 2000")), 2000, null)
        assertEquals(2300.0, looser["sodium_mg"]!!.max!!, 0.0)
        assertEquals("Lower salt", looser["sodium_mg"]!!.stricterThanOwn)

        val tighter = LimitStacker.stack(listOf(mine("me", "sodium_mg <= 1500"), list("Lower salt", "sodium_mg <= 2000")), 2000, null)
        assertEquals(1500.0, tighter["sodium_mg"]!!.max!!, 0.0)
        assertNull(tighter["sodium_mg"]!!.stricterThanOwn)
    }

    @Test
    fun aMinimumAboveAMaximumIsShownAsAConflict() {
        val limit = LimitStacker.stack(listOf(list("More", "protein_g >= 120"), list("Less", "protein_g <= 60")), 2000, null)["protein_g"]!!
        assertTrue(limit.isConflict)
        assertEquals("More" to "Less", limit.minFrom to limit.maxFrom)
    }

    @Test
    fun percentagesUseTheCalorieTargetAndPerKgNeedsAWeight() {
        val sources = listOf(list("A", "saturated_fat_g <= 10%", "added_sugars_g <= 10%"), list("B", "protein_g >= 1.0/kg"))
        val known = LimitStacker.stack(sources, 1800, 72.0)
        assertEquals(20.0, known["saturated_fat_g"]!!.max!!, 0.001)
        assertEquals(45.0, known["added_sugars_g"]!!.max!!, 0.001)
        assertEquals(72.0, known["protein_g"]!!.min!!, 0.001)
        assertTrue(known.needsWeight.isEmpty())

        val noWeight = LimitStacker.stack(sources, 1800, null)
        assertNull(noWeight["protein_g"])
        assertEquals(listOf("B"), noWeight.needsWeight)
    }

    @Test
    fun progressNeverCallsAnUnknownAmountFine() {
        val stack = LimitStacker.stack(listOf(list("A", "sodium_mg <= 2000")), 2000, null)
        assertEquals(LimitState.UNKNOWN, LimitTracker.progress(stack, listOf(log()), 0).single().state)

        val partly = LimitTracker.progress(stack, listOf(log(sodium = 800.0), log()), 0).single()
        assertEquals(LimitState.WITHIN, partly.state)
        assertTrue(partly.mayBeHigher)
        assertEquals("at least 800 / max 2000 mg", LimitTracker.describe(partly, isItalian = false))

        assertEquals(LimitState.ABOVE_MAX, LimitTracker.progress(stack, listOf(log(sodium = 2100.0), log()), 0).single().state)
    }

    @Test
    fun addedSugarIsFineWhenEvenAllSugarStaysUnderTheLimit() {
        val stack = LimitStacker.stack(listOf(list("A", "added_sugars_g <= 50")), 2000, null)
        val under = LimitTracker.progress(stack, listOf(log(sugars = 20.0)), 0).single()
        assertEquals(LimitState.WITHIN, under.state)
        assertEquals(20.0, under.atMost!!, 0.001)
        assertFalse(under.mayBeHigher)
        val over = LimitTracker.progress(stack, listOf(log(carbs = 90.0, sugars = 80.0)), 0).single()
        assertEquals(LimitState.UNKNOWN, over.state)
    }

    @Test
    fun waterComesFromTheWaterCard() {
        val stack = LimitStacker.stack(listOf(list("A", "water_ml >= 1500")), 2000, null)
        assertEquals(LimitState.BELOW_MIN, LimitTracker.progress(stack, emptyList(), 1250).single().state)
        assertEquals(LimitState.WITHIN, LimitTracker.progress(stack, emptyList(), 1500).single().state)
    }

    @Test
    fun higherPersonalCalorieMaxUsesDailyTargetAsMinimumAndDrivesPercentLimits() {
        val goal = DailyGoalEntity(kcalTarget = 1640, proteinTarget = 120, waterTargetMl = 2000)
        val settings = WellnessSettings(
            limits = listOf(
                NutrientLimit("kcal", max = 2000.0),
                NutrientLimit("saturated_fat_g", max = 10.0, basis = LimitBasis.PERCENT_KCAL),
                NutrientLimit("protein_g", min = 135.0),
                NutrientLimit("water_ml", min = 2500.0)
            )
        )
        val state = WellnessState.build(settings, emptyList(), emptySet(), goal.kcalTarget, weightKg = 68.0)
        val effective = state.applyLimitsToGoal(goal)
        assertEquals(2000, effective.kcalTarget)
        assertEquals(135, effective.proteinTarget)
        assertEquals(2500, effective.waterTargetMl)
        assertEquals(1640, state.calorieMinKcal)
        assertEquals(WellnessState.GOAL_TARGET_SOURCE, state.limits["kcal"]!!.minFrom)
        assertFalse(state.limits["kcal"]!!.isConflict)
        // 10% of 2000 kcal / 9 kcal/g = 22.22 g saturated fat
        assertEquals(22.22, state.limits["saturated_fat_g"]!!.max!!, 0.05)
    }

    @Test
    fun lowerPersonalCalorieMaxExplicitRangeAndMinOnlyWorkWithoutConflict() {
        val goal = DailyGoalEntity(kcalTarget = 1640)

        // max < weight-goal target -> no conflicting minimum
        val lowerMax = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", max = 1500.0))),
            emptyList(),
            emptySet(),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(1500, lowerMax.applyLimitsToGoal(goal).kcalTarget)
        assertNull(lowerMax.calorieMinKcal)
        assertFalse(lowerMax.limits["kcal"]!!.isConflict)

        // explicit range -> personal min wins over daily target
        val explicitRange = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", min = 1500.0, max = 2000.0))),
            emptyList(),
            emptySet(),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(2000, explicitRange.applyLimitsToGoal(goal).kcalTarget)
        assertEquals(1500, explicitRange.calorieMinKcal)
        assertEquals(WellnessState.OWN_SOURCE, explicitRange.limits["kcal"]!!.minFrom)

        // min only above target -> raises effective target & min
        val minOnly = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", min = 1800.0))),
            emptyList(),
            emptySet(),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(1800, minOnly.applyLimitsToGoal(goal).kcalTarget)
        assertEquals(1800, minOnly.calorieMinKcal)

        // no kcal limit -> limits stay empty and no calorie min
        val none = WellnessState.build(WellnessSettings(), emptyList(), emptySet(), goal.kcalTarget, weightKg = 68.0)
        assertTrue(none.limits.limits.isEmpty())
        assertNull(none.calorieMinKcal)
    }

    @Test
    fun yourLimitsOverrideImportedFilesAndDailyTargetRanksSecond() {
        val goal = DailyGoalEntity(kcalTarget = 1640)
        val imported = AiSkillPlugin(
            id = "file-rules",
            name = "My Food Rules",
            instructions = "Rules",
            updatedAtEpochMs = 1L,
            catalogId = "",
            limits = listOf(
                NutrientLimit("kcal", min = 1750.0, max = 2100.0),
                NutrientLimit("sodium_mg", max = 1800.0)
            )
        )
        val catalog = AiSkillPlugin(
            id = "list-lower-salt",
            name = "Lower salt",
            instructions = "Less salt",
            updatedAtEpochMs = 1L,
            catalogId = "lower-salt",
            limits = listOf(NutrientLimit("sodium_mg", max = 2000.0))
        )

        // 1. Your limits max-only (<= 2000) overrides imported file (1750-2100) -> daily target (1640) becomes min
        val ownMaxHigher = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", max = 2000.0))),
            listOf(imported),
            setOf(imported.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(2000, ownMaxHigher.applyLimitsToGoal(goal).kcalTarget)
        assertEquals(1640, ownMaxHigher.calorieMinKcal)
        assertEquals(WellnessState.GOAL_TARGET_SOURCE, ownMaxHigher.limits["kcal"]!!.minFrom)
        assertEquals(WellnessState.OWN_SOURCE, ownMaxHigher.limits["kcal"]!!.maxFrom)
        assertEquals(imported.name, ownMaxHigher.limits["kcal"]!!.stricterThanOwn)
        assertFalse(ownMaxHigher.limits["kcal"]!!.isConflict)

        // 2. Your limits explicit range (1500-2000) overrides imported file's 1750 min
        val ownRange = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", min = 1500.0, max = 2000.0))),
            listOf(imported),
            setOf(imported.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(1500, ownRange.calorieMinKcal)
        assertEquals(WellnessState.OWN_SOURCE, ownRange.limits["kcal"]!!.minFrom)
        assertEquals(imported.name, ownRange.limits["kcal"]!!.stricterThanOwn)

        // 3. Your limits max below daily target (<= 1500) clears min cleanly with no conflict
        val ownLowerMax = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("kcal", max = 1500.0))),
            listOf(imported),
            setOf(imported.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(1500, ownLowerMax.applyLimitsToGoal(goal).kcalTarget)
        assertNull(ownLowerMax.calorieMinKcal)
        assertFalse(ownLowerMax.limits["kcal"]!!.isConflict)

        // 4. Option A: no Calories in Your limits -> imported plugin's 1750 min applies as written
        val noOwnKcal = WellnessState.build(
            WellnessSettings(),
            listOf(imported),
            setOf(imported.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(1750, noOwnKcal.calorieMinKcal)
        assertEquals(imported.name, noOwnKcal.limits["kcal"]!!.minFrom)

        // 5. Your limits sodium (<= 2200) overrides imported file (<= 1800)
        val ownSodium = WellnessState.build(
            WellnessSettings(limits = listOf(NutrientLimit("sodium_mg", max = 2200.0))),
            listOf(imported),
            setOf(imported.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(2200.0, ownSodium.limits["sodium_mg"]!!.max!!, 0.0)
        assertEquals(WellnessState.OWN_SOURCE, ownSodium.limits["sodium_mg"]!!.maxFrom)
        assertEquals(imported.name, ownSodium.limits["sodium_mg"]!!.stricterThanOwn)

        // 6. Imported file (<= 2200) still beats catalog plugin (<= 2000) when Your limits has no sodium entry
        val importedSodium = imported.copy(limits = listOf(NutrientLimit("sodium_mg", max = 2200.0)))
        val impOverCatalog = WellnessState.build(
            WellnessSettings(),
            listOf(importedSodium, catalog),
            setOf(importedSodium.id, catalog.id),
            goal.kcalTarget,
            weightKg = 68.0
        )
        assertEquals(2200.0, impOverCatalog.limits["sodium_mg"]!!.max!!, 0.0)
        assertEquals(importedSodium.name, impOverCatalog.limits["sodium_mg"]!!.maxFrom)
        assertEquals(catalog.name, impOverCatalog.limits["sodium_mg"]!!.stricterThanOwn)
    }
}
