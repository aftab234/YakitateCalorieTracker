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

    private val frittata = "Frittata di cipolle 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber"
    private val broccoli = "Broccoli saltati 110 g: 65 kcal, 4 g protein, 5 g carbs, 4 g fat, 3.5 g fiber"
    private val trayTotal = "Total: 255 kcal, 15 g protein, 11 g carbs, 17 g fat, 4.5 g fiber"
    private val notes = "- Full bread roll counted: a half roll would save 75 kcal.\n- Daily check: 255 kcal and 15 g protein so far."

    private fun names(reply: String) = StructuredMealBlockParser.parse(reply).items.map { it.name }

    @Test
    fun notesAroundTheDishesAreLeftOutAndNamed() {
        val dishes = listOf("Frittata di cipolle", "Broccoli saltati")
        val fence = "`".repeat(3)
        val replies = mapOf(
            "notes after a code block" to "Your tray:\n${fence}text\n$frittata\n$broccoli\n$trayTotal\n$fence\n## Assumptions\n$notes",
            "notes after a plain block" to "$frittata\n$broccoli\n$trayTotal\n$notes",
            "notes before a plain block" to "$notes\n$frittata\n$broccoli\n$trayTotal"
        )
        replies.forEach { (label, reply) ->
            val parsed = StructuredMealBlockParser.parse(reply)
            assertEquals(label, dishes, parsed.items.map { it.name })
            assertEquals(label, listOf("Full bread roll counted", "Daily check"), parsed.leftOut)
            assertFalse(label, parsed.hasMismatch)
        }
    }

    @Test
    fun menuAdviceIsNotLoggedAsFood() {
        val reply = "No spaghetti option today.\n| Main | Trota al forno | Frittata: about 190 kcal |\nRough tray estimate: 550-650 kcal, 30-35 g protein"
        assertEquals(emptyList<String>(), names(reply))
    }

    @Test
    fun realDishesAreNeverDropped() {
        // Counted by the total, so it's a dish even without a weight.
        assertEquals(listOf("Pasta", "Olio"), names("Pasta 100 g: 350 kcal, 12 g protein, 70 g carbs, 2 g fat\nOlio: 90 kcal\nTotal: 440 kcal"))
        // No total to compare with: keep everything, as before.
        assertEquals(listOf("Pasta", "Caffè"), names("Pasta 100 g: 350 kcal, 12 g protein, 70 g carbs, 2 g fat\nCaffè: 5 kcal"))
        assertEquals(listOf("Mela"), names("Mela: 78 kcal"))
        // The total written first.
        assertEquals(listOf("Frittata di cipolle", "Broccoli saltati"), names("$trayTotal\n$frittata\n$broccoli"))
        // Headings between courses.
        assertEquals(listOf("Frittata di cipolle", "Broccoli saltati"), names("Secondo\n$frittata\n\nContorno\n$broccoli\n\n$trayTotal"))
        // A weighed dish given as a range is still a dish.
        assertEquals(listOf("Pizza"), names("Pizza 300 g: 700-800 kcal, 30 g protein, 90 g carbs, 25 g fat"))
    }

    @Test
    fun parsesMillilitersAndCaffeineFromStructuredDrinkLine() {
        val parsed = StructuredMealBlockParser.parse(
            "Red Bull Energy 250 ml: 112 kcal, 0 g protein, 27 g carbs, 0 g fat, 80 mg caffeine"
        )
        val item = parsed.items.single()
        assertEquals("ml", item.unit)
        assertEquals(250.0, item.grams, 0.01)
        assertEquals(80.0, item.caffeineMg!!, 0.01)
    }
}
