package com.aftab234.yakitate.domain.ocr

import kotlin.math.abs
import kotlin.math.roundToInt

enum class NutritionField {
    KCAL,
    PROTEIN,
    CARBS,
    FAT
}

enum class WarningKind {
    KJ_READ_AS_KCAL,
    DECIMAL_SHIFT_SUSPECT,
    GENERAL_MISMATCH
}

data class FieldWarning(
    val field: NutritionField,
    val kind: WarningKind,
    val message: String,
    val suggestedValue: Double? = null
)

data class AtwaterCheckResult(
    val isValid: Boolean,
    val expectedKcal: Double,
    val actualKcal: Double,
    val deltaPercent: Double,
    val warnings: List<FieldWarning>
)

/**
 * Deterministic Atwater energy sanity check:
 *   Expected kcal ≈ 4 * Protein + 4 * Carbs + 9 * Fat (+ optional 2 * Fiber for EU labels)
 * Allows ~20% tolerance band for rounding, sugar alcohols, and regional fiber rules.
 */
object AtwaterValidator {

    private const val TOLERANCE_RATIO = 0.20
    private const val LOW_KCAL_ABS_TOLERANCE = 15.0

    fun validate(
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        fiber: Double = 0.0
    ): AtwaterCheckResult {
        val baseExpected = 4.0 * protein + 4.0 * carbs + 9.0 * fat
        val euFiberExpected = baseExpected + 2.0 * fiber

        val bestExpected = if (abs(kcal - euFiberExpected) < abs(kcal - baseExpected)) {
            euFiberExpected
        } else {
            baseExpected
        }

        if (bestExpected <= 1.0 && kcal <= LOW_KCAL_ABS_TOLERANCE) {
            return AtwaterCheckResult(
                isValid = true,
                expectedKcal = bestExpected,
                actualKcal = kcal,
                deltaPercent = 0.0,
                warnings = emptyList()
            )
        }

        val diff = abs(kcal - bestExpected)
        val allowedDiff = maxOf(bestExpected * TOLERANCE_RATIO, LOW_KCAL_ABS_TOLERANCE)
        val deltaPct = if (bestExpected > 0.0) (diff / bestExpected) * 100.0 else 0.0

        if (diff <= allowedDiff) {
            return AtwaterCheckResult(
                isValid = true,
                expectedKcal = bestExpected,
                actualKcal = kcal,
                deltaPercent = deltaPct,
                warnings = emptyList()
            )
        }

        val warnings = mutableListOf<FieldWarning>()

        // 1. Check if kJ was accidentally read as kcal (ratio ~ 4.184)
        if (bestExpected > 5.0) {
            val ratio = kcal / bestExpected
            if (ratio in 3.6..4.8) {
                val fixedKcal = (kcal / 4.184).roundToInt().toDouble()
                warnings.add(
                    FieldWarning(
                        field = NutritionField.KCAL,
                        kind = WarningKind.KJ_READ_AS_KCAL,
                        message = "Calories (${kcal.roundToInt()}) look ~4.18x higher than macros (${bestExpected.roundToInt()} kcal) — kJ may have been read as kcal.",
                        suggestedValue = fixedKcal
                    )
                )
            }
        }

        // 2. Check if a single macro dropped a decimal point (e.g. 8.0g read as 80g)
        if (warnings.isEmpty()) {
            val candidates = listOf(
                Triple(NutritionField.FAT, fat, 4.0 * protein + 4.0 * carbs + 9.0 * (fat / 10.0)),
                Triple(NutritionField.CARBS, carbs, 4.0 * protein + 4.0 * (carbs / 10.0) + 9.0 * fat),
                Triple(NutritionField.PROTEIN, protein, 4.0 * (protein / 10.0) + 4.0 * carbs + 9.0 * fat)
            )
            for ((field, rawVal, fixedExpected) in candidates) {
                if (rawVal >= 10.0) {
                    val fixedDiff = abs(kcal - fixedExpected)
                    val fixedAllowed = maxOf(fixedExpected * TOLERANCE_RATIO, LOW_KCAL_ABS_TOLERANCE)
                    if (fixedDiff <= fixedAllowed) {
                        val fixedMacro = kotlin.math.round(rawVal) / 10.0
                        warnings.add(
                            FieldWarning(
                                field = field,
                                kind = WarningKind.DECIMAL_SHIFT_SUSPECT,
                                message = "${field.name.lowercase().replaceFirstChar { it.uppercase() }} (${rawVal}g) looks 10x too high — maybe ${fixedMacro}g?",
                                suggestedValue = fixedMacro
                            )
                        )
                        break
                    }
                }
            }
        }

        // 3. Generic mismatch fallback
        if (warnings.isEmpty()) {
            warnings.add(
                FieldWarning(
                    field = NutritionField.KCAL,
                    kind = WarningKind.GENERAL_MISMATCH,
                    message = "Label says ${kcal.roundToInt()} kcal, but macros sum to ~${bestExpected.roundToInt()} kcal (±20%). Tap to verify.",
                    suggestedValue = bestExpected.roundToInt().toDouble()
                )
            )
        }

        return AtwaterCheckResult(
            isValid = false,
            expectedKcal = bestExpected,
            actualKcal = kcal,
            deltaPercent = deltaPct,
            warnings = warnings
        )
    }
}
