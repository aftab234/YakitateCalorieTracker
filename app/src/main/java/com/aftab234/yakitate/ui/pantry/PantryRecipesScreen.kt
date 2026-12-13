package com.aftab234.yakitate.ui.pantry

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.ui.components.QuickLogFoodDialog
import kotlin.math.roundToInt

@Composable
fun PantryRecipesScreen(
    searchQuery: String,
    verifiedOnly: Boolean,
    foods: List<FoodItemEntity>,
    recipes: List<RecipeWithIngredients>,
    defaultMealSlot: MealSlot,
    onSearchQueryChange: (String) -> Unit,
    onVerifiedOnlyChange: (Boolean) -> Unit,
    onLogFood: (FoodItemEntity, Double, MealSlot, String) -> Unit,
    onSaveFood: (FoodItemEntity) -> Unit,
    onDeleteFood: (FoodItemEntity) -> Unit,
    onVerifyFoodViaOcr: (FoodItemEntity) -> Unit,
    onSaveRecipe: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit,
    onDeleteRecipe: (RecipeEntity) -> Unit,
    onLogRecipe: (RecipeWithIngredients, Double, MealSlot) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedFoodForLog by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFoodDialog by remember { mutableStateOf(false) }
    var showCreateRecipeDialog by remember { mutableStateOf(false) }
    var selectedRecipeForLog by remember { mutableStateOf<RecipeWithIngredients?>(null) }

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
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Foods & Pantry") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Recipes (${recipes.size})") })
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
                        onValueChange = onSearchQueryChange,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("Search foods, brands (offline FTS)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = verifiedOnly,
                            onClick = { onVerifiedOnlyChange(!verifiedOnly) },
                            label = { Text("Verified Pantry Only") }
                        )
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(foods, key = { it.id }) { food ->
                            Card(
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
                                    Column(modifier = Modifier.weight(1f)) {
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
                                        val subtitleParts = buildList {
                                            if (food.brand.isNotBlank()) add(food.brand)
                                            add("${food.kcalPer100g.roundToInt()} kcal/100g")
                                            add("P ${food.proteinPer100g.roundToInt()}g C ${food.carbsPer100g.roundToInt()}g F ${food.fatPer100g.roundToInt()}g")
                                        }
                                        Text(
                                            subtitleParts.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Badge { Text(food.source) }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (recipes.isEmpty()) {
                        item {
                            Text(
                                "No homemade recipes yet. Tap + to combine pantry ingredients into a reusable recipe.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(recipes, key = { it.recipe.id }) { recipeWith ->
                            val r = recipeWith.recipe
                            val srv = r.servings.coerceAtLeast(1.0)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedRecipeForLog = recipeWith }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${recipeWith.ingredients.size} ingredients • ${r.servings} serving(s) • " +
                                                "${(recipeWith.totalKcal / srv).roundToInt()} kcal / serving",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "Per serving: P ${(recipeWith.totalProtein / srv).roundToInt()}g  " +
                                                "C ${(recipeWith.totalCarbs / srv).roundToInt()}g  " +
                                                "F ${(recipeWith.totalFat / srv).roundToInt()}g",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    IconButton(onClick = { onDeleteRecipe(r) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete recipe")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedFoodForLog?.let { food ->
        QuickLogFoodDialog(
            food = food,
            initialMealSlot = defaultMealSlot,
            badgeLabel = if (food.isVerifiedPantry) "Verified Pantry" else food.source,
            onDismiss = { selectedFoodForLog = null },
            onVerifyLabel = {
                selectedFoodForLog = null
                onVerifyFoodViaOcr(food)
            },
            onConfirmLog = { grams, slot ->
                selectedFoodForLog = null
                onLogFood(food, grams, slot, "PANTRY")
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
            onSave = { recipe, ingredients ->
                onSaveRecipe(recipe, ingredients)
                showCreateRecipeDialog = false
            }
        )
    }

    selectedRecipeForLog?.let { rec ->
        LogRecipeDialog(
            recipeWith = rec,
            defaultMealSlot = defaultMealSlot,
            onDismiss = { selectedRecipeForLog = null },
            onConfirm = { servings, slot ->
                onLogRecipe(rec, servings, slot)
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
    var name by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("0") }
    var c by remember { mutableStateOf("0") }
    var f by remember { mutableStateOf("0") }
    var servingG by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Pantry Food (per 100g)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand (optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it },
                        label = { Text("kcal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = servingG,
                        onValueChange = { servingG = it },
                        label = { Text("Serving (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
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
                    val sg = servingG.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 } ?: 100.0
                    onSave(
                        FoodItemEntity(
                            name = name.trim(),
                            brand = brand.trim(),
                            kcalPer100g = kv,
                            proteinPer100g = pv,
                            carbsPer100g = cv,
                            fatPer100g = fv,
                            servingSizeGrams = sg,
                            servingLabel = "${sg.roundToInt()} g",
                            source = "MANUAL",
                            isVerifiedPantry = true
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateRecipeDialog(
    availableFoods: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onSave: (RecipeEntity, List<RecipeIngredientEntity>) -> Unit
) {
    var recipeName by remember { mutableStateOf("") }
    var servingsStr by remember { mutableStateOf("2") }
    var pickerFilter by remember { mutableStateOf("") }
    val selectedIngredients = remember { mutableStateListOf<RecipeIngredientEntity>() }
    var pendingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var pendingGrams by remember { mutableStateOf("100") }

    val filteredFoods = remember(availableFoods, pickerFilter) {
        val q = pickerFilter.trim().lowercase()
        if (q.isEmpty()) availableFoods.take(15)
        else availableFoods.filter { it.name.lowercase().contains(q) || it.brand.lowercase().contains(q) }.take(15)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Homemade Recipe") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = recipeName,
                    onValueChange = { recipeName = it },
                    label = { Text("Recipe Name (e.g. Pasta al Pollo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = servingsStr,
                    onValueChange = { servingsStr = it },
                    label = { Text("Servings") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedIngredients.isNotEmpty()) {
                    Text("Ingredients (${selectedIngredients.size}):", style = MaterialTheme.typography.labelMedium)
                    selectedIngredients.forEachIndexed { idx, ing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${ing.ingredientName} (${ing.grams.roundToInt()} g)", modifier = Modifier.weight(1f))
                            IconButton(onClick = { selectedIngredients.removeAt(idx) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pickerFilter,
                    onValueChange = { pickerFilter = it },
                    label = { Text("Filter foods to add") },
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
                        Text("+ ${food.name} (${food.kcalPer100g.roundToInt()} kcal/100g)")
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
                            totalCookedGrams = totalG
                        ),
                        selectedIngredients.toList()
                    )
                }
            ) { Text("Save Recipe") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    pendingFood?.let { food ->
        AlertDialog(
            onDismissRequest = { pendingFood = null },
            title = { Text("Add ${food.name}") },
            text = {
                OutlinedTextField(
                    value = pendingGrams,
                    onValueChange = { pendingGrams = it },
                    label = { Text("Grams") },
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
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { pendingFood = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LogRecipeDialog(
    recipeWith: RecipeWithIngredients,
    defaultMealSlot: MealSlot,
    onDismiss: () -> Unit,
    onConfirm: (servings: Double, mealSlot: MealSlot) -> Unit
) {
    var servingsStr by remember { mutableStateOf("1") }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val srvVal = servingsStr.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0
    val baseSrv = recipeWith.recipe.servings.coerceAtLeast(0.1)
    val kcal = (recipeWith.totalKcal * (srvVal / baseSrv)).roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log ${recipeWith.recipe.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = servingsStr,
                    onValueChange = { servingsStr = it },
                    label = { Text("Servings (recipe makes ${recipeWith.recipe.servings})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(selected = mealSlot == slot, onClick = { mealSlot = slot }, label = { Text(slot.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(srvVal, mealSlot) }) {
                Text("Log $kcal kcal")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
