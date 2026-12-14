package com.aftab234.yakitate.data.db

import androidx.room.Entity
import androidx.room.Index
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

@Entity(
    tableName = "workout_logs",
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["externalKey"], unique = true)
    ]
)
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val startEpochMs: Long,
    val workoutType: String,
    val durationMinutes: Double,
    val caloriesBurned: Double,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val source: String = "MANUAL", // MANUAL, EXTERNAL_IMPORT, HEALTH_CONNECT
    val externalKey: String
)
