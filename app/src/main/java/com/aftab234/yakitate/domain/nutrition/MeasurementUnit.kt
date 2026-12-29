package com.aftab234.yakitate.domain.nutrition

/**
 * Canonical measurement unit helpers (`g` vs `ml`) shared across Room entities,
 * scanners, online food databases, AI parsers, and UI dialogs.
 */
object MeasurementUnit {
    const val GRAMS = "g"
    const val ML = "ml"

    private val VOLUME_UNIT_REGEX = Regex(
        """^\s*(?:ml|milliliters?|millilitres?|millilitri|cl|centiliters?|centilitres?|l|lt|liters?|litres?|litri)\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val QUANTITY_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*(ml|cl|lt|l|kg|gr|g)\b""",
        RegexOption.IGNORE_CASE
    )
    private val SERVING_VOLUME_REGEX = Regex(
        """\b\d+(?:[.,]\d+)?\s*(ml|cl|lt|l)\b""",
        RegexOption.IGNORE_CASE
    )

    private val LIQUID_NAME_TERMS = listOf(
        "milk", "latte", "espresso", "cappuccino", "cappciocc", "americano",
        "coffee", "caffè", "caffe", "moka", "tea", "tè", "chai", "matcha",
        "juice", "succo", "spremuta", "soda", "cola", "coca-cola", "coca cola",
        "pepsi", "water", "acqua", "birra", "beer", "wine", "vino", "broth",
        "brodo", "smoothie", "shake", "frullato", "kefir", "lassi", "chaas",
        "buttermilk", "shikanji", "nimbu pani", "sharbat", "oil", "olio",
        "energy drink", "red bull", "monster", "orzo", "ginseng",
        "cioccolata calda", "ciolat", "hot chocolate", "bevanda", "bibita",
        "drink", "lemonade", "limonata", "coconut water", "acqua di cocco",
        "tamarind drink", "rasam", "sambar", "kanji", "infuso", "tisana"
    )

    private val SOLID_EXCLUSIONS = listOf(
        "cake", "torta", "biscott", "cookie", "gelato", "ice cream",
        "barretta", "energy bar", "protein bar", "yogurt", "skyr",
        "tiramisu", "tiramisù", "powder", "polvere", "beans", "chicchi",
        "leaves", "foglie", "candy", "caramell", "chocolate bar", "cioccolatino",
        "bread", "pane", "fetta", "cracker", "crema", "mousse", "budino",
        "pudding", "porridge", "oats", "avena", "cereali", "muesli",
        "pasta", "riso", "rice", "cornetto", "brioche", "muffin", "croissant",
        "pizza", "panino", "sandwich", "cheese", "formaggio", "ricotta", "paneer",
        "tofu", "butter", "burro", "ghee"
    )

    fun normalize(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return GRAMS
        return if (VOLUME_UNIT_REGEX.matches(cleaned)) ML else GRAMS
    }

    /**
     * Parses a quantity string like `"250 ml"`, `"33 cl"`, `"1.5 L"`, `"1 kg"`, `"125 g"`
     * into `(amountInBaseUnit, "g"|"ml")`.
     */
    fun parseQuantityToAmountAndUnit(raw: String): Pair<Double, String>? {
        val m = QUANTITY_REGEX.find(raw) ?: return null
        val num = m.groupValues[1].replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        return when (m.groupValues[2].lowercase()) {
            "ml" -> num to ML
            "cl" -> (num * 10.0) to ML
            "l", "lt" -> (num * 1000.0) to ML
            "kg" -> (num * 1000.0) to GRAMS
            else -> num to GRAMS
        }
    }

    fun inferFromLabelOrName(
        servingLabel: String? = null,
        name: String? = null,
        mealSlot: String? = null,
        origin: String? = null
    ): String {
        if (origin?.startsWith("COFFEE:", ignoreCase = true) == true) return ML
        if (!servingLabel.isNullOrBlank() && SERVING_VOLUME_REGEX.containsMatchIn(servingLabel)) return ML

        val lowerName = name?.lowercase()?.trim().orEmpty()
        if (lowerName.isNotEmpty()) {
            val isSolid = SOLID_EXCLUSIONS.any { term -> containsWholeOrPrefix(lowerName, term) }
            if (!isSolid) {
                val isLiquid = LIQUID_NAME_TERMS.any { term -> containsWholeOrPrefix(lowerName, term) }
                if (isLiquid) return ML
            }
        }
        return GRAMS
    }

    private fun containsWholeOrPrefix(text: String, term: String): Boolean {
        val idx = text.indexOf(term)
        if (idx < 0) return false
        val beforeOk = idx == 0 || !text[idx - 1].isLetter()
        val end = idx + term.length
        val afterOk = end >= text.length || !text[end].isLetter() || (term.length >= 6 && term != "butter")
        return beforeOk && afterOk
    }

    fun displayUnit(unit: String?): String = if (normalize(unit) == ML) ML else GRAMS

    fun longLabel(unit: String?, isItalian: Boolean): String = if (normalize(unit) == ML) {
        if (isItalian) "Millilitri (ml)" else "Milliliters (ml)"
    } else {
        if (isItalian) "Grammi (g)" else "Grams (g)"
    }
}
