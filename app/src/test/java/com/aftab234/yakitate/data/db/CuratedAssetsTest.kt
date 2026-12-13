package com.aftab234.yakitate.data.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@Serializable
private data class TestFoodDto(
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
private data class TestRecipeIngredientDto(
    val name: String,
    val grams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0
)

@Serializable
private data class TestRecipeDto(
    val name: String,
    val servings: Double,
    val notes: String = "",
    val ingredients: List<TestRecipeIngredientDto>
)

class CuratedAssetsTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun resolveAsset(filename: String): File {
        val candidates = listOf(
            File("src/main/assets/$filename"),
            File("app/src/main/assets/$filename")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate asset $filename from ${File(".").absolutePath}")
    }

    @Test
    fun curatedFoodsIncludeIndianAndIndianItalianWithoutDuplicates() {
        val raw = resolveAsset("curated_foods.json").readText(Charsets.UTF_8)
        val foods = json.decodeFromString<List<TestFoodDto>>(raw)

        assertTrue("Expected at least 130 curated foods", foods.size >= 130)
        val names = foods.map { it.name.trim() }
        assertEquals("Duplicate food names found", names.size, names.toSet().size)

        foods.forEach { f ->
            assertTrue("Blank name", f.name.isNotBlank())
            assertTrue("Negative macros in ${f.name}", f.kcal >= 0 && f.protein >= 0 && f.carbs >= 0 && f.fat >= 0)
            assertTrue("Invalid servingG in ${f.name}", f.servingG > 0)
        }

        val indianCount = foods.count { it.brand == "Indian" }
        val fusionCount = foods.count { it.brand == "Indian-Italian" }
        assertTrue("Expected >= 40 Indian foods, got $indianCount", indianCount >= 40)
        assertTrue("Expected >= 10 Indian-Italian foods, got $fusionCount", fusionCount >= 10)
    }

    @Test
    fun curatedRecipesIncludeIndianAndIndianItalianWithValidIngredients() {
        val raw = resolveAsset("curated_recipes.json").readText(Charsets.UTF_8)
        val recipes = json.decodeFromString<List<TestRecipeDto>>(raw)

        assertTrue("Expected at least 12 starter recipes", recipes.size >= 12)
        val names = recipes.map { it.name.trim() }
        assertEquals("Duplicate recipe names found", names.size, names.toSet().size)

        val indianRecipes = recipes.count { it.notes.startsWith("[Indian]") }
        val fusionRecipes = recipes.count { it.notes.startsWith("[Indian-Italian]") }
        assertTrue("Expected >= 5 Indian recipes", indianRecipes >= 5)
        assertTrue("Expected >= 6 Indian-Italian recipes", fusionRecipes >= 6)

        recipes.forEach { r ->
            assertTrue("Recipe ${r.name} must have servings > 0", r.servings > 0)
            assertTrue("Recipe ${r.name} must have ingredients", r.ingredients.isNotEmpty())
            r.ingredients.forEach { ing ->
                assertTrue("Ingredient ${ing.name} grams must be > 0", ing.grams > 0)
                assertTrue("Ingredient ${ing.name} macros must be >= 0", ing.kcalPer100g >= 0)
            }
        }
    }
}
