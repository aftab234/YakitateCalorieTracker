package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class NaturalMealParserTest {

    private val sampleCatalog = listOf(
        FoodItemEntity(
            id = 1,
            name = "Besan Chilla (savory chickpea pancake)",
            brand = "North Indian",
            kcalPer100g = 185.0,
            proteinPer100g = 9.0,
            carbsPer100g = 24.0,
            fatPer100g = 5.5,
            servingSizeGrams = 100.0
        ),
        FoodItemEntity(
            id = 2,
            name = "Cappuccino (bar)",
            brand = "Bar Italia",
            kcalPer100g = 48.0,
            proteinPer100g = 2.5,
            carbsPer100g = 4.2,
            fatPer100g = 2.3,
            servingSizeGrams = 150.0
        ),
        FoodItemEntity(
            id = 3,
            name = "Uova intere di gallina",
            brand = "Whole Food",
            kcalPer100g = 143.0,
            proteinPer100g = 12.6,
            carbsPer100g = 0.7,
            fatPer100g = 9.5,
            servingSizeGrams = 60.0
        )
    )

    @Test
    fun parseSentenceSplitsClausesAndScalesQuantitiesAndGrams() {
        val clauses = NaturalMealParser.parseSentence(
            "I had 200g besan chilla and 1 cappuccino",
            sampleCatalog
        )

        assertEquals(2, clauses.size)
        assertEquals("Besan Chilla (savory chickpea pancake)", clauses[0].matchedFood?.name)
        assertEquals(200.0, clauses[0].estimatedGrams, 0.01)

        assertEquals("Cappuccino (bar)", clauses[1].matchedFood?.name)
        assertEquals(150.0, clauses[1].estimatedGrams, 0.01)
    }

    @Test
    fun parseSentenceSupportsItalianAndEnglishNumberWords() {
        val clauses = NaturalMealParser.parseSentence(
            "two uova di gallina con half cappuccino",
            sampleCatalog
        )
        assertEquals(2, clauses.size)
        assertNotNull(clauses[0].matchedFood)
        assertEquals(120.0, clauses[0].estimatedGrams, 0.01)
        assertEquals(75.0, clauses[1].estimatedGrams, 0.01)
    }

    @Test
    fun decimalCommaStaysInsideOneFood() {
        val clauses = NaturalMealParser.parseSentence("82,5 g uova, 1,5 cappuccino", sampleCatalog)
        assertEquals(2, clauses.size)
        assertEquals(82.5, clauses[0].explicitGrams!!, 0.001)
        assertEquals(1.5, clauses[1].quantity, 0.001)
    }

    @Test
    fun listCommasStillSplitFoods() {
        val clauses = NaturalMealParser.parseSentence("uova,cappuccino, 2 besan chilla", sampleCatalog)
        assertEquals(3, clauses.size)
        assertEquals(2.0, clauses[2].quantity, 0.001)
    }

    @Test
    fun trailingDecimalGramsAfterTheName() {
        val clause = NaturalMealParser.parseSentence("uova 120,5 g", sampleCatalog).single()
        assertEquals(120.5, clause.explicitGrams!!, 0.001)
    }
}
