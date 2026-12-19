package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HalfwayCheckTest {

    private fun log(name: String, grams: Double, kcal: Double, group: String? = "grp_a") = FoodLogEntity(
        id = 1,
        dateIso = "2026-12-19",
        mealSlot = "DINNER",
        name = name,
        grams = grams,
        kcal = kcal,
        protein = 20.0,
        carbs = 40.0,
        fat = 10.0,
        sodiumMg = 400.0,
        salt = 1.0,
        loggedAtEpochMs = 77L,
        entryOrigin = "PLATE_AI",
        mealGroupId = group,
        mealGroupTitle = group?.let { "Dinner plate" }
    )

    private fun item(name: String, grams: Double, kcalPer100: Double) = PlateEstimateItem(
        name = name,
        estimatedGrams = grams,
        kcalPer100g = kcalPer100,
        proteinPer100g = 10.0,
        carbsPer100g = 20.0,
        fatPer100g = 5.0,
        sodiumMgPer100g = 200.0
    )

    @Test
    fun averageIsTheMeanOfBothEstimates() {
        // First: 300 g lasagna at 450 kcal. Half-way: 400 g at 160 kcal/100 g = 640 kcal.
        val merged = HalfwayCheck.merge(log("Lasagna", 300.0, 450.0), item("Lasagna", 400.0, 160.0), HalfwayMode.AVERAGE)
        assertEquals(350.0, merged.grams, 0.001)
        assertEquals(545.0, merged.kcal, 0.001)
        assertEquals((20.0 + 40.0) / 2, merged.protein, 0.001) // 10 g/100 g × 400 g = 40 g
        assertEquals((400.0 + 800.0) / 2, merged.sodiumMg, 0.001)
        assertEquals(600.0 / 400.0, merged.salt, 0.001)
        assertEquals(77L, merged.loggedAtEpochMs)
    }

    @Test
    fun halfwayOnlyUsesTheNewEstimate() {
        val merged = HalfwayCheck.merge(log("Lasagna", 300.0, 450.0), item("Lasagna", 400.0, 160.0), HalfwayMode.HALFWAY_ONLY)
        assertEquals(400.0, merged.grams, 0.001)
        assertEquals(640.0, merged.kcal, 0.001)
    }

    @Test
    fun missingHalfwayItemKeepsTheEntry() {
        val original = log("Salad", 80.0, 40.0)
        assertSame(original, HalfwayCheck.merge(original, null, HalfwayMode.AVERAGE))
    }

    @Test
    fun groupAlignsByNameAndKeepsHiddenExtras() {
        val originals = listOf(log("Basmati rice", 200.0, 260.0), log("Chicken curry", 250.0, 375.0))
        val returned = listOf(
            item("Chicken curry with cream", 280.0, 170.0),
            item("Rice (basmati)", 180.0, 130.0),
            item("Ghee", 15.0, 900.0)
        )
        val aligned = HalfwayCheck.align(originals, returned, allowExtras = true)
        assertEquals("Rice (basmati)", aligned.rows[0].halfway?.name)
        assertEquals("Chicken curry with cream", aligned.rows[1].halfway?.name)
        assertEquals(listOf("Ghee"), aligned.hiddenExtras.map { it.name })

        val ghee = HalfwayCheck.extraAsLog(aligned.hiddenExtras.single(), originals.first())
        assertEquals(0L, ghee.id)
        assertEquals("grp_a", ghee.mealGroupId)
        assertEquals("DINNER", ghee.mealSlot)
        assertEquals(135.0, ghee.kcal, 0.001)
        assertEquals("HALFWAY_AI", ghee.entryOrigin)
    }

    @Test
    fun singleDishTakesTheMainAnswerEvenIfRenamed() {
        val aligned = HalfwayCheck.align(
            listOf(log("Parmigiana", 300.0, 420.0, group = null)),
            listOf(item("Eggplant bake", 330.0, 150.0), item("Olive oil", 10.0, 900.0)),
            allowExtras = false
        )
        assertEquals("Eggplant bake", aligned.rows.single().halfway?.name)
        assertTrue(aligned.hiddenExtras.isEmpty())
    }

    @Test
    fun unmatchedNamesFallBackToPosition() {
        val aligned = HalfwayCheck.align(
            listOf(log("Primo", 200.0, 300.0), log("Secondo", 150.0, 250.0)),
            listOf(item("Pasta", 220.0, 150.0), item("Fish", 140.0, 170.0)),
            allowExtras = true
        )
        assertEquals("Pasta", aligned.rows[0].halfway?.name)
        assertEquals("Fish", aligned.rows[1].halfway?.name)
        assertTrue(aligned.hiddenExtras.isEmpty())
    }

    @Test
    fun firstEstimateIsSentPer100g() {
        val first = HalfwayCheck.firstEstimateItems(listOf(log("Lasagna", 300.0, 450.0))).single()
        assertEquals(150.0, first.kcalPer100g, 0.001)
        assertEquals(450.0, first.totalKcal, 0.001)
    }

    @Test
    fun cardInvitesACheckOnlyForTodaysUncheckedAiEstimates() {
        val today = "2026-12-19"
        val plate = log("Lasagna", 300.0, 450.0, group = null)
        assertTrue(HalfwayCheck.shouldSuggest(listOf(plate), today))
        assertFalse(HalfwayCheck.shouldSuggest(listOf(plate), "2026-12-20"))
        assertFalse(HalfwayCheck.shouldSuggest(listOf(plate.copy(entryOrigin = "BARCODE")), today))

        val checked = HalfwayCheck.markChecked(plate)
        assertEquals("PLATE_AI|HALFWAY", checked.entryOrigin)
        assertFalse(HalfwayCheck.shouldSuggest(listOf(checked), today))
        assertTrue(HalfwayCheck.wasApplied(listOf(checked)))
        assertTrue(HalfwayCheck.isAiEstimate(checked))
    }

    @Test
    fun groupCountsAsCheckedWhenAllItsAiItemsAre() {
        val rice = log("Rice", 200.0, 260.0)
        val curry = log("Curry", 250.0, 375.0)
        val ghee = HalfwayCheck.extraAsLog(item("Ghee", 15.0, 900.0), rice)
        val done = listOf(HalfwayCheck.markChecked(rice), HalfwayCheck.markChecked(curry), ghee)
        assertTrue(HalfwayCheck.wasApplied(done))
        assertFalse(HalfwayCheck.shouldSuggest(done, "2026-12-19"))
        assertTrue(HalfwayCheck.shouldSuggest(listOf(HalfwayCheck.markChecked(rice), curry), "2026-12-19"))
    }

    @Test
    fun coffeeIsNeverMarkedSoCaffeineStillCounts() {
        val coffee = log("Espresso", 30.0, 3.0, group = null).copy(entryOrigin = "COFFEE:espresso")
        assertEquals("COFFEE:espresso", HalfwayCheck.markChecked(coffee).entryOrigin)
    }

    @Test
    fun copiesDropTheCheckedMark() {
        val checked = HalfwayCheck.markChecked(log("Lasagna", 300.0, 450.0, group = null))
        val copy = LogCopier.copiesOf(listOf(checked), "2026-12-20", "LUNCH", 1L).single()
        assertEquals("PLATE_AI", copy.entryOrigin)
    }
}
