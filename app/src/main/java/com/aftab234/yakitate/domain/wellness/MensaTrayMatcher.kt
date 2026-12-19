package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import java.text.Normalizer

enum class MensaTrayMode {
    COMPLETO,
    RIDOTTO_PRIMO,
    RIDOTTO_SECONDO
}

data class MensaTrayGuess(
    val trayMode: MensaTrayMode,
    val primo: FoodItemEntity? = null,
    val secondo: FoodItemEntity? = null,
    val contorno: FoodItemEntity? = null,
    val secondContorno: FoodItemEntity? = null,
    val isHalfHalfContorno: Boolean = false,
    val extras: List<FoodItemEntity> = emptyList(),
    val unmatchedHints: List<String> = emptyList(),
    val sourceLabel: String = ""
) {
    val matchedCount: Int
        get() = listOfNotNull(primo, secondo, contorno, secondContorno).size + extras.size
}

/**
 * Built-in offline + hybrid Mensa UniBo tray matcher.
 *
 * Maps Vision AI detections or free-text meal descriptions (Italian or English)
 * against the official curated UniBo Canteen courses (`Primi`, `Secondi`, `Contorni`, `Extra`).
 */
object MensaTrayMatcher {

    private val STOP_WORDS = setOf(
        "con", "e", "ed", "al", "all", "alla", "alle", "allo", "ai", "agli",
        "di", "del", "della", "dello", "dei", "degli", "delle", "da", "in",
        "il", "lo", "la", "i", "gli", "le", "un", "una", "uno", "unibo", "mensa",
        "with", "and", "or", "in", "on", "of", "the", "a", "an", "for", "portion",
        "plate", "dish", "biologico", "intero", "vipiteno"
    )

    private val EN_TO_IT_SYNONYMS: Map<String, List<String>> = mapOf(
        "plain" to listOf("bianco", "bianca", "naturale"),
        "white" to listOf("bianco", "bianca"),
        "natural" to listOf("bianco", "naturale"),
        "fruit" to listOf("frutta"),
        "strawberry" to listOf("frutta"),
        "berry" to listOf("frutta"),
        "yogurt" to listOf("yogurt"),
        "yoghurt" to listOf("yogurt"),
        "whole" to listOf("integrale"),
        "wholemeal" to listOf("integrale"),
        "wheat" to listOf("integrale"),
        "brown" to listOf("integrale"),
        "bread" to listOf("pane"),
        "roll" to listOf("pane"),
        "bun" to listOf("pane"),
        "pasta" to listOf("penne", "spaghetti", "rigatoni", "farfalle", "fusilli", "maccheroni", "sedani", "gnocchi", "ravioli", "cannelloni"),
        "rice" to listOf("risotto"),
        "risotto" to listOf("risotto"),
        "trout" to listOf("trota"),
        "cod" to listOf("merluzzo"),
        "perch" to listOf("persico"),
        "fish" to listOf("pesce", "merluzzo", "trota", "persico"),
        "breaded" to listOf("impanata", "impanato", "crosta"),
        "chicken" to listOf("pollo"),
        "turkey" to listOf("tacchino"),
        "beef" to listOf("manzo", "vitello"),
        "veal" to listOf("vitello"),
        "pork" to listOf("lonza", "maiale", "suino", "porchetta"),
        "sausage" to listOf("salsiccia"),
        "burger" to listOf("hamburger"),
        "meatballs" to listOf("polpette"),
        "falafel" to listOf("falafel"),
        "omelette" to listOf("frittata"),
        "frittata" to listOf("frittata"),
        "lentil" to listOf("lenticchie"),
        "lentils" to listOf("lenticchie"),
        "mushroom" to listOf("funghi"),
        "mushrooms" to listOf("funghi"),
        "pea" to listOf("piselli"),
        "peas" to listOf("piselli"),
        "pumpkin" to listOf("zucca"),
        "squash" to listOf("zucca"),
        "broccoli" to listOf("broccoli"),
        "cauliflower" to listOf("cavolfiore"),
        "brussels" to listOf("cavolini"),
        "carrot" to listOf("carote"),
        "carrots" to listOf("carote"),
        "green" to listOf("fagiolini", "piselli"),
        "beans" to listOf("fagiolini", "fagioli"),
        "potato" to listOf("patate", "patatine"),
        "potatoes" to listOf("patate"),
        "fries" to listOf("patatine"),
        "chips" to listOf("patatine"),
        "eggplant" to listOf("melanzane"),
        "aubergine" to listOf("melanzane"),
        "zucchini" to listOf("zucchine"),
        "courgette" to listOf("zucchine"),
        "fennel" to listOf("finocchi"),
        "spinach" to listOf("spinaci"),
        "chard" to listOf("bieta"),
        "salad" to listOf("insalata", "insalatona"),
        "beet" to listOf("rape"),
        "beetroot" to listOf("rape"),
        "cabbage" to listOf("verza"),
        "chickpeas" to listOf("ceci"),
        "legumes" to listOf("legumi"),
        "clams" to listOf("vongole"),
        "mussels" to listOf("cozze"),
        "walnut" to listOf("noci"),
        "walnuts" to listOf("noci"),
        "almond" to listOf("mandorle"),
        "almonds" to listOf("mandorle"),
        "ham" to listOf("prosciutto"),
        "bacon" to listOf("pancetta", "speck"),
        "artichoke" to listOf("carciofi"),
        "artichokes" to listOf("carciofi"),
        "onion" to listOf("cipolle"),
        "onions" to listOf("cipolle"),
        "pepper" to listOf("peperoni"),
        "peppers" to listOf("peperoni"),
        "cheese" to listOf("formaggio", "formaggi", "scamorza", "feta", "ricotta", "zola", "asiago"),
        "flan" to listOf("sformato"),
        "bake" to listOf("sformato", "gratinati"),
        "stew" to listOf("spezzatino", "umido")
    )

