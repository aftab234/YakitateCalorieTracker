package com.aftab234.yakitate.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SourceCount(
    val source: String,
    val total: Int
)

data class CuratedNutrients(
    val name: String,
    val sugars: Double,
    val saturatedFat: Double,
    val sodiumMg: Double,
    val saltG: Double,
    val knownZerosJson: String
)

@Dao
interface YakitateDao {
    @Query("SELECT * FROM food_items WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE id = :id LIMIT 1")
    suspend fun findFoodById(id: Long): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE name = :name LIMIT 1")
    suspend fun findFoodByName(name: String): FoodItemEntity?

    @Query(
        """
        SELECT food_items.* FROM food_items
        JOIN food_items_fts ON food_items.id = food_items_fts.rowid
        WHERE food_items_fts MATCH :ftsQuery
        ORDER BY food_items.isVerifiedPantry DESC, food_items.updatedAtEpochMs DESC
        LIMIT 80
        """
    )
    fun searchFoodsFts(ftsQuery: String): Flow<List<FoodItemEntity>>

    @Query(
        """
        SELECT * FROM food_items
        WHERE (:verifiedOnly = 0 OR isVerifiedPantry = 1)
        ORDER BY isVerifiedPantry DESC, updatedAtEpochMs DESC, name ASC
        LIMIT 800
        """
    )
    fun observeFoods(verifiedOnly: Boolean): Flow<List<FoodItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFood(item: FoodItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFoodsIgnore(items: List<FoodItemEntity>)

    @Query("UPDATE food_items SET name = :newName, servingLabel = :newServingLabel WHERE name = :oldName AND source = 'CURATED'")
    suspend fun renameCuratedFood(oldName: String, newName: String, newServingLabel: String)

    /** Only a built-in food nobody has given sugars, saturated fat, salt or other nutrients yet. */
    @Query(
        """
        UPDATE food_items SET sugarsPer100g = :sugars, saturatedFatPer100g = :saturatedFat,
            sodiumMgPer100g = :sodiumMg, saltPer100g = :saltG, extraNutrientsJson = :knownZerosJson
        WHERE name = :name AND source = 'CURATED' AND sugarsPer100g = 0 AND saturatedFatPer100g = 0
            AND sodiumMgPer100g = 0 AND saltPer100g = 0 AND extraNutrientsJson = '{}'
        """
    )
    suspend fun fillCuratedNutrients(
        name: String, sugars: Double, saturatedFat: Double, sodiumMg: Double, saltG: Double, knownZerosJson: String
    )

    @Transaction
    suspend fun fillCuratedNutrients(foods: List<CuratedNutrients>) {
        foods.forEach { fillCuratedNutrients(it.name, it.sugars, it.saturatedFat, it.sodiumMg, it.saltG, it.knownZerosJson) }
    }

    @Query("UPDATE recipe_ingredients SET ingredientName = :newName WHERE ingredientName = :oldName")
    suspend fun renameRecipeIngredient(oldName: String, newName: String)

    @Query("UPDATE recipes SET name = :newName WHERE name = :oldName")
    suspend fun renameRecipe(oldName: String, newName: String)

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countAllFoods(): Int

    @Query("UPDATE food_items SET tags = :tags, updatedAtEpochMs = :now WHERE id = :foodId")
    suspend fun setFoodTags(foodId: Long, tags: String, now: Long)

    @Query("UPDATE food_items SET tags = :tags WHERE name = :name AND tags = ''")
    suspend fun fillMissingFoodTags(name: String, tags: String)

    @Query("SELECT name FROM food_items WHERE source IN ('CURATED', 'ITALY_REF', 'INDIA_REF')")
    suspend fun getCuratedFoodNames(): List<String>

    @Query("SELECT name FROM food_items")
    suspend fun getAllFoodNames(): List<String>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun countRecipes(): Int

    @Query("SELECT name FROM recipes")
    suspend fun getAllRecipeNames(): List<String>

    @Query("SELECT COUNT(*) FROM food_items WHERE isVerifiedPantry = 1")
    fun observeVerifiedCount(): Flow<Int>

    @Query("SELECT source, COUNT(*) as total FROM food_items GROUP BY source")
    fun observeSourceCounts(): Flow<List<SourceCount>>

    @Delete
    suspend fun deleteFood(item: FoodItemEntity)

    @Query("SELECT * FROM food_items WHERE brand LIKE 'Bologna Canteens%' ORDER BY name ASC")
    fun observeMensaFoods(): Flow<List<FoodItemEntity>>

    @Query("DELETE FROM recipes WHERE notes LIKE '[Bologna Canteens]%'")
    suspend fun deleteCuratedMensaRecipes()

    @Query("SELECT * FROM food_logs ORDER BY loggedAtEpochMs DESC LIMIT 500")
    fun observeRecentLogsForHistory(): Flow<List<FoodLogEntity>>

    // Food Logs
    @Query("SELECT * FROM food_logs WHERE dateIso = :dateIso ORDER BY loggedAtEpochMs DESC")
    fun observeLogsForDate(dateIso: String): Flow<List<FoodLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: FoodLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<FoodLogEntity>)

