package com.aftab234.yakitate.domain.ocr

import kotlin.math.abs

/**
 * Parses EU/Italian and English nutrition tables using OCR word bounding boxes.
 *
 * Groups elements by horizontal row (centerY) and inspects x-coordinates to separate
 * the "per 100 g / 100 ml" column from any "per serving / per porzione" column,
 * as well as separating kJ from kcal.
 */
object NutritionLabelParser {

    private val numberRegex = Regex("""(\d+(?:[.,]\d+)?)""")
    private val kjRegex = Regex("""(\d+(?:[.,]\d+)?)\s*k\s*j\b""", RegexOption.IGNORE_CASE)
    private val kcalRegex = Regex("""(\d+(?:[.,]\d+)?)\s*k\s*cal\b""", RegexOption.IGNORE_CASE)
    private val servingGramsRegex = Regex(
        """(?:porzione|serving|pz|biscotto|fetta|barretta|portion)[^0-9]{0,16}(\d+(?:[.,]\d+)?)\s*(?:g|ml)\b""",
        RegexOption.IGNORE_CASE
    )
    private val parenGramsRegex = Regex("""\(\s*(\d+(?:[.,]\d+)?)\s*(?:g|ml)\s*\)""", RegexOption.IGNORE_CASE)

    private data class RowCluster(
        val centerY: Float,
        val elements: List<TextElementBox>
    ) {
        val fullText: String
            get() = elements.sortedBy { it.left }.joinToString(" ") { it.text }
    }

    private data class NumberToken(
        val value: Double,
        val centerX: Float,
        val unitHint: String? = null
    )

