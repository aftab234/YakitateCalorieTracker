package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviousMealMatcherTest {

    private val sampleLogs = listOf(
        FoodLogEntity(
            id = 1L,
            dateIso = "2026-12-10",
            mealSlot = "LUNCH",
            foodItemId = null,
            name = "Bihari Chicken Curry",
            grams = 200.0,
            kcal = 290.0,
            protein = 28.0,
            carbs = 9.0,
            fat = 15.6,
            fiber = 2.0,
            salt = 1.2,
            sodiumMg = 480.0,
            entryOrigin = "PANTRY",
            loggedAtEpochMs = 1_000L
        ),
        FoodLogEntity(
            id = 2L,
            dateIso = "2026-12-13",
            mealSlot = "DINNER",
            foodItemId = null,
            name = "Bihari Chicken Curry",
            grams = 250.0,
            kcal = 375.0,
            protein = 35.0,
            carbs = 12.5,
            fat = 20.0,
            fiber = 2.5,
            salt = 1.5,
            sodiumMg = 600.0,
            entryOrigin = "PANTRY",
            loggedAtEpochMs = 5_000L
        ),
        FoodLogEntity(
            id = 3L,
            dateIso = "2026-12-12",
            mealSlot = "BREAKFAST",
            foodItemId = null,
            name = "Chitou Pitha",
            grams = 120.0,
            kcal = 216.0,
            protein = 5.0,
            carbs = 43.2,
            fat = 2.1,
            fiber = 1.8,
            salt = 0.2,
            sodiumMg = 80.0,
            entryOrigin = "PANTRY",
            loggedAtEpochMs = 3_000L
        )
    )

    @Test
    fun buildHistoryDeduplicatesAndUsesLatestMacrosPer100g() {
        val history = PreviousMealMatcher.buildHistory(sampleLogs)
        assertEquals(2, history.size)
        // Sorted by most recent first
        val curry = history[0]
        assertEquals("Bihari Chicken Curry", curry.name)
        assertEquals(2, curry.timesEaten)
        assertEquals(250.0, curry.typicalGrams, 0.01)
        assertEquals(150.0, curry.kcalPer100g, 0.01)
        assertEquals(14.0, curry.proteinPer100g, 0.01)
        assertEquals(240.0, curry.sodiumMgPer100g, 0.01)
    }

    @Test
    fun findBestMatchMatchesSimilarDishNamesAndRejectsUnrelated() {
        val history = PreviousMealMatcher.buildHistory(sampleLogs)

        val matched = PreviousMealMatcher.findBestMatch("Chicken Curry", history)
        assertNotNull(matched)
        assertEquals("Bihari Chicken Curry", matched?.name)

        val missed = PreviousMealMatcher.findBestMatch("Greek Moussaka", history)
        assertNull(missed)
    }

    @Test
    fun searchHistoryReturnsRecentOnBlankAndFiltersOnQuery() {
        val history = PreviousMealMatcher.buildHistory(sampleLogs)

        val recent = PreviousMealMatcher.searchHistory("", history, limit = 5)
        assertEquals(2, recent.size)

        val filtered = PreviousMealMatcher.searchHistory("chitou", history, limit = 5)
        assertEquals(1, filtered.size)
        assertTrue(filtered.first().name.contains("Chitou"))
    }
}
