package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MealSlot(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack"),
    BEVERAGES("Beverages")
}

@Entity(
    tableName = "food_logs",
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["foodItemId"])
    ]
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String, // yyyy-MM-dd
    val mealSlot: String, // MealSlot.name
    val foodItemId: Long? = null,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val sugars: Double = 0.0,
    val saturatedFat: Double = 0.0,
    val salt: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val extraNutrientsJson: String = "{}",
    val loggedAtEpochMs: Long = System.currentTimeMillis(),
    val entryOrigin: String = "PANTRY", // BARCODE, LABEL_OCR, PLATE_AI, PANTRY, RECIPE, QUICK_ADD
    val mealGroupId: String? = null,
    val mealGroupTitle: String? = null,
    val unit: String = "g",
    val servingSizeGrams: Double = 0.0
)
