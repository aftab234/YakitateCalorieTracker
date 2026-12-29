package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import kotlin.math.roundToInt

data class DishGuess(
    val dishName: String,
    val cuisineTag: String,
    val confidencePct: Int,
    val matchedIngredients: List<String>,
    val matchedFood: FoodItemEntity?,
    val suggestedGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val sodiumMgPer100g: Double = 0.0,
    val sugarsPer100g: Double = 0.0,
    val saturatedFatPer100g: Double = 0.0,
    val unit: String = "g",
    val isAiGuess: Boolean = false
)

private data class DishSignature(
    val dishName: String,
    val cuisineTag: String,
    val nameSearchHints: List<String>,
    val coreIngredients: Set<String>,
    val optionalIngredients: Set<String> = emptySet(),
    val defaultGrams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val sodiumMgPer100g: Double = 220.0
)

/**
 * Pure-JVM offline inference engine that maps scanned ingredient lists or fragmented
 * Plate AI ingredient outputs (e.g. "cooked lentils", "pumpkin", "potato") back to
 * curated regional Indian, Bologna/Italian, or user homemade dishes.
 */
object DishInferenceEngine {

    private val synonymMap: List<Pair<Regex, String>> = listOf(
        Regex("""\b(?:besan|gram\s*flour|chickpea\s*flour|farina\s+di\s+ceci)\b""", RegexOption.IGNORE_CASE) to "besan",
        Regex("""\b(?:sattu|roasted\s*gram\s*flour|roasted\s*chickpea\s*flour)\b""", RegexOption.IGNORE_CASE) to "sattu",
        Regex("""\b(?:paneer|cottage\s*cheese|white\s*cheese|cheese\s*cubes|primo\s*sale|indian\s*cheese)\b""", RegexOption.IGNORE_CASE) to "paneer",
        Regex("""\b(?:palak|spinach|spinaci)\b""", RegexOption.IGNORE_CASE) to "spinach",
        Regex("""\b(?:toor|arhar|masoor|lentils?|lenticchie|split\s*peas|dal|dhal|daal|yellow\s*lentil\w*)\b""", RegexOption.IGNORE_CASE) to "lentil",
        Regex("""\b(?:moong|mung|green\s*gram|moong\s*dal|mug\s*dal)\b""", RegexOption.IGNORE_CASE) to "moong",
        Regex("""\b(?:urad|black\s*gram|biri\s*dal|urad\s*dal)\b""", RegexOption.IGNORE_CASE) to "urad",
        Regex("""\b(?:chana(?!\s*(?:flour|besan))|chickpeas?(?!\s*flour)|garbanzo|ceci(?!\s*macinati)|chole|kabuli)\b""", RegexOption.IGNORE_CASE) to "chickpea",
        Regex("""\b(?:rajma|kidney\s*beans?|red\s*beans?|fagioli)\b""", RegexOption.IGNORE_CASE) to "rajma",
        Regex("""\b(?:aloo|alu|potato(?:es)?|patate)\b""", RegexOption.IGNORE_CASE) to "potato",
        Regex("""\b(?:kaddu|kakharu|pumpkin|squash|zucca|butternut)\b""", RegexOption.IGNORE_CASE) to "pumpkin",
        Regex("""\b(?:baingan|brinjal|eggplant|aubergine|melanzane)\b""", RegexOption.IGNORE_CASE) to "eggplant",
        Regex("""\b(?:gobi|cauliflower|cavolfiore)\b""", RegexOption.IGNORE_CASE) to "cauliflower",
        Regex("""\b(?:matar|green\s*peas?|peas|piselli)\b""", RegexOption.IGNORE_CASE) to "peas",
        Regex("""\b(?:dahi|curd|yogurt|yoghurt)\b""", RegexOption.IGNORE_CASE) to "yogurt",
        Regex("""\b(?:suji|sooji|rava|semolina|semolino)\b""", RegexOption.IGNORE_CASE) to "semolina",
        Regex("""\b(?:poha|chuda|flattened\s*rice|beaten\s*rice)\b""", RegexOption.IGNORE_CASE) to "poha",
        Regex("""\b(?:basmati|bhaat|chawal|rice|riso)\b""", RegexOption.IGNORE_CASE) to "rice",
        Regex("""\b(?:atta|whole\s*wheat\s*flour|wheat\s*flour|farina\s+integrale|chapati|roti)\b""", RegexOption.IGNORE_CASE) to "wheat_flour",
        Regex("""\b(?:maida|all\s*purpose\s*flour|refined\s*flour|farina\s*00)\b""", RegexOption.IGNORE_CASE) to "maida",
        Regex("""\b(?:chhena|chenna|ricotta)\b""", RegexOption.IGNORE_CASE) to "chhena",
        Regex("""\b(?:soya|soy\s*chunks?|nutrela|granulare\s+di\s+soia)\b""", RegexOption.IGNORE_CASE) to "soya",
        Regex("""\b(?:fish|macha|mach|pesce|rohu|hilsa|ilish|trota|merluzzo)\b""", RegexOption.IGNORE_CASE) to "fish",
        Regex("""\b(?:chicken|pollo|murgh)\b""", RegexOption.IGNORE_CASE) to "chicken",
        Regex("""\b(?:eggs?|uov[ao]|anda)\b""", RegexOption.IGNORE_CASE) to "egg",
        Regex("""\b(?:mustard|shorshe|sorisha|rai|senape)\b""", RegexOption.IGNORE_CASE) to "mustard",
        Regex("""\b(?:poppy\s*seeds?|posto|khus\s*khus)\b""", RegexOption.IGNORE_CASE) to "poppy",
        Regex("""\b(?:fenugreek|methi)\b""", RegexOption.IGNORE_CASE) to "fenugreek",
        Regex("""\b(?:onion|cipoll[ae]|pyaz)\b""", RegexOption.IGNORE_CASE) to "onion",
        Regex("""\b(?:tomato|pomodor[oi]|passata|tomato\s*sauce)\b""", RegexOption.IGNORE_CASE) to "tomato",
        Regex("""\b(?:capsicum|bell\s*pepper|peperoni)\b""", RegexOption.IGNORE_CASE) to "pepper",
        Regex("""\b(?:coconut|nariyal|cocco)\b""", RegexOption.IGNORE_CASE) to "coconut",
        Regex("""\b(?:jaggery|gur|gud|guda|palm\s*sugar|sugar|zucchero)\b""", RegexOption.IGNORE_CASE) to "sweetener",
        Regex("""\b(?:cardamom|elaichi)\b""", RegexOption.IGNORE_CASE) to "cardamom",
        Regex("""\b(?:peanuts?|arachidi|moongphali)\b""", RegexOption.IGNORE_CASE) to "peanut",
        Regex("""\b(?:turmeric|haldi|curcuma|spices?|masala|curry)\b""", RegexOption.IGNORE_CASE) to "spices",
        Regex("""\b(?:panch\s*phoran|cumin|jeera)\b""", RegexOption.IGNORE_CASE) to "spices",
        Regex("""\b(?:pasta|tagliatelle|penne|rigatoni|spaghetti|maccheroni|lasagn[ae])\b""", RegexOption.IGNORE_CASE) to "pasta",
        Regex("""\b(?:rag[uù]|bolognese|minced\s*meat|ground\s*beef|macinato)\b""", RegexOption.IGNORE_CASE) to "ragu",
        Regex("""\b(?:bechamel|besciamella)\b""", RegexOption.IGNORE_CASE) to "bechamel",
        Regex("""\b(?:pesto|basil|basilico|pine\s*nuts|pinoli)\b""", RegexOption.IGNORE_CASE) to "pesto",
        Regex("""\b(?:mushroom|funghi|champignon|porcini)\b""", RegexOption.IGNORE_CASE) to "mushroom",
        Regex("""\b(?:zucchin[ei]|courgette|caponata|eggplant|olives|olive)\b""", RegexOption.IGNORE_CASE) to "med_veg",
        Regex("""\b(?:mascarpone|coffee|caff[eè]|espresso|ladyfinger|savoiardi|cocoa|cacao)\b""", RegexOption.IGNORE_CASE) to "tiramisu_base",
        Regex("""\b(?:parmigiano|parmesan|mozzarella|cheese|formaggio)\b""", RegexOption.IGNORE_CASE) to "cheese"
    )

