package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanLimitsTest {

    private fun list(name: String, vararg limits: String) =
        LimitSource(name, isPersonal = false, limits = limits.map { LimitExpression.parse(it)!! })

    private fun mine(name: String, vararg limits: String) = list(name, *limits).copy(isPersonal = true)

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
}
