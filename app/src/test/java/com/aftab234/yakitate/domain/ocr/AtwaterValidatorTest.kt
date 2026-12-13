package com.aftab234.yakitate.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtwaterValidatorTest {

    @Test
    fun validLabelWithinTolerancePasses() {
        val res = AtwaterValidator.validate(
            kcal = 435.0,
            protein = 10.2,
            carbs = 65.0,
            fat = 14.5,
            fiber = 4.5
        )
        assertTrue(res.isValid)
        assertTrue(res.warnings.isEmpty())
    }

    @Test
    fun euFiberSeparateLabelPasses() {
        // 4*13 + 4*65 + 9*2.5 + 2*7.5 = 52 + 260 + 22.5 + 15 = 349.5
        val res = AtwaterValidator.validate(
            kcal = 340.0,
            protein = 13.0,
            carbs = 65.0,
            fat = 2.5,
            fiber = 7.5
        )
        assertTrue(res.isValid)
    }

    @Test
    fun detectsKjAccidentallyReadAsKcal() {
        // Macros sum to ~400 kcal, but kJ 1674 was read as kcal
        val res = AtwaterValidator.validate(
            kcal = 1674.0,
            protein = 25.0,
            carbs = 50.0,
            fat = 11.1
        )
        assertFalse(res.isValid)
        assertEquals(1, res.warnings.size)
        val warning = res.warnings.first()
        assertEquals(NutritionField.KCAL, warning.field)
        assertEquals(WarningKind.KJ_READ_AS_KCAL, warning.kind)
        assertEquals(400.0, warning.suggestedValue ?: 0.0, 2.0)
    }

    @Test
    fun detectsDroppedDecimalOnFat() {
        // Real fat is 8.0g -> 4*10 + 4*40 + 9*8 = 272 kcal, but OCR read 80g fat
        val res = AtwaterValidator.validate(
            kcal = 272.0,
            protein = 10.0,
            carbs = 40.0,
            fat = 80.0
        )
        assertFalse(res.isValid)
        val warning = res.warnings.first()
        assertEquals(NutritionField.FAT, warning.field)
        assertEquals(WarningKind.DECIMAL_SHIFT_SUSPECT, warning.kind)
        assertEquals(8.0, warning.suggestedValue ?: 0.0, 0.1)
    }
}
