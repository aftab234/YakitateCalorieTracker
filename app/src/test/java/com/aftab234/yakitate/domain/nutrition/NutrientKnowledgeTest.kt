package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutrientKnowledgeTest {

    private fun log(
        name: String = "Risotto", grams: Double = 100.0, carbs: Double = 30.0, fat: Double = 8.0,
        sugars: Double = 0.0, sat: Double = 0.0, sodium: Double = 0.0, extras: String = "{}"
    ) = FoodLogEntity(
        dateIso = "2026-12-24", mealSlot = "LUNCH", name = name, grams = grams, kcal = 200.0, protein = 5.0,
        carbs = carbs, fat = fat, sugars = sugars, saturatedFat = sat, sodiumMg = sodium, extraNutrientsJson = extras
    )

    @Test
    fun aStoredZeroWithNoRecordIsUnknown() {
        val entry = log()
        assertNull(NutrientKnowledge.amountOf(entry, NutrientKnowledge.SUGARS))
        assertNull(NutrientKnowledge.amountOf(entry, NutrientKnowledge.SATURATED_FAT))
        assertNull(NutrientKnowledge.amountOf(entry, NutrientKnowledge.SODIUM))
    }

    @Test
    fun aZeroThatWasReadOrFollowsFromTheMacrosIsKnown() {
        val read = NutrientKnowledge.withAmounts(log(), sugars = 0.0, saturatedFat = 1.5, sodiumMg = null)
        assertEquals(0.0, NutrientKnowledge.amountOf(read, NutrientKnowledge.SUGARS)!!, 0.0)
        assertEquals(1.5, NutrientKnowledge.amountOf(read, NutrientKnowledge.SATURATED_FAT)!!, 0.0)
        assertNull(NutrientKnowledge.amountOf(read, NutrientKnowledge.SODIUM))

        val oil = log(name = "Olio d'oliva", carbs = 0.0, fat = 100.0)
        assertEquals(0.0, NutrientKnowledge.amountOf(oil, NutrientKnowledge.SUGARS)!!, 0.0)
        assertNull(NutrientKnowledge.amountOf(oil, NutrientKnowledge.SATURATED_FAT))
    }

    @Test
    fun totalsCountTheEntriesThatDontSay() {
        val logs = listOf(log(sodium = 400.0), log(sodium = 250.0), log())
        val total = NutrientKnowledge.total(logs, NutrientKnowledge.SODIUM)
        assertEquals(650.0, total.amount, 0.001)
        assertEquals(1, total.unknownEntries)
        assertFalse(total.isComplete)
        assertFalse(total.isFullyUnknown)
        assertTrue(NutrientKnowledge.total(listOf(log()), NutrientKnowledge.SODIUM).isFullyUnknown)
        assertFalse(NutrientKnowledge.total(emptyList(), NutrientKnowledge.SODIUM).isFullyUnknown)
    }

    @Test
    fun caffeineIsOnlyUnknownForThingsThatUsuallyHaveIt() {
        assertEquals(0.0, NutrientKnowledge.amountOf(log(name = "Mela"), NutrientKnowledge.CAFFEINE)!!, 0.0)
        assertNull(NutrientKnowledge.amountOf(log(name = "Caffè espresso"), NutrientKnowledge.CAFFEINE))
    }

    @Test
    fun withAmountsKeepsOtherNutrientsAndCanForgetAZero() {
        val start = NutrientKnowledge.withAmounts(log(extras = """{"iron_mg":2.0}"""), 0.0, 0.0, 0.0)
        assertEquals(2.0, NutrientCatalog.decodeNutrientMap(start.extraNutrientsJson)["iron_mg"]!!, 0.0)
        val forgotten = NutrientKnowledge.withAmounts(start, sugars = null, saturatedFat = 0.0, sodiumMg = 300.0)
        assertNull(NutrientKnowledge.amountOf(forgotten, NutrientKnowledge.SUGARS))
        assertEquals(0.0, NutrientKnowledge.amountOf(forgotten, NutrientKnowledge.SATURATED_FAT)!!, 0.0)
        assertEquals(300.0, NutrientKnowledge.amountOf(forgotten, NutrientKnowledge.SODIUM)!!, 0.0)
        assertEquals(0.75, forgotten.salt, 0.001)
    }

    @Test
    fun halfwayCheckDoesNotAverageWithAnUnknownAmount() {
        val original = log(sugars = 10.0, sodium = 500.0)
        val second = PlateEstimateItem(
            name = "Risotto", estimatedGrams = 100.0, kcalPer100g = 200.0, proteinPer100g = 5.0, carbsPer100g = 30.0, fatPer100g = 8.0,
            sugarsPer100g = 0.0, saturatedFatPer100g = 4.0, sodiumMgPer100g = 700.0
        )
        val merged = HalfwayCheck.merge(original, second, HalfwayMode.AVERAGE)
        assertEquals(10.0, merged.sugars, 0.001)
        assertEquals(4.0, merged.saturatedFat, 0.001)
        assertEquals(600.0, merged.sodiumMg, 0.001)
    }
}
