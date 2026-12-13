package com.aftab234.yakitate.domain.ocr

import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientSpec
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import kotlin.math.abs

/**
 * Parses EU/Italian and English nutrition tables using OCR word bounding boxes.
 *
 * Groups elements by horizontal row (centerY) and inspects x-coordinates to separate
 * the "per 100 g / 100 ml" column from any "per serving / per porzione" column,
 * normalizes kJ -> kcal, derives sodium <-> salt, and captures vitamins, minerals,
 * fatty acids, cholesterol, added sugars, and caffeine.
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

    private val vitaminCodeTokenRegex = Regex(
        """^(?:omega-?[369]|vit(?:amina|amin)?\.?-?[bdk]?-?\d{1,2}|[bdk]-?\d{1,2})$""",
        RegexOption.IGNORE_CASE
    )
    private val unitSuffixRegex = Regex("""^\s*(mg|mcg|µg|μg|ug|g)\b""", RegexOption.IGNORE_CASE)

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
        val unitHint: NutrientUnit? = null,
        val energyUnit: String? = null
    )

    // Pre-sort alias pairs longest-first so "vitamina b12" matches before "vitamina b1",
    // and "added sugars" matches before "sugars".
    private val sortedAliasPairs: List<Pair<String, NutrientSpec>> = NutrientCatalog.allSpecs
        .flatMap { spec -> spec.aliases.map { alias -> alias.lowercase() to spec } }
        .sortedByDescending { it.first.length }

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
                    col100gX = sorted.drop(i).take(3)
                        .firstOrNull { it.text.contains("100") }
                        ?.centerX
                        ?: sorted[i].centerX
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
        var sodiumMg: Double? = null
        val extraNutrients = linkedMapOf<String, Double>()

        for (row in rows) {
            val lineLower = row.fullText.lowercase()

            when {
                isEnergyRow(lineLower) -> {
                    val (foundKcal, foundKj) = extractEnergyValues(row, col100gX, colServingX)
                    if (kcal == null && foundKcal != null) kcal = foundKcal
                    if (kj == null && foundKj != null) kj = foundKj
                }

                isFatRow(lineLower) -> {
                    if (fat == null) {
                        fat = extractColumnNumber(row, col100gX, colServingX, targetUnit = NutrientUnit.G, maxSane = 100.0)
                    }
                }

                isCarbsRow(lineLower) -> {
                    if (carbs == null) {
                        carbs = extractColumnNumber(row, col100gX, colServingX, targetUnit = NutrientUnit.G, maxSane = 100.0)
                    }
                }

                isFiberRow(lineLower) -> {
                    if (fiber == null) {
                        fiber = extractColumnNumber(row, col100gX, colServingX, targetUnit = NutrientUnit.G, maxSane = 100.0)
                    }
                }

                isProteinRow(lineLower) -> {
                    if (protein == null) {
                        protein = extractColumnNumber(row, col100gX, colServingX, targetUnit = NutrientUnit.G, maxSane = 100.0)
                    }
                }

                else -> {
                    val matchedSpec = findMatchingNutrientSpec(lineLower)
                    if (matchedSpec != null) {
                        val maxSane = when (matchedSpec.unit) {
                            NutrientUnit.G -> 100.0
                            NutrientUnit.MG -> 20000.0
                            NutrientUnit.UG -> 20000.0
                        }
                        val value = extractColumnNumber(
                            row = row,
                            col100gX = col100gX,
                            colServingX = colServingX,
                            targetUnit = matchedSpec.unit,
                            maxSane = maxSane
                        )
                        if (value != null) {
                            when (matchedSpec.key) {
                                "sugars_g" -> if (sugars == null) sugars = value
                                "saturated_fat_g" -> if (satFat == null) satFat = value
                                "salt_g" -> if (salt == null) salt = value
                                "sodium_mg" -> if (sodiumMg == null) sodiumMg = value
                                else -> extraNutrients.putIfAbsent(matchedSpec.key, value)
                            }
                        }
                    }
                }
            }
        }

        // Cross-derive sodium <-> salt when only one is printed on the label
        if (sodiumMg == null && salt != null && salt > 0.0) {
            sodiumMg = NutrientCatalog.saltGramsToSodiumMg(salt)
        } else if (salt == null && sodiumMg != null && sodiumMg > 0.0) {
            salt = NutrientCatalog.sodiumMgToSaltGrams(sodiumMg)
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
            sodiumMgPer100g = sodiumMg,
            extraNutrientsPer100g = extraNutrients,
            servingSizeGrams = servingSizeGrams,
            rawLines = rawLines,
            usedKjFallback = usedKjFallback
        )
    }

    private fun findMatchingNutrientSpec(lineLower: String): NutrientSpec? {
        for ((alias, spec) in sortedAliasPairs) {
            if (containsAlias(lineLower, alias)) {
                return spec
            }
        }
        return null
    }

    private fun containsAlias(lineLower: String, alias: String): Boolean {
        val trimmedAlias = alias.trim()
        val idx = lineLower.indexOf(trimmedAlias)
        if (idx < 0) return false
        val beforeOk = idx == 0 || !lineLower[idx - 1].isLetterOrDigit()
        val endIdx = idx + trimmedAlias.length
        val afterOk = endIdx >= lineLower.length || !lineLower[endIdx].isLetterOrDigit()
        return beforeOk && afterOk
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

        val kcalTokens = mutableListOf<NumberToken>()
        val kjTokens = mutableListOf<NumberToken>()

        val sorted = row.elements.sortedBy { it.left }
        for (i in sorted.indices) {
            val curr = sorted[i]
            val nextText = sorted.getOrNull(i + 1)?.text.orEmpty()
            val combined = "${curr.text} $nextText"

            kcalRegex.find(combined)?.let { m ->
                parseDecimal(m.groupValues[1])?.let { v ->
                    kcalTokens.add(NumberToken(v, curr.centerX, energyUnit = "kcal"))
                }
            }
            kjRegex.find(combined)?.let { m ->
                parseDecimal(m.groupValues[1])?.let { v ->
                    kjTokens.add(NumberToken(v, curr.centerX, energyUnit = "kj"))
                }
            }
        }

        val pickedKcal = pickByColumn(kcalTokens, col100gX, colServingX)?.value
            ?: kcalRegex.findAll(line).firstOrNull()?.groupValues?.getOrNull(1)?.let(::parseDecimal)
        val pickedKj = pickByColumn(kjTokens, col100gX, colServingX)?.value
            ?: kjRegex.findAll(line).firstOrNull()?.groupValues?.getOrNull(1)?.let(::parseDecimal)

        if (pickedKcal == null && pickedKj == null) {
            val tokens = extractNumericTokens(row)
            val chosen = pickByColumn(tokens, col100gX, colServingX)?.value
            return Pair(chosen, null)
        }

        return Pair(pickedKcal, pickedKj)
    }

    private fun extractColumnNumber(
        row: RowCluster,
        col100gX: Float?,
        colServingX: Float?,
        targetUnit: NutrientUnit,
        maxSane: Double
    ): Double? {
        val tokens = extractNumericTokens(row).map { tok ->
            val converted = if (tok.unitHint != null) {
                NutrientCatalog.convertUnit(tok.value, tok.unitHint, targetUnit)
            } else {
                tok.value
            }
            tok.copy(value = converted)
        }.filter { it.value <= maxSane * 10.0 }

        return pickByColumn(tokens, col100gX, colServingX)?.value
    }

    private fun extractNumericTokens(row: RowCluster): List<NumberToken> {
        val tokens = mutableListOf<NumberToken>()
        val sorted = row.elements.sortedBy { it.left }

        for (i in sorted.indices) {
            val el = sorted[i]
            val trimmed = el.text.trim()
            val prevLower = sorted.getOrNull(i - 1)?.text?.trim()?.lowercase().orEmpty()
            val nextLower = sorted.getOrNull(i + 1)?.text?.trim()?.lowercase().orEmpty()

            // Skip percentage / %DV / %VNR tokens
            if (trimmed.endsWith("%") || nextLower.startsWith("%")) continue
            // Skip vitamin index codes like B12, B6, D3, K2 when standing as the nutrient label
            if (vitaminCodeTokenRegex.matches(trimmed)) continue

            numberRegex.findAll(trimmed).forEach { match ->
                // Skip digits attached inside alphanumeric or hyphenated labels like B12, B-12, D3, Omega-3
                val startIdx = match.range.first
                if (startIdx > 0 && (trimmed[startIdx - 1].isLetter() || trimmed[startIdx - 1] == '-')) return@forEach

                val rawNumStr = match.groupValues[1]
                val afterIdx = match.range.last + 1
                if (afterIdx < trimmed.length && trimmed[afterIdx] == '%') return@forEach

                // Skip bare numbers immediately after "omega" / "omega-" / "vitamin(a) b/d/k" when followed by another number
                val isLabelNumber = (prevLower == "omega" || prevLower == "omega-" ||
                    prevLower == "vitamina" || prevLower == "vitamin" || prevLower == "vit" ||
                    prevLower == "vit." || prevLower == "b" || prevLower == "d" || prevLower == "k") &&
                    parseUnit(trimmed.substring(afterIdx)) == null &&
                    parseUnit(nextLower) == null
                if (isLabelNumber) return@forEach

                val value = parseDecimal(rawNumStr) ?: return@forEach
                val inlineUnit = parseUnit(trimmed.substring(afterIdx))
                val nextUnit = if (inlineUnit == null) parseUnit(nextLower) else null

                tokens.add(
                    NumberToken(
                        value = value,
                        centerX = el.centerX,
                        unitHint = inlineUnit ?: nextUnit
                    )
                )
            }
        }
        return tokens
    }

    private fun parseUnit(fragment: String): NutrientUnit? {
        val match = unitSuffixRegex.find(fragment) ?: return null
        return when (match.groupValues[1].lowercase()) {
            "mg" -> NutrientUnit.MG
            "mcg", "µg", "μg", "ug" -> NutrientUnit.UG
            "g" -> NutrientUnit.G
            else -> null
        }
    }

    private fun pickByColumn(
        tokens: List<NumberToken>,
        col100gX: Float?,
        colServingX: Float?
    ): NumberToken? {
        if (tokens.isEmpty()) return null
        if (tokens.size == 1) return tokens.first()

        if (col100gX != null) {
            val closestTo100g = tokens.minByOrNull { abs(it.centerX - col100gX) }
            if (closestTo100g != null) {
                if (colServingX == null ||
                    abs(closestTo100g.centerX - col100gX) <= abs(closestTo100g.centerX - colServingX) + 40f
                ) {
                    return closestTo100g
                }
            }
        }

        // Default European/English 2-column order: left value column is per 100g
        return tokens.minByOrNull { it.centerX }
    }

    private fun parseDecimal(raw: String): Double? =
        raw.replace(',', '.').toDoubleOrNull()

    private fun isEnergyRow(s: String): Boolean =
        s.contains("energia") || s.contains("valore energetico") ||
            s.contains("energy") || s.contains("calories") || s.contains("kcal")

    private fun isFatRow(s: String): Boolean =
        (s.contains("grassi") || s.contains("lipidi") || s.contains("fat")) &&
            !s.contains("saturi") && !s.contains("saturat") &&
            !s.contains("trans") && !s.contains("mono") && !s.contains("poli") &&
            !s.contains("poly") && !s.contains("omega")

    private fun isCarbsRow(s: String): Boolean =
        (s.contains("carboidrati") || s.contains("glucidi") || s.contains("carbohydrate") || s.contains("carbs")) &&
            !s.contains("zuccheri") && !s.contains("sugar")

    private fun isFiberRow(s: String): Boolean =
        s.contains("fibre") || s.contains("fibra") || s.contains("fiber")

    private fun isProteinRow(s: String): Boolean =
        s.contains("proteine") || s.contains("protein")
}
