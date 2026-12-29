package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodLogBuilderTest {

    private val oatMilk = FoodItemEntity(
        id = 42L,
        name = "Latte di avena",
        brand = "TestBrand",
        kcalPer100g = 43.0,
        proteinPer100g = 1.0,
        carbsPer100g = 6.7,
        fatPer100g = 1.5,
        fiberPer100g = 0.8,
        sugarsPer100g = 3.8,
        saturatedFatPer100g = 0.2,
        sodiumMgPer100g = 40.0,
        servingSizeGrams = 200.0,
        servingLabel = "200 ml",
        unit = "ml",
        source = "MANUAL"
    )

    @Test
    fun fromFoodCopiesUnitAndBaseServingSizeEvenWhenLoggedAmountDiffers() {
        val log = FoodLogBuilder.fromFood(
            food = oatMilk,
            grams = 300.0,
            dateIso = "2026-12-29",
            mealSlot = "BREAKFAST",
            origin = "PANTRY",
            loggedAtEpochMs = 1798500000000L
        )
        assertEquals("ml", log.unit)
        assertEquals(300.0, log.grams, 0.01)
        assertEquals(200.0, log.servingSizeGrams, 0.01)
        assertEquals(129.0, log.kcal, 0.01)
    }

    @Test
    fun recalculatedPreservesUnitAndBaseServingSizeWhenAmountChanges() {
        val initial = FoodLogBuilder.fromFood(
            food = oatMilk,
            grams = 200.0,
            dateIso = "2026-12-29",
            mealSlot = "BREAKFAST",
            origin = "PANTRY",
            loggedAtEpochMs = 1798500000000L
        ).copy(id = 7L, mealGroupId = "grp-1", mealGroupTitle = "Morning Coffee")

        val edited = FoodLogBuilder.recalculated(initial, oatMilk, grams = 350.0)
        assertEquals(7L, edited.id)
        assertEquals("grp-1", edited.mealGroupId)
        assertEquals("Morning Coffee", edited.mealGroupTitle)
        assertEquals("ml", edited.unit)
        assertEquals(350.0, edited.grams, 0.01)
        assertEquals(200.0, edited.servingSizeGrams, 0.01)
        assertEquals(150.5, edited.kcal, 0.01)
    }
}
