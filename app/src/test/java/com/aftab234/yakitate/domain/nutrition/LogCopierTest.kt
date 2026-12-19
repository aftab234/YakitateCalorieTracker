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
}