    private val displayLabels: Map<String, String> = mapOf(
        "besan" to "Gram flour (Besan)",
        "sattu" to "Roasted gram flour (Sattu)",
        "paneer" to "Paneer / cheese",
        "spinach" to "Spinach (Palak)",
        "lentil" to "Lentils (Dal)",
        "moong" to "Green gram (Moong)",
        "urad" to "Black gram (Urad)",
        "chickpea" to "Chickpeas (Chana)",
        "rajma" to "Kidney beans (Rajma)",
        "potato" to "Potato (Aloo)",
        "pumpkin" to "Pumpkin (Kaddu)",
        "eggplant" to "Eggplant (Baingan)",
        "cauliflower" to "Cauliflower (Gobi)",
        "peas" to "Green peas (Matar)",
        "yogurt" to "Yogurt / Dahi",
        "semolina" to "Semolina (Suji)",
        "poha" to "Flattened rice (Poha)",
        "rice" to "Rice",
        "wheat_flour" to "Whole wheat (Atta)",
        "maida" to "Refined flour (Maida)",
        "chhena" to "Chhena / Ricotta",
        "soya" to "Soya chunks",
        "fish" to "Fish",
        "chicken" to "Chicken",
        "egg" to "Egg",
        "mustard" to "Mustard paste/seeds",
        "poppy" to "Poppy seeds (Posto)",
        "fenugreek" to "Fenugreek",
        "onion" to "Onion",
        "tomato" to "Tomato",
        "pepper" to "Bell pepper",
        "coconut" to "Coconut",
        "sweetener" to "Jaggery / Sugar",
        "cardamom" to "Cardamom",
        "peanut" to "Peanuts",
        "spices" to "Indian spices / Masala",
        "pasta" to "Pasta",
        "ragu" to "Meat ragù",
        "bechamel" to "Béchamel",
        "pesto" to "Basil / Pesto",
        "mushroom" to "Mushrooms",
        "med_veg" to "Mediterranean veg",
        "tiramisu_base" to "Mascarpone / Coffee / Cocoa",
        "cheese" to "Italian cheese"
    )

