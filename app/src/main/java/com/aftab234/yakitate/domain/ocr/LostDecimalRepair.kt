package com.aftab234.yakitate.domain.ocr

import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientUnit
import kotlin.math.round

/**
 * Text recognition sometimes misses the small comma on a label, so "3,9 g" arrives as "39 g".
 * The parser can't see a comma that was never read, so this catches the values that are
 * impossible as read and become possible with the decimal put back (÷ 10):
 *  - sugars can't exceed carbohydrates, saturated fat can't exceed fat;
 *  - protein + carbs + fat + fibre + salt can't exceed 100 g per 100 g;
 *  - sodium can't exceed 40000 mg per 100 g, nor be 1000× what the salt row implies (mg read as g);
 *  - a misread basis ("per 10 g") can't make the values impossible per 100 g;
 *  - vitamins and minerals can't exceed 100× their daily reference in 100 g ("µg" read as "mg").
 * Each fix is listed in [ParsedNutritionLabel.decimalFixes] so the verify sheet can show it.
 */
object LostDecimalRepair {

    fun repair(label: ParsedNutritionLabel, isItalian: Boolean = false): ParsedNutritionLabel {
        var out = label
        val fixes = mutableListOf<String>()

        // A misread basis ("per 10 g" for "per 100 g") multiplies every value. If the scaled values are
        // impossible per 100 g and the values as printed are not, the label was per 100 g.
        if (out.detectedBasisGrams in 0.0..99.0 && out.detectedBasisGrams > 0.0 && isImpossible(out)) {
            val factor = 100.0 / out.detectedBasisGrams
            val asPrinted = unscaled(out, factor)
            if (!isImpossible(asPrinted)) {
                fixes += if (isItalian) {
                    "Valori letti come per ${fmtBasis(out.detectedBasisGrams)} g: per 100 g sarebbero impossibili (${out.kcalPer100g?.let { "${it.toInt()} kcal" } ?: "> 100 g"}). Usati come per 100 g."
                } else {
                    "Values read as per ${fmtBasis(out.detectedBasisGrams)} g would be impossible per 100 g (${out.kcalPer100g?.let { "${it.toInt()} kcal" } ?: "over 100 g"}). Used as per 100 g."
                }
                out = asPrinted
            }
        }

        fun fmt(v: Double): String {
            val r = round(v * 10.0) / 10.0
            return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString().replace('.', if (isItalian) ',' else '.')
        }

        // Sugars ≤ carbohydrates.
        val carbs = out.carbsPer100g
        val sugars = out.sugarsPer100g
        if (carbs != null && carbs > 0.0 && sugars != null && sugars > carbs && sugars / 10.0 <= carbs) {
            val fixed = sugars / 10.0
            fixes += if (isItalian) {
                "Zuccheri ${fmt(sugars)} → ${fmt(fixed)} g: non possono superare i carboidrati (${fmt(carbs)} g). Virgola persa?"
            } else {
                "Sugars ${fmt(sugars)} → ${fmt(fixed)} g: can't be more than carbs (${fmt(carbs)} g). Lost decimal comma?"
            }
            out = out.copy(sugarsPer100g = fixed)
        }

        // Saturated fat ≤ fat.
        val fat = out.fatPer100g
        val satFat = out.saturatedFatPer100g
        if (fat != null && fat > 0.0 && satFat != null && satFat > fat && satFat / 10.0 <= fat) {
            val fixed = satFat / 10.0
            fixes += if (isItalian) {
                "Grassi saturi ${fmt(satFat)} → ${fmt(fixed)} g: non possono superare i grassi (${fmt(fat)} g). Virgola persa?"
            } else {
                "Saturated fat ${fmt(satFat)} → ${fmt(fixed)} g: can't be more than fat (${fmt(fat)} g). Lost decimal comma?"
            }
            out = out.copy(saturatedFatPer100g = fixed)
        }

        // Sodium read in the wrong unit ("43,6 mg" with "mg" misread as "g" becomes 43600 mg).
        // Pure salt is 39.3 g sodium per 100 g, so more than 40000 mg is impossible; a value 1000×
        // what the salt row implies is the same mistake.
        val sodium = out.sodiumMgPer100g
        val salt = out.saltPer100g
        if (sodium != null && sodium > 0.0) {
            val impliedBySalt = salt?.takeIf { it > 0.0 }?.let { NutrientCatalog.saltGramsToSodiumMg(it) }
            val thousandTimesSalt = impliedBySalt != null && kotlin.math.abs(sodium / 1000.0 - impliedBySalt) <= impliedBySalt * 0.25
            if (sodium > 40_000.0 || thousandTimesSalt) {
                val fixed = sodium / 1000.0
                fixes += if (isItalian) {
                    "Sodio ${fmt(sodium)} → ${fmt(fixed)} mg: unità letta male (mg come g)?"
                } else {
                    "Sodium ${fmt(sodium)} → ${fmt(fixed)} mg: unit misread (mg as g)?"
                }
                // Salt that the parser derived from the wrong sodium follows it.
                val saltWasDerived = salt != null && kotlin.math.abs(salt - NutrientCatalog.sodiumMgToSaltGrams(sodium)) <= salt * 0.01
                out = out.copy(
                    sodiumMgPer100g = fixed,
                    saltPer100g = if (saltWasDerived) NutrientCatalog.sodiumMgToSaltGrams(fixed) else salt
                )
            }
        }

        // Everything that weighs: at most 100 g per 100 g (only for a gram basis).
        if (out.basisUnit.equals("g", ignoreCase = true)) {
            val parts = listOf(
                "protein" to out.proteinPer100g,
                "carbs" to out.carbsPer100g,
                "fat" to out.fatPer100g,
                "fiber" to out.fiberPer100g,
                "salt" to out.saltPer100g
            )
            val total = parts.sumOf { it.second ?: 0.0 }
            if (total > 102.0) {
                val kcal = out.kcalPer100g
                val candidates = parts.filter { (_, v) -> v != null && v >= 10.0 && total - v + v / 10.0 <= 102.0 }
                val pick = when {
                    candidates.size == 1 -> candidates.single()
                    candidates.size > 1 && kcal != null && kcal > 0.0 ->
                        candidates.minByOrNull { (name, v) -> kotlin.math.abs(kcal - atwaterWith(out, name, v!! / 10.0)) }
                    else -> null
                }
                if (pick != null) {
                    val (name, value) = pick
                    val fixed = value!! / 10.0
                    out = when (name) {
                        "protein" -> out.copy(proteinPer100g = fixed)
                        "carbs" -> out.copy(carbsPer100g = fixed)
                        "fat" -> out.copy(fatPer100g = fixed)
                        "fiber" -> out.copy(fiberPer100g = fixed)
                        else -> out.copy(saltPer100g = fixed)
                    }
                    val fieldName = if (isItalian) {
                        mapOf("protein" to "Proteine", "carbs" to "Carboidrati", "fat" to "Grassi", "fiber" to "Fibre", "salt" to "Sale")[name]
                    } else {
                        mapOf("protein" to "Protein", "carbs" to "Carbs", "fat" to "Fat", "fiber" to "Fibre", "salt" to "Salt")[name]
                    }
                    fixes += if (isItalian) {
                        "$fieldName ${fmt(value)} → ${fmt(fixed)} g: i valori superavano 100 g per 100 g. Virgola persa?"
                    } else {
                        "$fieldName ${fmt(value)} → ${fmt(fixed)} g: the values added up to more than 100 g per 100 g. Lost decimal comma?"
                    }
                }
            }
        }

        // Vitamins and minerals with "µg" read as "mg" (or "mg" as "g") come out 1000× too high.
        // More than 100× the daily reference in 100 g of a food is implausible; ÷ 1000 must make it plausible.
        if (out.extraNutrientsPer100g.isNotEmpty()) {
            val extras = out.extraNutrientsPer100g.toMutableMap()
            for ((key, value) in out.extraNutrientsPer100g) {
                val spec = NutrientCatalog.byKey[key] ?: continue
                val daily = spec.dailyReference ?: continue
                if (spec.unit == NutrientUnit.G || daily <= 0.0) continue
                if (value > daily * 100.0 && value / 1_000.0 <= daily * 100.0) {
                    val fixed = value / 1_000.0
                    val unit = if (spec.unit == NutrientUnit.UG) "µg" else "mg"
                    val misread = if (spec.unit == NutrientUnit.UG) "mg" else "g"
                    extras[key] = fixed
                    fixes += if (isItalian) {
                        "${spec.label} ${fmt(value)} → ${fmt(fixed)} $unit: unità letta male ($misread invece di $unit)?"
                    } else {
                        "${spec.label} ${fmt(value)} → ${fmt(fixed)} $unit: unit misread ($misread for $unit)?"
                    }
                }
            }
            out = out.copy(extraNutrientsPer100g = extras)
        }

        return if (fixes.isEmpty()) out else out.copy(decimalFixes = out.decimalFixes + fixes)
    }

