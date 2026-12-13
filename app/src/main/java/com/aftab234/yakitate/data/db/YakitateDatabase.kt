package com.aftab234.yakitate.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FoodItemEntity::class,
        FoodItemFtsEntity::class,
        FoodLogEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        DailyGoalEntity::class,
        WaterLogEntity::class,
        WeightEntryEntity::class,
        FastingSessionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class YakitateDatabase : RoomDatabase() {
    abstract fun dao(): YakitateDao

    companion object {
        @Volatile
        private var instance: YakitateDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN sodiumMgPer100g REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_items ADD COLUMN extraNutrientsJson TEXT NOT NULL DEFAULT '{}'")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN sugars REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN saturatedFat REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN salt REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN sodiumMg REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN extraNutrientsJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN fiberTarget INTEGER NOT NULL DEFAULT 28")
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN waterTargetMl INTEGER NOT NULL DEFAULT 2000")
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN fastingTargetHours INTEGER NOT NULL DEFAULT 16")
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN targetWeightKg REAL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS water_logs (
                        dateIso TEXT NOT NULL PRIMARY KEY,
                        totalMl INTEGER NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weight_entries (
                        dateIso TEXT NOT NULL PRIMARY KEY,
                        weightKg REAL NOT NULL,
                        note TEXT NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS fasting_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        startEpochMs INTEGER NOT NULL,
                        endEpochMs INTEGER,
                        targetHours INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): YakitateDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    YakitateDatabase::class.java,
                    "yakitate.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
