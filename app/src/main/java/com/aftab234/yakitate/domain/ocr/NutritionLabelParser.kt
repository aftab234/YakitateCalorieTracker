package com.aftab234.yakitate.domain.ocr

import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientSpec
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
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
        """(?:porzion[ei](?:\s+da)?|singola\s+porzione|monoporzione|serving(?:\s+size)?|portion(?:\s+size)?|pz|pezz[io]?|biscotto|fetta|barretta|cup|bar|unit)[^0-9]{0,20}(\d+(?:[.,]\d+)?)\s*(g|ml)\b""",
        RegexOption.IGNORE_CASE
    )
    private val explicitUsServingRegex = Regex(
        """(?:serving\s+size|portion\s+size)[^0-9]{0,20}(\d+(?:[.,]\d+)?)\s*(g|ml)\b""",
        RegexOption.IGNORE_CASE
    )
    private val packWeightServingRegex = Regex(
        """(?:peso\s+nett?o|vasetto|pack|confezion[ei]|busta|lattina|bottiglia)[^0-9]{0,20}(\d+(?:[.,]\d+)?)\s*(g|ml)\b""",
        RegexOption.IGNORE_CASE
    )
    private val perBasisRegex = Regex(
        """\b(?:per|valori\s+per|for|every|par)\s+(?:un[ao]?\s+|1\s+)?(?:[a-zà-ù]+\s+)?(?:\(\s*)?(\d+(?:[.,]\d+)?)\s*(g|ml)\b""",
        RegexOption.IGNORE_CASE
    )
    private val per100HeaderRegex = Regex(
        """\b(?:100\s*(?:g(?:r)?|ml)|per\s+100)\b""",
        RegexOption.IGNORE_CASE
    )
    private val parenGramsRegex = Regex("""\(\s*(\d+(?:[.,]\d+)?)\s*(g|ml)\s*\)""", RegexOption.IGNORE_CASE)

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

        // Detect column headers x-positions ("100 g"/"100 ml" vs "per XX g/ml" / "porzione" / "serving")
        var col100gX: Float? = null
        var col100gUnit = "g"
        var colServingX: Float? = null
        var explicitPerBasisGrams: Double? = null
        var explicitPerBasisUnit = "g"
        var servingSizeGrams: Double? = null

        for (row in rows.take(12)) {
            val joined = row.fullText.lowercase()
            val isNutrientRow = isEnergyRow(joined) || isFatRow(joined) || isCarbsRow(joined) ||
                isFiberRow(joined) || isProteinRow(joined) || findMatchingNutrientSpec(joined) != null
            if (isNutrientRow) continue

            val sorted = row.elements.sortedBy { it.left }
            if (servingSizeGrams == null) {
                servingGramsRegex.find(joined)?.let { m ->
                    val parsed = parseDecimal(m.groupValues[1])
                    if (parsed != null && parsed in 1.0..2000.0 && abs(parsed - 100.0) > 0.01) {
                        servingSizeGrams = parsed
                    }
                }
            }
            if (servingSizeGrams == null) {
                packWeightServingRegex.find(joined)?.let { m ->
                    val parsed = parseDecimal(m.groupValues[1])
                    if (parsed != null && parsed in 10.0..400.0 && abs(parsed - 100.0) > 0.01) {
                        servingSizeGrams = parsed
                    }
                }
            }
            if (explicitPerBasisGrams == null) {
                explicitUsServingRegex.find(joined)?.let { m ->
                    val parsed = parseDecimal(m.groupValues[1])
                    if (parsed != null && parsed in 1.0..2000.0 && abs(parsed - 100.0) > 0.01) {
                        explicitPerBasisGrams = parsed
                        explicitPerBasisUnit = m.groupValues[2].lowercase()
                    }
                }
            }
            if (explicitPerBasisGrams == null || servingSizeGrams == null) {
                perBasisRegex.findAll(joined).forEach { m ->
                    val parsed = parseDecimal(m.groupValues[1])
                    if (parsed != null && parsed in 1.0..2000.0 && abs(parsed - 100.0) > 0.01) {
                        if (explicitPerBasisGrams == null) {
                            explicitPerBasisGrams = parsed
                            explicitPerBasisUnit = m.groupValues[2].lowercase()
                        }
                        if (servingSizeGrams == null) {
                            servingSizeGrams = parsed
                        }
                    }
                }
            }
            for (i in sorted.indices) {
                val windowRaw = sorted.drop(i).take(3).joinToString(" ") { it.text }.lowercase()
                val window = windowRaw
                    .replace("1oo", "100")
                    .replace("1o0", "100")
                    .replace("10o", "100")
                    .replace("l00", "100")
                    .replace("i00", "100")
                if (col100gX == null && per100HeaderRegex.containsMatchIn(window)) {
                    col100gX = sorted.drop(i).take(3)
                        .firstOrNull {
                            val norm = it.text.lowercase()
                                .replace("1oo", "100")
                                .replace("1o0", "100")
                                .replace("10o", "100")
                                .replace("l00", "100")
                                .replace("i00", "100")
                            norm.contains("100")
                        }
                        ?.centerX
                        ?: sorted[i].centerX
                    if (window.contains("100ml") || window.contains("100 ml")) {
                        col100gUnit = "ml"
                    }
                    continue
                }

                // Match "per 60g", "per porzione (60g)", "serving (60g)", etc.
                val twoOrThree = sorted.drop(i).take(3).joinToString(" ").lowercase()
                val perMatch = perBasisRegex.find(twoOrThree)
                if (perMatch != null) {
                    val v = parseDecimal(perMatch.groupValues[1])
                    if (v != null && v in 1.0..2000.0 && abs(v - 100.0) > 0.01) {
                        if (colServingX == null) colServingX = sorted.drop(i).take(3).last().centerX
                        if (explicitPerBasisGrams == null) {
                            explicitPerBasisGrams = v
                            explicitPerBasisUnit = perMatch.groupValues[2].lowercase()
                        }
                        if (servingSizeGrams == null) {
                            servingSizeGrams = v
                        }
                    }
                }

                if (window.contains("porzion") || window.contains("serving") || window.contains("portion")) {
                    if (colServingX == null) colServingX = sorted[i].centerX
                    parenGramsRegex.find(window)?.let { m ->
                        val v = parseDecimal(m.groupValues[1])
                        if (v != null && v in 1.0..2000.0 && abs(v - 100.0) > 0.01) {
                            if (explicitPerBasisGrams == null) {
                                explicitPerBasisGrams = v
                                explicitPerBasisUnit = m.groupValues[2].lowercase()
                            }
                            if (servingSizeGrams == null) {
                                servingSizeGrams = v
                            }
                        }
                    }
                }
            }
        }

        if (explicitPerBasisGrams == null || servingSizeGrams == null) {
            for (line in rawLines) {
                perBasisRegex.find(line)?.let { m ->
                    val v = parseDecimal(m.groupValues[1])
                    if (v != null && v in 1.0..2000.0 && abs(v - 100.0) > 0.01) {
                        if (explicitPerBasisGrams == null) {
                            explicitPerBasisGrams = v
                            explicitPerBasisUnit = m.groupValues[2].lowercase()
                        }
                        if (servingSizeGrams == null) {
                            servingSizeGrams = v
                        }
                    }
                }
                if (explicitPerBasisGrams == null) {
                    explicitUsServingRegex.find(line)?.let { m ->
                        val v = parseDecimal(m.groupValues[1])
                        if (v != null && v in 1.0..2000.0 && abs(v - 100.0) > 0.01) {
                            explicitPerBasisGrams = v
                            explicitPerBasisUnit = m.groupValues[2].lowercase()
                        }
                    }
                }
                if (servingSizeGrams == null) {
                    servingGramsRegex.find(line)?.let { m ->
                        val v = parseDecimal(m.groupValues[1])
                        if (v != null && v in 1.0..2000.0 && abs(v - 100.0) > 0.01) {
                            servingSizeGrams = v
                        }
                    }
                }
                if (servingSizeGrams == null) {
                    packWeightServingRegex.find(line)?.let { m ->
                        val v = parseDecimal(m.groupValues[1])
                        if (v != null && v in 10.0..400.0 && abs(v - 100.0) > 0.01) {
                            servingSizeGrams = v
                        }
                    }
                }
            }
        }

        // If we identified a 100g/ml column and macro rows contain a 2nd column without an explicit serving weight,
        // infer the serving size from the 2-column ratio (e.g. "Carbs 50g | 30g" -> 60g serving).
        if (servingSizeGrams == null && col100gX != null) {
            val ratios = mutableListOf<Double>()
            for (row in rows) {
                val lineLower = row.fullText.lowercase()
                if (!(isFatRow(lineLower) || isCarbsRow(lineLower) || isProteinRow(lineLower))) continue
                val tokens = extractNumericTokens(row).filter { it.value in 0.1..100.0 }
                if (tokens.size < 2) continue
                val t100 = tokens.minByOrNull { abs(it.centerX - col100gX) } ?: continue
                if (t100.value < 1.5) continue
                val otherTokens = tokens.filter { it !== t100 }
                val tServ = if (colServingX != null) {
                    otherTokens.minByOrNull { abs(it.centerX - colServingX) }
                } else {
                    otherTokens.firstOrNull { abs(it.centerX - col100gX) > 35f }
                } ?: continue
                val estServing = kotlin.math.round((tServ.value / t100.value) * 100.0)
                if (estServing in 5.0..500.0 && abs(estServing - 100.0) > 2.0) {
                    ratios.add(estServing)
                }
            }
            if (ratios.size >= 2 || (colServingX != null && ratios.isNotEmpty())) {
                val sortedRatios = ratios.sorted()
                servingSizeGrams = sortedRatios[sortedRatios.size / 2]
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

        val detectedBasisGrams = if (
            col100gX == null &&
            explicitPerBasisGrams != null &&
            explicitPerBasisGrams!! > 0.0 &&
            abs(explicitPerBasisGrams!! - 100.0) > 0.01
        ) {
            explicitPerBasisGrams!!
        } else {
            100.0
        }
        val basisUnit = if (col100gX != null) col100gUnit else explicitPerBasisUnit
        val scaleTo100g = 100.0 / detectedBasisGrams
        fun scaleOpt(v: Double?): Double? = v?.let { if (detectedBasisGrams != 100.0) it * scaleTo100g else it }

        val scaledExtras = if (detectedBasisGrams != 100.0) {
            extraNutrients.mapValues { (_, v) -> v * scaleTo100g }.toMutableMap()
        } else {
            extraNutrients.toMutableMap()
        }
        if ("caffeine_mg" !in scaledExtras) {
            CaffeineEstimator.extractFromLabelText(rawLines)?.let { cafMg100 ->
                scaledExtras["caffeine_mg"] = cafMg100
            }
        }

        return ParsedNutritionLabel(
            kcalPer100g = scaleOpt(kcal),
            kjPer100g = scaleOpt(kj),
            proteinPer100g = scaleOpt(protein),
            carbsPer100g = scaleOpt(carbs),
            fatPer100g = scaleOpt(fat),
            fiberPer100g = scaleOpt(fiber),
            sugarsPer100g = scaleOpt(sugars),
            saturatedFatPer100g = scaleOpt(satFat),
            saltPer100g = scaleOpt(salt),
            sodiumMgPer100g = scaleOpt(sodiumMg),
            extraNutrientsPer100g = scaledExtras,
            servingSizeGrams = servingSizeGrams,
            rawLines = rawLines,
            usedKjFallback = usedKjFallback,
            detectedBasisGrams = detectedBasisGrams,
            basisUnit = basisUnit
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
        val sorted = mergeSplitDecimals(row.elements.sortedBy { it.left })

        for (i in sorted.indices) {
            val el = sorted[i]
            val trimmed = normalizeNumberText(el.text.trim())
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
        } else if (colServingX != null) {
            return tokens.minByOrNull { abs(it.centerX - colServingX) }
        }

        // Default European/English 2-column order: left value column is per 100g
        return tokens.minByOrNull { it.centerX }
    }

    private val letterZeroRegex = Regex("""(?<![\p{L}\d])[Oo](?=[.,]\d)""")
    private val bareDecimalRegex = Regex("""(^|[^\p{L}\d.,])([.,]\d)""")
    private val leadingZeroRegex = Regex("""(?<![\d.,])0(\d+)(?![\d.,])""")
    private val endsInSeparatorRegex = Regex("""^[<≤~]?\d+[.,]$""")
    private val bareIntegerRegex = Regex("""^[<≤~]?\d+$""")
    private val startsWithSeparatorRegex = Regex("""^[.,]\d""")

    /**
     * Repairs the ways text recognition mangles a small decimal like "0,7" before it is read:
     *  - the zero read as the letter O: "O,7g" → "0,7g";
     *  - the zero missed: ",7g" → "0,7g";
     *  - the comma missed: "07g" → "0,7g" (a label never prints a whole number with a leading zero).
     */
    internal fun normalizeNumberText(text: String): String {
        var t = letterZeroRegex.replace(text, "0")
        t = bareDecimalRegex.replace(t) { "${it.groupValues[1]}0${it.groupValues[2]}" }
        t = leadingZeroRegex.replace(t) { "0,${it.groupValues[1]}" }
        return t
    }

    /** Joins "0," + "7g" and "0" + ",7g": one number the recognizer split at the comma. */
    private fun mergeSplitDecimals(sorted: List<TextElementBox>): List<TextElementBox> {
        val out = mutableListOf<TextElementBox>()
        var i = 0
        while (i < sorted.size) {
            val cur = sorted[i]
            val next = sorted.getOrNull(i + 1)
            val a = cur.text.trim()
            val b = next?.text?.trim().orEmpty()
            val splitAtComma = next != null && (
                (endsInSeparatorRegex.matches(a) && b.firstOrNull()?.isDigit() == true) ||
                    (bareIntegerRegex.matches(a) && startsWithSeparatorRegex.containsMatchIn(b))
                )
            if (splitAtComma && next!!.left - cur.right <= maxOf(cur.height, next.height)) {
                out += TextElementBox(
                    text = a + b,
                    left = cur.left,
                    top = minOf(cur.top, next.top),
                    right = next.right,
                    bottom = maxOf(cur.bottom, next.bottom)
                )
                i += 2
            } else {
                out += cur
                i += 1
            }
        }
        return out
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
