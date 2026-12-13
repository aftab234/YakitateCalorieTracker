package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_goals")
data class DailyGoalEntity(
    @PrimaryKey val id: Int = 1,
    val kcalTarget: Int = 2000,
    val proteinTarget: Int = 140,
    val carbsTarget: Int = 220,
    val fatTarget: Int = 65
)
