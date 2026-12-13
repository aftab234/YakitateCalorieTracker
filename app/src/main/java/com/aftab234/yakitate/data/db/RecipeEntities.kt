package com.aftab234.yakitate.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servings: Double = 1.0,
    val totalCookedGrams: Double = 0.0,
    val notes: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["recipeId"])]
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodItemId: Long? = null,
    val ingredientName: String,
    val grams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0
)

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId"
    )
    val ingredients: List<RecipeIngredientEntity>
) {
    val totalGrams: Double
        get() = if (recipe.totalCookedGrams > 0.0) recipe.totalCookedGrams else ingredients.sumOf { it.grams }.coerceAtLeast(1.0)
    val totalKcal: Double get() = ingredients.sumOf { it.kcalPer100g * it.grams / 100.0 }
    val totalProtein: Double get() = ingredients.sumOf { it.proteinPer100g * it.grams / 100.0 }
    val totalCarbs: Double get() = ingredients.sumOf { it.carbsPer100g * it.grams / 100.0 }
    val totalFat: Double get() = ingredients.sumOf { it.fatPer100g * it.grams / 100.0 }
    val totalFiber: Double get() = ingredients.sumOf { it.fiberPer100g * it.grams / 100.0 }
}
