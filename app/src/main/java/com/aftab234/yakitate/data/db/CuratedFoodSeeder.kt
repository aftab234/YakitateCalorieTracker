package com.aftab234.yakitate.data.db

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class CuratedFoodDto(
    val name: String,
    val brand: String = "",
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val servingG: Double = 100.0,
    val servingLabel: String = "100 g"
)

@Serializable
private data class CuratedRecipeIngredientDto(
    val name: String,
    val grams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0
)

@Serializable
private data class CuratedRecipeDto(
    val name: String,
    val servings: Double = 1.0,
    val notes: String = "",
    val ingredients: List<CuratedRecipeIngredientDto> = emptyList()
)

class CuratedFoodSeeder(
    private val context: Context,
    private val dao: YakitateDao
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context.getSharedPreferences("yakitate_seed_prefs", Context.MODE_PRIVATE)

    suspend fun seedIfEmpty() = withContext(Dispatchers.IO) {
        seedCuratedFoods()
        seedCuratedRecipes()
    }

    private suspend fun seedCuratedFoods() {
        dao.renameCuratedFood(
            oldName = "Pane integrale in panino (Mensa UniBo)",
            newName = "Pane integrale (Mensa UniBo)",
            newServingLabel = "1 porzione (60 g)"
        )
        dao.renameCuratedFood(
            oldName = "Pane bianco in panino (Mensa UniBo)",
            newName = "Pane bianco (Mensa UniBo)",
            newServingLabel = "1 porzione (60 g)"
        )
        dao.renameRecipeIngredient(
            oldName = "Pane integrale in panino (Mensa UniBo)",
            newName = "Pane integrale (Mensa UniBo)"
        )
        dao.renameRecipeIngredient(
            oldName = "Pane bianco in panino (Mensa UniBo)",
            newName = "Pane bianco (Mensa UniBo)"
        )

        val cornettoToBriocheRenames = listOf(
            Triple("Cornetto vuoto", "Cornetto / Brioche Vuota", "1 cornetto / brioche (60 g)"),
            Triple("Cornetto alla Crema / Cioccolato (Italian Bar)", "Cornetto / Brioche alla Crema / Cioccolato (Italian Bar)", "1 cornetto / brioche (75 g)"),
            Triple("Cornetto al Pistacchio (Italian Bar)", "Cornetto / Brioche al Pistacchio (Italian Bar)", "1 cornetto / brioche (80 g)"),
            Triple("Cornetto Integrale al Miele (Bar / Forno)", "Cornetto / Brioche Integrale al Miele (Bar / Forno)", "1 cornetto / brioche (65 g)"),
            Triple("Cornetto all'Albicocca / Marmellata (Bar / Lidl / In's)", "Cornetto / Brioche all'Albicocca / Marmellata (Bar / Lidl / In's)", "1 cornetto / brioche (75 g)"),
            Triple("Cornetto Vegano ai Frutti di Bosco (Bar / Forno)", "Cornetto / Brioche Vegana ai Frutti di Bosco (Bar / Forno)", "1 cornetto / brioche (75 g)")
        )
        cornettoToBriocheRenames.forEach { (oldName, newName, newServingLabel) ->
            dao.renameCuratedFood(oldName = oldName, newName = newName, newServingLabel = newServingLabel)
            dao.renameRecipeIngredient(oldName = oldName, newName = newName)
        }
        dao.renameRecipe(
            oldName = "Bologna Bar Breakfast (Cappuccino & Cornetto)",
            newName = "Bologna Bar Breakfast (Cappuccino & Cornetto / Brioche)"
        )

        val raw = context.assets.open("curated_foods.json").bufferedReader().use { it.readText() }
        val items = json.decodeFromString<List<CuratedFoodDto>>(raw)
        val existingNames = dao.getCuratedFoodNames().toHashSet()
        val now = System.currentTimeMillis()
        val missing = items
            .filter { it.name !in existingNames }
            .map { dto ->
                FoodItemEntity(
                    barcode = null,
                    name = dto.name,
                    brand = dto.brand,
                    kcalPer100g = dto.kcal,
                    proteinPer100g = dto.protein,
                    carbsPer100g = dto.carbs,
                    fatPer100g = dto.fat,
                    fiberPer100g = dto.fiber,
                    servingSizeGrams = dto.servingG,
                    servingLabel = dto.servingLabel,
                    source = "CURATED",
                    isVerifiedPantry = false,
                    updatedAtEpochMs = now
                )
            }
        if (missing.isNotEmpty()) {
            dao.insertFoodsIgnore(missing)
        }
    }

    private suspend fun seedCuratedRecipes() {
        if (prefs.getInt(PREF_RECIPES_VERSION, 0) >= CURRENT_RECIPES_VERSION) return

        val assetList = context.assets.list("")?.toSet().orEmpty()
        if (!assetList.contains("curated_recipes.json")) return

        dao.deleteCuratedMensaRecipes()
        val raw = context.assets.open("curated_recipes.json").bufferedReader().use { it.readText() }
        val recipes = json.decodeFromString<List<CuratedRecipeDto>>(raw)
        val existingNames = dao.getAllRecipeNames().toHashSet()
        val now = System.currentTimeMillis()

        recipes.forEachIndexed { idx, dto ->
            if (dto.name in existingNames) return@forEachIndexed
            val totalGrams = dto.ingredients.sumOf { it.grams }
            val entity = RecipeEntity(
                name = dto.name,
                servings = dto.servings.coerceAtLeast(1.0),
                totalCookedGrams = totalGrams,
                notes = dto.notes,
                updatedAtEpochMs = now - idx
            )
            val ingredients = dto.ingredients.map { ing ->
                RecipeIngredientEntity(
                    recipeId = 0L,
                    foodItemId = null,
                    ingredientName = ing.name,
                    grams = ing.grams,
                    kcalPer100g = ing.kcalPer100g,
                    proteinPer100g = ing.proteinPer100g,
                    carbsPer100g = ing.carbsPer100g,
                    fatPer100g = ing.fatPer100g,
                    fiberPer100g = ing.fiberPer100g
                )
            }
            dao.saveRecipeWithIngredients(entity, ingredients)
        }
        prefs.edit().putInt(PREF_RECIPES_VERSION, CURRENT_RECIPES_VERSION).apply()
    }

    companion object {
        private const val PREF_RECIPES_VERSION = "curated_recipes_seed_version"
        private const val CURRENT_RECIPES_VERSION = 6
    }
}
