package com.aftab234.yakitate.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "meal_presets")
data class MealPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val defaultMealSlot: String = MealSlot.LUNCH.name,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meal_preset_items",
    foreignKeys = [
        ForeignKey(
            entity = MealPresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["presetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("presetId")]
)
data class MealPresetItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val presetId: Long = 0,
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
    val extraNutrientsJson: String = "{}"
)

data class MealPresetWithItems(
    @Embedded val preset: MealPresetEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "presetId"
    )
    val items: List<MealPresetItemEntity>
) {
    val totalKcal: Double get() = items.sumOf { it.kcal }
    val totalProtein: Double get() = items.sumOf { it.protein }
    val totalCarbs: Double get() = items.sumOf { it.carbs }
    val totalFat: Double get() = items.sumOf { it.fat }
    val totalFiber: Double get() = items.sumOf { it.fiber }
}