    /** Over 905 kcal (pure fat is ~900) or over 102 g of weighed nutrients in 100 g. */
    private fun isImpossible(l: ParsedNutritionLabel): Boolean {
        val grams = listOf(l.proteinPer100g, l.carbsPer100g, l.fatPer100g, l.fiberPer100g, l.saltPer100g).sumOf { it ?: 0.0 }
        return (l.kcalPer100g ?: 0.0) > 905.0 || (l.basisUnit.equals("g", ignoreCase = true) && grams > 102.0)
    }

    private fun unscaled(l: ParsedNutritionLabel, factor: Double): ParsedNutritionLabel {
        fun d(v: Double?) = v?.div(factor)
        return l.copy(
            kcalPer100g = d(l.kcalPer100g), kjPer100g = d(l.kjPer100g), proteinPer100g = d(l.proteinPer100g),
            carbsPer100g = d(l.carbsPer100g), fatPer100g = d(l.fatPer100g), fiberPer100g = d(l.fiberPer100g),
            sugarsPer100g = d(l.sugarsPer100g), saturatedFatPer100g = d(l.saturatedFatPer100g),
            saltPer100g = d(l.saltPer100g), sodiumMgPer100g = d(l.sodiumMgPer100g),
            extraNutrientsPer100g = l.extraNutrientsPer100g.mapValues { it.value / factor },
            detectedBasisGrams = 100.0
        )
    }

    private fun fmtBasis(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

    private fun atwaterWith(label: ParsedNutritionLabel, name: String, value: Double): Double {
        val p = if (name == "protein") value else label.proteinPer100g ?: 0.0
        val c = if (name == "carbs") value else label.carbsPer100g ?: 0.0
        val f = if (name == "fat") value else label.fatPer100g ?: 0.0
        val fib = if (name == "fiber") value else label.fiberPer100g ?: 0.0
        return 4.0 * p + 4.0 * c + 9.0 * f + 2.0 * fib
    }
}
