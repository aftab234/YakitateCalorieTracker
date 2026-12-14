package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoffeeCaffeineCatalogTest {

    @Test
    fun includesAllSixCategoriesIncludingGinsengAndExactVendingCodes() {
        CoffeeCategory.entries.forEach { cat ->
            val list = CoffeeCaffeineCatalog.drinksForCategory(cat)
            assertTrue("Category $cat should have drinks", list.isNotEmpty())
        }
        val espresso = CoffeeCaffeineCatalog.findById("bean_11")!!
        assertEquals("11", espresso.code)
        assertEquals(68.0, espresso.caffeineMg, 0.01)
        assertEquals(23.0, espresso.kcalWithSugar(SugarLevel.STANDARD), 0.01)

        val ginseng = CoffeeCaffeineCatalog.drinksForCategory(CoffeeCategory.GINSENG)
        assertEquals(6, ginseng.size)
        assertTrue(ginseng.any { it.name.contains("cappuccino", ignoreCase = true) })
    }

    @Test
    fun summarizesCategorizedCupsAndCaffeineTotalFromDailyLogs() {
        val logs = listOf(
            FoodLogEntity(
                dateIso = "2026-12-14",
                mealSlot = MealSlot.BEVERAGES.name,
                name = "Caffè espresso corto",
                grams = 40.0,
                kcal = 3.0,
                protein = 0.1,
                carbs = 0.5,
                fat = 0.0,
                extraNutrientsJson = NutrientCatalog.encodeNutrientMap(mapOf("caffeine_mg" to 68.0)),
                entryOrigin = "COFFEE:CAFFE_GRANI"
            ),
            FoodLogEntity(
                dateIso = "2026-12-14",
                mealSlot = MealSlot.BEVERAGES.name,
                name = "Ginseng lungo",
                grams = 85.0,
                kcal = 0.0,
                protein = 0.0,
                carbs = 0.0,
                fat = 0.0,
                extraNutrientsJson = NutrientCatalog.encodeNutrientMap(mapOf("caffeine_mg" to 30.0)),
                entryOrigin = "COFFEE:GINSENG"
            )
        )

        val summary = CoffeeCaffeineCatalog.summarizeTodayCoffeeLogs(logs)
        assertEquals(2, summary.totalCups)
        assertEquals(98.0, summary.totalCaffeineMg, 0.01)
        assertEquals(1, summary.countsByCategory[CoffeeCategory.CAFFE_GRANI])
        assertEquals(1, summary.countsByCategory[CoffeeCategory.GINSENG])
    }
}
