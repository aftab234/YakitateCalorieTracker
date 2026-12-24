package com.aftab234.yakitate.domain.wellness

import kotlin.math.abs
import kotlin.math.roundToInt

data class ParsedDishLine(
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sodiumMg: Double,
    /** Null when the reply didn't say. */
    val sugars: Double? = null,
    val saturatedFat: Double? = null
)

data class ParsedTotalLine(
    val kcal: Double,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null
)

data class StructuredMealParseResult(
    val items: List<ParsedDishLine>,
    val calculatedTotal: ParsedTotalLine,
    val reportedTotal: ParsedTotalLine?,
    val discrepancies: List<String>,
    val hasMismatch: Boolean
)

/**
 * Parses single-line structured meal output emitted by an external AI Skill or the
 * built-in SKILL.md assistant, while retaining any reported `Total:` line solely as
 * an arithmetic checksum against the computed sum of dishes.
 */
object StructuredMealBlockParser {

    private val TOTAL_PREFIX_REGEX = Regex(
        """^(?:total|totale|somma|grand total|meal total|sum)\b""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_WEIGHT_REGEX = Regex(
        """^(.+?)\s*(?:\(\s*(\d+(?:[.,]\d+)?)\s*(g|gr|grams|grammi|ml)\s*\)|\b(\d+(?:[.,]\d+)?)\s*(g|gr|grams|grammi|ml))\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val KCAL_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(?:kcal|cal|calorie|calories)\b""", RegexOption.IGNORE_CASE)
    private val PROTEIN_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*g?\s*(?:protein|proteine|prot|p\b)|(?:\bp|protein|proteine)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*g?\b)""", RegexOption.IGNORE_CASE)
    private val CARBS_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*g?\s*(?:carbs|carbohydrates|carboidrati|carb|cho|c\b)|(?:\bc|carbs|carboidrati)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*g?\b)""", RegexOption.IGNORE_CASE)
    private val FAT_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*g?\s*(?:fat|fats|grassi|lipidi|f\b)|(?:\bf|fat|grassi)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*g?\b)""", RegexOption.IGNORE_CASE)
    private val FIBER_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*g?\s*(?:fiber|fibre|fibra|fib)|(?:fiber|fibre|fibra|fib)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*g?\b)""", RegexOption.IGNORE_CASE)
    private val SODIUM_MG_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*mg\s*(?:sodium|sodio|na\b)|(?:sodium|sodio)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*mg\b)""", RegexOption.IGNORE_CASE)

    private val THOUSANDS_REGEX = Regex("""[1-9]\d{0,2}[.,]\d{3}""")

    private val SUGARS_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*g?\s*(?:sugars?|zuccheri)\b""", RegexOption.IGNORE_CASE)
    private val SATURATES_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*g?\s*(?:saturates|saturated(?:\s+fats?)?|sat\.?\s*fats?|(?:grassi\s+)?saturi)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String, isItalian: Boolean = false): StructuredMealParseResult {
        val items = mutableListOf<ParsedDishLine>()
        var reportedTotal: ParsedTotalLine? = null

        rawText.lineSequence().forEach { rawLine ->
            val cleaned = cleanMarkdownLine(rawLine)
            if (cleaned.isBlank() || cleaned.startsWith("```")) return@forEach

            val colonIdx = cleaned.indexOf(':')
            if (colonIdx <= 0) return@forEach

            val lhs = cleaned.substring(0, colonIdx).trim()
            val rhs = cleaned.substring(colonIdx + 1).trim()
            if (rhs.isEmpty() || !KCAL_REGEX.containsMatchIn(rhs)) return@forEach

            val kcal = extractWholeNumber(KCAL_REGEX, rhs) ?: return@forEach
            val protein = extractNumber(PROTEIN_REGEX, rhs)
            val carbs = extractNumber(CARBS_REGEX, rhs)
            val saturatedFat = extractNumber(SATURATES_REGEX, rhs)
            val fat = extractNumber(FAT_REGEX, SATURATES_REGEX.replace(rhs, " "))
            val sugars = extractNumber(SUGARS_REGEX, rhs)
            val fiber = extractNumber(FIBER_REGEX, rhs)
            val sodiumMg = extractWholeNumber(SODIUM_MG_REGEX, rhs) ?: 0.0

            val normalizedLhs = lhs.replace("*", "").trim()
            if (TOTAL_PREFIX_REGEX.containsMatchIn(normalizedLhs)) {
                reportedTotal = ParsedTotalLine(
                    kcal = kcal,
                    protein = protein,
                    carbs = carbs,
                    fat = fat,
                    fiber = fiber
                )
                return@forEach
            }

            val (dishName, grams) = extractDishNameAndWeight(normalizedLhs)
            if (dishName.isBlank()) return@forEach

            items.add(
                ParsedDishLine(
                    name = dishName,
                    grams = grams,
                    kcal = kcal.coerceAtLeast(0.0),
                    protein = (protein ?: 0.0).coerceAtLeast(0.0),
                    carbs = (carbs ?: 0.0).coerceAtLeast(0.0),
                    fat = (fat ?: 0.0).coerceAtLeast(0.0),
                    fiber = (fiber ?: 0.0).coerceAtLeast(0.0),
                    sodiumMg = sodiumMg.coerceAtLeast(0.0),
                    sugars = sugars?.coerceAtLeast(0.0),
                    saturatedFat = saturatedFat?.coerceAtLeast(0.0)
                )
            )
        }

        val calculated = ParsedTotalLine(
            kcal = items.sumOf { it.kcal },
            protein = items.sumOf { it.protein },
            carbs = items.sumOf { it.carbs },
            fat = items.sumOf { it.fat },
            fiber = items.sumOf { it.fiber }
        )

        val discrepancies = if (reportedTotal != null && items.isNotEmpty()) {
            computeDiscrepancies(reportedTotal!!, calculated, isItalian)
        } else {
            emptyList()
        }

        return StructuredMealParseResult(
            items = items,
            calculatedTotal = calculated,
            reportedTotal = reportedTotal,
            discrepancies = discrepancies,
            hasMismatch = discrepancies.isNotEmpty()
        )
    }

    private fun computeDiscrepancies(
        reported: ParsedTotalLine,
        calculated: ParsedTotalLine,
        isItalian: Boolean
    ): List<String> {
        val diffs = mutableListOf<String>()
        if (abs(reported.kcal - calculated.kcal) > 2.0) {
            diffs += if (isItalian) {
                "Calorie: AI ha scritto ${reported.kcal.roundToInt()} kcal, somma reale ${calculated.kcal.roundToInt()} kcal"
            } else {
                "Calories: AI wrote ${reported.kcal.roundToInt()} kcal, actual dish sum is ${calculated.kcal.roundToInt()} kcal"
            }
        }
        checkMacroDiff(reported.protein, calculated.protein ?: 0.0, if (isItalian) "Proteine" else "Protein", isItalian)?.let(diffs::add)
        checkMacroDiff(reported.carbs, calculated.carbs ?: 0.0, if (isItalian) "Carboidrati" else "Carbs", isItalian)?.let(diffs::add)
        checkMacroDiff(reported.fat, calculated.fat ?: 0.0, if (isItalian) "Grassi" else "Fat", isItalian)?.let(diffs::add)
        checkMacroDiff(reported.fiber, calculated.fiber ?: 0.0, if (isItalian) "Fibre" else "Fiber", isItalian)?.let(diffs::add)
        return diffs
    }

    private fun checkMacroDiff(
        reported: Double?,
        calculated: Double,
        label: String,
        isItalian: Boolean
    ): String? {
        if (reported == null) return null
        if (abs(reported - calculated) <= 0.5) return null
        return if (isItalian) {
            "$label: AI ha scritto ${formatOneDec(reported)}g, somma reale ${formatOneDec(calculated)}g"
        } else {
            "$label: AI wrote ${formatOneDec(reported)}g, actual dish sum is ${formatOneDec(calculated)}g"
        }
    }

    private fun formatOneDec(value: Double): String =
        ((value * 10.0).roundToInt() / 10.0).toString()

    private fun cleanMarkdownLine(line: String): String {
        var s = line.trim()
        s = s.replace(Regex("""^(?:[-*•]+|\d+[.)])\s+"""), "")
        s = s.replace("**", "").replace("__", "").replace("`", "")
        return s.trim()
    }

    private fun extractDishNameAndWeight(lhs: String): Pair<String, Double> {
        val m = TRAILING_WEIGHT_REGEX.find(lhs) ?: return lhs.trim() to 100.0
        val name = m.groupValues[1].trim().trimEnd('-', '•', ',')
        val numStr = m.groupValues[2].ifBlank { m.groupValues[4] }
        val grams = numStr.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
        return name.ifBlank { lhs.trim() } to grams
    }

    private fun extractNumber(regex: Regex, text: String): Double? =
        extractRaw(regex, text)?.replace(',', '.')?.toDoubleOrNull()

    /** For kcal and mg: nobody writes three decimals there, so "1,240" and "1.240" both mean 1240. Grams never use this. */
    private fun extractWholeNumber(regex: Regex, text: String): Double? {
        val raw = extractRaw(regex, text) ?: return null
        return if (THOUSANDS_REGEX.matches(raw)) raw.filter { it.isDigit() }.toDouble() else raw.replace(',', '.').toDoubleOrNull()
    }

    private fun extractRaw(regex: Regex, text: String): String? {
        val m = regex.find(text) ?: return null
        return (1 until m.groupValues.size).firstNotNullOfOrNull { idx -> m.groupValues[idx].takeIf { it.isNotBlank() } }
    }
}
