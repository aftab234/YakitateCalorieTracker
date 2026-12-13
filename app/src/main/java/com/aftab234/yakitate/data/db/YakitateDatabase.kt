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
        DailyGoalEntity::class
    ],
    version = 2,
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

        fun getInstance(context: Context): YakitateDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    YakitateDatabase::class.java,
                    "yakitate.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
