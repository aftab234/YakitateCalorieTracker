package com.aftab234.yakitate.domain.ocr

import com.aftab234.yakitate.data.vision.LenientJson
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
import kotlin.math.round

/**
 * Reads a nutrition label with a vision AI (on the user's own API key) instead of on-device text
 * recognition: the prompt, the reply parser, and the comparison with what offline OCR read.
 */
object AiLabelReader {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val numberRegex = Regex("""-?\d+(?:[.,]\d+)?""")

    fun prompt(): String = buildString {
        appendLine("Read the nutrition table on this food package label.")
        appendLine("Use the per 100 g (or per 100 ml) column. Only if the label has no per-100 column, use the per-serving column and set basis_grams to that serving's grams.")
        appendLine("Copy every number exactly as printed. A comma is a decimal separator: \"0,7\" means 0.7 and \"14,5\" means 14.5. A value printed as \"<0,5\" is 0.5; \"tracce\" / \"trace\" is 0.")
        appendLine("Use null for anything the label does not print. Do not estimate, compute or fill in values.")
        appendLine("Energy: kcal (and kJ if printed). Salt in g. Sodium in mg. Vitamins and minerals only if printed, in these keys and units: " +
            NutrientCatalog.micronutrientSpecs.joinToString(", ") { it.key } + ".")
        appendLine("Return ONLY valid JSON matching this exact schema without any prose:")
        append("""{"basis_grams":100,"basis_unit":"g","serving_size_g":30,"kcal":442,"kj":1850,"fat":14.5,"saturated_fat":3.2,"carbs":65.0,"sugars":18.0,"fiber":4.5,"protein":10.2,"salt":0.85,"sodium_mg":null,"micros":{"vitamin_d_ug":2.5}}""")
    }

    /** The label per 100 g from the AI's [content], or null if it read no nutrition values. */
    fun parse(content: String): ParsedNutritionLabel? {
        val payload = extractObject(content)
        val root = (
            runCatching { json.parseToJsonElement(payload) }.getOrNull()
                ?: runCatching { json.parseToJsonElement(LenientJson.repair(payload)) }.getOrNull()
            ) as? JsonObject ?: return null
        val fields = root.entries.associate { it.key.lowercase() to it.value }
        fun num(vararg keys: String): Double? = keys.firstNotNullOfOrNull { numberOf(fields[it]) }

        val basis = num("basis_grams", "basis_g", "per_grams")?.takeIf { it > 0.0 && it <= 1_000.0 } ?: 100.0
        val basisUnit = (fields["basis_unit"] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
            ?.takeIf { it == "g" || it == "ml" } ?: "g"
        val toPer100 = 100.0 / basis
        fun per100(vararg keys: String): Double? = num(*keys)?.let { it * toPer100 }

        val kj = per100("kj", "energy_kj")
        var kcal = per100("kcal", "energy_kcal", "calories")
        var usedKj = false
        if (kcal == null && kj != null && kj > 0.0) {
            kcal = kj / 4.184
            usedKj = true
        }
        val fat = per100("fat", "total_fat")
        val carbs = per100("carbs", "carbohydrates", "carbohydrate")
        val protein = per100("protein", "proteins")
        if (kcal == null && fat == null && carbs == null && protein == null) return null

        var salt = per100("salt", "salt_g")
        var sodiumMg = per100("sodium_mg")
        if (sodiumMg == null && salt != null && salt > 0.0) sodiumMg = NutrientCatalog.saltGramsToSodiumMg(salt)
        if (salt == null && sodiumMg != null && sodiumMg > 0.0) salt = NutrientCatalog.sodiumMgToSaltGrams(sodiumMg)

        val micros = (fields["micros"] as? JsonObject)?.entries?.mapNotNull { (k, v) ->
            val key = k.lowercase()
            val value = numberOf(v) ?: return@mapNotNull null
            if (key !in NutrientCatalog.byKey || value <= 0.0) null else key to value * toPer100
        }?.toMap().orEmpty()

        return ParsedNutritionLabel(
            kcalPer100g = kcal,
            kjPer100g = kj,
            proteinPer100g = protein,
            carbsPer100g = carbs,
            fatPer100g = fat,
            fiberPer100g = per100("fiber", "fibre"),
            sugarsPer100g = per100("sugars", "sugar"),
            saturatedFatPer100g = per100("saturated_fat", "sat_fat"),
            saltPer100g = salt,
            sodiumMgPer100g = sodiumMg,
            extraNutrientsPer100g = micros,
            servingSizeGrams = num("serving_size_g", "serving_g")?.takeIf { it > 0.0 },
            usedKjFallback = usedKj,
            detectedBasisGrams = basis,
            basisUnit = basisUnit
        )
    }

    /**
     * Where offline OCR ([ocr]) and the AI ([ai]) disagree, per 100 g, as short lines such as
     * "Salt: offline OCR 7 g → AI 0.7 g". Values offline OCR missed are listed too.
     */
    fun differences(ocr: ParsedNutritionLabel, ai: ParsedNutritionLabel, isItalian: Boolean = false): List<String> {
        val rows = listOf(
            Triple(if (isItalian) "Energia" else "Energy", "kcal", ocr.kcalPer100g to ai.kcalPer100g),
            Triple(if (isItalian) "Grassi" else "Fat", "g", ocr.fatPer100g to ai.fatPer100g),
            Triple(if (isItalian) "Grassi saturi" else "Saturated fat", "g", ocr.saturatedFatPer100g to ai.saturatedFatPer100g),
            Triple(if (isItalian) "Carboidrati" else "Carbs", "g", ocr.carbsPer100g to ai.carbsPer100g),
            Triple(if (isItalian) "Zuccheri" else "Sugars", "g", ocr.sugarsPer100g to ai.sugarsPer100g),
            Triple(if (isItalian) "Fibre" else "Fiber", "g", ocr.fiberPer100g to ai.fiberPer100g),
            Triple(if (isItalian) "Proteine" else "Protein", "g", ocr.proteinPer100g to ai.proteinPer100g),
            Triple(if (isItalian) "Sale" else "Salt", "g", ocr.saltPer100g to ai.saltPer100g)
        )
        val ocrLabel = if (isItalian) "OCR offline" else "offline OCR"
        val missed = if (isItalian) "non letto" else "not read"
        return rows.mapNotNull { (name, unit, pair) ->
            val (o, a) = pair
            when {
                a == null -> null
                o == null -> "$name: $ocrLabel $missed → AI ${fmt(a, isItalian)} $unit"
                abs(o - a) > maxOf(0.1, abs(a) * 0.05) -> "$name: $ocrLabel ${fmt(o, isItalian)} $unit → AI ${fmt(a, isItalian)} $unit"
                else -> null
            }
        }
    }

    private fun numberOf(el: JsonElement?): Double? {
        if (el == null || el is JsonNull) return null
        val raw = (el as? JsonPrimitive)?.contentOrNull?.trim() ?: return null
        val lower = raw.lowercase()
        if (lower.contains("trac")) return 0.0
        val match = numberRegex.find(raw) ?: return null
        return match.value.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0.0 }
    }

    private fun extractObject(raw: String): String {
        val trimmed = raw.trim()
        Regex("""```(?:json)?\s*(\{[\s\S]*\})\s*```""", RegexOption.IGNORE_CASE).find(trimmed)?.let {
            return it.groupValues[1]
        }
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun fmt(v: Double, isItalian: Boolean): String {
        val r = round(v * 100.0) / 100.0
        val s = if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString()
        return if (isItalian) s.replace('.', ',') else s
    }
}
