package com.aftab234.yakitate.data.remote

import com.aftab234.yakitate.data.db.FoodItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeUrlImporterTest {

    private val catalog = listOf(
        FoodItemEntity(
            id = 1,
            name = "Red Masoor Dal (dry)",
            brand = "Indian",
            kcalPer100g = 352.0,
            proteinPer100g = 24.6,
            carbsPer100g = 60.1,
            fatPer100g = 1.1,
            servingSizeGrams = 60.0
        ),
        FoodItemEntity(
            id = 2,
            name = "Passata di pomodoro",
            brand = "Dispensa Italia",
            kcalPer100g = 32.0,
            proteinPer100g = 1.6,
            carbsPer100g = 5.0,
            fatPer100g = 0.2,
            servingSizeGrams = 150.0
        )
    )

    @Test
    fun parseHtmlRecipeExtractsSchemaOrgJsonLdIngredients() {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "Recipe",
              "name": "Quick Masoor Dal",
              "recipeYield": "4 servings",
              "recipeIngredient": [
                "200g red masoor dal",
                "150g passata di pomodoro"
              ]
            }
            </script>
            </head><body></body></html>
        """.trimIndent()

        val draft = RecipeUrlImporter().parseHtmlRecipe(html, sourceUrl = "https://example.com/dal", catalog = catalog)
        assertEquals("Quick Masoor Dal", draft.title)
        assertEquals(4.0, draft.servings, 0.01)
        assertEquals(2, draft.ingredients.size)
        assertEquals("Red Masoor Dal (dry)", draft.ingredients[0].matchedFood?.name)
        assertEquals(200.0, draft.ingredients[0].grams, 0.01)
        assertEquals("Passata di pomodoro", draft.ingredients[1].matchedFood?.name)
        assertEquals(150.0, draft.ingredients[1].grams, 0.01)
        assertTrue(draft.notes.contains("example.com"))
    }
}
