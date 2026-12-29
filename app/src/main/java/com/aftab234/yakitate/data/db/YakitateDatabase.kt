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
        FastingSessionEntity::class,
        MealPresetEntity::class,
        MealPresetItemEntity::class,
        WorkoutLogEntity::class
    ],
    version = 8,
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meal_presets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        defaultMealSlot TEXT NOT NULL,
                        updatedAtEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS meal_preset_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        presetId INTEGER NOT NULL,
                        foodItemId INTEGER,
                        name TEXT NOT NULL,
                        grams REAL NOT NULL,
                        kcal REAL NOT NULL,
                        protein REAL NOT NULL,
                        carbs REAL NOT NULL,
                        fat REAL NOT NULL,
                        fiber REAL NOT NULL,
                        sugars REAL NOT NULL,
                        saturatedFat REAL NOT NULL,
                        salt REAL NOT NULL,
                        sodiumMg REAL NOT NULL,
                        extraNutrientsJson TEXT NOT NULL,
                        FOREIGN KEY(presetId) REFERENCES meal_presets(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_meal_preset_items_presetId ON meal_preset_items(presetId)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS workout_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        dateIso TEXT NOT NULL,
                        startEpochMs INTEGER NOT NULL,
                        workoutType TEXT NOT NULL,
                        durationMinutes REAL NOT NULL,
                        caloriesBurned REAL NOT NULL,
                        steps INTEGER NOT NULL,
                        distanceKm REAL NOT NULL,
                        source TEXT NOT NULL,
                        externalKey TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_workout_logs_dateIso ON workout_logs(dateIso)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_workout_logs_externalKey ON workout_logs(externalKey)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN activeBurnTargetKcal INTEGER NOT NULL DEFAULT 400")
                db.execSQL("ALTER TABLE daily_goals ADD COLUMN dailyStepsTarget INTEGER NOT NULL DEFAULT 8000")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN mealGroupId TEXT")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN mealGroupTitle TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN unit TEXT NOT NULL DEFAULT 'g'")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN unit TEXT NOT NULL DEFAULT 'g'")
                db.execSQL("ALTER TABLE food_logs ADD COLUMN servingSizeGrams REAL NOT NULL DEFAULT 0.0")
                db.execSQL("UPDATE food_items SET unit = 'ml' WHERE LOWER(servingLabel) LIKE '%ml%'")
                db.execSQL("UPDATE food_logs SET unit = 'ml' WHERE entryOrigin LIKE 'COFFEE:%'")
            }
        }

        fun getInstance(context: Context): YakitateDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    YakitateDatabase::class.java,
                    "yakitate.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
