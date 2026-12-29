package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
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
    val saturatedFat: Double? = null,
    val unit: String = MeasurementUnit.GRAMS,
    val caffeineMg: Double? = null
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
    val hasMismatch: Boolean,
    /** Names of lines that had calories but aren't dishes, such as a note after the total. Shown, never logged. */
    val leftOut: List<String> = emptyList()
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
    private val CAFFEINE_MG_REGEX = Regex("""(?:(\d+(?:[.,]\d+)?)\s*mg\s*(?:caffeine|caffeina)\b|(?:caffeine|caffeina)\s*[:=]?\s*(\d+(?:[.,]\d+)?)\s*mg\b)""", RegexOption.IGNORE_CASE)

    private val KCAL_RANGE_REGEX = Regex("""\d\s*(?:-|–|—|to|a)\s*\d+(?:[.,]\d+)?\s*(?:kcal|cal|calorie|calories)\b""", RegexOption.IGNORE_CASE)
    private val THOUSANDS_REGEX = Regex("""[1-9]\d{0,2}[.,]\d{3}""")

    private val SUGARS_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*g?\s*(?:sugars?|zuccheri)\b""", RegexOption.IGNORE_CASE)
    private val SATURATES_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*g?\s*(?:saturates|saturated(?:\s+fats?)?|sat\.?\s*fats?|(?:grassi\s+)?saturi)\b""",
        RegexOption.IGNORE_CASE
    )

    fun parse(rawText: String, isItalian: Boolean = false): StructuredMealParseResult {
        val candidates = mutableListOf<Candidate>()
        val totals = mutableListOf<FoundTotal>()
        var inFence = false

        rawText.lineSequence().forEachIndexed { index, rawLine ->
            if (rawLine.trim().startsWith("```")) {
                inFence = !inFence
                return@forEachIndexed
            }
            // Table rows describe options; a dish line never starts with "|".
            if (rawLine.trim().startsWith("|")) return@forEachIndexed
            val cleaned = cleanMarkdownLine(rawLine)
            if (cleaned.isBlank()) return@forEachIndexed

            val colonIdx = cleaned.indexOf(':')
            if (colonIdx <= 0) return@forEachIndexed

            val lhs = cleaned.substring(0, colonIdx).trim()
            val rhs = cleaned.substring(colonIdx + 1).trim()
            if (rhs.isEmpty() || !KCAL_REGEX.containsMatchIn(rhs)) return@forEachIndexed

            val kcal = extractWholeNumber(KCAL_REGEX, rhs) ?: return@forEachIndexed
            val protein = extractNumber(PROTEIN_REGEX, rhs)
            val carbs = extractNumber(CARBS_REGEX, rhs)
            val saturatedFat = extractNumber(SATURATES_REGEX, rhs)
            val fat = extractNumber(FAT_REGEX, SATURATES_REGEX.replace(rhs, " "))
            val sugars = extractNumber(SUGARS_REGEX, rhs)
            val fiber = extractNumber(FIBER_REGEX, rhs)
            val sodiumMg = extractWholeNumber(SODIUM_MG_REGEX, rhs) ?: 0.0
            val caffeineMg = extractWholeNumber(CAFFEINE_MG_REGEX, rhs)?.coerceAtLeast(0.0)

            val normalizedLhs = lhs.replace("*", "").trim()
            if (TOTAL_PREFIX_REGEX.containsMatchIn(normalizedLhs)) {
                totals += FoundTotal(ParsedTotalLine(kcal, protein, carbs, fat, fiber), index, inFence)
                return@forEachIndexed
            }

            val (dishName, grams, unit) = extractDishNameAndWeight(normalizedLhs)
            if (dishName.isBlank()) return@forEachIndexed

            candidates += Candidate(
                line = ParsedDishLine(
                    name = dishName,
                    grams = grams,
                    kcal = kcal.coerceAtLeast(0.0),
                    protein = (protein ?: 0.0).coerceAtLeast(0.0),
                    carbs = (carbs ?: 0.0).coerceAtLeast(0.0),
                    fat = (fat ?: 0.0).coerceAtLeast(0.0),
                    fiber = (fiber ?: 0.0).coerceAtLeast(0.0),
                    sodiumMg = sodiumMg.coerceAtLeast(0.0),
                    sugars = sugars?.coerceAtLeast(0.0),
                    saturatedFat = saturatedFat?.coerceAtLeast(0.0),
                    unit = unit,
                    caffeineMg = caffeineMg
                ),
                index = index,
                inFence = inFence,
                isFull = TRAILING_WEIGHT_REGEX.matches(normalizedLhs) || (protein != null && carbs != null && fat != null),
                isRange = KCAL_RANGE_REGEX.containsMatchIn(rhs)
            )
        }

        val (dishes, reportedTotal) = pickDishes(candidates, totals)
        val items = dishes.map { it.line }
        val leftOut = (candidates - dishes.toSet()).map { it.line.name }

        val calculated = ParsedTotalLine(
            kcal = items.sumOf { it.kcal },
            protein = items.sumOf { it.protein },
            carbs = items.sumOf { it.carbs },
            fat = items.sumOf { it.fat },
            fiber = items.sumOf { it.fiber }
        )

        val discrepancies = if (reportedTotal != null && items.isNotEmpty()) {
            computeDiscrepancies(reportedTotal, calculated, isItalian)
        } else {
            emptyList()
        }

        return StructuredMealParseResult(
            items = items,
            calculatedTotal = calculated,
            reportedTotal = reportedTotal,
            discrepancies = discrepancies,
            hasMismatch = discrepancies.isNotEmpty(),
            leftOut = leftOut
        )
    }

    private data class Candidate(
        val line: ParsedDishLine,
        val index: Int,
        val inFence: Boolean,
        /** Has a weight, or all of protein, carbs and fat. */
        val isFull: Boolean,
        val isRange: Boolean
    )

    private data class FoundTotal(val line: ParsedTotalLine, val index: Int, val inFence: Boolean)

    /**
     * Notes around the dishes can also hold a colon and calories ("Daily check: 531 kcal so far"). Dishes in a
     * code block win over everything outside it, and nothing after the total is a dish. A bare "name: kcal" line
     * above the total is kept only if the total includes it.
     */
    private fun pickDishes(all: List<Candidate>, totals: List<FoundTotal>): Pair<List<Candidate>, ParsedTotalLine?> {
        val fenced = all.filter { it.inFence }
        val useFence = fenced.any { it.isFull }
        val pool = if (useFence) fenced else all
        val total = totals.lastOrNull { !useFence || it.inFence } ?: totals.lastOrNull()
        if (useFence) return pool to total?.line

        val hasFull = pool.any { it.isFull }
        val withoutGuesses = pool.filter { it.isFull || !it.isRange }
        if (total == null) return withoutGuesses to null

        val aboveTotal = withoutGuesses.filter { it.index < total.index }.ifEmpty { withoutGuesses }
        val addsUp = abs(aboveTotal.sumOf { it.line.kcal } - total.line.kcal) <= 2.0
        return (if (addsUp || !hasFull) aboveTotal else aboveTotal.filter { it.isFull }) to total.line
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

    private fun extractDishNameAndWeight(lhs: String): Triple<String, Double, String> {
        val m = TRAILING_WEIGHT_REGEX.find(lhs)
            ?: return Triple(lhs.trim(), 100.0, MeasurementUnit.inferFromLabelOrName(name = lhs))
        val name = m.groupValues[1].trim().trimEnd('-', '•', ',')
        val numStr = m.groupValues[2].ifBlank { m.groupValues[4] }
        val unitStr = m.groupValues[3].ifBlank { m.groupValues[5] }
        val grams = numStr.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
        val resolvedName = name.ifBlank { lhs.trim() }
        val unit = if (unitStr.equals("ml", ignoreCase = true)) {
            MeasurementUnit.ML
        } else {
            MeasurementUnit.inferFromLabelOrName(name = resolvedName)
        }
        return Triple(resolvedName, grams, unit)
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
