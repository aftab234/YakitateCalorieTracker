package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogCopierTest {

    private fun log(id: Long, name: String, groupId: String? = null, groupTitle: String? = null, origin: String = "PLATE_AI") =
        FoodLogEntity(
            id = id,
            dateIso = "2026-12-17",
            mealSlot = "LUNCH",
            name = name,
            grams = 150.0,
            kcal = 300.0,
            protein = 20.0,
            carbs = 30.0,
            fat = 10.0,
            loggedAtEpochMs = 1_000L,
            entryOrigin = origin,
            mealGroupId = groupId,
            mealGroupTitle = groupTitle
        )

    @Test
    fun singleEntryGoesToChosenDayMealAndTime() {
        val copies = LogCopier.copiesOf(
            listOf(log(7, "Pasta", groupId = "grp_old", groupTitle = "Mensa")),
            dateIso = "2026-12-20",
            mealSlot = "DINNER",
            loggedAtEpochMs = 5_000L
        )
        val c = copies.single()
        assertEquals(0L, c.id)
        assertEquals("2026-12-20", c.dateIso)
        assertEquals("DINNER", c.mealSlot)
        assertEquals(5_000L, c.loggedAtEpochMs)
        assertEquals(300.0, c.kcal, 0.0)
        // A single copied item stands alone, outside the original group.
        assertNull(c.mealGroupId)
        assertNull(c.mealGroupTitle)
    }

    @Test
    fun copiedCoffeeKeepsItsSourceForCaffeine() {
        val c = LogCopier.copiesOf(
            listOf(log(3, "Espresso", origin = "COFFEE:espresso")),
            dateIso = "2026-12-19", mealSlot = "BEVERAGES", loggedAtEpochMs = 1L
        ).single()
        assertEquals("COFFEE:espresso", c.entryOrigin)
    }

    @Test
    fun groupStaysTogetherUnderAFreshId() {
        val original = listOf(
            log(1, "Rice", groupId = "grp_old", groupTitle = "Poke bowl"),
            log(2, "Salmon", groupId = "grp_old", groupTitle = "Poke bowl")
        )
        val copies = LogCopier.copiesOf(
            original, dateIso = "2026-12-21", mealSlot = "LUNCH", loggedAtEpochMs = 9L,
            groupTitle = "Poke bowl", newGroupId = { "grp_new" }
        )
        assertEquals(2, copies.size)
        assertTrue(copies.all { it.mealGroupId == "grp_new" && it.mealGroupTitle == "Poke bowl" })
        assertTrue(copies.all { it.id == 0L && it.dateIso == "2026-12-21" && it.loggedAtEpochMs == 9L })
        assertEquals(listOf("Rice", "Salmon"), copies.map { it.name })
    }

    @Test
    fun nothingToCopy() {
        assertTrue(LogCopier.copiesOf(emptyList(), "2026-12-19", "LUNCH", 0L).isEmpty())
    }

    @Test
    fun wholeMealKeepsItsGroupsAndLooseEntries() {
        val meal = listOf(
            log(1, "Rice", groupId = "grp_a", groupTitle = "Poke bowl"),
            log(2, "Salmon", groupId = "grp_a", groupTitle = "Poke bowl"),
            log(3, "Espresso", origin = "COFFEE:espresso"),
            log(4, "Bread", groupId = "grp_b", groupTitle = "Mensa")
        )
        var n = 0
        val copies = LogCopier.copiesOfMeal(meal, "2026-12-20", "DINNER", 42L, newGroupId = { "grp_new${++n}" })
        assertEquals(4, copies.size)
        assertEquals(listOf("grp_new1", "grp_new1", null, "grp_new2"), copies.map { it.mealGroupId })
        assertEquals(listOf("Poke bowl", "Poke bowl", null, "Mensa"), copies.map { it.mealGroupTitle })
        assertTrue(copies.all { it.dateIso == "2026-12-20" && it.mealSlot == "DINNER" && it.loggedAtEpochMs == 42L && it.id == 0L })
        assertEquals("COFFEE:espresso", copies[2].entryOrigin)
    }

    @Test
    fun reverifiedLabelRecalculatesTheEntryInPlace() {
        val entry = log(9, "Yogurt", groupId = "grp_x", groupTitle = "Breakfast bowl", origin = "BARCODE").copy(grams = 125.0, foodItemId = 4)
        val food = com.aftab234.yakitate.data.db.FoodItemEntity(
            id = 4, name = "Yogurt greco", kcalPer100g = 97.0, proteinPer100g = 9.0, carbsPer100g = 3.9, fatPer100g = 5.0
        )
        val updated = FoodLogBuilder.recalculated(entry, food)
        assertEquals(9L, updated.id)
        assertEquals(125.0, updated.grams, 0.001)
        assertEquals(121.25, updated.kcal, 0.001)
        assertEquals(4.875, updated.carbs, 0.001)
        assertEquals("2026-12-17", updated.dateIso)
        assertEquals("LUNCH", updated.mealSlot)
        assertEquals(1_000L, updated.loggedAtEpochMs)
        assertEquals("grp_x", updated.mealGroupId)
        assertEquals("BARCODE", updated.entryOrigin)
    }

    @Test
    fun scaledSingleCopyPreservesServingDefinitionAndExplicitZeros() {
        val original = log(10, "Greek Yogurt", origin = "BARCODE").copy(
            grams = 150.0,
            servingSizeGrams = 100.0,
            unit = "g",
            kcal = 150.0,
            protein = 15.0,
            carbs = 6.0,
            fat = 7.5,
            fiber = 0.0,
            sugars = 0.0,
            saturatedFat = 4.0,
            salt = 0.15,
            sodiumMg = 60.0,
            extraNutrientsJson = """{"sugars_g":0.0,"caffeine_mg":40.0}"""
        )
        val half = LogCopier.copiesOf(
            listOf(original),
            dateIso = "2026-12-22",
            mealSlot = "SNACK",
            loggedAtEpochMs = 99L,
            scale = 0.5
        ).single()
        assertEquals(75.0, half.grams, 0.001)
        assertEquals(75.0, half.kcal, 0.001)
        assertEquals(7.5, half.protein, 0.001)
        assertEquals(3.0, half.carbs, 0.001)
        assertEquals(3.75, half.fat, 0.001)
        assertEquals(2.0, half.saturatedFat, 0.001)
        assertEquals(30.0, half.sodiumMg, 0.001)
        // 1x serving size and unit stay untouched.
        assertEquals(100.0, half.servingSizeGrams, 0.001)
        assertEquals("g", half.unit)
        val extras = NutrientCatalog.decodeNutrientMap(half.extraNutrientsJson)
        assertTrue(extras.containsKey("sugars_g"))
        assertEquals(0.0, extras["sugars_g"]!!, 0.0)
        assertEquals(20.0, extras["caffeine_mg"]!!, 0.001)
    }

    @Test
    fun scaledGroupAndWholeMealScaleEveryRowProportionally() {
        val meal = listOf(
            log(1, "Rice", groupId = "grp_a", groupTitle = "Bowl"),
            log(2, "Tofu", groupId = "grp_a", groupTitle = "Bowl")
        )
        val scaledGroup = LogCopier.copiesOf(
            meal, "2026-12-22", "LUNCH", 123L, groupTitle = "Bowl", newGroupId = { "grp_b" }, scale = 1.5
        )
        assertTrue(scaledGroup.all { it.grams == 225.0 && it.kcal == 450.0 && it.mealGroupId == "grp_b" })

        val scaledWholeMeal = LogCopier.copiesOfMeal(
            meal, "2026-12-23", "DINNER", 456L, newGroupId = { "grp_c" }, scale = 0.5
        )
        assertTrue(scaledWholeMeal.all { it.grams == 75.0 && it.kcal == 150.0 && it.mealGroupId == "grp_c" })
    }
}
