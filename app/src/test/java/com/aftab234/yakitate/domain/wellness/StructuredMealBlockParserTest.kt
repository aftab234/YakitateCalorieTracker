package com.aftab234.yakitate.domain.wellness

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StructuredMealBlockParserTest {

    @Test
    fun parsesSingleLineDishesAndVerifiesExactTotalChecksum() {
        val text = """
            Here is your Mensa estimate:
            - Frittata di cipolle 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber
            - Patate arrosto al rosmarino (75 g): 101 kcal, 1.8 g protein, 17 g carbs, 2.5 g fat, 1.5 g fiber
            - Pane integrale 60 g: 150 kcal, 5 g protein, 27 g carbs, 2 g fat, 4 g fiber
            **Total:** 441 kcal, 17.8 g protein, 50 g carbs, 17.5 g fat, 6.5 g fiber
        """.trimIndent()

        val result = StructuredMealBlockParser.parse(text)
        assertEquals(3, result.items.size)
        assertFalse(result.items.any { it.name.contains("Total", ignoreCase = true) })
        assertNotNull(result.reportedTotal)
        assertFalse(result.hasMismatch)
        assertTrue(result.discrepancies.isEmpty())
        assertEquals(441.0, result.calculatedTotal.kcal, 0.01)
        assertEquals(17.8, result.calculatedTotal.protein ?: 0.0, 0.01)
    }

    @Test
    fun detectsArithmeticMismatchInReportedTotalAndKeepsTrueDishSum() {
        val text = """
            Pollo alla piastra 150 g: 240 kcal, 45 g protein, 0 g carbs, 5 g fat, 0 g fiber
            Broccoli al vapore 150 g: 57 kcal, 4.5 g protein, 9 g carbs, 0.6 g fat, 4.5 g fiber
            Total: 350 kcal, 42 g protein, 9 g carbs, 5.6 g fat, 4.5 g fiber
        """.trimIndent()

        val result = StructuredMealBlockParser.parse(text)
        assertEquals(2, result.items.size)
        assertTrue(result.hasMismatch)
        assertEquals(2, result.discrepancies.size)
        assertEquals(297.0, result.calculatedTotal.kcal, 0.01)
        assertEquals(49.5, result.calculatedTotal.protein ?: 0.0, 0.01)
    }

    @Test
    fun supportsItalianMacroLabelsAndCommaDecimals() {
        val text = """
            • Yogurt Vipiteno Bianco 125g: 85 kcal, 4,5 g proteine, 5,8 g carboidrati, 4,9 g grassi, 0 g fibre
        """.trimIndent()

        val result = StructuredMealBlockParser.parse(text, isItalian = true)
        assertEquals(1, result.items.size)
        val item = result.items.first()
        assertEquals(125.0, item.grams, 0.01)
        assertEquals(85.0, item.kcal, 0.01)
        assertEquals(4.5, item.protein, 0.01)
        assertEquals(5.8, item.carbs, 0.01)
        assertEquals(4.9, item.fat, 0.01)
    }

    @Test
    fun saturatedFatIsNotReadAsTheDishsFat() {
        val item = StructuredMealBlockParser.parse(
            "Lasagne 300 g: 430 kcal, 22 g protein, 38 g carbs, 20 g fat, 3 g fiber, 6 g sugars, 9 g saturates, 820 mg sodium"
        ).items.single()
        assertEquals(20.0, item.fat, 0.001)
        assertEquals(9.0, item.saturatedFat!!, 0.001)
        assertEquals(6.0, item.sugars!!, 0.001)
        val silent = StructuredMealBlockParser.parse("Lasagne 300 g: 430 kcal, 22 g protein, 38 g carbs, 20 g fat, 3 g fiber").items.single()
        assertEquals(null, silent.sugars)
        assertEquals(null, silent.saturatedFat)
    }

    @Test
    fun thousandsSeparatorsInCaloriesAndSodiumAreNotDecimals() {
        val items = StructuredMealBlockParser.parse(
            """
            Pizza 450 g: 1,240 kcal, 45,5 g protein, 150 g carbs, 48 g fat, 2,150 mg sodium
            Kebab 400 g: 1.050 kcal, 52.5 g protein, 80 g carbs, 55 g fat, 1.900 mg sodium
            Mela 150 g: 78,5 kcal, 0,4 g protein, 20 g carbs, 0,3 g fat, 1,5 mg sodium
            """.trimIndent()
        ).items
        assertEquals(listOf(1240.0, 1050.0, 78.5), items.map { it.kcal })
        assertEquals(listOf(2150.0, 1900.0, 1.5), items.map { it.sodiumMg })
        assertEquals(listOf(45.5, 52.5, 0.4), items.map { it.protein })
    }

    @Test
    fun linesInBackticksKeepTheTotalOutOfTheDishes() {
        val tick = "`"
        val lines = listOf("Riso 200 g: 260 kcal, 5 g protein, 57 g carbs, 1 g fat", "Total: 260 kcal, 5 g protein, 57 g carbs, 1 g fat")
        listOf(
            lines.joinToString("\n") { tick + it + tick },
            lines.joinToString("\n") { "- $tick$it$tick" },
            "$tick$tick$tick\n" + lines.joinToString("\n") + "\n$tick$tick$tick"
        ).forEach { reply ->
            val parsed = StructuredMealBlockParser.parse(reply)
            assertEquals(listOf("Riso"), parsed.items.map { it.name })
            assertEquals(260.0, parsed.reportedTotal!!.kcal, 0.001)
            assertFalse(parsed.hasMismatch)
        }
    }
}
