package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = FoodItemEntity::class)
@Entity(tableName = "food_items_fts")
data class FoodItemFtsEntity(
    val name: String,
    val brand: String
)
