package com.aftab234.yakitate.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FoodItemEntity::class,
        FoodItemFtsEntity::class,
        FoodLogEntity::class,
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        DailyGoalEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class YakitateDatabase : RoomDatabase() {
    abstract fun dao(): YakitateDao

    companion object {
        @Volatile
        private var instance: YakitateDatabase? = null

        fun getInstance(context: Context): YakitateDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    YakitateDatabase::class.java,
                    "yakitate.db"
                ).build().also { instance = it }
            }
        }
    }
}