    @Query("SELECT entryOrigin FROM food_logs WHERE entryOrigin LIKE 'EXTERNAL_CSV:%' OR entryOrigin LIKE 'BITEPAL:%'")
    suspend fun getBitePalEntryOrigins(): List<String>

    @Update
    suspend fun updateLog(log: FoodLogEntity)

    @Update
    suspend fun updateLogs(logs: List<FoodLogEntity>)

    @Query("SELECT COUNT(*) FROM food_logs WHERE name = :name")
    suspend fun countLogsNamed(name: String): Int

    @Query("UPDATE food_logs SET name = :newName WHERE name = :oldName")
    suspend fun renameLogsNamed(oldName: String, newName: String): Int

    @Query("SELECT COUNT(*) FROM food_logs WHERE foodItemId = :foodId AND name = :loggedName")
    suspend fun countLogsOfFood(foodId: Long, loggedName: String): Int

    @Query("UPDATE food_logs SET name = :newName WHERE foodItemId = :foodId AND name = :oldName")
    suspend fun renameLogsOfFood(foodId: Long, oldName: String, newName: String): Int

    @Query("SELECT * FROM food_logs WHERE entryOrigin = 'RECIPE'")
    suspend fun getRecipeLogs(): List<FoodLogEntity>

    @Query("UPDATE recipes SET name = :newName, updatedAtEpochMs = :now WHERE id = :id")
    suspend fun renameRecipeById(id: Long, newName: String, now: Long)

    @Delete
    suspend fun deleteLog(log: FoodLogEntity)

    @Delete
    suspend fun deleteLogs(logs: List<FoodLogEntity>)

