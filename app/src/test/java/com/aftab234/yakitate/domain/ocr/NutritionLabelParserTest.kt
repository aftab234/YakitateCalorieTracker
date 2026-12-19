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

    @Test
    fun parsesSodiumVitaminsMineralsWithoutPickingVitaminIndexNumbers() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "per" to 190f, "100g" to 230f))
            addAll(rowBoxes(40f, "Energia" to 10f, "210" to 230f, "kcal" to 270f))
            addAll(rowBoxes(70f, "Sale" to 10f, "1,2" to 230f, "g" to 270f))
            addAll(rowBoxes(100f, "Vitamina" to 10f, "B12" to 95f, "1,5" to 230f, "µg" to 270f, "60%" to 330f))
            addAll(rowBoxes(130f, "Vitamina" to 10f, "D" to 95f, "2,5" to 230f, "µg" to 270f))
            addAll(rowBoxes(160f, "Calcio" to 10f, "120" to 230f, "mg" to 270f))
            addAll(rowBoxes(190f, "Ferro" to 10f, "4,2" to 230f, "mg" to 270f))
            addAll(rowBoxes(220f, "Potassio" to 10f, "350" to 230f, "mg" to 270f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(1.2, parsed.saltPer100g ?: -1.0, 0.01)
        assertEquals(480.0, parsed.sodiumMgPer100g ?: -1.0, 0.5)
        assertEquals(1.5, parsed.extraNutrientsPer100g["vitamin_b12_ug"] ?: -1.0, 0.01)
        assertEquals(2.5, parsed.extraNutrientsPer100g["vitamin_d_ug"] ?: -1.0, 0.01)
        assertEquals(120.0, parsed.extraNutrientsPer100g["calcium_mg"] ?: -1.0, 0.01)
        assertEquals(4.2, parsed.extraNutrientsPer100g["iron_mg"] ?: -1.0, 0.01)
        assertEquals(350.0, parsed.extraNutrientsPer100g["potassium_mg"] ?: -1.0, 0.01)
    }

    @Test
    fun parsesEnglishSodiumInMgAndDerivesSaltPlusHealthNutrients() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Nutrition" to 10f, "per" to 190f, "100g" to 230f))
            addAll(rowBoxes(40f, "Calories" to 10f, "250" to 230f))
            addAll(rowBoxes(70f, "Sodium" to 10f, "540" to 230f, "mg" to 270f))
            addAll(rowBoxes(100f, "Cholesterol" to 10f, "35mg" to 230f))
            addAll(rowBoxes(130f, "Added" to 10f, "Sugars" to 65f, "8g" to 230f))
            addAll(rowBoxes(160f, "Vitamin" to 10f, "C" to 80f, "45" to 230f, "mg" to 270f))
            addAll(rowBoxes(190f, "Omega-3" to 10f, "1.4g" to 230f))
            addAll(rowBoxes(220f, "Caffeine" to 10f, "80" to 230f, "mg" to 270f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(540.0, parsed.sodiumMgPer100g ?: -1.0, 0.01)
        assertEquals(1.35, parsed.saltPer100g ?: -1.0, 0.01)
        assertEquals(35.0, parsed.extraNutrientsPer100g["cholesterol_mg"] ?: -1.0, 0.01)
        assertEquals(8.0, parsed.extraNutrientsPer100g["added_sugars_g"] ?: -1.0, 0.01)
        assertEquals(45.0, parsed.extraNutrientsPer100g["vitamin_c_mg"] ?: -1.0, 0.01)
        assertEquals(1.4, parsed.extraNutrientsPer100g["omega3_g"] ?: -1.0, 0.01)
        assertEquals(80.0, parsed.extraNutrientsPer100g["caffeine_mg"] ?: -1.0, 0.01)
    }

    @Test
    fun autoDetectsSingleColumnPer60gLabelAndNormalizesToPer100g() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Nutrition" to 10f, "Per" to 210f, "60g" to 245f))
            addAll(rowBoxes(40f, "Energy" to 10f, "240" to 220f, "kcal" to 260f))
            addAll(rowBoxes(70f, "Protein" to 10f, "12.0g" to 220f))
            addAll(rowBoxes(100f, "Carbohydrate" to 10f, "30.0g" to 220f))
            addAll(rowBoxes(130f, "Fat" to 10f, "8.0g" to 220f))
            addAll(rowBoxes(160f, "Salt" to 10f, "1.2g" to 220f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(60.0, parsed.detectedBasisGrams, 0.01)
        assertEquals("g", parsed.basisUnit)
        assertEquals(60.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(400.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(20.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(50.0, parsed.carbsPer100g ?: -1.0, 0.01)
        assertEquals(13.33, parsed.fatPer100g ?: -1.0, 0.05)
        assertEquals(2.0, parsed.saltPer100g ?: -1.0, 0.01)
    }

    @Test
    fun autoDetectsSingleColumnPer250mlDrinkLabelAndNormalizesToPer100ml() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "medi" to 65f, "per" to 200f, "250" to 235f, "ml" to 270f))
            addAll(rowBoxes(40f, "Energia" to 10f, "125" to 230f, "kcal" to 270f))
            addAll(rowBoxes(70f, "Carboidrati" to 10f, "25,0g" to 230f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(250.0, parsed.detectedBasisGrams, 0.01)
        assertEquals("ml", parsed.basisUnit)
        assertEquals(50.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(10.0, parsed.carbsPer100g ?: -1.0, 0.01)
    }

    @Test
    fun picks100gColumnEvenWhenPer60gColumnIsOnTheLeft() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Nutrition" to 10f, "Per" to 200f, "60g" to 235f, "Per" to 380f, "100g" to 415f))
            addAll(rowBoxes(40f, "Energy" to 10f, "240" to 220f, "kcal" to 260f, "400" to 400f, "kcal" to 440f))
            addAll(rowBoxes(70f, "Protein" to 10f, "12g" to 220f, "20g" to 400f))
            addAll(rowBoxes(100f, "Fat" to 10f, "6g" to 220f, "10g" to 400f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(100.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(60.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(400.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(20.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(10.0, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun pesoNettoPackWeightSetsServingButNeverRescalesPer100gValues() {
        // The "100g" header was missed by OCR; "Peso netto 125g" is the pack weight, not the table basis.
        val boxes = buildList {
            addAll(rowBoxes(10f, "Peso" to 10f, "netto" to 60f, "125g" to 130f))
            addAll(rowBoxes(40f, "Energia" to 10f, "95" to 230f, "kcal" to 270f))
            addAll(rowBoxes(70f, "Proteine" to 10f, "3,5g" to 230f))
            addAll(rowBoxes(100f, "Carboidrati" to 10f, "12,0g" to 230f))
            addAll(rowBoxes(130f, "Grassi" to 10f, "3,0g" to 230f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(100.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(125.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(95.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(3.5, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(12.0, parsed.carbsPer100g ?: -1.0, 0.01)
        assertEquals(3.0, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun strayStandaloneGramNumberAboveTableIsNotTreatedAsBasis() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "250g" to 300f))
            addAll(rowBoxes(40f, "Energy" to 10f, "390" to 250f, "kcal" to 290f))
            addAll(rowBoxes(70f, "Protein" to 10f, "24.0g" to 255f))
            addAll(rowBoxes(100f, "Fat" to 10f, "8.2g" to 255f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(100.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(390.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(24.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(8.2, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun italianValoriPer60gHeaderWithoutPer100ColumnNormalizes() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "per" to 200f, "60g" to 235f))
            addAll(rowBoxes(40f, "Energia" to 10f, "240" to 230f, "kcal" to 270f))
            addAll(rowBoxes(70f, "Proteine" to 10f, "12,0g" to 230f))
            addAll(rowBoxes(100f, "Grassi" to 10f, "6,0g" to 230f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(60.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(60.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(400.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(20.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(10.0, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun infersServingSizeFromTwoColumnRatioWhenServingHeaderIsCropped() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "medi" to 80f, "100g" to 260f))
            addAll(rowBoxes(45f, "Energia" to 10f, "400" to 250f, "kcal" to 290f, "240" to 450f, "kcal" to 490f))
            addAll(rowBoxes(80f, "Grassi" to 10f, "10g" to 255f, "6g" to 455f))
            addAll(rowBoxes(115f, "Carboidrati" to 10f, "50g" to 255f, "30g" to 455f))
            addAll(rowBoxes(150f, "Proteine" to 10f, "20g" to 255f, "12g" to 455f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(100.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(60.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(400.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(20.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(50.0, parsed.carbsPer100g ?: -1.0, 0.01)
        assertEquals(10.0, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun ocrTypo1OOgStillMatchesThe100gColumn() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Nutrition" to 10f, "Per" to 200f, "60g" to 235f, "Per" to 380f, "1OOg" to 415f))
            addAll(rowBoxes(40f, "Energy" to 10f, "240" to 220f, "kcal" to 260f, "400" to 400f, "kcal" to 440f))
            addAll(rowBoxes(70f, "Protein" to 10f, "12g" to 220f, "20g" to 400f))
            addAll(rowBoxes(100f, "Fat" to 10f, "6g" to 220f, "10g" to 400f))
        }

        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(100.0, parsed.detectedBasisGrams, 0.01)
        assertEquals(60.0, parsed.servingSizeGrams ?: -1.0, 0.01)
        assertEquals(400.0, parsed.kcalPer100g ?: -1.0, 0.01)
        assertEquals(20.0, parsed.proteinPer100g ?: -1.0, 0.01)
        assertEquals(10.0, parsed.fatPer100g ?: -1.0, 0.01)
    }

    @Test
    fun readsFibreFibraAndFiberSpellings() {
        listOf("Fibre", "FIBRE", "Fibra", "Fiber", "fibres").forEach { word ->
            val boxes = buildList {
                addAll(rowBoxes(10f, "Valori" to 10f, "per" to 220f, "100g" to 260f))
                addAll(rowBoxes(45f, "Energia" to 10f, "380" to 220f, "kcal" to 270f))
                addAll(rowBoxes(80f, "Carboidrati" to 10f, "60,0g" to 250f))
                addAll(rowBoxes(115f, word to 10f, "alimentari" to 80f, "6,8g" to 250f))
                addAll(rowBoxes(150f, "Proteine" to 10f, "12,0g" to 250f))
            }
            val parsed = NutritionLabelParser.parse(boxes)
            assertEquals(word, 6.8, parsed.fiberPer100g ?: -1.0, 0.01)
        }
    }

    @Test
    fun keepsTheDecimalCommaWhenOcrReadsIt() {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "per" to 220f, "100g" to 260f))
            addAll(rowBoxes(45f, "Grassi" to 10f, "3,9" to 250f, "g" to 290f))
            addAll(rowBoxes(80f, "Zuccheri" to 10f, "3,9g" to 250f))
        }
        val parsed = NutritionLabelParser.parse(boxes)
        assertEquals(3.9, parsed.fatPer100g ?: -1.0, 0.01)
        assertEquals(3.9, parsed.sugarsPer100g ?: -1.0, 0.01)
    }

    private fun saltFrom(vararg saltRow: Pair<String, Float>): Double? {
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "per" to 220f, "100g" to 260f))
            addAll(rowBoxes(45f, "Grassi" to 10f, "12,0g" to 250f))
            addAll(rowBoxes(80f, *saltRow))
        }
        return NutritionLabelParser.parse(boxes).saltPer100g
    }

    @Test
    fun smallDecimalsSurviveCommonRecognitionMistakes() {
        assertEquals("intact", 0.7, saltFrom("Sale" to 10f, "0,7g" to 250f)!!, 0.001)
        assertEquals("zero read as O", 0.7, saltFrom("Sale" to 10f, "O,7g" to 250f)!!, 0.001)
        assertEquals("zero read as o", 0.7, saltFrom("Sale" to 10f, "o,7" to 250f, "g" to 295f)!!, 0.001)
        assertEquals("zero missed", 0.7, saltFrom("Sale" to 10f, ",7g" to 250f)!!, 0.001)
        assertEquals("comma missed", 0.7, saltFrom("Sale" to 10f, "07g" to 250f)!!, 0.001)
        assertEquals("split after comma", 0.7, saltFrom("Sale" to 10f, "0," to 250f, "7g" to 275f)!!, 0.001)
        assertEquals("split before comma", 0.7, saltFrom("Sale" to 10f, "0" to 250f, ",7g" to 275f)!!, 0.001)
        assertEquals("less than", 0.5, saltFrom("Sale" to 10f, "<0,5g" to 250f)!!, 0.001)
        assertEquals("two digits", 0.75, saltFrom("Sale" to 10f, "075g" to 250f)!!, 0.001)
    }

    @Test
    fun ordinaryNumbersAreNotTouched() {
        assertEquals("07,5", NutritionLabelParser.normalizeNumberText("07,5"))
        assertEquals("10g", NutritionLabelParser.normalizeNumberText("10g"))
        assertEquals("0g", NutritionLabelParser.normalizeNumberText("0g"))
        assertEquals("100g", NutritionLabelParser.normalizeNumberText("100g"))
        assertEquals("Omega-3", NutritionLabelParser.normalizeNumberText("Omega-3"))
        assertEquals("4,5g", NutritionLabelParser.normalizeNumberText("4,5g"))
        assertEquals(10.0, saltFrom("Sale" to 10f, "10g" to 250f)!!, 0.001)
        // Two columns far apart are two values, not one split number.
        val boxes = buildList {
            addAll(rowBoxes(10f, "Valori" to 10f, "100g" to 250f, "porzione" to 460f))
            addAll(rowBoxes(45f, "Fibre" to 10f, "0" to 250f, "7g" to 460f))
        }
        assertEquals(0.0, NutritionLabelParser.parse(boxes).fiberPer100g ?: -1.0, 0.001)
    }
}
