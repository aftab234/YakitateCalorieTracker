package com.aftab234.yakitate.domain.ocr

import com.aftab234.yakitate.data.db.FoodItemEntity
import kotlin.math.abs

data class NutritionFieldDiff(
    val label: String,
    val dbValue: Double,
    val scannedValue: Double,
    val unit: String
)

object NutritionDiff {
    fun compute(existing: FoodItemEntity, scanned: ParsedNutritionLabel): List<NutritionFieldDiff> {
        val diffs = mutableListOf<NutritionFieldDiff>()

        fun check(label: String, dbVal: Double, newVal: Double?, unit: String, absThreshold: Double) {
            if (newVal == null) return
            val diff = abs(dbVal - newVal)
            val pct = if (dbVal > 0.0) diff / dbVal else if (newVal > 0.0) 1.0 else 0.0
            if (diff > absThreshold && pct > 0.05) {
                diffs.add(NutritionFieldDiff(label, dbVal, newVal, unit))
            }
        }

        check("Calories", existing.kcalPer100g, scanned.kcalPer100g, "kcal", 5.0)
        check("Protein", existing.proteinPer100g, scanned.proteinPer100g, "g", 1.0)
        check("Carbs", existing.carbsPer100g, scanned.carbsPer100g, "g", 1.0)
        check("Fat", existing.fatPer100g, scanned.fatPer100g, "g", 1.0)
        check("Fiber", existing.fiberPer100g, scanned.fiberPer100g, "g", 1.0)

        return diffs
    }
}