    // Recipes
    @Transaction
    @Query("SELECT * FROM recipes ORDER BY updatedAtEpochMs DESC")
    fun observeRecipesWithIngredients(): Flow<List<RecipeWithIngredients>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: RecipeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: Long)

    @Delete
    suspend fun deleteRecipe(recipe: RecipeEntity)

    @Transaction
    suspend fun saveRecipeWithIngredients(
        recipe: RecipeEntity,
        ingredients: List<RecipeIngredientEntity>
    ): Long {
        val recipeId = insertRecipe(recipe)
        deleteIngredientsForRecipe(recipeId)
        insertRecipeIngredients(ingredients.map { it.copy(recipeId = recipeId) })
        return recipeId
    }

    // Daily Goals
    @Query("SELECT * FROM daily_goals WHERE id = 1")
    fun observeDailyGoal(): Flow<DailyGoalEntity?>

    @Query("SELECT * FROM daily_goals WHERE id = 1")
    suspend fun getDailyGoalSnapshot(): DailyGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyGoal(goal: DailyGoalEntity)

    // Calendar, Insights & Export Snapshots
    @Query(
        """
        SELECT dateIso,
               SUM(kcal) AS totalKcal,
               SUM(protein) AS totalProtein,
               SUM(carbs) AS totalCarbs,
               SUM(fat) AS totalFat,
               SUM(fiber) AS totalFiber,
               SUM(CASE WHEN sodiumMg > 0 THEN sodiumMg ELSE salt * 400.0 END) AS totalSodiumMg,
               COUNT(*) AS mealCount
        FROM food_logs
        WHERE dateIso BETWEEN :startDateIso AND :endDateIso
        GROUP BY dateIso
        ORDER BY dateIso ASC
        """
    )
    fun observeDailySummaries(startDateIso: String, endDateIso: String): Flow<List<DailySummaryRow>>

    @Query("SELECT DISTINCT dateIso FROM food_logs ORDER BY dateIso DESC")
    fun observeAllLoggedDates(): Flow<List<String>>

    @Query("SELECT DISTINCT dateIso FROM food_logs ORDER BY dateIso DESC")
    suspend fun getAllLoggedDatesSnapshot(): List<String>

    @Query("SELECT * FROM food_logs ORDER BY dateIso DESC, loggedAtEpochMs DESC")
    suspend fun getAllLogs(): List<FoodLogEntity>

    @Query("SELECT * FROM food_items WHERE isVerifiedPantry = 1 OR source != 'CURATED' OR tags != '' ORDER BY name ASC")
    suspend fun getAllUserFoods(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items ORDER BY isVerifiedPantry DESC, name ASC")
    suspend fun getAllFoodsSnapshot(): List<FoodItemEntity>

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY name ASC")
    suspend fun getAllRecipesWithIngredientsSnapshot(): List<RecipeWithIngredients>

    // Hydration / Water Tracking
    @Query("SELECT * FROM water_logs WHERE dateIso = :dateIso LIMIT 1")
    fun observeWaterForDate(dateIso: String): Flow<WaterLogEntity?>

    @Query("SELECT * FROM water_logs WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getWaterForDate(dateIso: String): WaterLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWaterLog(entry: WaterLogEntity)

    @Query("SELECT * FROM water_logs ORDER BY dateIso DESC")
    suspend fun getAllWaterLogs(): List<WaterLogEntity>

    // Weight Tracking
    @Query("SELECT * FROM weight_entries ORDER BY dateIso DESC")
    fun observeWeightEntries(): Flow<List<WeightEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeightEntry(entry: WeightEntryEntity)

    @Delete
    suspend fun deleteWeightEntry(entry: WeightEntryEntity)

    @Query("SELECT * FROM weight_entries ORDER BY dateIso DESC")
    suspend fun getAllWeightEntries(): List<WeightEntryEntity>

    // Intermittent Fasting Sessions
    @Query("SELECT * FROM fasting_sessions WHERE endEpochMs IS NULL ORDER BY startEpochMs DESC LIMIT 1")
    fun observeActiveFast(): Flow<FastingSessionEntity?>

    @Query("SELECT * FROM fasting_sessions ORDER BY startEpochMs DESC LIMIT 20")
    fun observeRecentFasts(): Flow<List<FastingSessionEntity>>

    @Query("SELECT * FROM fasting_sessions WHERE endEpochMs IS NULL ORDER BY startEpochMs DESC LIMIT 1")
    suspend fun getActiveFastSnapshot(): FastingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFast(session: FastingSessionEntity): Long

    @Update
    suspend fun updateFast(session: FastingSessionEntity)

    // Saved Meal Presets & Analytics Snapshots
    @Transaction
    @Query("SELECT * FROM meal_presets ORDER BY updatedAtEpochMs DESC")
    fun observeMealPresetsWithItems(): Flow<List<MealPresetWithItems>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPreset(preset: MealPresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPresetItems(items: List<MealPresetItemEntity>)

    @Query("DELETE FROM meal_preset_items WHERE presetId = :presetId")
    suspend fun deletePresetItems(presetId: Long)

    @Delete
    suspend fun deleteMealPreset(preset: MealPresetEntity)

    @Transaction
    suspend fun saveMealPresetWithItems(
        preset: MealPresetEntity,
        items: List<MealPresetItemEntity>
    ): Long {
        val presetId = insertMealPreset(preset)
        deletePresetItems(presetId)
        insertMealPresetItems(items.map { it.copy(presetId = presetId) })
        return presetId
    }

    @Query("SELECT * FROM food_logs WHERE dateIso = :dateIso ORDER BY loggedAtEpochMs DESC")
    suspend fun getLogsForDateSnapshot(dateIso: String): List<FoodLogEntity>

    @Query("SELECT * FROM food_logs WHERE dateIso BETWEEN :startDateIso AND :endDateIso ORDER BY dateIso DESC, loggedAtEpochMs DESC")
    fun observeLogsInRange(startDateIso: String, endDateIso: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs WHERE dateIso BETWEEN :startDateIso AND :endDateIso ORDER BY dateIso DESC, loggedAtEpochMs DESC")
    suspend fun getLogsInRangeSnapshot(startDateIso: String, endDateIso: String): List<FoodLogEntity>

    // Workouts & Activity
    @Query("SELECT * FROM workout_logs WHERE dateIso = :dateIso ORDER BY startEpochMs DESC")
    fun observeWorkoutsForDate(dateIso: String): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs WHERE dateIso = :dateIso ORDER BY startEpochMs DESC")
    suspend fun getWorkoutsForDateSnapshot(dateIso: String): List<WorkoutLogEntity>

    @Query("SELECT * FROM workout_logs ORDER BY startEpochMs DESC LIMIT :limit")
    fun observeRecentWorkouts(limit: Int = 100): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs ORDER BY startEpochMs DESC")
    suspend fun getAllWorkouts(): List<WorkoutLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(entry: WorkoutLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkouts(entries: List<WorkoutLogEntity>)

    @Delete
    suspend fun deleteWorkout(entry: WorkoutLogEntity)
}