    fun parse(elements: List<TextElementBox>): ParsedNutritionLabel {
        if (elements.isEmpty()) return ParsedNutritionLabel()

        val rows = clusterRows(elements)
        val rawLines = rows.map { it.fullText }

        // Detect column headers x-positions ("100 g"/"100 ml" vs "porzione"/"serving")
        var col100gX: Float? = null
        var colServingX: Float? = null
        var servingSizeGrams: Double? = null

        for (row in rows.take(6)) {
            val sorted = row.elements.sortedBy { it.left }
            val joined = row.fullText.lowercase()
            if (servingSizeGrams == null) {
                servingGramsRegex.find(joined)?.groupValues?.getOrNull(1)?.let {
                    servingSizeGrams = parseDecimal(it)
                }
            }
            for (i in sorted.indices) {
                val window = sorted.drop(i).take(3).joinToString(" ") { it.text }.lowercase()
                if (col100gX == null && (window.contains("100g") || window.contains("100 g") ||
                            window.contains("100ml") || window.contains("100 ml"))
                ) {
                    col100gX = sorted[i].centerX
                }
                if (colServingX == null && (window.contains("porzion") || window.contains("serving") ||
                            window.contains("portion"))
                ) {
                    colServingX = sorted[i].centerX
                    if (servingSizeGrams == null) {
                        parenGramsRegex.find(window)?.groupValues?.getOrNull(1)?.let {
                            servingSizeGrams = parseDecimal(it)
                        }
                    }
                }
            }
        }

        if (servingSizeGrams == null) {
            for (line in rawLines) {
                servingGramsRegex.find(line)?.groupValues?.getOrNull(1)?.let {
                    servingSizeGrams = parseDecimal(it)
                    break
                }
            }
        }

        var kcal: Double? = null
        var kj: Double? = null
        var fat: Double? = null
        var satFat: Double? = null
        var carbs: Double? = null
        var sugars: Double? = null
        var fiber: Double? = null
        var protein: Double? = null
        var salt: Double? = null

        for (row in rows) {
            val lineLower = row.fullText.lowercase()

            when {
                isEnergyRow(lineLower) -> {
                    val (foundKcal, foundKj) = extractEnergyValues(row, col100gX, colServingX)
                    if (kcal == null && foundKcal != null) kcal = foundKcal
                    if (kj == null && foundKj != null) kj = foundKj
                }

                isSaturatedFatRow(lineLower) -> {
                    if (satFat == null) satFat = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isFatRow(lineLower) -> {
                    if (fat == null) fat = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isSugarsRow(lineLower) -> {
                    if (sugars == null) sugars = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isCarbsRow(lineLower) -> {
                    if (carbs == null) carbs = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isFiberRow(lineLower) -> {
                    if (fiber == null) fiber = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isProteinRow(lineLower) -> {
                    if (protein == null) protein = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                }

                isSaltRow(lineLower) -> {
                    if (salt == null) {
                        val rawVal = extractColumnValue(row, col100gX, colServingX, maxSane = 100.0)
                        salt = if (rawVal != null && (lineLower.contains("sodio") || lineLower.contains("sodium"))) {
                            // Convert sodium (g) to salt (g) roughly * 2.5 if clearly labeled sodium
                            (rawVal * 2.5)
                        } else {
                            rawVal
                        }
                    }
                }
            }
        }

        var usedKjFallback = false
        if (kcal == null && kj != null && kj > 0.0) {
            kcal = (kj / 4.184)
            usedKjFallback = true
        }

        return ParsedNutritionLabel(
            kcalPer100g = kcal,
            kjPer100g = kj,
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            fiberPer100g = fiber,
            sugarsPer100g = sugars,
            saturatedFatPer100g = satFat,
            saltPer100g = salt,
            servingSizeGrams = servingSizeGrams,
            rawLines = rawLines,
            usedKjFallback = usedKjFallback
        )
    }

    private fun clusterRows(elements: List<TextElementBox>): List<RowCluster> {
        val heights = elements.map { it.height }.sorted()
        val medianHeight = heights[heights.size / 2]
        val yTolerance = (medianHeight * 0.55f).coerceAtLeast(8f)

        val sorted = elements.sortedBy { it.centerY }
        val clusters = mutableListOf<MutableList<TextElementBox>>()

        for (box in sorted) {
            val target = clusters.lastOrNull()
            if (target == null) {
                clusters.add(mutableListOf(box))
            } else {
                val avgY = target.map { it.centerY }.average().toFloat()
                if (abs(box.centerY - avgY) <= yTolerance) {
                    target.add(box)
                } else {
                    clusters.add(mutableListOf(box))
                }
            }
        }

        return clusters.map { group ->
            RowCluster(
                centerY = group.map { it.centerY }.average().toFloat(),
                elements = group.sortedBy { it.left }
            )
        }
    }

    private fun extractEnergyValues(
        row: RowCluster,
        col100gX: Float?,
        colServingX: Float?
    ): Pair<Double?, Double?> {
        val line = row.fullText

        // Collect all explicitly tagged kcal / kJ tokens with x-positions from elements
        val kcalTokens = mutableListOf<NumberToken>()
        val kjTokens = mutableListOf<NumberToken>()

        val sorted = row.elements.sortedBy { it.left }
        for (i in sorted.indices) {
            val curr = sorted[i]
            val nextText = sorted.getOrNull(i + 1)?.text.orEmpty()
            val combined = "${curr.text} $nextText"

            kcalRegex.find(combined)?.let { m ->
                parseDecimal(m.groupValues[1])?.let { v ->
                    kcalTokens.add(NumberToken(v, curr.centerX, "kcal"))
                }
            }
            kjRegex.find(combined)?.let { m ->
                parseDecimal(m.groupValues[1])?.let { v ->
                    kjTokens.add(NumberToken(v, curr.centerX, "kj"))
                }
            }
        }

        val pickedKcal = pickByColumn(kcalTokens, col100gX, colServingX)
            ?: kcalRegex.findAll(line).firstOrNull()?.groupValues?.getOrNull(1)?.let(::parseDecimal)
        val pickedKj = pickByColumn(kjTokens, col100gX, colServingX)
            ?: kjRegex.findAll(line).firstOrNull()?.groupValues?.getOrNull(1)?.let(::parseDecimal)

        // Fallback if neither "kcal" nor "kj" keyword appeared on the energy line
        if (pickedKcal == null && pickedKj == null) {
            val tokens = extractNumericTokens(row)
            val chosen = pickByColumn(tokens, col100gX, colServingX)
            return Pair(chosen, null)
        }

        return Pair(pickedKcal, pickedKj)
    }

    private fun extractColumnValue(
        row: RowCluster,
        col100gX: Float?,
        colServingX: Float?,
        maxSane: Double
    ): Double? {
        val tokens = extractNumericTokens(row).filter { it.value <= maxSane * 10.0 }
        return pickByColumn(tokens, col100gX, colServingX)
    }

    private fun extractNumericTokens(row: RowCluster): List<NumberToken> {
        val tokens = mutableListOf<NumberToken>()
        for (el in row.elements.sortedBy { it.left }) {
            // Skip label numbers like "100g" inside text only when attached to unit "100g" if alone?
            // Actually nutrition tables rarely put numbers in nutrient names except omega-3; ignore pure % values
            if (el.text.trim().endsWith("%")) continue
            numberRegex.findAll(el.text).forEach { match ->
                val value = parseDecimal(match.groupValues[1]) ?: return@forEach
                // Ignore trailing "%" in next element or same token
                val afterIdx = match.range.last + 1
                if (afterIdx < el.text.length && el.text[afterIdx] == '%') return@forEach
                tokens.add(NumberToken(value, el.centerX))
            }
        }
        return tokens
    }

    private fun pickByColumn(
        tokens: List<NumberToken>,
        col100gX: Float?,
        colServingX: Float?
    ): Double? {
        if (tokens.isEmpty()) return null
        if (tokens.size == 1) return tokens.first().value

        if (col100gX != null) {
            val closestTo100g = tokens.minByOrNull { abs(it.centerX - col100gX) }
            if (closestTo100g != null) {
                if (colServingX == null ||
                    abs(closestTo100g.centerX - col100gX) <= abs(closestTo100g.centerX - colServingX) + 40f
                ) {
                    return closestTo100g.value
                }
            }
        }

        // Default European/English 2-column order: left value column is per 100g
        return tokens.minByOrNull { it.centerX }?.value
    }

    private fun parseDecimal(raw: String): Double? =
        raw.replace(',', '.').toDoubleOrNull()

    private fun isEnergyRow(s: String): Boolean =
        s.contains("energia") || s.contains("valore energetico") ||
            s.contains("energy") || s.contains("calories") || s.contains("kcal")

    private fun isSaturatedFatRow(s: String): Boolean =
        s.contains("saturi") || s.contains("saturat") || s.contains("acidi grassi saturi")

    private fun isFatRow(s: String): Boolean =
        (s.contains("grassi") || s.contains("lipidi") || s.contains("fat")) && !isSaturatedFatRow(s)

    private fun isSugarsRow(s: String): Boolean =
        s.contains("zuccheri") || s.contains("sugars") || s.contains("sugar")

    private fun isCarbsRow(s: String): Boolean =
        (s.contains("carboidrati") || s.contains("glucidi") || s.contains("carbohydrate") || s.contains("carbs")) &&
            !isSugarsRow(s)

    private fun isFiberRow(s: String): Boolean =
        s.contains("fibre") || s.contains("fibra") || s.contains("fiber")

    private fun isProteinRow(s: String): Boolean =
        s.contains("proteine") || s.contains("protein")

    private fun isSaltRow(s: String): Boolean =
        s.contains("sale") || s.contains("salt") || s.contains("sodio") || s.contains("sodium")
}
