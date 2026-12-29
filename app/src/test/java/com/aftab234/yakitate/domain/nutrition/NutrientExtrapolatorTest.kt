package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NutrientExtrapolatorTest {

    private val curatedPaneIntegrale = FoodItemEntity(
        id = 1L,
        barcode = null,
        name = "Pane integrale (Mensa UniBo)",
        brand = "Bologna Canteens • Extra",
        kcalPer100g = 250.0,
        proteinPer100g = 8.3,
        carbsPer100g = 45.0,
        fatPer100g = 3.3,
        fiberPer100g = 6.7,
        sodiumMgPer100g = 480.0,
        source = "CURATED"
    )

    @Test
    fun computesMissingCaloriesAndSingleMissingMacroViaAtwater() {
        val missingKcal = MajorNutrientsPer100g(0.0, protein = 20.0, carbs = 30.0, fat = 10.0, fiber = 4.0, sodiumMg = 200.0)
        val p1 = NutrientExtrapolator.proposeOffline("Homemade Wrap", missingKcal)
        val kcalField = p1.fields.first { it.key == MajorNutrientKey.KCAL }
        assertEquals(290.0, kcalField.proposedValue, 0.01)

        // Carbs missing while kcal=300, P=20 (80), F=10 (90) -> remaining 130 kcal / 4 = 32.5g carbs
        val missingCarbs = MajorNutrientsPer100g(300.0, protein = 20.0, carbs = 0.0, fat = 10.0, fiber = 0.0, sodiumMg = 200.0)
        val p2 = NutrientExtrapolator.proposeOffline("Pasta Dish", missingCarbs)
        val carbsField = p2.fields.first { it.key == MajorNutrientKey.CARBS }
        assertEquals(32.5, carbsField.proposedValue, 0.01)
    }

    @Test
    fun borrowsFiberAndSodiumFromClosestPantryNeighbor() {
        val sparseBread = MajorNutrientsPer100g(245.0, protein = 8.0, carbs = 44.0, fat = 3.0, fiber = 0.0, sodiumMg = 0.0)
        val proposal = NutrientExtrapolator.proposeOffline(
            name = "Pane Integrale Mulino",
            current = sparseBread,
            referenceFoods = listOf(curatedPaneIntegrale)
        )
        val fiberField = proposal.fields.first { it.key == MajorNutrientKey.FIBER }
        val sodiumField = proposal.fields.first { it.key == MajorNutrientKey.SODIUM_MG }
        assertEquals(6.7, fiberField.proposedValue, 0.01)
        assertEquals(480.0, sodiumField.proposedValue, 0.01)
        assertTrue(fiberField.reasonEn.contains("Pane integrale"))
    }

    @Test
    fun avoidsProposingFiberForPureAnimalOrOilFoods() {
        val chicken = MajorNutrientsPer100g(165.0, protein = 31.0, carbs = 0.0, fat = 3.6, fiber = 0.0, sodiumMg = 70.0)
        val chickenMissing = NutrientExtrapolator.detectMissingMajorKeys("Grilled Chicken Breast", chicken)
        assertFalse(MajorNutrientKey.FIBER in chickenMissing)

        val oliveOil = MajorNutrientsPer100g(884.0, protein = 0.0, carbs = 0.0, fat = 100.0, fiber = 0.0, sodiumMg = 0.0)
        val oilMissing = NutrientExtrapolator.detectMissingMajorKeys("Olio Extra Vergine", oliveOil)
        assertFalse(MajorNutrientKey.FIBER in oilMissing)
        assertFalse(MajorNutrientKey.SODIUM_MG in oilMissing)
    }

    @Test
    fun fallsBackToCategoryPriorsAndAppliesSelectionCleanly() {
        val current = MajorNutrientsPer100g(180.0, protein = 7.0, carbs = 28.0, fat = 4.0, fiber = 0.0, sodiumMg = 0.0)
        val proposal = NutrientExtrapolator.proposeOffline("Lentil Dal Bowl", current, referenceFoods = emptyList())
        val fiberField = proposal.fields.first { it.key == MajorNutrientKey.FIBER }
        assertEquals(6.0, fiberField.proposedValue, 0.01)

        val applied = NutrientExtrapolator.applySelected(current, proposal.fields)
        assertEquals(6.0, applied.fiber, 0.01)
        assertTrue(applied.sodiumMg > 0.0)
    }

    @Test
    fun detectsAndProposesMissingSugarsAndSaturatedFatRespectingKnownZeros() {
        val current = MajorNutrientsPer100g(
            kcal = 480.0,
            protein = 7.0,
            carbs = 62.0,
            fat = 22.0,
            fiber = 3.0,
            sugars = 0.0,
            saturatedFat = 0.0,
            sodiumMg = 320.0
        )
        val missing = NutrientExtrapolator.detectMissingMajorKeys("Chocolate Biscuit", current)
        assertTrue(MajorNutrientKey.SUGARS in missing)
        assertTrue(MajorNutrientKey.SATURATED_FAT in missing)

        val missingWithKnownZero = NutrientExtrapolator.detectMissingMajorKeys(
            "Sugar-Free Biscuit",
            current.copy(knownZeroKeys = setOf(MajorNutrientKey.SUGARS, MajorNutrientKey.SATURATED_FAT))
        )
        assertFalse(MajorNutrientKey.SUGARS in missingWithKnownZero)
        assertFalse(MajorNutrientKey.SATURATED_FAT in missingWithKnownZero)

        val proposal = NutrientExtrapolator.proposeOffline("Chocolate Biscuit", current)
        assertTrue(proposal.fields.any { it.key == MajorNutrientKey.SUGARS && it.proposedValue > 0.0 })
        assertTrue(proposal.fields.any { it.key == MajorNutrientKey.SATURATED_FAT && it.proposedValue > 0.0 })
    }
}
