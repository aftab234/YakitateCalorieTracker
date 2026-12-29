package com.aftab234.yakitate.ui.pantry

import com.aftab234.yakitate.ui.components.RenameEntryDialog
import androidx.compose.material.icons.filled.Edit
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.ui.components.LogWhenRow
import com.aftab234.yakitate.ui.components.rememberLogWhenState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.remote.ImportedRecipeDraft
import com.aftab234.yakitate.data.repository.OnlineFoodSource
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.ui.components.AnimeHeroHeader
import com.aftab234.yakitate.ui.components.MacroChipRow
import com.aftab234.yakitate.ui.components.MensaTrayBuilderDialog
import com.aftab234.yakitate.ui.components.QuickLogFoodDialog
import com.aftab234.yakitate.ui.components.FoodWarningChips
import com.aftab234.yakitate.ui.components.LocalWellness
import com.aftab234.yakitate.ui.components.hideable
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.theme.AppThemeStyle
import com.aftab234.yakitate.ui.theme.LocalAppThemeStyle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val indianRegionalBrands = setOf(
    "indian",
    "odia",
    "bengali",
    "bihari",
    "north indian",
    "indian-italian"
)

private val bolognaCanteenBrands = setOf(
    "bologna canteens • primi piatti",
    "bologna canteens • secondi piatti",
    "bologna canteens • contorni",
    "bologna canteens • extra"
)

private val bakeryCafeBrands = setOf(
    "bakery • breads & rolls",
    "bakery • savory forno & bar",
    "bakery • sweet pastries & cafe"
)

private val bolognaStudentBrands = setOf(
    "bologna",
    "bologna drinks",
    "middle eastern",
    "greek",
    "asian bologna",
    "bar italia",
    "forno",
    "ristorante",
    "salumi",
    "latticini",
    "dispensa italia"
) + bolognaCanteenBrands + bakeryCafeBrands

private val globalStreetBrands = setOf(
    "middle eastern",
    "greek",
    "asian bologna"
)

private enum class FoodCuisineFilter(val labelEn: String, val labelIt: String) {
    ALL("All", "Tutto"),
    BOLOGNA("Bologna", "Bologna"),
    BOLOGNA_CANTEENS("UniBo Canteens", "Mensa UniBo"),
    BAKERY_CAFE("Bakery & Cafe", "Forno & Bar"),
    DRINKS("Drinks", "Bevande"),
    MIDDLE_EASTERN("Kebab / Lebanese", "Kebab / Libanese"),
    GREEK("Greek", "Greco"),
    ASIAN("Chinese / Asian", "Cinese / Asiatico"),
    ODIA("Odia", "Odia"),
    BENGALI("Bengali", "Bengalese"),
    BIHARI("Bihari", "Bihari"),
    NORTH_INDIAN("North Indian", "Nord India"),
    INDIAN("Indian", "Indiano"),
    INDIAN_ITALIAN("Indian-Italian", "Indo-Italiano"),
    ITALIAN_WHOLE("Italian / Whole", "Italiano / Integrale");

