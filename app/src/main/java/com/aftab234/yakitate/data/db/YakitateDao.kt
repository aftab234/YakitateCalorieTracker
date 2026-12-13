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

@Dao
interface YakitateDao {
    @Query("SELECT * FROM food_items WHERE barcode = :barcode LIMIT 1")
    suspend fun findByBarcode(barcode: String): FoodItemEntity?

    @Query("SELECT * FROM food_items WHERE id = :id LIMIT 1")
    suspend fun findFoodById(id: Long): FoodItemEntity?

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

    @Query("UPDATE recipe_ingredients SET ingredientName = :newName WHERE ingredientName = :oldName")
    suspend fun renameRecipeIngredient(oldName: String, newName: String)

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countAllFoods(): Int

    @Query("SELECT name FROM food_items WHERE source = 'CURATED'")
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

    @Delete
    suspend fun deleteLog(log: FoodLogEntity)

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyGoal(goal: DailyGoalEntity)
}
