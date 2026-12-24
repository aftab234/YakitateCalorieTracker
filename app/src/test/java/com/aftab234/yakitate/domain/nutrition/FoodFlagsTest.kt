package com.aftab234.yakitate.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodFlagsTest {

    private fun flags(name: String, tags: String = "") = FoodFlags.of(name, tags).flags

    @Test
    fun namesInEnglishAndItalianAreGuessedAsLikely() {
        assertEquals(FlagCertainty.LIKELY, flags("Pasta alla carbonara")[FoodFlag.PORK])
        assertEquals(FlagCertainty.LIKELY, flags("Tiramisù")[FoodFlag.ALCOHOL])
        assertTrue(FoodFlag.MEAT in flags("Prosciutto crudo"))
        assertTrue(FoodFlag.FISH in flags("Trota al forno"))
        assertTrue(FoodFlag.NUTS in flags("Almond butter"))
        assertTrue(FoodFlag.GLUTEN in flags("Wholegrain bread"))
    }

    @Test
    fun lookalikesAreNotFlagged() {
        assertFalse(FoodFlag.ALCOHOL in flags("Aceto di vino rosso"))
        assertFalse(FoodFlag.ALCOHOL in flags("Birra analcolica"))
        assertFalse(FoodFlag.PORK in flags("Prosciutto di tacchino"))
        assertFalse(FoodFlag.MILK in flags("Latte di mandorla"))
        assertFalse(FoodFlag.MEAT in flags("Burger vegetale"))
        assertFalse(FoodFlag.GLUTEN in flags("Pane senza glutine"))
        assertTrue(flags("Mela").isEmpty())
    }

    @Test
    fun packDataBeatsGuessesAndTracesAreKeptApart() {
        val tags = FoodFlags.fromOpenFoodFacts(
            allergens = listOf("en:milk", "en:soybeans"), traces = listOf("en:nuts", "en:milk"),
            labels = listOf("en:halal"), ingredients = listOf("en:pork-fat", "en:sugar")
        )
        val food = FoodFlags.of("Snack", tags)
        assertEquals(FlagCertainty.LISTED, food.flags[FoodFlag.MILK])
        assertEquals(FlagCertainty.LISTED, food.flags[FoodFlag.SOY])
        assertEquals(FlagCertainty.TRACES, food.flags[FoodFlag.NUTS])
        assertEquals(setOf(LabelClaim.HALAL), food.claims)
        // An ingredient on the pack wins over a claim, so a contradiction still warns.
        assertEquals(FlagCertainty.LISTED, food.flags[FoodFlag.PORK])
    }

    @Test
    fun theUserCanCorrectAGuessBothWays() {
        val notPork = FoodFlags.withUserChoice("", FoodFlag.PORK, contains = false)
        assertFalse(FoodFlag.PORK in flags("Pasta alla carbonara", notPork))
        val hasNuts = FoodFlags.withUserChoice("traces:nuts,milk", FoodFlag.NUTS, contains = true)
        assertEquals("milk,nuts", hasNuts)
        assertEquals(FlagCertainty.LISTED, flags("Torta", hasNuts)[FoodFlag.NUTS])
        assertEquals("milk,not:nuts", FoodFlags.withUserChoice(hasNuts, FoodFlag.NUTS, contains = false))
    }

    @Test
    fun warningsCoverOnlyWhatTheUserAvoids() {
        val food = FoodFlags.of("Pizza al prosciutto")
        assertEquals(setOf(FoodFlag.PORK), food.matching(setOf(FoodFlag.PORK, FoodFlag.FISH)).keys)
        assertTrue(food.matching(emptySet()).isEmpty())
    }
}