    fun matchFromFreeText(
        text: String,
        mensaFoods: List<FoodItemEntity>
    ): MensaTrayGuess {
        val rawParts = text
            .split(Regex("""(?:[;\n+]|${NaturalMealParser.LIST_COMMA})+|\s+(?:and|e|&|plus)\s+""", RegexOption.IGNORE_CASE))
            .flatMap { clause -> splitHalfHalfSubClauses(clause) }
            .map { it.trim() }
            .filter { it.length >= 2 }
        return matchCandidateNames(rawParts, mensaFoods, sourceLabel = "Built-in Matcher")
    }

    private fun splitHalfHalfSubClauses(clause: String): List<String> {
        val halfRegex = Regex("""\b(?:half|mezzo|mezza|50/50)\b|½""", RegexOption.IGNORE_CASE)
        if (!halfRegex.containsMatchIn(clause)) return listOf(clause)
        val splitParts = clause
            .split(halfRegex)
            .map { it.trim() }
            .filter { it.length >= 2 }
        return if (splitParts.isNotEmpty()) splitParts else listOf(clause)
    }

    fun matchCandidateNames(
        detectedNames: List<String>,
        mensaFoods: List<FoodItemEntity>,
        sourceLabel: String = ""
    ): MensaTrayGuess {
        if (detectedNames.isEmpty() || mensaFoods.isEmpty()) {
            return MensaTrayGuess(trayMode = MensaTrayMode.COMPLETO, sourceLabel = sourceLabel)
        }

        val primi = mensaFoods.filter { it.brand.contains("Primi", ignoreCase = true) }
        val secondi = mensaFoods.filter { it.brand.contains("Secondi", ignoreCase = true) }
        val contorni = mensaFoods.filter { it.brand.contains("Contorni", ignoreCase = true) }
        val extrasPool = mensaFoods.filter { it.brand.contains("Extra", ignoreCase = true) }

        var bestPrimo: Pair<FoodItemEntity, Double>? = null
        var bestSecondo: Pair<FoodItemEntity, Double>? = null
        val matchedContorni = linkedMapOf<Long, Pair<FoodItemEntity, Double>>()
        val matchedExtras = linkedMapOf<Long, FoodItemEntity>()
        val unmatched = mutableListOf<String>()

        for (rawCandidate in detectedNames) {
            val candidate = rawCandidate.trim()
            if (candidate.length < 2) continue

            val scoredPrimi = bestMatch(candidate, primi)
            val scoredSecondi = bestMatch(candidate, secondi)
            val scoredContorni = bestMatch(candidate, contorni)
            val scoredExtra = bestMatch(candidate, extrasPool)

            val allTops = listOfNotNull(
                scoredPrimi?.let { Triple("PRIMO", it.first, it.second) },
                scoredSecondi?.let { Triple("SECONDO", it.first, it.second) },
                scoredContorni?.let { Triple("CONTORNO", it.first, it.second) },
                scoredExtra?.let { Triple("EXTRA", it.first, it.second) }
            ).maxByOrNull { it.third }

            if (allTops == null || allTops.third < 0.28) {
                unmatched.add(candidate)
                continue
            }

            when (allTops.first) {
                "PRIMO" -> if (bestPrimo == null || allTops.third > bestPrimo.second) {
                    bestPrimo = allTops.second to allTops.third
                }
                "SECONDO" -> if (bestSecondo == null || allTops.third > bestSecondo.second) {
                    bestSecondo = allTops.second to allTops.third
                }
                "CONTORNO" -> {
                    val prev = matchedContorni[allTops.second.id]
                    if (prev == null || allTops.third > prev.second) {
                        matchedContorni[allTops.second.id] = allTops.second to allTops.third
                    }
                }
                "EXTRA" -> matchedExtras[allTops.second.id] = allTops.second
            }
        }

        val topContorni = matchedContorni.values
            .sortedByDescending { it.second }
            .take(2)
            .map { it.first }
        val p = bestPrimo?.first
        val s = bestSecondo?.first
        val c1 = topContorni.getOrNull(0)
        val c2 = topContorni.getOrNull(1)
        val mode = when {
            p != null && s == null -> MensaTrayMode.RIDOTTO_PRIMO
            s != null && p == null -> MensaTrayMode.RIDOTTO_SECONDO
            else -> MensaTrayMode.COMPLETO
        }

        return MensaTrayGuess(
            trayMode = mode,
            primo = p,
            secondo = s,
            contorno = c1,
            secondContorno = c2,
            isHalfHalfContorno = c2 != null,
            extras = matchedExtras.values.toList(),
            unmatchedHints = unmatched.distinct(),
            sourceLabel = sourceLabel
        )
    }

