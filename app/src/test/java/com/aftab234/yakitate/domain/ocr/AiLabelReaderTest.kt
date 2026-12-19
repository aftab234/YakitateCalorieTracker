package com.aftab234.yakitate.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiLabelReaderTest {

    @Test
    fun readsAPer100gReplyInsideProseAndCodeFence() {
        val reply = """
            Here are the values:
            ```json
            {"basis_grams":100,"basis_unit":"g","serving_size_g":30,"kcal":442,"kj":1850,"fat":14.5,
             "saturated_fat":3.2,"carbs":65.0,"sugars":18,"fiber":4.5,"protein":10.2,"salt":0.7,"sodium_mg":null,
             "micros":{"vitamin_d_ug":2.5,"made_up_key":9}}
            ```
        """.trimIndent()
        val label = AiLabelReader.parse(reply)!!
        assertEquals(442.0, label.kcalPer100g!!, 0.001)
        assertEquals(0.7, label.saltPer100g!!, 0.001)
        assertEquals(280.0, label.sodiumMgPer100g!!, 0.001)
        assertEquals(30.0, label.servingSizeGrams!!, 0.001)
        assertEquals(mapOf("vitamin_d_ug" to 2.5), label.extraNutrientsPer100g)
    }

    @Test
    fun acceptsDecimalCommaStringsAndLessThan() {
        val label = AiLabelReader.parse("""{"kcal":"380","fat":"0,7 g","sugars":"<0,5","fiber":"tracce","protein":"12,0"}""")!!
        assertEquals(0.7, label.fatPer100g!!, 0.001)
        assertEquals(0.5, label.sugarsPer100g!!, 0.001)
        assertEquals(0.0, label.fiberPer100g!!, 0.001)
        assertEquals(12.0, label.proteinPer100g!!, 0.001)
    }

    @Test
    fun perServingOnlyLabelIsScaledTo100g() {
        val label = AiLabelReader.parse("""{"basis_grams":30,"kcal":120,"fat":4.5,"carbs":15,"protein":3}""")!!
        assertEquals(400.0, label.kcalPer100g!!, 0.001)
        assertEquals(15.0, label.fatPer100g!!, 0.001)
        assertEquals(30.0, label.detectedBasisGrams, 0.001)
    }

    @Test
    fun kilojoulesOnlyBecomeKcal() {
        val label = AiLabelReader.parse("""{"kj":1850,"fat":14.5}""")!!
        assertEquals(442.16, label.kcalPer100g!!, 0.01)
        assertTrue(label.usedKjFallback)
    }

    @Test
    fun replyWithoutNutritionIsNotALabel() {
        assertNull(AiLabelReader.parse("""{"error":"no label visible"}"""))
        assertNull(AiLabelReader.parse("I can't read this photo."))
    }

    @Test
    fun differencesListWhatOfflineOcrGotWrongOrMissed() {
        val ocr = ParsedNutritionLabel(kcalPer100g = 442.0, fatPer100g = 14.5, saltPer100g = 7.0, proteinPer100g = 10.2)
        val ai = ParsedNutritionLabel(kcalPer100g = 442.0, fatPer100g = 14.5, saltPer100g = 0.7, proteinPer100g = 10.2, fiberPer100g = 4.5)
        val diffs = AiLabelReader.differences(ocr, ai)
        assertEquals(listOf("Fiber: offline OCR not read → AI 4.5 g", "Salt: offline OCR 7 g → AI 0.7 g"), diffs)
        assertEquals(
            listOf("Fibre: OCR offline non letto → AI 4,5 g", "Sale: OCR offline 7 g → AI 0,7 g"),
            AiLabelReader.differences(ocr, ai, isItalian = true)
        )
        assertTrue(AiLabelReader.differences(ai, ai).isEmpty())
    }
}
