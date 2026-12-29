package com.aftab234.yakitate.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasurementUnitTest {

    @Test
    fun normalizesVolumeAndMassUnits() {
        assertEquals("ml", MeasurementUnit.normalize("ml"))
        assertEquals("ml", MeasurementUnit.normalize("mL"))
        assertEquals("ml", MeasurementUnit.normalize("cl"))
        assertEquals("ml", MeasurementUnit.normalize("L"))
        assertEquals("ml", MeasurementUnit.normalize("litri"))
        assertEquals("g", MeasurementUnit.normalize("g"))
        assertEquals("g", MeasurementUnit.normalize("grams"))
        assertEquals("g", MeasurementUnit.normalize(""))
        assertEquals("g", MeasurementUnit.normalize(null))
    }

    @Test
    fun parsesQuantityStringsToBaseUnit() {
        val (ml1, u1) = MeasurementUnit.parseQuantityToAmountAndUnit("33 cl")!!
        assertEquals(330.0, ml1, 0.01)
        assertEquals("ml", u1)

        val (ml2, u2) = MeasurementUnit.parseQuantityToAmountAndUnit("1.5 L")!!
        assertEquals(1500.0, ml2, 0.01)
        assertEquals("ml", u2)

        val (g1, u3) = MeasurementUnit.parseQuantityToAmountAndUnit("1,2 kg")!!
        assertEquals(1200.0, g1, 0.01)
        assertEquals("g", u3)

        assertNull(MeasurementUnit.parseQuantityToAmountAndUnit("1 pack"))
    }

    @Test
    fun infersLiquidVsSolidWithoutFalsePositives() {
        assertEquals("ml", MeasurementUnit.inferFromLabelOrName(name = "Latte parzialmente scremato"))
        assertEquals("ml", MeasurementUnit.inferFromLabelOrName(name = "Cappuccino"))
        assertEquals("ml", MeasurementUnit.inferFromLabelOrName(name = "Chaas (Salted Buttermilk)"))
        assertEquals("ml", MeasurementUnit.inferFromLabelOrName(servingLabel = "250 ml", name = "Custom Drink"))
        assertEquals("ml", MeasurementUnit.inferFromLabelOrName(origin = "COFFEE:11"))

        assertEquals("g", MeasurementUnit.inferFromLabelOrName(name = "Tiramisù"))
        assertEquals("g", MeasurementUnit.inferFromLabelOrName(name = "Coffee Cake"))
        assertEquals("g", MeasurementUnit.inferFromLabelOrName(name = "Yogurt bianco"))
        assertEquals("g", MeasurementUnit.inferFromLabelOrName(name = "Pane integrale"))
    }
}
