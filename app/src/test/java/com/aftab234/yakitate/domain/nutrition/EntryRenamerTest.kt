package com.aftab234.yakitate.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryRenamerTest {

    @Test
    fun cleansSpacesAndKeepsBrandFormat() {
        assertEquals("Beef doner wrap", EntryRenamer.clean("  Beef   doner wrap "))
        assertEquals("", EntryRenamer.clean("   "))
        assertEquals("Yogurt (Müller)", EntryRenamer.loggedFoodName("Yogurt", "Müller"))
        assertEquals("Yogurt", EntryRenamer.loggedFoodName("Yogurt", " "))
    }

    @Test
    fun renamesRecipeEntriesKeepingTheirServings() {
        assertEquals("Lentil dal (1.5 srv)", EntryRenamer.renamedRecipeLog("Dal (1.5 srv)", "Dal", "Lentil dal"))
        assertEquals("Lentil dal (2,0 srv)", EntryRenamer.renamedRecipeLog("Dal (2,0 srv)", "Dal", "Lentil dal"))
        // A recipe name with its own brackets.
        assertEquals(
            "Pasta al forno (0.5 srv)",
            EntryRenamer.renamedRecipeLog("Pasta (baked) (0.5 srv)", "Pasta (baked)", "Pasta al forno")
        )
    }

    @Test
    fun leavesOtherEntriesAlone() {
        assertNull(EntryRenamer.renamedRecipeLog("Pasta al forno (1.0 srv)", "Pasta", "Penne"))
        assertNull(EntryRenamer.renamedRecipeLog("Pasta (baked) (1.0 srv)", "Pasta", "Penne"))
        assertNull(EntryRenamer.renamedRecipeLog("Pasta", "Pasta", "Penne"))
        assertNull(EntryRenamer.renamedRecipeLog("Pasta ( srv)", "Pasta", "Penne"))
    }
}
