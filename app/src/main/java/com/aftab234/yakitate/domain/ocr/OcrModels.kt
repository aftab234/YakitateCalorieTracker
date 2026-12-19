package com.aftab234.yakitate.domain.ocr

data class TextElementBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

data class ParsedNutritionLabel(
    val kcalPer100g: Double? = null,
    val kjPer100g: Double? = null,
    val proteinPer100g: Double? = null,
    val carbsPer100g: Double? = null,
    val fatPer100g: Double? = null,
    val fiberPer100g: Double? = null,
    val sugarsPer100g: Double? = null,
    val saturatedFatPer100g: Double? = null,
    val saltPer100g: Double? = null,
    val sodiumMgPer100g: Double? = null,
    val extraNutrientsPer100g: Map<String, Double> = emptyMap(),
    val servingSizeGrams: Double? = null,
    val rawLines: List<String> = emptyList(),
    val usedKjFallback: Boolean = false,
    val detectedBasisGrams: Double = 100.0,
    val basisUnit: String = "g",
    /** Values corrected because the decimal comma was likely lost by text recognition. */
    val decimalFixes: List<String> = emptyList(),
    /** Set when an AI read the label (provider · model) instead of offline OCR. */
    val readBy: String? = null,
    /** Where the AI's reading differs from what offline OCR read. */
    val ocrDifferences: List<String> = emptyList()
)
