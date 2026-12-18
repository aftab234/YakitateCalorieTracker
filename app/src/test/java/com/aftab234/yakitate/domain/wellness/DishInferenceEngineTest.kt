package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DishInferenceEngineTest {

    private val sampleCatalog = listOf(
        FoodItemEntity(
            name = "Odia Dalma",
            kcalPer100g = 90.0,
            proteinPer100g = 4.5,
            carbsPer100g = 12.0,
            fatPer100g = 2.5,
            fiberPer100g = 3.2,
            sodiumMgPer100g = 260.0,
            servingSizeGrams = 300.0
        ),
        FoodItemEntity(
            name = "Palak Paneer",
            kcalPer100g = 148.0,
            proteinPer100g = 8.4,
            carbsPer100g = 5.5,
            fatPer100g = 10.5,
            fiberPer100g = 2.4,
            sodiumMgPer100g = 340.0,
            servingSizeGrams = 250.0
        ),
        FoodItemEntity(
            name = "Besan Chilla",
            kcalPer100g = 192.0,
            proteinPer100g = 9.8,
            carbsPer100g = 23.0,
            fatPer100g = 6.5,
            fiberPer100g = 4.6,
            sodiumMgPer100g = 280.0,
            servingSizeGrams = 160.0
        )
    )

    @Test
    fun infersIndianDishesFromEnglishOrHindiSynonymsInOcrText() {
        val besanGuesses = DishInferenceEngine.inferFromIngredientText(
            rawText = "Ingredients: Chickpea flour (besan), onion, tomato, turmeric, salt",
            referenceFoods = sampleCatalog
        )
        assertTrue(besanGuesses.isNotEmpty())
        assertEquals("Besan Chilla", besanGuesses.first().dishName)
        assertTrue(besanGuesses.first().confidencePct >= 80)

        val palakGuesses = DishInferenceEngine.inferFromIngredientText(
            rawText = "spinaci, primo sale, cipolla, spezie",
            referenceFoods = sampleCatalog
        )
        assertTrue(palakGuesses.isNotEmpty())
        assertEquals("Palak Paneer", palakGuesses.first().dishName)
    }

    @Test
    fun infersCuratedDishFromFragmentedPlateAiItemsAndPreservesTotalWeight() {
        val fragmentedPlate = listOf(
            PlateEstimateItem("Yellow lentils cooked", 160.0, 110.0, 7.0, 18.0, 1.0),
            PlateEstimateItem("Steamed pumpkin pieces", 110.0, 30.0, 1.0, 6.0, 0.2),
            PlateEstimateItem("Boiled potato", 80.0, 86.0, 2.0, 19.0, 0.1)
        )
        val guesses = DishInferenceEngine.inferFromPlateItems(fragmentedPlate, sampleCatalog)
        assertTrue(guesses.isNotEmpty())
        assertEquals("Odia Dalma", guesses.first().dishName)
        assertEquals(350.0, guesses.first().suggestedGrams, 0.01)
        assertEquals(90.0, guesses.first().kcalPer100g, 0.01)
    }

    @Test
    fun skipsRedundantSuggestionWhenSinglePlateItemAlreadyNamedDish() {
        val alreadyNamed = listOf(
            PlateEstimateItem("Odia Dalma (cooked lentils pumpkin potato)", 300.0, 90.0, 4.5, 12.0, 2.5)
        )
        val guesses = DishInferenceEngine.inferFromPlateItems(alreadyNamed, sampleCatalog)
        assertTrue(guesses.none { it.dishName == "Odia Dalma" })
    }

    @Test
    fun infersUserCustomRecipeFromScannedIngredients() {
        val recipes = listOf(
            RecipeWithIngredients(
                recipe = RecipeEntity(id = 1, name = "Homemade Mushroom Pasta", servings = 2.0, totalCookedGrams = 400.0),
                ingredients = listOf(
                    RecipeIngredientEntity(recipeId = 1, ingredientName = "Penne Pasta", grams = 200.0, kcalPer100g = 350.0, proteinPer100g = 12.0, carbsPer100g = 70.0, fatPer100g = 1.5),
                    RecipeIngredientEntity(recipeId = 1, ingredientName = "Funghi Champignon", grams = 200.0, kcalPer100g = 22.0, proteinPer100g = 3.1, carbsPer100g = 3.3, fatPer100g = 0.3)
                )
            )
        )
        val guesses = DishInferenceEngine.inferFromIngredientText("pasta, funghi", emptyList(), recipes)
        assertTrue(guesses.any { it.dishName == "Homemade Mushroom Pasta" && it.cuisineTag == "Recipe" })
    }
}
