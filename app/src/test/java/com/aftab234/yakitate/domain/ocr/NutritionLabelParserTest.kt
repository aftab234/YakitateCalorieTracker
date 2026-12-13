package com.aftab234.yakitate.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionLabelParserTest {

    private fun rowBoxes(y: Float, vararg words: Pair<String, Float>): List<TextElementBox> {
        return words.map { (text, x) ->
            TextElementBox(
                text = text,
                left = x,
                top = y,
                right = x + (text.length * 10f).coerceAtLeast(20f),
                bottom = y + 20f
            )
        }
    }

    @Test
    fun parsesItalianTwoColumnTableWithCommasAndKjKcal() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "medi" to 80f, "per" to 220f, "100g" to 260f, "per" to 420f, "porzione" to 460f, "(30g)" to 550f))
            addAll(rowBoxes(45f, "Energia" to 10f, "1850" to 220f, "kJ" to 270f, "/" to 295f, "442" to 310f, "kcal" to 350f, "555" to 430f, "kJ" to 470f, "133" to 510f, "kcal" to 550f))
            addAll(rowBoxes(80f, "Grassi" to 10f, "14,5g" to 250f, "4,4g" to 460f))
            addAll(rowBoxes(115f, "di" to 10f, "cui" to 35f, "acidi" to 70f, "grassi" to 120f, "saturi" to 175f, "3,2g" to 250f, "1,0g" to 460f))
            addAll(rowBoxes(150f, "Carboidrati" to 10f, "65,0g" to 250f, "19,5g" to 460f))
            addAll(rowBoxes(185f, "di" to 10f, "cui" to 35f, "zuccheri" to 75f, "18,0g" to 250f, "5,4g" to 460f))
            addAll(rowBoxes(220f, "Fibre" to 10f, "4,5g" to 250f, "1,4g" to 460f))
            addAll(rowBoxes(255f, "Proteine" to 10f, "10,2g" to 250f, "3,1g" to 460f))
            addAll(rowBoxes(290f, "Sale" to 10f, "0,85g" to 250f, "0,26g" to 460f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertFalse(parsed.usedKjFallback)
        assertEquals(442.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(1850.0, parsed.kjPer100g ?: -1.0, 0.01)
        assertEquals(14.5, parsed.fatPer100g ?: -1.0, 0.01)
        assertEquals(3.2, parsed.saturatedFatPer100g ?: -1.0, 0.01)
        assertEquals(65.0, parsed.carbsPer100g ?: -1.0, 0.01)
        assertEquals(18.0, parsed.sugarsPer100g ?: -1.0, 0.01)
        assertEquals(4.5, parsed.fiberPer100g ?: -1.0, 0.01)
        assertEquals(10.2, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(0.85, parsed.saltPer100g ?: -1.0, 0.01)
        assertEquals(30.0, parsed.servingSizeGrams ?: -1.0, 0.01)
    }

    @Test
    fun parsesEnglishTwoColumnTable() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Nutrition" to 10f, "Per" to 230f, "100g" to 265f, "Per" to 420f, "serving" to 455f, "(40g)" to 525f))
            addAll(rowBoxes(45f, "Energy" to 10f, "390" to 250f, "kcal" to 290f, "156" to 450f, "kcal" to 490f))
            addAll(rowBoxes(80f, "Fat" to 10f, "8.2g" to 255f, "3.3g" to 455f))
            addAll(rowBoxes(115f, "Carbohydrate" to 10f, "54.0g" to 255f, "21.6g" to 455f))
            addAll(rowBoxes(150f, "Protein" to 10f, "24.0g" to 255f, "9.6g" to 455f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(390.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(8.2, parsed.fatPer100g ?: -1.0, 0.01)
        assertEquals(54.0, parsed.carbsPer100g ?: -1.0, 0.01)
        assertEquals(24.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(40.0, parsed.servingSizeGrams ?: -1.0, 0.01)
    }

    @Test
    fun convertsKjOnlyTableToKcalFallback() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "per" to 190f, "100" to 220f, "g" to 255f))
            addAll(rowBoxes(45f, "Energia" to 10f, "1674" to 220f, "kJ" to 270f))
            addAll(rowBoxes(80f, "Grassi" to 10f, "10g" to 220f))
            addAll(rowBoxes(115f, "Carboidrati" to 10f, "50g" to 220f))
            addAll(rowBoxes(150f, "Proteine" to 10f, "25g" to 220f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertTrue(parsed.usedKjFallback)
        assertNotNull(parsed.kcalPer100g)
        assertEquals(400.1, parsed.kcalPer100g ?: 0.0, 0.5)
    }
}
