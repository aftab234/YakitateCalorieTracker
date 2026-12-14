package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MensaTrayMatcherTest {

    private fun mensaFood(id: Long, name: String, brand: String, kcal: Double, servingG: Double) =
        FoodItemEntity(
            id = id,
            name = name,
            brand = brand,
            kcalPer100g = kcal,
            proteinPer100g = 5.0,
            carbsPer100g = 15.0,
            fatPer100g = 4.0,
            servingSizeGrams = servingG
        )

    private val mensaCatalog = listOf(
        mensaFood(1, "Penne al ragù di lenticchie (Mensa UniBo)", "Bologna Canteens • Primi", 140.0, 260.0),
        mensaFood(2, "Risotto funghi e piselli (Mensa UniBo)", "Bologna Canteens • Primi", 145.0, 260.0),
        mensaFood(3, "Filetto di trota alla mugnaia (Mensa UniBo)", "Bologna Canteens • Secondi", 155.0, 160.0),
        mensaFood(4, "Sovracosce di pollo alla paprika (Mensa UniBo)", "Bologna Canteens • Secondi", 185.0, 160.0),
        mensaFood(5, "Broccoli al vapore (Mensa UniBo)", "Bologna Canteens • Contorni", 38.0, 150.0),
        mensaFood(6, "Patate arrosto al rosmarino (Mensa UniBo)", "Bologna Canteens • Contorni", 135.0, 150.0),
        mensaFood(7, "Pane bianco (Mensa UniBo)", "Bologna Canteens • Extra", 266.0, 60.0),
        mensaFood(8, "Pane integrale (Mensa UniBo)", "Bologna Canteens • Extra", 250.0, 60.0),
        mensaFood(9, "Yogurt intero biologico Vipiteno alla frutta (Mensa UniBo)", "Bologna Canteens • Extra", 101.0, 125.0),
        mensaFood(10, "Yogurt intero biologico Vipiteno bianco (Mensa UniBo)", "Bologna Canteens • Extra", 68.0, 125.0)
    )

    @Test
    fun matchesFullEnglishTrayDescriptionWithPlainYogurtAndWholeBread() {
        val guess = MensaTrayMatcher.matchFromFreeText(
            text = "lentil pasta, grilled trout, steamed broccoli, whole wheat bread, plain yogurt",
            mensaFoods = mensaCatalog
        )

        assertEquals(MensaTrayMode.COMPLETO, guess.trayMode)
        assertNotNull(guess.primo)
        assertTrue(guess.primo!!.name.contains("lenticchie", ignoreCase = true))
        assertNotNull(guess.secondo)
        assertTrue(guess.secondo!!.name.contains("trota", ignoreCase = true))
        assertNotNull(guess.contorno)
        assertTrue(guess.contorno!!.name.contains("Broccoli", ignoreCase = true))

        val extraIds = guess.extras.map { it.id }.toSet()
        assertTrue("Expected Pane integrale (8)", 8L in extraIds)
        assertTrue("Expected Yogurt bianco (10)", 10L in extraIds)
        assertTrue("Did not expect Fruit yogurt (9)", 9L !in extraIds)
    }

    @Test
    fun autoDetectsRidottoPrimoAndRidottoSecondoModes() {
        val primoOnly = MensaTrayMatcher.matchCandidateNames(
            detectedNames = listOf("Risotto funghi e piselli", "Patate arrosto"),
            mensaFoods = mensaCatalog,
            sourceLabel = "Test AI"
        )
        assertEquals(MensaTrayMode.RIDOTTO_PRIMO, primoOnly.trayMode)
        assertNotNull(primoOnly.primo)
        assertNull(primoOnly.secondo)
        assertNotNull(primoOnly.contorno)

        val secondoOnly = MensaTrayMatcher.matchCandidateNames(
            detectedNames = listOf("Pollo alla paprika", "Fruit yogurt"),
            mensaFoods = mensaCatalog,
            sourceLabel = "Test AI"
        )
        assertEquals(MensaTrayMode.RIDOTTO_SECONDO, secondoOnly.trayMode)
        assertNull(secondoOnly.primo)
        assertNotNull(secondoOnly.secondo)
        assertTrue(secondoOnly.extras.any { it.id == 9L })
    }

    @Test
    fun collectsUnmatchedHintsWithoutCrashing() {
        val partial = MensaTrayMatcher.matchFromFreeText(
            text = "mystery dessert xyz123, pane bianco",
            mensaFoods = mensaCatalog
        )
        assertEquals(listOf("mystery dessert xyz123"), partial.unmatchedHints)
        assertTrue(partial.extras.any { it.id == 7L })
    }

    @Test
    fun detectsHalfAndHalfTwoContorniCorrectly() {
        val guess = MensaTrayMatcher.matchFromFreeText(
            text = "trout, half broccoli half roasted potatoes, whole wheat bread",
            mensaFoods = mensaCatalog
        )
        assertTrue("Expected isHalfHalfContorno=true", guess.isHalfHalfContorno)
        assertNotNull(guess.contorno)
        assertNotNull(guess.secondContorno)
        val cNames = setOf(guess.contorno!!.id, guess.secondContorno!!.id)
        assertEquals(setOf(5L, 6L), cNames)
        assertEquals(MensaTrayMode.RIDOTTO_SECONDO, guess.trayMode)
    }
}