    private val signatures: List<DishSignature> = listOf(
        // Odia
        DishSignature(
            dishName = "Odia Dalma",
            cuisineTag = "Odia",
            nameSearchHints = listOf("odia dalma", "dalma"),
            coreIngredients = setOf("lentil", "pumpkin", "potato"),
            optionalIngredients = setOf("eggplant", "coconut", "spices", "tomato"),
            defaultGrams = 300.0,
            kcalPer100g = 90.0, proteinPer100g = 4.5, carbsPer100g = 12.0, fatPer100g = 2.5, fiberPer100g = 3.2, sodiumMgPer100g = 260.0
        ),
        DishSignature(
            dishName = "Dahi Pakhala",
            cuisineTag = "Odia",
            nameSearchHints = listOf("dahi pakhala", "pakhala"),
            coreIngredients = setOf("rice", "yogurt"),
            optionalIngredients = setOf("mustard", "onion", "potato", "spices"),
            defaultGrams = 320.0,
            kcalPer100g = 78.0, proteinPer100g = 2.4, carbsPer100g = 14.5, fatPer100g = 1.1, fiberPer100g = 0.5, sodiumMgPer100g = 210.0
        ),
        DishSignature(
            dishName = "Chakuli Pitha",
            cuisineTag = "Odia",
            nameSearchHints = listOf("chakuli pitha", "chakuli"),
            coreIngredients = setOf("rice", "urad"),
            optionalIngredients = setOf("fenugreek", "spices"),
            defaultGrams = 150.0,
            kcalPer100g = 215.0, proteinPer100g = 6.2, carbsPer100g = 38.0, fatPer100g = 4.0, fiberPer100g = 2.1, sodiumMgPer100g = 240.0
        ),
        DishSignature(
            dishName = "Chhena Poda",
            cuisineTag = "Odia",
            nameSearchHints = listOf("chhena poda"),
            coreIngredients = setOf("chhena", "sweetener", "semolina"),
            optionalIngredients = setOf("cardamom"),
            defaultGrams = 100.0,
            kcalPer100g = 295.0, proteinPer100g = 10.5, carbsPer100g = 32.0, fatPer100g = 14.0, fiberPer100g = 0.4, sodiumMgPer100g = 95.0
        ),
        DishSignature(
            dishName = "Macha Besara",
            cuisineTag = "Odia",
            nameSearchHints = listOf("macha besara", "besara"),
            coreIngredients = setOf("fish", "mustard"),
            optionalIngredients = setOf("potato", "tomato", "spices"),
            defaultGrams = 220.0,
            kcalPer100g = 148.0, proteinPer100g = 14.0, carbsPer100g = 3.5, fatPer100g = 8.5, fiberPer100g = 1.0, sodiumMgPer100g = 340.0
        ),
        // Bengali
        DishSignature(
            dishName = "Aloo Posto",
            cuisineTag = "Bengali",
            nameSearchHints = listOf("aloo posto"),
            coreIngredients = setOf("potato", "poppy"),
            optionalIngredients = setOf("onion", "spices", "mustard"),
            defaultGrams = 200.0,
            kcalPer100g = 152.0, proteinPer100g = 3.8, carbsPer100g = 16.5, fatPer100g = 8.2, fiberPer100g = 2.8, sodiumMgPer100g = 250.0
        ),
        DishSignature(
            dishName = "Bhuna Khichuri",
            cuisineTag = "Bengali",
            nameSearchHints = listOf("bhuna khichuri", "khichuri", "khichdi"),
            coreIngredients = setOf("rice", "moong", "spices"),
            optionalIngredients = setOf("potato", "peas", "cauliflower"),
            defaultGrams = 280.0,
            kcalPer100g = 145.0, proteinPer100g = 4.5, carbsPer100g = 23.0, fatPer100g = 3.8, fiberPer100g = 2.4, sodiumMgPer100g = 260.0
        ),
        DishSignature(
            dishName = "Macher Jhol",
            cuisineTag = "Bengali",
            nameSearchHints = listOf("macher jhol"),
            coreIngredients = setOf("fish", "potato", "spices"),
            optionalIngredients = setOf("tomato", "onion", "cauliflower"),
            defaultGrams = 250.0,
            kcalPer100g = 128.0, proteinPer100g = 13.0, carbsPer100g = 6.2, fatPer100g = 5.6, fiberPer100g = 1.1, sodiumMgPer100g = 320.0
        ),
        DishSignature(
            dishName = "Kolkata Egg Roll / Mughlai",
            cuisineTag = "Bengali",
            nameSearchHints = listOf("kolkata egg roll", "egg roll"),
            coreIngredients = setOf("maida", "egg", "onion"),
            optionalIngredients = setOf("spices", "pepper"),
            defaultGrams = 190.0,
            kcalPer100g = 245.0, proteinPer100g = 8.5, carbsPer100g = 26.0, fatPer100g = 11.8, fiberPer100g = 1.6, sodiumMgPer100g = 410.0
        ),
        // Bihari
        DishSignature(
            dishName = "Litti Chokha",
            cuisineTag = "Bihari",
            nameSearchHints = listOf("litti", "chokha"),
            coreIngredients = setOf("wheat_flour", "sattu", "eggplant"),
            optionalIngredients = setOf("potato", "tomato", "onion", "spices"),
            defaultGrams = 260.0,
            kcalPer100g = 210.0, proteinPer100g = 7.2, carbsPer100g = 32.0, fatPer100g = 6.0, fiberPer100g = 4.5, sodiumMgPer100g = 310.0
        ),
        DishSignature(
            dishName = "Sattu Paratha",
            cuisineTag = "Bihari",
            nameSearchHints = listOf("sattu paratha"),
            coreIngredients = setOf("wheat_flour", "sattu"),
            optionalIngredients = setOf("onion", "spices", "mustard"),
            defaultGrams = 160.0,
            kcalPer100g = 258.0, proteinPer100g = 9.5, carbsPer100g = 38.0, fatPer100g = 7.5, fiberPer100g = 5.2, sodiumMgPer100g = 320.0
        ),
        DishSignature(
            dishName = "Kala Chana Ghugni",
            cuisineTag = "Bihari",
            nameSearchHints = listOf("ghugni", "kala chana"),
            coreIngredients = setOf("chickpea", "onion", "spices"),
            optionalIngredients = setOf("potato", "tomato"),
            defaultGrams = 220.0,
            kcalPer100g = 135.0, proteinPer100g = 7.1, carbsPer100g = 19.0, fatPer100g = 3.2, fiberPer100g = 5.5, sodiumMgPer100g = 290.0
        ),
        // North & South Indian
        DishSignature(
            dishName = "Besan Chilla",
            cuisineTag = "Indian",
            nameSearchHints = listOf("besan chilla", "chilla"),
            coreIngredients = setOf("besan", "onion"),
            optionalIngredients = setOf("tomato", "spices", "spinach", "paneer"),
            defaultGrams = 160.0,
            kcalPer100g = 192.0, proteinPer100g = 9.8, carbsPer100g = 23.0, fatPer100g = 6.5, fiberPer100g = 4.6, sodiumMgPer100g = 280.0
        ),
        DishSignature(
            dishName = "Moong Dal Chilla",
            cuisineTag = "Indian",
            nameSearchHints = listOf("moong dal chilla"),
            coreIngredients = setOf("moong", "spices"),
            optionalIngredients = setOf("onion", "paneer", "tomato", "spinach"),
            defaultGrams = 160.0,
            kcalPer100g = 170.0, proteinPer100g = 11.0, carbsPer100g = 21.0, fatPer100g = 4.5, fiberPer100g = 4.2, sodiumMgPer100g = 260.0
        ),
        DishSignature(
            dishName = "Palak Paneer",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("palak paneer"),
            coreIngredients = setOf("spinach", "paneer"),
            optionalIngredients = setOf("onion", "tomato", "spices"),
            defaultGrams = 250.0,
            kcalPer100g = 148.0, proteinPer100g = 8.4, carbsPer100g = 5.5, fatPer100g = 10.5, fiberPer100g = 2.4, sodiumMgPer100g = 340.0
        ),
        DishSignature(
            dishName = "Kadai Paneer",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("kadai paneer", "paneer masala"),
            coreIngredients = setOf("paneer", "pepper", "tomato"),
            optionalIngredients = setOf("onion", "spices"),
            defaultGrams = 240.0,
            kcalPer100g = 185.0, proteinPer100g = 9.0, carbsPer100g = 7.2, fatPer100g = 13.5, fiberPer100g = 1.9, sodiumMgPer100g = 370.0
        ),
        DishSignature(
            dishName = "Dal Tadka",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("dal tadka", "dal fry"),
            coreIngredients = setOf("lentil", "tomato", "onion"),
            optionalIngredients = setOf("spices"),
            defaultGrams = 250.0,
            kcalPer100g = 118.0, proteinPer100g = 6.2, carbsPer100g = 15.0, fatPer100g = 3.6, fiberPer100g = 3.8, sodiumMgPer100g = 290.0
        ),
        DishSignature(
            dishName = "Rajma Masala",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("rajma"),
            coreIngredients = setOf("rajma", "tomato", "onion"),
            optionalIngredients = setOf("spices", "rice"),
            defaultGrams = 250.0,
            kcalPer100g = 122.0, proteinPer100g = 6.8, carbsPer100g = 17.5, fatPer100g = 2.8, fiberPer100g = 5.4, sodiumMgPer100g = 310.0
        ),
        DishSignature(
            dishName = "Chole Masala",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("chole", "chana masala"),
            coreIngredients = setOf("chickpea", "tomato", "onion"),
            optionalIngredients = setOf("spices", "potato"),
            defaultGrams = 240.0,
            kcalPer100g = 148.0, proteinPer100g = 6.9, carbsPer100g = 20.5, fatPer100g = 4.2, fiberPer100g = 5.2, sodiumMgPer100g = 340.0
        ),
        DishSignature(
            dishName = "Soya Keema Matar",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("soya keema", "soya"),
            coreIngredients = setOf("soya", "peas", "tomato"),
            optionalIngredients = setOf("onion", "spices"),
            defaultGrams = 220.0,
            kcalPer100g = 155.0, proteinPer100g = 16.5, carbsPer100g = 12.0, fatPer100g = 4.2, fiberPer100g = 4.5, sodiumMgPer100g = 320.0
        ),
        DishSignature(
            dishName = "Aloo Paratha",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("aloo paratha"),
            coreIngredients = setOf("wheat_flour", "potato"),
            optionalIngredients = setOf("onion", "spices", "yogurt"),
            defaultGrams = 150.0,
            kcalPer100g = 250.0, proteinPer100g = 5.8, carbsPer100g = 38.0, fatPer100g = 8.4, fiberPer100g = 4.1, sodiumMgPer100g = 340.0
        ),
        DishSignature(
            dishName = "Aloo Gobi",
            cuisineTag = "North Indian",
            nameSearchHints = listOf("aloo gobi"),
            coreIngredients = setOf("potato", "cauliflower", "spices"),
            optionalIngredients = setOf("onion", "tomato", "peas"),
            defaultGrams = 220.0,
            kcalPer100g = 104.0, proteinPer100g = 2.6, carbsPer100g = 13.5, fatPer100g = 4.4, fiberPer100g = 3.0, sodiumMgPer100g = 270.0
        ),
        DishSignature(
            dishName = "Kanda Poha",
            cuisineTag = "Indian",
            nameSearchHints = listOf("poha"),
            coreIngredients = setOf("poha", "onion"),
            optionalIngredients = setOf("peanut", "potato", "peas", "spices"),
            defaultGrams = 200.0,
            kcalPer100g = 152.0, proteinPer100g = 3.5, carbsPer100g = 25.0, fatPer100g = 4.2, fiberPer100g = 2.2, sodiumMgPer100g = 280.0
        ),
        DishSignature(
            dishName = "Masala Dosa / Idli",
            cuisineTag = "South Indian",
            nameSearchHints = listOf("dosa", "idli"),
            coreIngredients = setOf("rice", "urad", "fenugreek"),
            optionalIngredients = setOf("potato", "coconut", "spices"),
            defaultGrams = 200.0,
            kcalPer100g = 178.0, proteinPer100g = 4.8, carbsPer100g = 30.0, fatPer100g = 4.3, fiberPer100g = 2.1, sodiumMgPer100g = 310.0
        ),
        DishSignature(
            dishName = "Chicken Biryani",
            cuisineTag = "Indian",
            nameSearchHints = listOf("chicken biryani", "biryani"),
            coreIngredients = setOf("rice", "chicken", "spices"),
            optionalIngredients = setOf("yogurt", "onion", "tomato"),
            defaultGrams = 320.0,
            kcalPer100g = 182.0, proteinPer100g = 10.5, carbsPer100g = 21.0, fatPer100g = 6.2, fiberPer100g = 1.4, sodiumMgPer100g = 380.0
        ),
        DishSignature(
            dishName = "Khaman Dhokla",
            cuisineTag = "Indian",
            nameSearchHints = listOf("dhokla"),
            coreIngredients = setOf("besan", "yogurt", "mustard"),
            optionalIngredients = setOf("spices", "sweetener"),
            defaultGrams = 150.0,
            kcalPer100g = 165.0, proteinPer100g = 6.5, carbsPer100g = 25.0, fatPer100g = 4.2, fiberPer100g = 3.1, sodiumMgPer100g = 350.0
        ),
        DishSignature(
            dishName = "Vegetable Upma",
            cuisineTag = "South Indian",
            nameSearchHints = listOf("upma"),
            coreIngredients = setOf("semolina", "onion"),
            optionalIngredients = setOf("peas", "mustard", "peanut", "spices"),
            defaultGrams = 220.0,
            kcalPer100g = 148.0, proteinPer100g = 4.0, carbsPer100g = 23.0, fatPer100g = 4.5, fiberPer100g = 2.0, sodiumMgPer100g = 290.0
        ),
        // Italian / Bologna
        DishSignature(
            dishName = "Tagliatelle al Ragù Bolognese",
            cuisineTag = "Bologna / Italian",
            nameSearchHints = listOf("tagliatelle al rag", "ragù bolognese"),
            coreIngredients = setOf("pasta", "ragu"),
            optionalIngredients = setOf("tomato", "onion", "cheese"),
            defaultGrams = 300.0,
            kcalPer100g = 172.0, proteinPer100g = 8.5, carbsPer100g = 19.5, fatPer100g = 6.5, fiberPer100g = 1.6, sodiumMgPer100g = 340.0
        ),
        DishSignature(
            dishName = "Lasagne alla Bolognese",
            cuisineTag = "Bologna / Italian",
            nameSearchHints = listOf("lasagne"),
            coreIngredients = setOf("pasta", "ragu", "bechamel"),
            optionalIngredients = setOf("cheese", "tomato"),
            defaultGrams = 300.0,
            kcalPer100g = 165.0, proteinPer100g = 8.2, carbsPer100g = 15.0, fatPer100g = 8.0, fiberPer100g = 1.2, sodiumMgPer100g = 360.0
        ),
        DishSignature(
            dishName = "Pasta al Pesto Genovese",
            cuisineTag = "Italian",
            nameSearchHints = listOf("pesto"),
            coreIngredients = setOf("pasta", "pesto"),
            optionalIngredients = setOf("cheese", "potato"),
            defaultGrams = 260.0,
            kcalPer100g = 198.0, proteinPer100g = 6.0, carbsPer100g = 24.5, fatPer100g = 8.4, fiberPer100g = 1.8, sodiumMgPer100g = 320.0
        ),
        DishSignature(
            dishName = "Risotto ai Funghi",
            cuisineTag = "Italian",
            nameSearchHints = listOf("risotto funghi", "risotto ai funghi"),
            coreIngredients = setOf("rice", "mushroom"),
            optionalIngredients = setOf("onion", "cheese", "peas"),
            defaultGrams = 280.0,
            kcalPer100g = 142.0, proteinPer100g = 3.8, carbsPer100g = 22.0, fatPer100g = 4.2, fiberPer100g = 1.4, sodiumMgPer100g = 310.0
        ),
        DishSignature(
            dishName = "Tiramisù",
            cuisineTag = "Italian",
            nameSearchHints = listOf("tiramisù", "tiramisu"),
            coreIngredients = setOf("tiramisu_base", "sweetener"),
            optionalIngredients = setOf("egg"),
            defaultGrams = 130.0,
            kcalPer100g = 285.0, proteinPer100g = 4.8, carbsPer100g = 26.0, fatPer100g = 18.0, fiberPer100g = 0.8, sodiumMgPer100g = 90.0
        )
    )

