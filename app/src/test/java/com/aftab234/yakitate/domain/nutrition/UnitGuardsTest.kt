package com.aftab234.yakitate.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitGuardsTest {

    @Test
    fun sodiumGivenInGramsIsConvertedOnce() {
        assertEquals(400.0, NutrientCatalog.sodiumGramsFieldToMg(0.4), 1e-9)
        // An AI that wrote mg into a grams field: 436 g of sodium is impossible, so it is 436 mg.
        assertEquals(436.0, NutrientCatalog.sodiumGramsFieldToMg(436.0), 1e-9)
    }

    @Test
    fun saltGivenInMilligramsIsBroughtBackToGrams() {
        assertEquals(1.1, NutrientCatalog.saltGramsFieldToGrams(1.1), 1e-9)
        assertEquals(1.1, NutrientCatalog.saltGramsFieldToGrams(1_100.0), 1e-9)
    }
}
