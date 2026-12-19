package com.aftab234.yakitate.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LostDecimalRepairTest {

    @Test
    fun sugarsAboveCarbsGetTheirCommaBack() {
        // Label: carbs 12 g, sugars 3,9 g, read as "39".
        val fixed = LostDecimalRepair.repair(
            ParsedNutritionLabel(kcalPer100g = 90.0, carbsPer100g = 12.0, sugarsPer100g = 39.0, fatPer100g = 2.0, proteinPer100g = 3.0)
        )
        assertEquals(3.9, fixed.sugarsPer100g!!, 0.001)
        assertEquals(1, fixed.decimalFixes.size)
        assertTrue(fixed.decimalFixes.single().contains("39 → 3.9"))
    }

    @Test
    fun saturatedFatAboveFatGetsItsCommaBack() {
        val fixed = LostDecimalRepair.repair(ParsedNutritionLabel(fatPer100g = 10.0, saturatedFatPer100g = 39.0))
        assertEquals(3.9, fixed.saturatedFatPer100g!!, 0.001)
    }

    @Test
    fun overHundredGramsPicksTheValueThatMatchesTheCalories() {
        // Real label: 442 kcal, fat 14,5, carbs 65,0, protein 10,2, fibre 4,5, salt 0,85. Carbs read as "650".
        val fixed = LostDecimalRepair.repair(
            ParsedNutritionLabel(
                kcalPer100g = 442.0, fatPer100g = 14.5, carbsPer100g = 650.0, proteinPer100g = 10.2,
                fiberPer100g = 4.5, saltPer100g = 0.85
            )
        )
        assertEquals(65.0, fixed.carbsPer100g!!, 0.001)
        assertEquals(14.5, fixed.fatPer100g!!, 0.001)
        assertEquals(1, fixed.decimalFixes.size)
    }

    @Test
    fun italianMessagesUseDecimalCommas() {
        val fixed = LostDecimalRepair.repair(ParsedNutritionLabel(carbsPer100g = 12.0, sugarsPer100g = 39.0), isItalian = true)
        assertTrue(fixed.decimalFixes.single(), fixed.decimalFixes.single().startsWith("Zuccheri 39 → 3,9 g"))
    }

    @Test
    fun plausibleLabelsAreLeftAlone() {
        val label = ParsedNutritionLabel(
            kcalPer100g = 442.0, fatPer100g = 14.5, saturatedFatPer100g = 3.2, carbsPer100g = 65.0,
            sugarsPer100g = 18.0, proteinPer100g = 10.2, fiberPer100g = 4.5, saltPer100g = 0.85
        )
        assertEquals(label, LostDecimalRepair.repair(label))
    }

    @Test
    fun sodiumReadAsGramsComesBackToMilligrams() {
        // "Sodio 43,6 mg" with "mg" misread as "g": 43600 mg; salt was derived from it (109 g).
        val fixed = LostDecimalRepair.repair(ParsedNutritionLabel(sodiumMgPer100g = 43_600.0, saltPer100g = 109.0))
        assertEquals(43.6, fixed.sodiumMgPer100g!!, 0.001)
        assertEquals(0.109, fixed.saltPer100g!!, 0.0001)
    }

    @Test
    fun sodiumThousandTimesTheSaltRowIsFixedAndPrintedSaltKept() {
        val fixed = LostDecimalRepair.repair(ParsedNutritionLabel(sodiumMgPer100g = 16_000.0, saltPer100g = 0.04))
        assertEquals(16.0, fixed.sodiumMgPer100g!!, 0.001)
        assertEquals(0.04, fixed.saltPer100g!!, 0.0001)
    }

    @Test
    fun realisticSodiumIsLeftAlone() {
        val label = ParsedNutritionLabel(sodiumMgPer100g = 436.0, saltPer100g = 1.09)
        assertEquals(label, LostDecimalRepair.repair(label))
    }

    @Test
    fun misreadBasisThatMakesValuesImpossibleIsUsedAsPer100g() {
        // "per 100 g" read as "per 10 g": the parser scaled everything ×10.
        val fixed = LostDecimalRepair.repair(
            ParsedNutritionLabel(
                kcalPer100g = 4_420.0, proteinPer100g = 102.0, carbsPer100g = 650.0, fatPer100g = 145.0,
                sugarsPer100g = 180.0, sodiumMgPer100g = 3_400.0, extraNutrientsPer100g = mapOf("iron_mg" to 40.0),
                detectedBasisGrams = 10.0
            )
        )
        assertEquals(442.0, fixed.kcalPer100g!!, 0.001)
        assertEquals(65.0, fixed.carbsPer100g!!, 0.001)
        assertEquals(18.0, fixed.sugarsPer100g!!, 0.001)
        assertEquals(340.0, fixed.sodiumMgPer100g!!, 0.001)
        assertEquals(4.0, fixed.extraNutrientsPer100g["iron_mg"]!!, 0.001)
        assertEquals(100.0, fixed.detectedBasisGrams, 0.001)
    }

    @Test
    fun aRealPerServingBasisIsKept() {
        // Per 30 g serving, scaled to 100 g: plausible, so nothing changes.
        val label = ParsedNutritionLabel(kcalPer100g = 400.0, proteinPer100g = 10.0, carbsPer100g = 70.0, fatPer100g = 8.0, detectedBasisGrams = 30.0)
        assertEquals(label, LostDecimalRepair.repair(label))
    }

    @Test
    fun vitaminWithMicrogramsReadAsMilligramsComesBack() {
        // "Vitamina D 2,5 µg" with "µg" read as "mg": 2500 µg.
        val fixed = LostDecimalRepair.repair(
            ParsedNutritionLabel(extraNutrientsPer100g = mapOf("vitamin_d_ug" to 2_500.0, "calcium_mg" to 120.0, "vitamin_b12_ug" to 80.0))
        )
        assertEquals(2.5, fixed.extraNutrientsPer100g["vitamin_d_ug"]!!, 0.0001)
        assertEquals(120.0, fixed.extraNutrientsPer100g["calcium_mg"]!!, 0.0001)
        // Liver-level B12 (32× daily) is real and stays.
        assertEquals(80.0, fixed.extraNutrientsPer100g["vitamin_b12_ug"]!!, 0.0001)
        assertEquals(1, fixed.decimalFixes.size)
    }
}
