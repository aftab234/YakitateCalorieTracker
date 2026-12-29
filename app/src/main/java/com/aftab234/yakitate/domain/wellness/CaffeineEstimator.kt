package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import kotlin.math.roundToInt

data class CaffeineEstimate(
    val caffeineMg: Double,
    val category: CoffeeCategory?,
    val reasonEn: String,
    val reasonIt: String
)

/**
 * Estimates caffeine (mg) from drink names across barcode/OCR/Plate AI/pasted AI logs
 * and parses EU mandatory `"caffeina: XX mg / 100 ml"` label notices.
 */
object CaffeineEstimator {

    private val NON_DRINK_EXCLUSIONS = listOf(
        "tiramisu", "tiramisù", "torta", "cake", "biscott", "cookie", "gelato",
        "ice cream", "barretta", "energy bar", "protein bar", "yogurt", "caramell",
        "candy", "sauce", "salsa", "powder", "polvere", "beans", "chicchi", "muffin",
        "cornetto", "brioche", "croissant", "crema", "pudding", "budino", "mousse",
        "cheesecake", "brownie", "donut", "ciambella", "cioccolatino", "chocolate bar",
        "tavoletta", "spread", "crema spalmabile"
    )

    private val LABEL_CAFFEINE_PER_100ML_REGEX = Regex(
        """(?:caffeina|caffeine|elevato\s+tenore\s+di\s+caffeina|high\s+caffeine\s+content)[^0-9]{0,20}(\d+(?:[.,]\d+)?)\s*mg\s*/\s*100\s*(?:ml|g)""",
        RegexOption.IGNORE_CASE
    )
    private val LABEL_CAFFEINE_MG_100_REGEX = Regex(
        """(\d+(?:[.,]\d+)?)\s*mg\s*/\s*100\s*ml[^a-z]{0,12}(?:caffeina|caffeine)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Returns an estimated caffeine amount (mg) for the logged serving [amount] ([unit]),
     * or `null` if the food doesn't appear to be a caffeinated drink.
     */
    fun estimate(name: String, amount: Double, unit: String = MeasurementUnit.ML): CaffeineEstimate? {
        val lower = name.trim().lowercase()
        if (lower.isEmpty()) return null
        if (NON_DRINK_EXCLUSIONS.any { it in lower }) return null

        val safeAmt = amount.takeIf { it > 0.0 } ?: 100.0
        val isDecaf = lower.contains("decaf") || lower.contains("decaffeinat") || lower.contains("dek")

        if (isDecaf) {
            val mg = if (lower.contains("cacao") || lower.contains("cioccolat") || lower.contains("choc")) 6.0 else 3.0
            return CaffeineEstimate(mg, CoffeeCategory.DECAFFEINATO, "Decaf coffee estimate", "Stima caffè decaffeinato")
        }

        // Barley (orzo) is naturally caffeine-free unless blended with cocoa/chocolate
        if (containsWord(lower, "orzo") || lower.contains("barley coffee")) {
            return if (lower.contains("cioccolat") || lower.contains("cacao") || lower.contains("cappciocc")) {
                CaffeineEstimate(4.0, CoffeeCategory.ORZO, "Orzo with cocoa estimate", "Stima orzo con cacao")
            } else {
                null
            }
        }

        if (lower.contains("ginseng")) {
            val mg = if (lower.contains("cappciocc") || lower.contains("cioccolat")) 33.0 else 28.0
            return CaffeineEstimate(mg, CoffeeCategory.GINSENG, "Ginseng coffee estimate", "Stima caffè al ginseng")
        }

        if (lower.contains("matcha")) {
            val cups = if (unit.equals(MeasurementUnit.ML, true) && safeAmt > 220.0) safeAmt / 200.0 else 1.0
            return CaffeineEstimate((65.0 * cups).roundToInt().toDouble(), CoffeeCategory.ALTRE_BEVANDE, "Matcha estimate", "Stima matcha")
        }

        if (lower.contains("energy drink") || lower.contains("red bull") || lower.contains("monster") ||
            lower.contains("celsius") || lower.contains("rockstar") || lower.contains("bang energy") ||
            containsWord(lower, "burn")
        ) {
            val ml = if (safeAmt in 50.0..1000.0) safeAmt else 250.0
            val mg = (ml * 0.32).roundToInt().toDouble()
            return CaffeineEstimate(mg, CoffeeCategory.ALTRE_BEVANDE, "Energy drink (~32 mg/100 ml)", "Energy drink (~32 mg/100 ml)")
        }

        if (containsWord(lower, "cola") || lower.contains("coca-cola") || lower.contains("coca cola") ||
            containsWord(lower, "pepsi") || lower.contains("chinotto")
        ) {
            if (lower.contains("zero caff") || lower.contains("caffeine free") || lower.contains("senza caffeina")) return null
            val ml = if (safeAmt in 50.0..1500.0) safeAmt else 330.0
            val mg = (ml * 0.10).roundToInt().toDouble()
            return CaffeineEstimate(mg, CoffeeCategory.ALTRE_BEVANDE, "Cola estimate (~10 mg/100 ml)", "Stima cola (~10 mg/100 ml)")
        }

        if (lower.contains("cold brew")) {
            val ml = if (safeAmt in 50.0..750.0) safeAmt else 240.0
            val mg = (ml * 0.85).roundToInt().toDouble()
            return CaffeineEstimate(mg, CoffeeCategory.CAFFE_GRANI, "Cold brew estimate", "Stima cold brew")
        }

        val isCoffee = listOf(
            "espresso", "ristretto", "cappuccino", "cappciocc", "macchiato",
            "americano", "flat white", "caffè", "caffe", "coffee", "moka",
            "filter coffee", "cortado", "mocha", "marocchino"
        ).any { containsWord(lower, it) } || (lower.contains("lungo") && (lower.contains("caff") || lower.contains("esp")))

        if (isCoffee) {
            val catalogHit = CoffeeCaffeineCatalog.drinks
                .filter { it.category == CoffeeCategory.CAFFE_GRANI }
                .firstOrNull { d ->
                    val dn = d.name.lowercase()
                    (lower.contains("cappciocc") && dn.contains("cappciocc")) ||
                        (lower.contains("cappuccino") && lower.contains("goloso") && dn.contains("cappuccino") && dn.contains("goloso")) ||
                        (lower.contains("cappuccino") && dn == "cappuccino") ||
                        (lower.contains("macchiato") && dn.contains("macchiato") && !dn.contains("cioccolato") && !dn.contains("goloso")) ||
                        (lower.contains("lungo") && dn.contains("lungo") && !dn.contains("goloso")) ||
                        (lower.contains("corto") && dn.contains("corto") && !dn.contains("goloso"))
                }
            val mg = when {
                catalogHit != null -> catalogHit.caffeineMg
                lower.contains("double") || lower.contains("doppio") -> 130.0
                lower.contains("americano") -> 95.0
                lower.contains("filter") || lower.contains("drip") -> 95.0
                lower.contains("cappuccino") || lower.contains("latte") || lower.contains("flat white") -> 65.0
                lower.contains("espresso") || lower.contains("ristretto") || lower.contains("moka") -> 68.0
                else -> 65.0
            }
            return CaffeineEstimate(mg, CoffeeCategory.CAFFE_GRANI, "Coffee drink estimate", "Stima bevanda al caffè")
        }

        if (lower.contains("masala chai") || containsWord(lower, "chai") ||
            lower.contains("black tea") || lower.contains("tè nero") || lower.contains("te nero") ||
            lower.contains("earl grey") || lower.contains("english breakfast")
        ) {
            val cups = if (safeAmt > 280.0) safeAmt / 200.0 else 1.0
            return CaffeineEstimate((45.0 * cups).roundToInt().toDouble(), CoffeeCategory.ALTRE_BEVANDE, "Black tea / chai estimate", "Stima tè nero / chai")
        }

        if (lower.contains("green tea") || lower.contains("tè verde") || lower.contains("te verde") ||
            lower.contains("tè al limone") || lower.contains("iced tea") || lower.contains("tè freddo") ||
            lower.contains("oolong") || containsWord(lower, "tea") || containsWord(lower, "tè")
        ) {
            if (lower.contains("tisana") || lower.contains("camomilla") || lower.contains("chamomile") ||
                lower.contains("hibiscus") || lower.contains("rooibos") || lower.contains("herbal") ||
                lower.contains("deteinato") || lower.contains("decaf")
            ) {
                return null
            }
            val cups = if (safeAmt > 300.0) safeAmt / 220.0 else 1.0
            return CaffeineEstimate((25.0 * cups).roundToInt().toDouble(), CoffeeCategory.ALTRE_BEVANDE, "Tea estimate", "Stima tè")
        }

        if (lower.contains("cioccolata calda") || lower.contains("hot chocolate") || lower.contains("ciolat")) {
            return CaffeineEstimate(7.0, CoffeeCategory.CIOCCOLATE, "Hot chocolate estimate", "Stima cioccolata calda")
        }

        return null
    }

    /**
     * Extracts caffeine in `mg / 100 ml` from EU mandatory label text such as
     * `"Elevato tenore di caffeina (32 mg/100 ml)"` or `"Caffeine 32 mg / 100 ml"`.
     */
    fun extractFromLabelText(rawLines: List<String>): Double? {
        for (line in rawLines) {
            val m = LABEL_CAFFEINE_PER_100ML_REGEX.find(line) ?: LABEL_CAFFEINE_MG_100_REGEX.find(line)
            if (m != null) {
                val value = m.groupValues[1].replace(',', '.').toDoubleOrNull()
                if (value != null && value in 1.0..500.0) return value
            }
        }
        return null
    }

    private fun containsWord(text: String, word: String): Boolean {
        val idx = text.indexOf(word)
        if (idx < 0) return false
        val beforeOk = idx == 0 || !text[idx - 1].isLetter()
        val end = idx + word.length
        val afterOk = end >= text.length || !text[end].isLetter()
        return beforeOk && afterOk
    }
}