    fun extractCanonicalIngredients(rawText: String): Set<String> {
        val cleaned = rawText.lowercase()
            .replace(Regex("""[àáâä]"""), "a")
            .replace(Regex("""[èéêë]"""), "e")
            .replace(Regex("""[ìíîï]"""), "i")
            .replace(Regex("""[òóôö]"""), "o")
            .replace(Regex("""[ùúûü]"""), "u")
        if (cleaned.isBlank()) return emptySet()
        val found = linkedSetOf<String>()
        for ((pattern, canonicalKey) in synonymMap) {
            if (pattern.containsMatchIn(cleaned)) {
                found.add(canonicalKey)
            }
        }
        return found
    }

    fun inferFromIngredientText(
        rawText: String,
        referenceFoods: List<FoodItemEntity>,
        recipes: List<RecipeWithIngredients> = emptyList(),
        limit: Int = 3
    ): List<DishGuess> {
        val tokens = extractCanonicalIngredients(rawText)
        if (tokens.isEmpty()) return emptyList()
        return rankGuesses(tokens, referenceFoods, recipes, overrideGrams = null, skipDishNames = emptySet(), limit = limit)
    }

    fun inferFromPlateItems(
        items: List<PlateEstimateItem>,
        referenceFoods: List<FoodItemEntity>,
        recipes: List<RecipeWithIngredients> = emptyList(),
        limit: Int = 3
    ): List<DishGuess> {
        if (items.isEmpty()) return emptyList()
        val combinedText = items.joinToString(", ") { it.name }
        val tokens = extractCanonicalIngredients(combinedText)
        if (tokens.size < 2) return emptyList()

        val totalGrams = items.sumOf { it.estimatedGrams }.takeIf { it > 0.0 }?.coerceIn(60.0, 900.0)
        // Avoid redundant suggestion when Plate AI already named the single dish accurately
        val skipNames = if (items.size == 1) setOf(items.first().name.lowercase().trim()) else emptySet()

        return rankGuesses(
            detected = tokens,
            referenceFoods = referenceFoods,
            recipes = recipes,
            overrideGrams = totalGrams,
            skipDishNames = skipNames,
            limit = limit
        )
    }