    private fun bestMatch(
        candidate: String,
        pool: List<FoodItemEntity>
    ): Pair<FoodItemEntity, Double>? {
        if (pool.isEmpty()) return null
        val expanded = expandTokens(candidate)
        if (expanded.isEmpty()) return null
        val candNorm = normalize(candidate)

        var winner: FoodItemEntity? = null
        var winnerScore = 0.0

        for (item in pool) {
            val score = scorePair(candNorm, expanded, item)
            if (score > winnerScore) {
                winnerScore = score
                winner = item
            }
        }
        return winner?.let { it to winnerScore }
    }

    private fun scorePair(
        candNorm: String,
        candTokens: Set<String>,
        item: FoodItemEntity
    ): Double {
        val cleanName = item.name.removeSuffix(" (Mensa UniBo)")
        val itemNorm = normalize(cleanName)
        if (itemNorm == candNorm) return 1.0
        if (candNorm.length >= 6 && itemNorm.contains(candNorm)) return 0.92
        if (itemNorm.length >= 6 && candNorm.contains(itemNorm)) return 0.90

        val itemTokens = tokenize(cleanName)
        if (itemTokens.isEmpty()) return 0.0

        var hits = 0.0
        for (itok in itemTokens) {
            val matched = candTokens.any { ctok ->
                ctok == itok || (ctok.length >= 4 && itok.length >= 4 && (ctok.startsWith(itok.take(4)) || itok.startsWith(ctok.take(4))))
            }
            if (matched) hits += 1.0
        }
        if (hits <= 0.0) return 0.0

        // Penalize contradictions between plain/bianco vs fruit yogurt or white vs wholemeal bread
        var adjustment = 0.0
        if ("yogurt" in candTokens && "yogurt" in itemTokens) {
            if ("bianco" in candTokens && "bianco" in itemTokens) adjustment += 0.35
            if ("frutta" in candTokens && "frutta" in itemTokens) adjustment += 0.35
            if ("bianco" in candTokens && "frutta" in itemTokens) adjustment -= 0.35
            if ("frutta" in candTokens && "bianco" in itemTokens) adjustment -= 0.35
        }
        if ("pane" in candTokens && "pane" in itemTokens) {
            if ("integrale" in candTokens && "integrale" in itemTokens) adjustment += 0.35
            if ("bianco" in candTokens && "bianco" in itemTokens) adjustment += 0.35
            if ("integrale" in candTokens && "bianco" in itemTokens) adjustment -= 0.35
            if ("bianco" in candTokens && "integrale" in itemTokens) adjustment -= 0.35
        }

        val recall = hits / itemTokens.size.toDouble()
        val precision = hits / candTokens.size.coerceAtLeast(1).toDouble()
        val f1 = (2.0 * recall * precision) / (recall + precision).coerceAtLeast(1e-6)
        return (0.65 * recall + 0.35 * f1 + adjustment).coerceIn(0.0, 1.0)
    }

    private fun expandTokens(raw: String): Set<String> {
        val base = tokenize(raw)
        val out = LinkedHashSet<String>(base.size * 2)
        for (t in base) {
            out.add(t)
            EN_TO_IT_SYNONYMS[t]?.forEach { syn -> out.add(syn) }
        }
        return out
    }

    private fun tokenize(raw: String): Set<String> {
        return normalize(raw)
            .split(' ')
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
    }

    private fun normalize(raw: String): String {
        val noAccents = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("""\p{Mn}+"""), "")
        return noAccents
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }
}
