package com.aftab234.yakitate.data.db

import android.content.Context
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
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
    /** Typical values, estimated: the app marks built-in foods as estimates. */
    val sugars: Double? = null,
    val satFat: Double? = null,
    val sodiumMg: Double? = null,
    val servingG: Double = 100.0,
    val servingLabel: String = "100 g",
    val unit: String? = null,
    val source: String? = null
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

    /** A built-in food the user renamed: never re-add it under its old name. */
    fun rememberRenamedFood(oldName: String) = remember(PREF_RENAMED_FOODS, oldName)

    /** A recipe the user renamed: a built-in recipe of that name is never re-added. */
    fun rememberRenamedRecipe(oldName: String) = remember(PREF_RENAMED_RECIPES, oldName)

    private fun remember(key: String, name: String) {
        val names = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        if (names.add(name)) prefs.edit().putStringSet(key, names).apply()
    }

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

        val assetList = context.assets.list("")?.toSet().orEmpty()
        val raw = context.assets.open("curated_foods.json").bufferedReader().use { it.readText() }
        val curatedItems = json.decodeFromString<List<CuratedFoodDto>>(raw)
        val regionalItems = if (assetList.contains("regional_reference_foods.json")) {
            val regRaw = context.assets.open("regional_reference_foods.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<CuratedFoodDto>>(regRaw)
        } else {
            emptyList()
        }
        val items = curatedItems + regionalItems
        val existingNames = dao.getCuratedFoodNames().toHashSet()
        val renamedAway = prefs.getStringSet(PREF_RENAMED_FOODS, emptySet()).orEmpty()
        val now = System.currentTimeMillis()
        val missing = items
            .filter { it.name !in existingNames && it.name !in renamedAway }
            .distinctBy { it.name.lowercase() }
            .map { dto ->
                val resolvedUnit = dto.unit?.let { MeasurementUnit.normalize(it) }
                    ?: MeasurementUnit.inferFromLabelOrName(dto.servingLabel, dto.name)
                FoodItemEntity(
                    barcode = null,
                    name = dto.name,
                    brand = dto.brand,
                    kcalPer100g = dto.kcal,
                    proteinPer100g = dto.protein,
                    carbsPer100g = dto.carbs,
                    fatPer100g = dto.fat,
                    fiberPer100g = dto.fiber,
                    sugarsPer100g = dto.sugars ?: 0.0,
                    saturatedFatPer100g = dto.satFat ?: 0.0,
                    saltPer100g = NutrientCatalog.sodiumMgToSaltGrams(dto.sodiumMg ?: 0.0),
                    sodiumMgPer100g = dto.sodiumMg ?: 0.0,
                    extraNutrientsJson = dto.knownZerosJson(),
                    servingSizeGrams = dto.servingG,
                    servingLabel = dto.servingLabel,
                    unit = resolvedUnit,
                    source = dto.source?.takeIf { it.isNotBlank() } ?: "CURATED",
                    isVerifiedPantry = false,
                    updatedAtEpochMs = now
                )
            }
        if (missing.isNotEmpty()) {
            dao.insertFoodsIgnore(missing)
        }
        fillBuiltInNutrients(curatedItems)
    }

    /** v1.11.0 added sugars, saturated fat and sodium to the built-in foods: fill them in once where they're still empty. */
    private suspend fun fillBuiltInNutrients(items: List<CuratedFoodDto>) {
        if (prefs.getInt(PREF_NUTRIENTS_VERSION, 0) >= CURRENT_NUTRIENTS_VERSION) return
        dao.fillCuratedNutrients(
            items.filter { it.sugars != null && it.satFat != null && it.sodiumMg != null }.map { dto ->
                CuratedNutrients(
                    name = dto.name,
                    sugars = dto.sugars ?: 0.0,
                    saturatedFat = dto.satFat ?: 0.0,
                    sodiumMg = dto.sodiumMg ?: 0.0,
                    saltG = NutrientCatalog.sodiumMgToSaltGrams(dto.sodiumMg ?: 0.0),
                    knownZerosJson = dto.knownZerosJson()
                )
            }
        )
        prefs.edit().putInt(PREF_NUTRIENTS_VERSION, CURRENT_NUTRIENTS_VERSION).apply()
    }

    private fun CuratedFoodDto.knownZerosJson(): String = NutrientCatalog.encodeNutrientMap(
        NutrientKnowledge.withKnownZeros(emptyMap(), NutrientKnowledge.readAsZero(sugars, satFat, sodiumMg))
    )

    private suspend fun seedCuratedRecipes() {
        if (prefs.getInt(PREF_RECIPES_VERSION, 0) >= CURRENT_RECIPES_VERSION) return

        val assetList = context.assets.list("")?.toSet().orEmpty()
        if (!assetList.contains("curated_recipes.json")) return

        dao.deleteCuratedMensaRecipes()
        val raw = context.assets.open("curated_recipes.json").bufferedReader().use { it.readText() }
        val recipes = json.decodeFromString<List<CuratedRecipeDto>>(raw)
        val existingNames = dao.getAllRecipeNames().toHashSet()
        val renamedRecipes = prefs.getStringSet(PREF_RENAMED_RECIPES, emptySet()).orEmpty()
        val now = System.currentTimeMillis()

        recipes.forEachIndexed { idx, dto ->
            if (dto.name in existingNames || dto.name in renamedRecipes) return@forEachIndexed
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
        private const val PREF_RENAMED_FOODS = "renamed_curated_foods_v1"
        private const val PREF_RENAMED_RECIPES = "renamed_curated_recipes_v1"
        private const val CURRENT_RECIPES_VERSION = 6
        private const val PREF_NUTRIENTS_VERSION = "curated_nutrients_version"
        private const val CURRENT_NUTRIENTS_VERSION = 1
    }
}
