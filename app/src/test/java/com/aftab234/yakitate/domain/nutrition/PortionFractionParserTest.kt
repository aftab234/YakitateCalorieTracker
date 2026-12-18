package com.aftab234.yakitate.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortionFractionParserTest {

    @Test
    fun parsesSimpleAndMixedFractions() {
        assertEquals(0.5, PortionFractionParser.parse("1/2")!!, 1e-9)
        assertEquals(1.0 / 3.0, PortionFractionParser.parse("1/3")!!, 1e-9)
        assertEquals(0.75, PortionFractionParser.parse(" 3 / 4 ")!!, 1e-9)
        assertEquals(1.5, PortionFractionParser.parse("1 1/2")!!, 1e-9)
        assertEquals(2.25, PortionFractionParser.parse("2 1/4")!!, 1e-9)
    }

    @Test
    fun parsesUnicodeFractionsAndDecimals() {
        assertEquals(0.5, PortionFractionParser.parse("½")!!, 1e-9)
        assertEquals(1.75, PortionFractionParser.parse("1¾")!!, 1e-9)
        assertEquals(0.75, PortionFractionParser.parse("0.75")!!, 1e-9)
        assertEquals(1.25, PortionFractionParser.parse("1,25")!!, 1e-9)
        assertEquals(2.0, PortionFractionParser.parse("2")!!, 1e-9)
    }

    @Test
    fun rejectsInvalidZeroAndNegativeInput() {
        assertNull(PortionFractionParser.parse(""))
        assertNull(PortionFractionParser.parse("   "))
        assertNull(PortionFractionParser.parse("abc"))
        assertNull(PortionFractionParser.parse("1/0"))
        assertNull(PortionFractionParser.parse("0"))
        assertNull(PortionFractionParser.parse("-1"))
        assertNull(PortionFractionParser.parse("1/2/3"))
    }

    @Test
    fun formatsPortionsAsFriendlyFractions() {
        assertEquals("1", PortionFractionParser.format(1.0))
        assertEquals("1/2", PortionFractionParser.format(0.5))
        assertEquals("1/3", PortionFractionParser.format(1.0 / 3.0))
        assertEquals("1 1/2", PortionFractionParser.format(1.5))
        assertEquals("2 3/4", PortionFractionParser.format(2.75))
        assertEquals("2", PortionFractionParser.format(1.99))
        assertEquals("1.4", PortionFractionParser.format(1.4))
        assertEquals("0", PortionFractionParser.format(0.0))
    }

    @Test
    fun formatsGramsAsPlainDecimalsThatParseBack() {
        assertEquals("60", PortionFractionParser.formatGrams(60.0))
        assertEquals("66.7", PortionFractionParser.formatGrams(200.0 / 3.0))
        assertEquals("30.5", PortionFractionParser.formatGrams(30.5))
        assertEquals("125", PortionFractionParser.formatGrams(124.98))
        assertEquals("0", PortionFractionParser.formatGrams(-5.0))
        // Grams text must always be readable by the dialogs' toDoubleOrNull() save path.
        listOf(1.0 / 3.0 * 200.0, 30.5, 45.25, 333.333).forEach { g ->
            val text = PortionFractionParser.formatGrams(g)
            assertEquals(g, text.toDouble(), 0.051)
        }
    }

    @Test
    fun roundTripsFormattedPortions() {
        listOf(0.25, 0.5, 0.75, 1.0, 1.5, 2.0, 3.25).forEach { p ->
            val text = PortionFractionParser.format(p)
            assertEquals("round trip of $text", p, PortionFractionParser.parse(text)!!, 1e-9)
        }
    }
}
