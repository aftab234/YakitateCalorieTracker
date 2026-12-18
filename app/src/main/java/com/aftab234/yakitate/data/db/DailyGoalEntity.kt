package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_goals")
data class DailyGoalEntity(
    @PrimaryKey val id: Int = 1,
    val kcalTarget: Int = 2000,
    val proteinTarget: Int = 140,
    val carbsTarget: Int = 220,
    val fatTarget: Int = 65,
    val fiberTarget: Int = 28,
    val waterTargetMl: Int = 2000,
    val fastingTargetHours: Int = 16,
    val targetWeightKg: Double? = null,
    val activeBurnTargetKcal: Int = 400,
    val dailyStepsTarget: Int = 8000
)
