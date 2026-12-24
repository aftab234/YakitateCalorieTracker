package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.FoodItemEntity

/** What a food contains that someone may want to avoid: pork, alcohol, meat and the 14 EU allergens. */
enum class FoodFlag(val id: String, val emoji: String, val labelEn: String, val labelIt: String, val isAllergen: Boolean = false) {
    PORK("pork", "🐖", "Pork", "Maiale"),
    ALCOHOL("alcohol", "🍷", "Alcohol", "Alcol"),
    MEAT("meat", "🥩", "Meat", "Carne"),
    GLUTEN("gluten", "🌾", "Gluten", "Glutine", true),
    MILK("milk", "🥛", "Milk", "Latte", true),
    EGG("egg", "🥚", "Egg", "Uova", true),
    FISH("fish", "🐟", "Fish", "Pesce", true),
    CRUSTACEANS("crustaceans", "🦐", "Crustaceans", "Crostacei", true),
    MOLLUSCS("molluscs", "🦑", "Molluscs", "Molluschi", true),
    NUTS("nuts", "🌰", "Tree nuts", "Frutta a guscio", true),
    PEANUTS("peanuts", "🥜", "Peanuts", "Arachidi", true),
    SOY("soy", "🫘", "Soy", "Soia", true),
    SESAME("sesame", "⚪", "Sesame", "Sesamo", true),
    CELERY("celery", "🥬", "Celery", "Sedano", true),
    MUSTARD("mustard", "🟡", "Mustard", "Senape", true),
    LUPIN("lupin", "🌼", "Lupin", "Lupini", true),
    SULPHITES("sulphites", "🧪", "Sulphites", "Solfiti", true);

    fun label(isItalian: Boolean): String = if (isItalian) labelIt else labelEn

    companion object {
        fun fromId(id: String): FoodFlag? = entries.firstOrNull { it.id == id.trim().lowercase() }
    }
}

/** A claim printed on the pack. Shown as the label's claim, never worked out by the app. */
enum class LabelClaim(val id: String, val labelEn: String, val labelIt: String) {
    HALAL("label:halal", "Halal label", "Etichetta halal"),
    VEGETARIAN("label:vegetarian", "Vegetarian label", "Etichetta vegetariana"),
    VEGAN("label:vegan", "Vegan label", "Etichetta vegana"),
    GLUTEN_FREE("label:gluten-free", "Gluten-free label", "Etichetta senza glutine");