    fun localizedLabel(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

private enum class CanteenCourseFilter(val labelEn: String, val labelIt: String) {
    ALL("All Mensa", "Tutta Mensa"),
    PRIMI("Primi Piatti", "Primi Piatti"),
    SECONDI("Secondi Piatti", "Secondi Piatti"),
    CONTORNI("Contorni", "Contorni"),
    EXTRA("Pane & Extra", "Pane & Extra");

    fun localizedLabel(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

private enum class BakerySubFilter(val labelEn: String, val labelIt: String) {
    ALL("All Bakery", "Tutto Forno"),
    BREADS("Breads & Rolls", "Pane & Panini"),
    SAVORY("Savory Forno & Bar", "Salato Forno & Bar"),
    SWEET("Sweet Pastries & Cafe", "Dolci, Brioche & Bar");

    fun localizedLabel(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

private enum class RecipeCategoryFilter(val labelEn: String, val labelIt: String) {
    ALL("All", "Tutto"),
    BOLOGNA("Bologna", "Bologna"),
    ODIA("Odia", "Odia"),
    BENGALI("Bengali", "Bengalese"),
    BIHARI("Bihari", "Bihari"),
    NORTH_INDIAN("North Indian", "Nord India"),
    INDIAN("Indian", "Indiano"),
    INDIAN_ITALIAN("Indian-Italian", "Indo-Italiano"),
    CUSTOM("Custom", "Personalizzate");

    fun localizedLabel(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

private fun recipeCategoryLabel(notes: String, isItalian: Boolean = false): String =
    when (recipeCategoryPrefixes.firstOrNull { (prefix, _) -> notes.startsWith(prefix) }?.second) {
        "UniBo Canteens" -> if (isItalian) "Mensa UniBo" else "UniBo Canteens"
        "North Indian" -> if (isItalian) "Nord India" else "North Indian"
        "Bengali" -> if (isItalian) "Bengalese" else "Bengali"
        "Indian" -> if (isItalian) "Indiano" else "Indian"
        "Indian-Italian" -> if (isItalian) "Indo-Italiano" else "Indian-Italian"
        null -> if (isItalian) "Personale" else "Custom"
        else -> recipeCategoryPrefixes.firstOrNull { (prefix, _) -> notes.startsWith(prefix) }?.second ?: "Custom"
    }

private val recipeCategoryPrefixes = listOf(
    "[Indian-Italian]" to "Indian-Italian",
    "[North Indian]" to "North Indian",
    "[Bologna Canteens]" to "UniBo Canteens",
    "[Bologna]" to "Bologna",
    "[Odia]" to "Odia",
    "[Bengali]" to "Bengali",
    "[Bihari]" to "Bihari",
    "[Indian]" to "Indian"
)

private val allIndianRecipeLabels = setOf(
    "Odia",
    "Bengali",
    "Bihari",
    "North Indian",
    "Indian",
    "Indian-Italian"
)

private fun cleanRecipeNotes(notes: String): String {
    val matchedPrefix = recipeCategoryPrefixes.firstOrNull { (prefix, _) -> notes.startsWith(prefix) }?.first
    return if (matchedPrefix != null) notes.removePrefix(matchedPrefix).trim() else notes.trim()
}

@Composable
fun PantryRecipesScreen(
    searchQuery: String,
    verifiedOnly: Boolean,
    foods: List<FoodItemEntity>,
    recipes: List<RecipeWithIngredients>,
    mensaFoods: List<FoodItemEntity>,
    defaultMealSlot: MealSlot,
    hasReadyVisionProvider: Boolean = false,
    onlineSearchResults: List<FoodItemEntity> = emptyList(),
    onlineSearchBusy: Boolean = false,
    onlineSearchError: String? = null,
    onSearchOnlineFoods: (String, OnlineFoodSource) -> Unit = { _, _ -> },
    onClearOnlineSearch: () -> Unit = {},
    onCacheOnlineFood: suspend (FoodItemEntity) -> FoodItemEntity = { it },
    onSearchQueryChange: (String) -> Unit,
    onVerifiedOnlyChange: (Boolean) -> Unit,
    onLogFood: (FoodItemEntity, Double, MealSlot, String, LogMoment) -> Unit,
    onLogMensaTray: (List<FoodItemEntity>, MealSlot, LogMoment) -> Unit,
    onGuessMensaTray: (suspend (ByteArray) -> Result<MensaTrayGuess>)? = null,
    onDescribeMensaTrayWithAi: (suspend (String) -> Result<MensaTrayGuess>)? = null,
    onAskAiExtrapolate: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)? = null,
    onSaveFood: (FoodItemEntity) -> Unit,
    onDeleteFood: (FoodItemEntity) -> Unit,
    onVerifyFoodViaOcr: (FoodItemEntity) -> Unit,
    onSaveRecipe: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit,
    onDeleteRecipe: (RecipeEntity) -> Unit,
    onLogRecipe: (RecipeWithIngredients, Double, MealSlot, LogMoment) -> Unit,
    onImportRecipeUrl: suspend (String) -> Result<ImportedRecipeDraft>,
    onParsePastedRecipe: suspend (String, Double, String) -> ImportedRecipeDraft,
    onRenameFood: (FoodItemEntity, String, Boolean) -> Unit = { _, _, _ -> },
    onRenameRecipe: (RecipeEntity, String, Boolean) -> Unit = { _, _, _ -> },
    countFoodDiaryEntries: suspend (FoodItemEntity) -> Int = { 0 },
    countRecipeDiaryEntries: suspend (RecipeEntity) -> Int = { 0 }
) {
    val s = LocalAppStrings.current
    val hideNumbers = LocalWellness.current.hideNumbers
    val themeStyle = LocalAppThemeStyle.current
    val scope = rememberCoroutineScope()
    var selectedOnlineSource by remember { mutableStateOf(OnlineFoodSource.OFF_ITALY) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var foodCuisineFilter by remember { mutableStateOf(FoodCuisineFilter.ALL) }
    var canteenCourseFilter by remember { mutableStateOf(CanteenCourseFilter.ALL) }
    var bakerySubFilter by remember { mutableStateOf(BakerySubFilter.ALL) }
    var recipeQuery by remember { mutableStateOf("") }
    var recipeCategoryFilter by remember { mutableStateOf(RecipeCategoryFilter.ALL) }
    var selectedFoodForLog by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFoodDialog by remember { mutableStateOf(false) }
    var showCreateRecipeDialog by remember { mutableStateOf(false) }
    var showMensaTrayDialog by remember { mutableStateOf(false) }
    var selectedRecipeForLog by remember { mutableStateOf<RecipeWithIngredients?>(null) }
    var renamingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var renamingRecipe by remember { mutableStateOf<RecipeEntity?>(null) }

    val displayedFoods = remember(foods, foodCuisineFilter, canteenCourseFilter, bakerySubFilter) {
        when (foodCuisineFilter) {
            FoodCuisineFilter.ALL -> foods
            FoodCuisineFilter.BOLOGNA -> foods.filter {
                it.brand.trim().lowercase() in bolognaStudentBrands
            }
            FoodCuisineFilter.BOLOGNA_CANTEENS -> foods.filter { food ->
                val b = food.brand.trim().lowercase()
                when (canteenCourseFilter) {
                    CanteenCourseFilter.ALL -> b in bolognaCanteenBrands
                    CanteenCourseFilter.PRIMI -> b == "bologna canteens • primi piatti"
                    CanteenCourseFilter.SECONDI -> b == "bologna canteens • secondi piatti"
                    CanteenCourseFilter.CONTORNI -> b == "bologna canteens • contorni"
                    CanteenCourseFilter.EXTRA -> b == "bologna canteens • extra"
                }
            }
            FoodCuisineFilter.BAKERY_CAFE -> foods.filter { food ->
                val b = food.brand.trim().lowercase()
                val n = food.name.lowercase()
                val isBread = b == "bakery • breads & rolls" || (b == "forno" && "pane" in n)
                val isSavory = b == "bakery • savory forno & bar" ||
                    (b == "forno" && "focaccia" in n) ||
                    (b == "bologna" && ("pizza al taglio" in n || "focaccia" in n || "tramezzino" in n || "panino con mortadella" in n))
                val isSweet = b == "bakery • sweet pastries & cafe" || "cornetto" in n || "brioche" in n || "torta di riso" in n
                when (bakerySubFilter) {
                    BakerySubFilter.ALL -> isBread || isSavory || isSweet
                    BakerySubFilter.BREADS -> isBread
                    BakerySubFilter.SAVORY -> isSavory
                    BakerySubFilter.SWEET -> isSweet
                }
            }
            FoodCuisineFilter.DRINKS -> foods.filter { food ->
                val b = food.brand.trim().lowercase()
                val n = food.name.lowercase()
                b == "bologna drinks" || b == "bar italia" ||
                    "matcha" in n || "boba" in n || "spritz" in n || "caffè" in n ||
                    "cappuccino" in n || "chai" in n || "sharbat" in n || "ayran" in n ||
                    "tea" in n || "juice" in n || "birra" in n || "wine" in n
            }
            FoodCuisineFilter.MIDDLE_EASTERN -> foods.filter { it.brand.equals("Middle Eastern", ignoreCase = true) }
            FoodCuisineFilter.GREEK -> foods.filter { it.brand.equals("Greek", ignoreCase = true) }
            FoodCuisineFilter.ASIAN -> foods.filter { it.brand.equals("Asian Bologna", ignoreCase = true) }
            FoodCuisineFilter.ODIA -> foods.filter { it.brand.equals("Odia", ignoreCase = true) }
            FoodCuisineFilter.BENGALI -> foods.filter { it.brand.equals("Bengali", ignoreCase = true) }
            FoodCuisineFilter.BIHARI -> foods.filter { it.brand.equals("Bihari", ignoreCase = true) }
            FoodCuisineFilter.NORTH_INDIAN -> foods.filter { it.brand.equals("North Indian", ignoreCase = true) }
            FoodCuisineFilter.INDIAN -> foods.filter {
                it.brand.trim().lowercase() in indianRegionalBrands
            }
            FoodCuisineFilter.INDIAN_ITALIAN -> foods.filter {
                it.brand.equals("Indian-Italian", ignoreCase = true)
            }
            FoodCuisineFilter.ITALIAN_WHOLE -> foods.filter {
                val b = it.brand.trim().lowercase()
                b !in indianRegionalBrands && b !in globalStreetBrands
            }
        }
    }

    val displayedRecipes = remember(recipes, recipeQuery, recipeCategoryFilter) {
        val q = recipeQuery.trim().lowercase()
        recipes.filter { rw ->
            val cat = recipeCategoryLabel(rw.recipe.notes)
            val matchesCat = when (recipeCategoryFilter) {
                RecipeCategoryFilter.ALL -> true
                RecipeCategoryFilter.BOLOGNA -> cat == "Bologna"
                RecipeCategoryFilter.ODIA -> cat == "Odia"
                RecipeCategoryFilter.BENGALI -> cat == "Bengali"
                RecipeCategoryFilter.BIHARI -> cat == "Bihari"
                RecipeCategoryFilter.NORTH_INDIAN -> cat == "North Indian"
                RecipeCategoryFilter.INDIAN -> cat in allIndianRecipeLabels
                RecipeCategoryFilter.INDIAN_ITALIAN -> cat == "Indian-Italian"
                RecipeCategoryFilter.CUSTOM -> cat == "Custom"
            }
            val matchesQuery = q.isEmpty() ||
                rw.recipe.name.lowercase().contains(q) ||
                rw.recipe.notes.lowercase().contains(q) ||
                rw.ingredients.any { it.ingredientName.lowercase().contains(q) }
            matchesCat && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) showCreateFoodDialog = true
                    else showCreateRecipeDialog = true
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                AnimeHeroHeader(
                    bannerRes = if (themeStyle == AppThemeStyle.NEW_YEAR) {
                        R.drawable.pantry_recipes_banner_new_year
                    } else {
                        R.drawable.pantry_recipes_banner
                    },
                    title = s.pantryTitle,
                    subtitle = s.pantrySubtitle,
                    height = 114.dp
                )
            }
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            s.tabFoodsPantry,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            "${s.tabRecipes} (${recipes.size})",
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                )
            }

            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { next ->
                            onSearchQueryChange(next)
                            if (next.trim().length < 2 && (onlineSearchResults.isNotEmpty() || onlineSearchError != null)) {
                                onClearOnlineSearch()
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text(s.searchPantryHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (searchQuery.trim().length >= 2) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (s.isItalian) "Cerca Online" else "Search Online",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (onlineSearchResults.isNotEmpty() || onlineSearchError != null) {
                                            TextButton(onClick = onClearOnlineSearch) {
                                                Text(if (s.isItalian) "Pulisci" else "Clear")
                                            }
                                        }
                                        Button(
                                            enabled = !onlineSearchBusy,
                                            onClick = { onSearchOnlineFoods(searchQuery, selectedOnlineSource) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            if (onlineSearchBusy) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Text(if (s.isItalian) "Cerca" else "Search")
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OnlineFoodSource.entries.forEach { src ->
                                        FilterChip(
                                            selected = selectedOnlineSource == src,
                                            onClick = { selectedOnlineSource = src },
                                            label = { Text(if (s.isItalian) src.labelIt else src.labelEn) }
                                        )
                                    }
                                }
                                onlineSearchError?.let { err ->
                                    Text(
                                        err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (onlineSearchResults.isNotEmpty()) {
                                    onlineSearchResults.take(8).forEach { onlineFood ->
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    scope.launch {
                                                        val cached = onCacheOnlineFood(onlineFood)
                                                        selectedFoodForLog = cached
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(onlineFood.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                                    val meta = buildList {
                                                        if (onlineFood.brand.isNotBlank()) add(onlineFood.brand)
                                                        if (!hideNumbers) add("${onlineFood.kcalPer100g.roundToInt()} kcal / 100${onlineFood.unit}")
                                                    }
                                                    if (meta.isNotEmpty()) {
                                                        Text(
                                                            meta.joinToString(" • "),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        onlineFood.source,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = verifiedOnly,
                            onClick = { onVerifiedOnlyChange(!verifiedOnly) },
                            label = { Text(s.verifiedOnlyChip) }
                        )
                        FoodCuisineFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = foodCuisineFilter == filter,
                                onClick = { foodCuisineFilter = filter },
                                label = { Text(filter.localizedLabel(s.isItalian)) }
                            )
                        }
                    }

                    if (foodCuisineFilter == FoodCuisineFilter.BOLOGNA_CANTEENS) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CanteenCourseFilter.entries.forEach { courseFilter ->
                                FilterChip(
                                    selected = canteenCourseFilter == courseFilter,
                                    onClick = { canteenCourseFilter = courseFilter },
                                    label = { Text(courseFilter.localizedLabel(s.isItalian)) }
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    s.mensaBannerInPantry,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = { showMensaTrayDialog = true }) {
                                    Text(s.buildMensaTrayBtn)
                                }
                            }
                        }
                    } else if (foodCuisineFilter == FoodCuisineFilter.BAKERY_CAFE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BakerySubFilter.entries.forEach { subFilter ->
                                FilterChip(
                                    selected = bakerySubFilter == subFilter,
                                    onClick = { bakerySubFilter = subFilter },
                                    label = { Text(subFilter.localizedLabel(s.isItalian)) }
                                )
                            }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedFoods, key = { it.id }) { food ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedFoodForLog = food }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(food.name, fontWeight = FontWeight.SemiBold)
                                            if (food.isVerifiedPantry) {
                                                Spacer(Modifier.width(6.dp))
                                                Icon(
                                                    Icons.Default.Verified,
                                                    contentDescription = "Verified",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        val labelParts = buildList {
                                            if (food.brand.isNotBlank()) add(food.brand)
                                            if (!hideNumbers) add("${food.kcalPer100g.roundToInt()} kcal / 100${food.unit}")
                                        }
                                        if (labelParts.isNotEmpty()) Text(
                                            labelParts.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MacroChipRow(
                                            protein = food.proteinPer100g,
                                            carbs = food.carbsPer100g,
                                            fat = food.fatPer100g,
                                            fiber = food.fiberPer100g.takeIf { it > 0.0 }
                                        )
                                        FoodWarningChips(food.name, food.tags)
                                    }
                                    IconButton(onClick = { renamingFood = food }) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = if (s.isItalian) "Rinomina" else "Rename",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            food.source,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = recipeQuery,
                        onValueChange = { recipeQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text(s.searchRecipesHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecipeCategoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = recipeCategoryFilter == filter,
                                onClick = { recipeCategoryFilter = filter },
                                label = { Text(filter.localizedLabel(s.isItalian)) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (displayedRecipes.isEmpty()) {
                            item {
                                Text(
                                    if (s.isItalian) {
                                        "Nessuna ricetta trovata. Tocca + per creare una ricetta dalla dispensa."
                                    } else {
                                        "No matching recipes. Tap + to create a custom recipe from pantry ingredients."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(displayedRecipes, key = { it.recipe.id }) { recipeWith ->
                                val r = recipeWith.recipe
                                val srv = r.servings.coerceAtLeast(1.0)
                                val category = recipeCategoryLabel(r.notes, s.isItalian)
                                val tip = cleanRecipeNotes(r.notes)
                                val ingPreview = recipeWith.ingredients
                                    .take(4)
                                    .joinToString(", ") { "${it.ingredientName} (${it.grams.roundToInt()}g)" }

                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedRecipeForLog = recipeWith }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        r.name,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            category,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    if (s.isItalian) {
                                                        "${recipeWith.ingredients.size} ingredienti • ${r.servings} porz.${hideable(" • ${(recipeWith.totalKcal / srv).roundToInt()} kcal / porz.")}"
                                                    } else {
                                                        "${recipeWith.ingredients.size} ingredients • ${r.servings} serving(s)${hideable(" • ${(recipeWith.totalKcal / srv).roundToInt()} kcal / serving")}"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                MacroChipRow(
                                                    protein = recipeWith.totalProtein / srv,
                                                    carbs = recipeWith.totalCarbs / srv,
                                                    fat = recipeWith.totalFat / srv,
                                                    fiber = (recipeWith.totalFiber / srv).takeIf { it > 0.0 }
                                                )
                                            }
                                            IconButton(onClick = { renamingRecipe = r }) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = if (s.isItalian) "Rinomina ricetta" else "Rename recipe",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { onDeleteRecipe(r) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete recipe")
                                            }
                                        }

                                        if (ingPreview.isNotBlank()) {
                                            Text(
                                                ingPreview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (tip.isNotBlank()) {
                                            Text(
                                                tip,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingFood?.let { food ->
        RenameEntryDialog(
            currentName = food.name,
            countDiaryEntries = { countFoodDiaryEntries(food) },
            onDismiss = { renamingFood = null },
            onRename = { newName, alsoInDiary ->
                renamingFood = null
                onRenameFood(food, newName, alsoInDiary)
            }
        )
    }

    renamingRecipe?.let { recipe ->
        RenameEntryDialog(
            currentName = recipe.name,
            countDiaryEntries = { countRecipeDiaryEntries(recipe) },
            onDismiss = { renamingRecipe = null },
            onRename = { newName, alsoInDiary ->
                renamingRecipe = null
                onRenameRecipe(recipe, newName, alsoInDiary)
            }
        )
    }

    selectedFoodForLog?.let { food ->
        QuickLogFoodDialog(
            food = food,
            initialMealSlot = defaultMealSlot,
            badgeLabel = if (food.isVerifiedPantry) {
                if (s.isItalian) "Dispensa Verificata" else "Verified Pantry"
            } else food.source,
            referenceFoods = foods,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            onDismiss = { selectedFoodForLog = null },
            onVerifyLabel = {
                selectedFoodForLog = null
                onVerifyFoodViaOcr(food)
            },
            onUpdateDefaultServing = { updated -> onSaveFood(updated) },
            onConfirmLog = { updatedFood, grams, slot, at ->
                selectedFoodForLog = null
                onLogFood(updatedFood, grams, slot, "PANTRY", at)
            }
        )
    }

    if (showCreateFoodDialog) {
        CreateFoodDialog(
            onDismiss = { showCreateFoodDialog = false },
            onSave = { item ->
                onSaveFood(item)
                showCreateFoodDialog = false
            }
        )
    }

    if (showCreateRecipeDialog) {
        CreateRecipeDialog(
            availableFoods = foods,
            onDismiss = { showCreateRecipeDialog = false },
            onImportRecipeUrl = onImportRecipeUrl,
            onParsePastedRecipe = onParsePastedRecipe,
            onSave = { recipe, ingredients ->
                onSaveRecipe(recipe, ingredients)
                showCreateRecipeDialog = false
            }
        )
    }

    if (showMensaTrayDialog) {
        MensaTrayBuilderDialog(
            mensaFoods = mensaFoods,
            defaultMealSlot = defaultMealSlot,
            hasReadyAiProvider = hasReadyVisionProvider,
            onGuessTrayWithAi = onGuessMensaTray,
            onDescribeTrayWithAi = onDescribeMensaTrayWithAi,
            onDismiss = { showMensaTrayDialog = false },
            onConfirmLogTray = { items, slot, at ->
                onLogMensaTray(items, slot, at)
                showMensaTrayDialog = false
            }
        )
    }

    selectedRecipeForLog?.let { rec ->
        LogRecipeDialog(
            recipeWith = rec,
            defaultMealSlot = defaultMealSlot,
            onDismiss = { selectedRecipeForLog = null },
            onConfirm = { servings, slot, at ->
                onLogRecipe(rec, servings, slot, at)
                selectedRecipeForLog = null
            }
        )
    }
}

@Composable
private fun CreateFoodDialog(
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("0") }
    var c by remember { mutableStateOf("0") }
    var f by remember { mutableStateOf("0") }
    var basisG by remember { mutableStateOf("100") }
    var servingG by remember { mutableStateOf("100") }
    var unitChoice by remember { mutableStateOf(MeasurementUnit.GRAMS) }
    val unitSuffix = unitChoice

    val basisVal = basisG.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 100.0
    val pvPreview = p.replace(',', '.').toDoubleOrNull() ?: 0.0
    val cvPreview = c.replace(',', '.').toDoubleOrNull() ?: 0.0
    val fvPreview = f.replace(',', '.').toDoubleOrNull() ?: 0.0
    val kvPreview = kcal.replace(',', '.').toDoubleOrNull() ?: (4 * pvPreview + 4 * cvPreview + 9 * fvPreview)
    val scalePreview = 100.0 / basisVal

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newFoodTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(if (s.isItalian) "Nome" else "Name") }, singleLine = true)
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(if (s.isItalian) "Marca (opzionale)" else "Brand (optional)") }, singleLine = true)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (s.isItalian) "Unità:" else "Unit:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    FilterChip(
                        selected = unitChoice == MeasurementUnit.GRAMS,
                        onClick = { unitChoice = MeasurementUnit.GRAMS },
                        label = { Text("g") }
                    )
                    FilterChip(
                        selected = unitChoice == MeasurementUnit.ML,
                        onClick = { unitChoice = MeasurementUnit.ML },
                        label = { Text("ml") }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = basisG,
                        onValueChange = { basisG = it },
                        label = { Text(if (s.isItalian) "Valori per ($unitSuffix)" else "Values per ($unitSuffix)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = servingG,
                        onValueChange = { servingG = it },
                        label = { Text(if (s.isItalian) "Porzione ($unitSuffix)" else "Serving ($unitSuffix)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = {
                        Text(
                            if (kotlin.math.abs(basisVal - 100.0) <= 0.01) "kcal / 100$unitSuffix"
                            else "kcal / ${basisG.trim().ifBlank { "100" }} $unitSuffix"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = p,
                        onValueChange = { p = it },
                        label = { Text("P (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = c,
                        onValueChange = { c = it },
                        label = { Text("C (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = f,
                        onValueChange = { f = it },
                        label = { Text("F (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (kotlin.math.abs(basisVal - 100.0) > 0.01) {
                    Text(
                        if (s.isItalian) {
                            "→ Per 100$unitSuffix: ${(kvPreview * scalePreview).roundToInt()} kcal • P ${(pvPreview * scalePreview).roundToInt()}g • C ${(cvPreview * scalePreview).roundToInt()}g • G ${(fvPreview * scalePreview).roundToInt()}g"
                        } else {
                            "→ Per 100$unitSuffix: ${(kvPreview * scalePreview).roundToInt()} kcal • P ${(pvPreview * scalePreview).roundToInt()}g • C ${(cvPreview * scalePreview).roundToInt()}g • F ${(fvPreview * scalePreview).roundToInt()}g"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val pv = p.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val cv = c.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val fv = f.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val kv = kcal.replace(',', '.').toDoubleOrNull() ?: (4 * pv + 4 * cv + 9 * fv)
                    val factor = 100.0 / basisVal
                    val sg = servingG.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 } ?: 100.0
                    onSave(
                        FoodItemEntity(
                            name = name.trim(),
                            brand = brand.trim(),
                            kcalPer100g = kv * factor,
                            proteinPer100g = pv * factor,
                            carbsPer100g = cv * factor,
                            fatPer100g = fv * factor,
                            servingSizeGrams = sg,
                            servingLabel = "${sg.roundToInt()} $unitSuffix",
                            unit = unitSuffix,
                            source = "MANUAL",
                            isVerifiedPantry = true
                        )
                    )
                }
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun CreateRecipeDialog(
    availableFoods: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onImportRecipeUrl: suspend (String) -> Result<ImportedRecipeDraft>,
    onParsePastedRecipe: suspend (String, Double, String) -> ImportedRecipeDraft,
    onSave: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit
) {
    val s = LocalAppStrings.current
    var recipeName by remember { mutableStateOf("") }
    var servingsStr by remember { mutableStateOf("2") }
    var notesStr by remember { mutableStateOf("") }
    var pickerFilter by remember { mutableStateOf("") }
    var showImportSection by remember { mutableStateOf(false) }
    var importUrlStr by remember { mutableStateOf("") }
    var pastedLinesStr by remember { mutableStateOf("") }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var importBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val selectedIngredients = remember { mutableStateListOf<RecipeIngredientEntity>() }
    var pendingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var pendingGrams by remember { mutableStateOf("100") }

    val filteredFoods = remember(availableFoods, pickerFilter) {
        val q = pickerFilter.trim().lowercase()
        if (q.isEmpty()) availableFoods.take(20)
        else availableFoods.filter { it.name.lowercase().contains(q) || it.brand.lowercase().contains(q) }.take(20)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newRecipeTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showImportSection = !showImportSection },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (showImportSection) {
                            if (s.isItalian) "Nascondi Importa URL / Testo" else "Hide URL / Paste Importer"
                        } else s.pasteRecipeOrUrlBtn
                    )
                }

                if (showImportSection) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = importUrlStr,
                                onValueChange = { importUrlStr = it },
                                label = { Text(if (s.isItalian) "URL Ricetta https://" else "https:// Recipe URL") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = !importBusy && importUrlStr.trim().startsWith("https://"),
                                onClick = {
                                    importBusy = true
                                    importStatus = null
                                    scope.launch {
                                        onImportRecipeUrl(importUrlStr)
                                            .onSuccess { draft ->
                                                if (recipeName.isBlank()) recipeName = draft.title
                                                servingsStr = draft.servings.roundToInt().coerceAtLeast(1).toString()
                                                if (notesStr.isBlank() && draft.notes.isNotBlank()) notesStr = draft.notes
                                                var added = 0
                                                draft.ingredients.forEach { ing ->
                                                    val f = ing.matchedFood ?: return@forEach
                                                    selectedIngredients.add(
                                                        RecipeIngredientEntity(
                                                            recipeId = 0L,
                                                            foodItemId = f.id,
                                                            ingredientName = f.name,
                                                            grams = ing.grams,
                                                            kcalPer100g = f.kcalPer100g,
                                                            proteinPer100g = f.proteinPer100g,
                                                            carbsPer100g = f.carbsPer100g,
                                                            fatPer100g = f.fatPer100g,
                                                            fiberPer100g = f.fiberPer100g
                                                        )
                                                    )
                                                    added++
                                                }
                                                importStatus = if (s.isItalian) {
                                                    "Lette ${draft.ingredients.size} righe, abbinati $added ingredienti."
                                                } else {
                                                    "Parsed ${draft.ingredients.size} line(s), matched $added pantry ingredient(s)."
                                                }
                                            }
                                            .onFailure { err ->
                                                importStatus = "${if (s.isItalian) "Errore importazione URL" else "URL import failed"}: ${err.message}"
                                            }
                                        importBusy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (importBusy) (if (s.isItalian) "Scaricamento…" else "Fetching Recipe…") else s.importUrlBtn)
                            }

                            OutlinedTextField(
                                value = pastedLinesStr,
                                onValueChange = { pastedLinesStr = it },
                                label = {
                                    Text(if (s.isItalian) "Oppure incolla righe (es. 150g farina, 80g passata)" else "Or paste lines (e.g. 150g besan, 80g passata)")
                                },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                enabled = pastedLinesStr.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val srv = servingsStr.replace(',', '.').toDoubleOrNull() ?: 2.0
                                        val draft = onParsePastedRecipe(recipeName, srv, pastedLinesStr)
                                        var added = 0
                                        draft.ingredients.forEach { ing ->
                                            val f = ing.matchedFood ?: return@forEach
                                            selectedIngredients.add(
                                                RecipeIngredientEntity(
                                                    recipeId = 0L,
                                                    foodItemId = f.id,
                                                    ingredientName = f.name,
                                                    grams = ing.grams,
                                                    kcalPer100g = f.kcalPer100g,
                                                    proteinPer100g = f.proteinPer100g,
                                                    carbsPer100g = f.carbsPer100g,
                                                    fatPer100g = f.fatPer100g,
                                                    fiberPer100g = f.fiberPer100g
                                                )
                                            )
                                            added++
                                        }
                                        importStatus = if (s.isItalian) {
                                            "Abbinati $added su ${draft.ingredients.size} ingredienti."
                                        } else {
                                            "Matched $added of ${draft.ingredients.size} pasted ingredient(s)."
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (s.isItalian) "Abbina Righe Incollate" else "Match Pasted Lines")
                            }

                            importStatus?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = recipeName,
                    onValueChange = { recipeName = it },
                    label = { Text(if (s.isItalian) "Nome Ricetta (es. Palak Paneer)" else "Recipe Name (e.g. Palak Paneer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = servingsStr,
                    onValueChange = { servingsStr = it },
                    label = { Text(if (s.isItalian) "Porzioni" else "Servings") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesStr,
                    onValueChange = { notesStr = it },
                    label = { Text(s.noteOptional) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedIngredients.isNotEmpty()) {
                    Text(
                        "${if (s.isItalian) "Ingredienti" else "Ingredients"} (${selectedIngredients.size}):",
                        style = MaterialTheme.typography.labelMedium
                    )
                    selectedIngredients.forEachIndexed { idx, ing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${ing.ingredientName} (${ing.grams.roundToInt()} g)", modifier = Modifier.weight(1f))
                            IconButton(onClick = { selectedIngredients.removeAt(idx) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pickerFilter,
                    onValueChange = { pickerFilter = it },
                    label = { Text(if (s.isItalian) "Filtra alimenti da aggiungere" else "Filter foods to add") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                filteredFoods.forEach { food ->
                    OutlinedButton(
                        onClick = {
                            pendingFood = food
                            pendingGrams = food.servingSizeGrams.roundToInt().toString()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ ${food.name}${hideable(" (${food.kcalPer100g.roundToInt()} kcal/100g)")}")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = recipeName.isNotBlank() && selectedIngredients.isNotEmpty(),
                onClick = {
                    val srv = servingsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0
                    val totalG = selectedIngredients.sumOf { it.grams }
                    onSave(
                        RecipeEntity(
                            name = recipeName.trim(),
                            servings = srv,
                            totalCookedGrams = totalG,
                            notes = notesStr.trim()
                        ),
                        selectedIngredients.toList()
                    )
                }
            ) { Text(if (s.isItalian) "Salva Ricetta" else "Save Recipe") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )

    pendingFood?.let { food ->
        AlertDialog(
            onDismissRequest = { pendingFood = null },
            title = { Text("${s.add} ${food.name}") },
            text = {
                OutlinedTextField(
                    value = pendingGrams,
                    onValueChange = { pendingGrams = it },
                    label = { Text(if (s.isItalian) "Grammi" else "Grams") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val g = pendingGrams.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
                    selectedIngredients.add(
                        RecipeIngredientEntity(
                            recipeId = 0L,
                            foodItemId = food.id,
                            ingredientName = food.name,
                            grams = g,
                            kcalPer100g = food.kcalPer100g,
                            proteinPer100g = food.proteinPer100g,
                            carbsPer100g = food.carbsPer100g,
                            fatPer100g = food.fatPer100g,
                            fiberPer100g = food.fiberPer100g
                        )
                    )
                    pendingFood = null
                }) { Text(s.add) }
            },
            dismissButton = { TextButton(onClick = { pendingFood = null }) { Text(s.cancel) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogRecipeDialog(
    recipeWith: RecipeWithIngredients,
    defaultMealSlot: MealSlot,
    onDismiss: () -> Unit,
    onConfirm: (servings: Double, mealSlot: MealSlot, at: LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    var servingsStr by remember { mutableStateOf("1") }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)
    val srvVal = servingsStr.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
    val baseSrv = recipeWith.recipe.servings.coerceAtLeast(0.1)
    val ratio = srvVal / baseSrv
    val kcal = (recipeWith.totalKcal * ratio).roundToInt()
    val protein = (recipeWith.totalProtein * ratio).roundToInt()
    val carbs = (recipeWith.totalCarbs * ratio).roundToInt()
    val fat = (recipeWith.totalFat * ratio).roundToInt()
    val tip = cleanRecipeNotes(recipeWith.recipe.notes)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(recipeWith.recipe.name, fontWeight = FontWeight.Bold)
                Text(
                    if (s.isItalian) {
                        "${recipeCategoryLabel(recipeWith.recipe.notes, true)} • ${recipeWith.recipe.servings} porz."
                    } else {
                        "${recipeCategoryLabel(recipeWith.recipe.notes, false)} • Makes ${recipeWith.recipe.servings} serving(s)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!LocalWellness.current.hideNumbers) Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "${if (s.isItalian) "Selezionato" else "Selected"}: $kcal kcal  •  P ${protein}g  C ${carbs}g  F ${fat}g",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (tip.isNotBlank()) {
                    Text(
                        tip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Text(
                    if (s.isItalian) "Ingredienti Ricetta Intera:" else "Full Batch Ingredients:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                recipeWith.ingredients.forEach { ing ->
                    val ingKcal = (ing.kcalPer100g * ing.grams / 100.0).roundToInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("• ${ing.ingredientName} (${ing.grams.roundToInt()} g)", style = MaterialTheme.typography.bodySmall)
                            FoodWarningChips(ing.ingredientName)
                        }
                        Text(hideable("$ingKcal kcal"), style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = servingsStr,
                    onValueChange = { servingsStr = it },
                    label = { Text(if (s.isItalian) "Porzioni da registrare" else "Servings to log") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("0.5", "1", "1.5", "2").forEach { mult ->
                        AssistChip(
                            onClick = { servingsStr = mult },
                            label = { Text("${mult}x") }
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(srvVal, mealSlot, logWhen.moment) }) {
                Text(s.logKcalPrefix + hideable(" $kcal kcal"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}
