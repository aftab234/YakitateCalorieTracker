package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.VisionProviderType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DualSourceCrossCheckerTest {

    private val pantry = listOf(
        FoodItemEntity(
            name = "Besan Chilla",
            kcalPer100g = 192.0,
            proteinPer100g = 9.8,
            carbsPer100g = 23.0,
            fatPer100g = 6.5,
            servingSizeGrams = 150.0
        )
    )

    @Test
    fun offlineCrossCheckComparesAiItemsAgainstTypedNoteViaLocalPantry() {
        val aiItems = listOf(
            PlateEstimateItem("Besan Chilla", 200.0, 260.0, 9.0, 25.0, 14.0) // AI over-estimated kcal/g: 520 kcal
        )
        val comp = DualSourceCrossChecker.buildOfflineCrossCheck(
            aiItems = aiItems,
            userNote = "150g besan chilla",
            referenceFoods = pantry,
            previousFoods = emptyList()
        )
        assertNotNull(comp)
        assertEquals(520, comp!!.primaryKcal)
        assertEquals(288, comp.secondaryKcal) // 150g * 192/100 = 288 kcal
        assertEquals(CrossCheckVerdict.LARGE_DIFF, comp.verdict)
    }

    @Test
    fun offlineCrossCheckUsesPreviousHistoryMacrosWhenNoteBlank() {
        val aiItems = listOf(
            PlateEstimateItem("Cappuccino", 150.0, 90.0, 4.0, 8.0, 4.0) // 135 kcal
        )
        val history = listOf(
            PreviousFoodMatch("Cappuccino", 150.0, 48.0, 2.5, 4.2, 2.3, 0.0, 40.0, 5, "2026-12-14")
        )
        val comp = DualSourceCrossChecker.buildOfflineCrossCheck(
            aiItems = aiItems,
            userNote = "",
            referenceFoods = emptyList(),
            previousFoods = history
        )
        assertNotNull(comp)
        assertEquals(135, comp!!.primaryKcal)
        assertEquals(72, comp.secondaryKcal)
    }

    @Test
    fun dualAiCrossCheckMergesAlignedItemsByAveraging() {
        val photo = PlateVisionResult(
            providerUsed = VisionProviderType.OPENROUTER,
            modelUsed = "gemma",
            items = listOf(PlateEstimateItem("Grilled Chicken Breast", 200.0, 165.0, 31.0, 0.0, 3.6))
        )
        val text = PlateVisionResult(
            providerUsed = VisionProviderType.GROQ,
            modelUsed = "llama",
            items = listOf(PlateEstimateItem("Chicken Breast", 160.0, 165.0, 31.0, 0.0, 3.6))
        )
        val comp = DualSourceCrossChecker.buildDualAiCrossCheck(photo, text)
        assertEquals(330, comp.primaryKcal)
        assertEquals(264, comp.secondaryKcal)
        assertEquals(CrossCheckVerdict.MODERATE_DIFF, comp.verdict)
        assertEquals(1, comp.mergedItems.size)
        assertEquals(180.0, comp.mergedItems.first().estimatedGrams, 0.01)
    }
}