    private fun rankGuesses(
        detected: Set<String>,
        referenceFoods: List<FoodItemEntity>,
        recipes: List<RecipeWithIngredients>,
        overrideGrams: Double?,
        skipDishNames: Set<String>,
        limit: Int
    ): List<DishGuess> {
        val out = mutableListOf<DishGuess>()

        for (sig in signatures) {
            if (skipDishNames.any { it.contains(sig.dishName.lowercase()) || sig.dishName.lowercase().contains(it) }) {
                continue
            }
            val coreHits = sig.coreIngredients.intersect(detected)
            val optHits = sig.optionalIngredients.intersect(detected)
            if (coreHits.isEmpty()) continue
            val minCoreNeeded = if (sig.coreIngredients.size >= 2) 2 else 1
            if (coreHits.size < minCoreNeeded && (coreHits.size + optHits.size) < 2) continue

            val coreRatio = coreHits.size.toDouble() / sig.coreIngredients.size.toDouble()
            val optBonus = if (sig.optionalIngredients.isNotEmpty()) {
                0.15 * (optHits.size.toDouble() / sig.optionalIngredients.size.toDouble())
            } else {
                0.0
            }
            val rawScore = (coreRatio * 0.85 + optBonus).coerceIn(0.0, 1.0)
            val confidencePct = (rawScore * 100.0).roundToInt().coerceIn(35, 98)

            val matchedFood = findMatchingReferenceFood(sig.nameSearchHints, referenceFoods)
            val grams = overrideGrams
                ?: matchedFood?.servingSizeGrams?.takeIf { it > 0.0 }
                ?: sig.defaultGrams

            val allHits = (coreHits + optHits).map { displayLabels[it] ?: it }
            out += DishGuess(
                dishName = matchedFood?.name ?: sig.dishName,
                cuisineTag = sig.cuisineTag,
                confidencePct = confidencePct,
                matchedIngredients = allHits,
                matchedFood = matchedFood,
                suggestedGrams = grams,
                kcalPer100g = matchedFood?.kcalPer100g ?: sig.kcalPer100g,
                proteinPer100g = matchedFood?.proteinPer100g ?: sig.proteinPer100g,
                carbsPer100g = matchedFood?.carbsPer100g ?: sig.carbsPer100g,
                fatPer100g = matchedFood?.fatPer100g ?: sig.fatPer100g,
                fiberPer100g = matchedFood?.fiberPer100g ?: sig.fiberPer100g,
                sodiumMgPer100g = matchedFood?.sodiumMgPer100g ?: sig.sodiumMgPer100g,
                isAiGuess = false
            )
        }

        // Also match against homemade/starter recipes when 2+ recipe ingredients appear
        for (rw in recipes) {
            val rName = rw.recipe.name
            if (skipDishNames.any { it.contains(rName.lowercase()) }) continue
            val ingTokens = extractCanonicalIngredients(rw.ingredients.joinToString(", ") { it.ingredientName })
            if (ingTokens.size < 2) continue
            val hits = ingTokens.intersect(detected)
            if (hits.size < 2) continue
            if (out.any { it.dishName.equals(rName, ignoreCase = true) }) continue

            val ratio = (hits.size.toDouble() / ingTokens.size.coerceAtLeast(1).toDouble()).coerceIn(0.0, 1.0)
            val confidencePct = (ratio * 92.0).roundToInt().coerceIn(40, 95)
            val totalRawG = rw.ingredients.sumOf { it.grams }.coerceAtLeast(1.0)
            val cookedG = rw.recipe.totalCookedGrams.takeIf { it > 0.0 } ?: totalRawG
            val scale = 100.0 / cookedG
            val totKcal = rw.ingredients.sumOf { it.kcalPer100g * it.grams / 100.0 }
            val totP = rw.ingredients.sumOf { it.proteinPer100g * it.grams / 100.0 }
            val totC = rw.ingredients.sumOf { it.carbsPer100g * it.grams / 100.0 }
            val totF = rw.ingredients.sumOf { it.fatPer100g * it.grams / 100.0 }
            val totFib = rw.ingredients.sumOf { it.fiberPer100g * it.grams / 100.0 }
            val servings = rw.recipe.servings.coerceAtLeast(1.0)

            out += DishGuess(
                dishName = rName,
                cuisineTag = "Recipe",
                confidencePct = confidencePct,
                matchedIngredients = hits.map { displayLabels[it] ?: it },
                matchedFood = null,
                suggestedGrams = overrideGrams ?: (cookedG / servings).coerceIn(60.0, 600.0),
                kcalPer100g = totKcal * scale,
                proteinPer100g = totP * scale,
                carbsPer100g = totC * scale,
                fatPer100g = totF * scale,
                fiberPer100g = totFib * scale,
                sodiumMgPer100g = 250.0,
                isAiGuess = false
            )
        }

        return out
            .sortedWith(
                compareByDescending<DishGuess> { it.confidencePct }
                    .thenByDescending { it.matchedIngredients.size }
            )
            .distinctBy { it.dishName.lowercase() }
            .take(limit)
    }

    private fun findMatchingReferenceFood(
        hints: List<String>,
        referenceFoods: List<FoodItemEntity>
    ): FoodItemEntity? {
        for (hint in hints) {
            val match = referenceFoods.firstOrNull { food ->
                food.name.lowercase().contains(hint.lowercase())
            }
            if (match != null) return match
        }
        return null
    }
}
