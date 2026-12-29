package com.aftab234.yakitate.data.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

        assertTrue("Expected at least 458 curated foods", foods.size >= 458)
        val names = foods.map { it.name.trim() }
        assertEquals("Duplicate food names found", names.size, names.toSet().size)

        foods.forEach { f ->
            assertTrue("Blank name", f.name.isNotBlank())
            assertTrue("Negative macros in ${f.name}", f.kcal >= 0 && f.protein >= 0 && f.carbs >= 0 && f.fat >= 0)
            assertTrue("Invalid servingG in ${f.name}", f.servingG > 0)
        }

        val indianCount = foods.count { it.brand == "Indian" }
        val odiaCount = foods.count { it.brand == "Odia" }
        val bengaliCount = foods.count { it.brand == "Bengali" }
        val bihariCount = foods.count { it.brand == "Bihari" }
        val northIndianCount = foods.count { it.brand == "North Indian" }
        val fusionCount = foods.count { it.brand == "Indian-Italian" }
        val bolognaCount = foods.count { it.brand == "Bologna" }
        val bolognaDrinksCount = foods.count { it.brand == "Bologna Drinks" }
        val middleEasternCount = foods.count { it.brand == "Middle Eastern" }
        val greekCount = foods.count { it.brand == "Greek" }
        val asianCount = foods.count { it.brand == "Asian Bologna" }
        val canteenPrimiCount = foods.count { it.brand == "Bologna Canteens • Primi Piatti" }
        val canteenSecondiCount = foods.count { it.brand == "Bologna Canteens • Secondi Piatti" }
        val canteenContorniCount = foods.count { it.brand == "Bologna Canteens • Contorni" }
        val canteenExtraCount = foods.count { it.brand == "Bologna Canteens • Extra" }
        val bakeryBreadsCount = foods.count { it.brand == "Bakery • Breads & Rolls" }
        val bakerySavoryCount = foods.count { it.brand == "Bakery • Savory Forno & Bar" }
        val bakerySweetCount = foods.count { it.brand == "Bakery • Sweet Pastries & Cafe" }
        assertTrue("Expected >= 40 Indian foods, got $indianCount", indianCount >= 40)
        assertTrue("Expected >= 18 Odia foods, got $odiaCount", odiaCount >= 18)
        assertTrue("Expected >= 15 Bengali foods, got $bengaliCount", bengaliCount >= 15)
        assertTrue("Expected >= 14 Bihari foods, got $bihariCount", bihariCount >= 14)
        assertTrue("Expected >= 15 North Indian foods, got $northIndianCount", northIndianCount >= 15)
        assertTrue("Expected >= 10 Indian-Italian foods, got $fusionCount", fusionCount >= 10)
        assertTrue("Expected >= 25 Bologna foods, got $bolognaCount", bolognaCount >= 25)
        assertTrue("Expected >= 18 Bologna drinks, got $bolognaDrinksCount", bolognaDrinksCount >= 18)
        assertTrue("Expected >= 15 Middle Eastern foods, got $middleEasternCount", middleEasternCount >= 15)
        assertTrue("Expected >= 8 Greek foods, got $greekCount", greekCount >= 8)
        assertTrue("Expected >= 18 Asian Bologna foods, got $asianCount", asianCount >= 18)
        assertTrue("Expected >= 23 UniBo Canteen primi, got $canteenPrimiCount", canteenPrimiCount >= 23)
        assertTrue("Expected >= 30 UniBo Canteen secondi, got $canteenSecondiCount", canteenSecondiCount >= 30)
        assertTrue("Expected >= 26 UniBo Canteen contorni, got $canteenContorniCount", canteenContorniCount >= 26)
        assertTrue("Expected >= 4 UniBo Canteen extra items, got $canteenExtraCount", canteenExtraCount >= 4)
        assertTrue("Expected >= 14 Bakery breads & rolls, got $bakeryBreadsCount", bakeryBreadsCount >= 14)
        assertTrue("Expected >= 12 Bakery savory items, got $bakerySavoryCount", bakerySavoryCount >= 12)
        assertTrue("Expected >= 29 Bakery sweet pastries, got $bakerySweetCount", bakerySweetCount >= 29)

        val lowerNames = names.map { it.lowercase() }
        assertTrue("Unexpected 'in panino' naming in foods", lowerNames.none { it.contains("in panino") })
        assertTrue("Missing Chitou Pitha", lowerNames.any { it.contains("chitou pitha") })
        assertTrue("Missing Chakuli Pitha", lowerNames.any { it.contains("chakuli pitha") })
        assertTrue("Missing Besan Chilla", lowerNames.any { it.contains("besan chilla") })
        assertTrue("Missing Moong Dal Chilla", lowerNames.any { it.contains("moong dal chilla") })
        assertTrue("Missing Litti", lowerNames.any { it.contains("litti") })
        assertTrue("Missing Tortellini", lowerNames.any { it.contains("tortellini") })
        assertTrue("Missing Tigella", lowerNames.any { it.contains("tigella") })
        assertTrue("Missing Matcha", lowerNames.any { it.contains("matcha") })
        assertTrue("Missing Kebab", lowerNames.any { it.contains("kebab") })
        assertTrue("Missing Shawarma", lowerNames.any { it.contains("shawarma") })
        assertTrue("Missing Gyros", lowerNames.any { it.contains("gyros") })
        assertTrue("Missing Bao", lowerNames.any { it.contains("bao") })
        assertTrue("Missing Sformato legumi", lowerNames.any { it.contains("sformato legumi") })
        assertTrue("Missing Feta al forno", lowerNames.any { it.contains("feta al forno") })
        assertTrue("Missing Trota alla mugnaia", lowerNames.any { it.contains("trota alla mugnaia") })
        assertTrue("Missing Misto legumi", lowerNames.any { it.contains("misto legumi") })
        assertTrue("Missing Carote al sesamo", lowerNames.any { it.contains("carote al sesamo") })
        assertTrue("Missing Yogurt Vipiteno", lowerNames.any { it.contains("vipiteno") })
        assertTrue("Missing Brezel", lowerNames.any { it.contains("brezel") })
        assertTrue("Missing Pain au chocolat", lowerNames.any { it.contains("pain au chocolat") })
        assertTrue("Missing Bombolone", lowerNames.any { it.contains("bombolone") })
        assertTrue("Missing Treccia Noci Pecan", lowerNames.any { it.contains("treccia noci pecan") })
        assertTrue("Missing Pastel de Nata", lowerNames.any { it.contains("pastel de nata") })
        assertTrue("Missing Raviola Bolognese", lowerNames.any { it.contains("raviola bolognese") })
        assertTrue("Missing Bauli Cornetto", lowerNames.any { it.contains("bauli") })
        assertTrue("Missing Honey Cheerios", lowerNames.any { it.contains("cheerios") })
        assertTrue("Missing Perugina Chocolate", lowerNames.any { it.contains("perugina") })
        assertTrue("Missing Indomie", lowerNames.any { it.contains("indomie") })
        assertTrue("Missing Isabgol", lowerNames.any { it.contains("isabgol") })
        assertTrue("Missing Mango Fresco", lowerNames.contains("mango fresco"))
        assertTrue("Missing Pane integrale (Mensa UniBo)", lowerNames.contains("pane integrale (mensa unibo)"))
        assertTrue("Missing Pane bianco (Mensa UniBo)", lowerNames.contains("pane bianco (mensa unibo)"))
    }

    @Test
    fun curatedRecipesIncludeIndianAndIndianItalianWithValidIngredients() {
        val raw = resolveAsset("curated_recipes.json").readText(Charsets.UTF_8)
        val recipes = json.decodeFromString<List<TestRecipeDto>>(raw)

        assertTrue("Expected at least 29 starter recipes", recipes.size >= 29)
        val names = recipes.map { it.name.trim() }
        assertEquals("Duplicate recipe names found", names.size, names.toSet().size)

        val bolognaRecipes = recipes.count { it.notes.startsWith("[Bologna]") }
        val bolognaCanteenRecipes = recipes.count { it.notes.startsWith("[Bologna Canteens]") }
        val indianRecipes = recipes.count { it.notes.startsWith("[Indian]") }
        val odiaRecipes = recipes.count { it.notes.startsWith("[Odia]") }
        val bengaliRecipes = recipes.count { it.notes.startsWith("[Bengali]") }
        val bihariRecipes = recipes.count { it.notes.startsWith("[Bihari]") }
        val northIndianRecipes = recipes.count { it.notes.startsWith("[North Indian]") }
        val fusionRecipes = recipes.count { it.notes.startsWith("[Indian-Italian]") }
        assertTrue("Expected >= 6 Bologna recipes", bolognaRecipes >= 6)
        assertEquals("Mensa combos should live in Mensa Tray Builder, not recipes", 0, bolognaCanteenRecipes)
        assertTrue("Expected >= 5 Indian recipes", indianRecipes >= 5)
        assertTrue("Expected >= 3 Odia recipes", odiaRecipes >= 3)
        assertTrue("Expected >= 2 Bengali recipes", bengaliRecipes >= 2)
        assertTrue("Expected >= 2 Bihari recipes", bihariRecipes >= 2)
        assertTrue("Expected >= 1 North Indian recipe", northIndianRecipes >= 1)
        assertTrue("Expected >= 6 Indian-Italian recipes", fusionRecipes >= 6)

        recipes.forEach { r ->
            assertTrue("Recipe ${r.name} must have servings > 0", r.servings > 0)
            assertTrue("Recipe ${r.name} must have ingredients", r.ingredients.isNotEmpty())
            assertTrue("Unexpected 'half bread' note in ${r.name}", !r.notes.lowercase().contains("half bread"))
            r.ingredients.forEach { ing ->
                assertTrue("Unexpected 'in panino' in ${ing.name}", !ing.name.lowercase().contains("in panino"))
                assertTrue("Ingredient ${ing.name} grams must be > 0", ing.grams > 0)
                assertTrue("Ingredient ${ing.name} macros must be >= 0", ing.kcalPer100g >= 0)
            }
        }
    }

    @Test
    fun animeUiDrawablesAndMascotMipmapsExistAndAreNonEmpty() {
        val resRoot = listOf(File("src/main/res"), File("app/src/main/res")).firstOrNull { it.exists() }
            ?: error("Could not locate res dir from ${File(".").absolutePath}")

        val requiredDrawables = listOf(
            "drawable-nodpi/ic_launcher_foreground_art.png",
            "drawable-nodpi/mascot_avatar.webp",
            "drawable-nodpi/mascot_scanner_plate.webp",
            "drawable-nodpi/diary_hero_banner.webp",
            "drawable-nodpi/pantry_recipes_banner.webp",
            "drawable-nodpi/icon_nav_diary.webp",
            "drawable-nodpi/icon_nav_scan.webp",
            "drawable-nodpi/icon_nav_pantry.webp",
            "drawable-nodpi/icon_nav_settings.webp",
            "drawable-nodpi/icon_meal_breakfast.webp",
            "drawable-nodpi/icon_meal_lunch.webp",
            "drawable-nodpi/icon_meal_dinner.webp",
            "drawable-nodpi/icon_meal_snack.webp",
            "mipmap-xxxhdpi/ic_launcher.png",
            "mipmap-xxxhdpi/ic_launcher_round.png"
        )
        requiredDrawables.forEach { rel ->
            val file = File(resRoot, rel)
            assertTrue("Missing generated resource: $rel", file.exists() && file.length() > 100L)
        }
    }

    @Test
    fun builtInSugarSaturatedFatAndSodiumEstimatesAreCompleteAndPossible() {
        val foods = Json.parseToJsonElement(resolveAsset("curated_foods.json").readText(Charsets.UTF_8)).jsonArray.map { it.jsonObject }
        foods.forEach { f ->
            fun num(key: String) = f[key]?.jsonPrimitive?.double ?: error("${f["name"]} has no $key")
            val name = f["name"].toString()
            assertTrue(name, num("sugars") in 0.0..num("carbs"))
            assertTrue(name, num("satFat") in 0.0..num("fat"))
            assertTrue(name, num("sodiumMg") in 0.0..40_000.0)
        }
    }

    @Test
    fun regionalReferenceFoodsAreUniqueNonOverlappingAndValid() {
        val curatedNames = Json.parseToJsonElement(resolveAsset("curated_foods.json").readText(Charsets.UTF_8))
            .jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content.trim().lowercase() }
            .toSet()

        val regional = Json.parseToJsonElement(resolveAsset("regional_reference_foods.json").readText(Charsets.UTF_8))
            .jsonArray
            .map { it.jsonObject }

        assertTrue("Expected >= 100 regional reference foods, got ${regional.size}", regional.size >= 100)
        val seen = mutableSetOf<String>()
        regional.forEach { f ->
            val name = f["name"]!!.jsonPrimitive.content.trim()
            val key = name.lowercase()
            assertTrue("Blank name in regional_reference_foods.json", name.isNotBlank())
            assertTrue("Duplicate regional food: $name", seen.add(key))
            assertTrue("Regional food overlaps curated_foods.json: $name", key !in curatedNames)

            val unit = f["unit"]?.jsonPrimitive?.content.orEmpty()
            assertTrue("Invalid unit '$unit' in $name", unit == "g" || unit == "ml")

            val source = f["source"]?.jsonPrimitive?.content.orEmpty()
            assertTrue("Invalid source '$source' in $name", source == "ITALY_REF" || source == "INDIA_REF")

            assertTrue("Negative kcal in $name", f["kcal"]!!.jsonPrimitive.double >= 0.0)
            assertTrue("Negative protein in $name", f["protein"]!!.jsonPrimitive.double >= 0.0)
            assertTrue("Negative carbs in $name", f["carbs"]!!.jsonPrimitive.double >= 0.0)
            assertTrue("Negative fat in $name", f["fat"]!!.jsonPrimitive.double >= 0.0)
            assertTrue("Invalid servingG in $name", f["servingG"]!!.jsonPrimitive.double > 0.0)
        }
    }
}
