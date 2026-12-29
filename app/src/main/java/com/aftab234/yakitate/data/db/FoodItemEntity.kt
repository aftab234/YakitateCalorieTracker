package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "food_items",
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["isVerifiedPantry"]),
        Index(value = ["source"])
    ]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val barcode: String? = null,
    val name: String,
    val brand: String = "",
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val sugarsPer100g: Double = 0.0,
    val saturatedFatPer100g: Double = 0.0,
    val saltPer100g: Double = 0.0,
    val sodiumMgPer100g: Double = 0.0,
    val extraNutrientsJson: String = "{}",
    val servingSizeGrams: Double = 100.0,
    val servingLabel: String = "100 g",
    val unit: String = "g",
    val source: String = "MANUAL", // CURATED, OFF_LIVE, OFF_BUNDLE, LABEL_OCR, MANUAL
    val isVerifiedPantry: Boolean = false,
    /** What it contains, as [com.aftab234.yakitate.domain.nutrition.FoodFlags] ids; blank = not known. */
    val tags: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)
