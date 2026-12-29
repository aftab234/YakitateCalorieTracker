package com.aftab234.yakitate.domain.wellness

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaffeineEstimatorTest {

    @Test
    fun detectsCoffeeTeaColaAndEnergyDrinks() {
        val espresso = CaffeineEstimator.estimate("Espresso doppio", 60.0, "ml")
        assertNotNull(espresso)
        assertEquals(130.0, espresso!!.caffeineMg, 0.1)
        assertEquals(CoffeeCategory.CAFFE_GRANI, espresso.category)

        val energy = CaffeineEstimator.estimate("Red Bull Energy Drink", 250.0, "ml")
        assertNotNull(energy)
        assertEquals(80.0, energy!!.caffeineMg, 1.0)

        val cola = CaffeineEstimator.estimate("Coca-Cola", 330.0, "ml")
        assertNotNull(cola)
        assertEquals(33.0, cola!!.caffeineMg, 1.0)

        val chai = CaffeineEstimator.estimate("Masala Chai", 200.0, "ml")
        assertNotNull(chai)
        assertTrue(chai!!.caffeineMg >= 40.0)

        val ginseng = CaffeineEstimator.estimate("Caffè al ginseng", 60.0, "ml")
        assertNotNull(ginseng)
        assertEquals(CoffeeCategory.GINSENG, ginseng!!.category)
    }

    @Test
    fun ignoresOrzoAndNonDrinkSweets() {
        assertNull(CaffeineEstimator.estimate("Orzo corto", 50.0, "ml"))
        assertNull(CaffeineEstimator.estimate("Tiramisù della nonna", 120.0, "g"))
        assertNull(CaffeineEstimator.estimate("Coffee cake", 80.0, "g"))
        assertNull(CaffeineEstimator.estimate("Camomilla", 200.0, "ml"))
        assertNull(CaffeineEstimator.estimate("Coca-Cola Zero Caffeina", 330.0, "ml"))
    }

    @Test
    fun extractsEuMandatoryCaffeineLabelNotice() {
        val lines = listOf(
            "Ingredienti: acqua, zucchero, taurina",
            "Elevato tenore di caffeina (32 mg/100 ml)"
        )
        assertEquals(32.0, CaffeineEstimator.extractFromLabelText(lines)!!, 0.01)

        val enLines = listOf("High caffeine content: 30 mg / 100 ml")
        assertEquals(30.0, CaffeineEstimator.extractFromLabelText(enLines)!!, 0.01)

        assertNull(CaffeineEstimator.extractFromLabelText(listOf("Acqua minerale naturale")))
    }
}