    fun label(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

enum class FlagCertainty {
    /** From the pack's data, or set by the user. */
    LISTED,
    /** "May contain traces of…" on the pack. */
    TRACES,
    /** Guessed from the food's name. */
    LIKELY
}

data class FlaggedFood(val flags: Map<FoodFlag, FlagCertainty> = emptyMap(), val claims: Set<LabelClaim> = emptySet()) {
    fun matching(avoid: Set<FoodFlag>): Map<FoodFlag, FlagCertainty> = flags.filterKeys { it in avoid }
}

/**
 * Food tags. A tag only ever says a food contains something. No tag means "not known", never "free
 * from", so nothing here may be used to decide that a food is safe for an allergy.
 *
 * Stored on a food as comma-separated ids: "milk", "traces:nuts", "not:pork" (the user says the
 * name-based guess is wrong), "label:halal".
 */
object FoodFlags {
    private const val TRACES = "traces:"
    private const val NOT = "not:"

    fun of(food: FoodItemEntity): FlaggedFood = of("${food.name} ${food.brand}", food.tags)

    fun of(name: String, storedTags: String = ""): FlaggedFood {
        val tags = split(storedTags)
        val claims = LabelClaim.entries.filter { it.id in tags }.toSet()
        val denied = tags.filter { it.startsWith(NOT) }.mapNotNull { FoodFlag.fromId(it.removePrefix(NOT)) }.toMutableSet()
        if (LabelClaim.HALAL in claims) denied += listOf(FoodFlag.PORK, FoodFlag.ALCOHOL)
        if (LabelClaim.VEGETARIAN in claims) denied += listOf(FoodFlag.PORK, FoodFlag.MEAT, FoodFlag.FISH, FoodFlag.CRUSTACEANS, FoodFlag.MOLLUSCS)
        if (LabelClaim.VEGAN in claims) {
            denied += listOf(
                FoodFlag.PORK, FoodFlag.MEAT, FoodFlag.FISH, FoodFlag.CRUSTACEANS, FoodFlag.MOLLUSCS, FoodFlag.MILK, FoodFlag.EGG
            )
        }
        if (LabelClaim.GLUTEN_FREE in claims) denied += FoodFlag.GLUTEN

        val result = linkedMapOf<FoodFlag, FlagCertainty>()
        guess(name).filterNot { it in denied }.forEach { result[it] = FlagCertainty.LIKELY }
        tags.filter { it.startsWith(TRACES) }.mapNotNull { FoodFlag.fromId(it.removePrefix(TRACES)) }
            .forEach { if (it !in result) result[it] = FlagCertainty.TRACES }
        tags.mapNotNull { FoodFlag.fromId(it) }.forEach { result[it] = FlagCertainty.LISTED }
        if (FoodFlag.PORK in result && FoodFlag.MEAT !in result) result[FoodFlag.MEAT] = result.getValue(FoodFlag.PORK)
        return FlaggedFood(result.toSortedMap(compareBy { it.ordinal }), claims)
    }

    /** [storedTags] after the user marks [flag] as contained or not contained. */
    fun withUserChoice(storedTags: String, flag: FoodFlag, contains: Boolean): String {
        val others = split(storedTags).filterNot { it == flag.id || it == TRACES + flag.id || it == NOT + flag.id }
        return (others + if (contains) flag.id else NOT + flag.id).joinToString(",")
    }

    /** Tags from Open Food Facts' allergen, trace, label and ingredient lists ("en:milk", "en:halal"…). */
    fun fromOpenFoodFacts(
        allergens: List<String>, traces: List<String>, labels: List<String>, ingredients: List<String>
    ): String {
        val contains = (allergens.mapNotNull { offAllergens[it.bare()] } + ingredients.mapNotNull { ingredientFlag(it.bare()) }).toSet()
        val traceFlags = traces.mapNotNull { offAllergens[it.bare()] }.toSet() - contains
        val claims = labels.mapNotNull { offLabels[it.bare()] }.toSet()
        return (contains.map { it.id } + traceFlags.map { TRACES + it.id } + claims.map { it.id }).joinToString(",")
    }

    private fun split(raw: String): List<String> = raw.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()

    private fun String.bare(): String = substringAfter(':').trim().lowercase()

    private val offAllergens = mapOf(
        "gluten" to FoodFlag.GLUTEN, "milk" to FoodFlag.MILK, "eggs" to FoodFlag.EGG, "fish" to FoodFlag.FISH,
        "crustaceans" to FoodFlag.CRUSTACEANS, "molluscs" to FoodFlag.MOLLUSCS, "nuts" to FoodFlag.NUTS,
        "peanuts" to FoodFlag.PEANUTS, "soybeans" to FoodFlag.SOY, "sesame-seeds" to FoodFlag.SESAME,
        "celery" to FoodFlag.CELERY, "mustard" to FoodFlag.MUSTARD, "lupin" to FoodFlag.LUPIN,
        "sulphur-dioxide-and-sulphites" to FoodFlag.SULPHITES
    )

    private val offLabels = mapOf(
        "halal" to LabelClaim.HALAL, "vegetarian" to LabelClaim.VEGETARIAN, "vegan" to LabelClaim.VEGAN,
        "no-gluten" to LabelClaim.GLUTEN_FREE, "gluten-free" to LabelClaim.GLUTEN_FREE
    )

    private fun ingredientFlag(ingredient: String): FoodFlag? = when {
        ingredient.startsWith("pork") || ingredient == "lard" || ingredient == "bacon" || ingredient == "ham" -> FoodFlag.PORK
        ingredient in setOf("wine", "red-wine", "white-wine", "beer", "rum", "marsala", "liqueur", "brandy", "alcohol", "ethyl-alcohol") -> FoodFlag.ALCOHOL
        ingredient in setOf("beef", "beef-meat", "chicken", "chicken-meat", "turkey", "turkey-meat", "lamb", "lamb-meat", "meat", "veal") -> FoodFlag.MEAT
        else -> null
    }

    // ---- Guessing from the name (English, Italian and the built-in Indian, Asian and Middle Eastern dishes) ----

    private class Rule(val flag: FoodFlag, words: String, unless: String? = null) {
        private val hit = Regex("""(?<![\p{L}])(?:$words)""", RegexOption.IGNORE_CASE)
        private val miss = unless?.let { Regex("""(?<![\p{L}])(?:$it)""", RegexOption.IGNORE_CASE) }
        fun matches(name: String): Boolean = hit.containsMatchIn(name) && miss?.containsMatchIn(name) != true
    }

    private const val PLANT_BASED = "vegan|veget|plant[- ]based|veggie|di verdure|di legumi|di lenticchie|di soia"
    private const val NOT_PORK = "$PLANT_BASED|halal|tacchino|turkey|manzo|beef|pollo|chicken|bovin"
    private const val PLANT_MILK = "$PLANT_BASED|di mandorla|di riso|di cocco|d'avena|di avena|di soia|almond milk|oat|soy milk|rice milk|coconut milk|cocoa butter|peanut butter|burro di arachidi|burro di cacao"

    private val rules: List<Rule> = listOf(
        Rule(
            FoodFlag.PORK,
            "maiale|suino|suina|pork|prosciutto|pancetta|guanciale|speck\\b|mortadella|salame|salami|salsicci|bacon|ham\\b|w[uü]rstel|" +
                "porchetta|lonza|coppa\\b|capocollo|braciola|cotechino|zampone|culatello|chorizo|'?nduja|strutto|lard\\b|lardo|char siu|chashu|" +
                "tonkotsu|amatriciana|carbonara|gricia|tortellini|cotoletta alla bolognese",
            NOT_PORK
        ),
        Rule(FoodFlag.PORK, "(?:tagliatelle|lasagne)[^,]*(?:rag[uù]|bolognese)|rag[uù] (?:alla )?bolognese|crescentina|gnocco fritto|piadina romagnola", NOT_PORK),
        Rule(FoodFlag.ALCOHOL, "vino|wine|birra|beer\\b|spritz|prosecco|lambrusco|pignoletto|champagne|marsala|rum\\b|rhum|limoncello|grappa|whisk|vodka|gin\\b|amaretto|brandy|cognac|sangria|ubriac|bab[aà] al|tiramis", "aceto|vinegar|analcolic|alcohol[- ]free|non[- ]alcoholic|senza alcol|0[.,]0"),
        Rule(
            FoodFlag.MEAT,
            "carne|manzo|vitell|bovin|bresaola|hamburger|burger|pollo|tacchino|agnello|coniglio|anatra|meat\\b|beef|veal|chicken|turkey\\b|lamb|mutton|duck|" +
                "keema|mangsho|mansa|murgh|kebab|shawarma|kibbeh|gyros|souvlaki|moussaka|lahmacun|rag[uù]|polpett|spezzatino|arrosto di|bolognese|lasagne|cotoletta",
            "$PLANT_BASED|soya|falafel|torta di riso|raviola bolognese|melanzan|pesce|fish"
        ),
        Rule(
            FoodFlag.GLUTEN,
            "pasta\\b|spaghett|penne|fusilli|rigatoni|farfalle|maccheroni|sedani,|tagliatelle|lasagne|tortell|ravioli|gnocc|cannelloni|orecchiette|gramigna|passatelli|" +
                "noodle|ramen|pane\\b|panino|pan bauletto|bread|pizz|focacci|piadin|tigell|crescentin|ciabatta|baguette|rosetta|grissin|tarall|fette biscottate|brezel|pretzel|laugen|" +
                "cornett|brioche|croissant|biscott|cookie|torta|cake|crostat|muffin|brownie|donut|ciambell|bombolon|krapfen|sfogli|strudel|plumcake|bign|cannol|tiramis|girella|ventaglio|treccia|saccottino|pain au|" +
                "farina|flour\\b|atta\\b|semolin|semola|suji|roti\\b|chapati|paratha|naan|luchi|bhatura|bhature|samosa|litti|thekua|daliya|bulgur|couscous|cous cous|farro|farrotto|orzo|seitan|" +
                "pita|wrap|d[uü]r[uü]m|kebab panino|baklava|spanakopita|bao\\b|dumpling|jiaozi|wonton|jianbing|roujiamo|impanat|in crosta|gratinat|birra|beer\\b|muesli|cereali",
            "senza glutine|gluten[- ]free|farina di ceci|chickpea flour|di riso integrale puro|besan"
        ),
        Rule(
            FoodFlag.MILK,
            "latte\\b|milk|formagg|cheese|mozzarella|parmigian|grana\\b|ricotta|burro\\b|butter|panna\\b|cream\\b|yogurt|skyr|dahi|curd|paneer|ghee|lassi|chaas|raita|chhena|kefir|ayran|" +
                "squacquerone|gorgonzola|zola\\b|scamorza|asiago|feta\\b|halloumi|tzatziki|primo sale|fiocchi di latte|burrata|stracchino|whey|cappuccino|macchiato|marocchino|gelato (?:artigianale )?crema|" +
                "pizz|besciamella|b[eé]chamel|tiramis|mishti doi|rosogolla|rasabali|korma|makhani|chai|lasagne|sorrentina|alla crema|cioccolato al latte",
            PLANT_MILK
        ),
        Rule(FoodFlag.EGG, "uov[oa]|albume|egg\\b|eggs\\b|omelette|frittata|carbonara|maionese|mayo|tagliatelle|lasagne|passatelli|tortell|dim kosha|bhurji|tiramis|meringa|zabaione|crema pasticcera", "$PLANT_BASED|paneer|eggplant"),
        Rule(FoodFlag.FISH, "pesce|fish\\b|salmon|tonno|tuna|merluzzo|nasello|orata|branzino|trota|persico|acciugh|anchov|sardin|sgombro|mackerel|cod\\b|macha|macher|ilish|surimi|nigiri"),
        Rule(FoodFlag.CRUSTACEANS, "gamber|shrimp|prawn|crab|granchi|aragost|lobster|scamp|chingudi|chingri"),
        Rule(FoodFlag.MOLLUSCS, "cozze|vongole|calamar|polpo|polip|seppi|squid|octopus|mussel|clam|oyster|ostric|scallop|capesant"),
        Rule(FoodFlag.NUTS, "mandorl|almond|noci\\b|walnut|nocciol|hazelnut|nutella|pistacch|pistachio|anacard|cashew|pecan|macadamia|gianduia|marzapane|pesto|baklava|torta di riso|cantucci", "noce moscata|noci di cocco"),
        Rule(FoodFlag.PEANUTS, "arachid|peanut|kung pao|satay"),
        Rule(FoodFlag.SOY, "soia|soy\\b|soya|tofu|edamame|miso|tempeh|tamari|shoyu|natto", "spaghetti di soia"),
        Rule(FoodFlag.SESAME, "sesam|tahin|hummus|baba ghanoush|moutabal|halva|gomasio"),
        Rule(FoodFlag.CELERY, "sedano|celery"),
        Rule(FoodFlag.MUSTARD, "senape|mustard|besara|shorshe"),
        Rule(FoodFlag.LUPIN, "lupin"),
        Rule(FoodFlag.SULPHITES, "vino\\b|wine\\b|spritz|prosecco|lambrusco|pignoletto", "aceto|vinegar")
    )

    fun guess(name: String): Set<FoodFlag> = rules.filter { it.matches(name) }.map { it.flag }.toSet()
}
