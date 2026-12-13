package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey val dateIso: String,
    val totalMl: Int = 0,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "weight_entries")
data class WeightEntryEntity(
    @PrimaryKey val dateIso: String,
    val weightKg: Double,
    val note: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "fasting_sessions")
data class FastingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochMs: Long,
    val endEpochMs: Long? = null,
    val targetHours: Int = 16
)

data class DailySummaryRow(
    val dateIso: String,
    val totalKcal: Double,
    val totalProtein: Double,
    val totalCarbs: Double,
    val totalFat: Double,
    val totalFiber: Double,
    val totalSodiumMg: Double,
    val mealCount: Int
)
