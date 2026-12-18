package com.aftab234.yakitate.domain.nutrition

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Parses and formats portion counts in both decimal ("1.5", "0,5") and fractional
 * ("1/2", "1 1/2", "½", "¾") notation so users can adjust servings naturally.
 */
object PortionFractionParser {

    private val unicodeFractions = mapOf(
        "¼" to 0.25,
        "½" to 0.5,
        "¾" to 0.75,
        "⅓" to (1.0 / 3.0),
        "⅔" to (2.0 / 3.0),
        "⅕" to 0.2,
        "⅖" to 0.4,
        "⅗" to 0.6,
        "⅘" to 0.8,
        "⅛" to 0.125,
        "⅜" to 0.375,
        "⅝" to 0.625,
        "⅞" to 0.875
    )

    private val mixedFractionRegex = Regex("""^(\d+)\s+(\d+(?:[.,]\d+)?)\s*/\s*(\d+(?:[.,]\d+)?)$""")
    private val simpleFractionRegex = Regex("""^(\d+(?:[.,]\d+)?)\s*/\s*(\d+(?:[.,]\d+)?)$""")
    private val unicodeMixedRegex = Regex("""^(\d+)\s*([¼½¾⅓⅔⅕⅖⅗⅘⅛⅜⅝⅞])$""")

    fun parse(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null

        unicodeFractions[cleaned]?.let { return it }
        unicodeMixedRegex.matchEntire(cleaned)?.let { m ->
            val whole = m.groupValues[1].toDoubleOrNull() ?: return null
            val frac = unicodeFractions[m.groupValues[2]] ?: return null
            val sum = whole + frac
            return sum.takeIf { it > 0.0 }
        }

        mixedFractionRegex.matchEntire(cleaned)?.let { m ->
            val whole = m.groupValues[1].toDoubleOrNull() ?: return null
            val num = m.groupValues[2].toDoubleOrNull() ?: return null
            val den = m.groupValues[3].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            val sum = whole + (num / den)
            return sum.takeIf { it > 0.0 }
        }

        simpleFractionRegex.matchEntire(cleaned)?.let { m ->
            val num = m.groupValues[1].toDoubleOrNull() ?: return null
            val den = m.groupValues[2].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            val ratio = num / den
            return ratio.takeIf { it > 0.0 }
        }

        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    /**
     * Formats a gram/ml amount as a plain decimal ("67", "66.7") that [String.toDoubleOrNull]
     * can read back. Never use [format] for grams: it would render 66.67 g as "66 2/3".
     */
    fun formatGrams(grams: Double): String {
        if (!grams.isFinite() || grams <= 0.0) return "0"
        val tenths = (grams * 10.0).roundToInt() / 10.0
        val whole = tenths.roundToInt()
        return if (abs(tenths - whole) < 0.05) whole.toString() else tenths.toString()
    }

    fun format(portions: Double): String {
        if (!portions.isFinite() || portions <= 0.0) return "0"
        val whole = portions.toInt()
        val frac = portions - whole
        val namedFrac = listOf(
            0.0 to "",
            0.25 to "1/4",
            (1.0 / 3.0) to "1/3",
            0.5 to "1/2",
            (2.0 / 3.0) to "2/3",
            0.75 to "3/4",
            1.0 to "WHOLE_UP"
        ).firstOrNull { (target, _) -> abs(frac - target) < 0.03 }?.second

        if (namedFrac == "WHOLE_UP") return (whole + 1).toString()
        if (namedFrac != null) {
            return when {
                namedFrac.isEmpty() -> whole.toString()
                whole == 0 -> namedFrac
                else -> "$whole $namedFrac"
            }
        }
        val hundredths = (portions * 100.0).roundToInt() / 100.0
        return if (abs(hundredths - hundredths.toInt()) < 0.005) {
            hundredths.toInt().toString()
        } else {
            hundredths.toString().trimEnd('0').trimEnd('.')
        }
    }
}
