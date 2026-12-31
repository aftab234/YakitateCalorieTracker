package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.wellness.PantryMealPlanner
import com.aftab234.yakitate.domain.wellness.PlannedMeal
import com.aftab234.yakitate.domain.wellness.PlannerCuisine
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlin.math.roundToInt

private enum class PlannerMode {
    REMAINING_TODAY,
    BREAKFAST,
    THREE_DAY,
    SEVEN_DAY
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealPlannerDialog(
    remainingKcal: Double,
    remainingProtein: Double,
    goal: DailyGoalEntity,
    pantryFoods: List<FoodItemEntity>,
    loggedSlots: Set<MealSlot> = emptySet(),
    includeIndian: Boolean = true,
    excludedIngredients: List<String> = emptyList(),
    onToggleIncludeIndian: (Boolean) -> Unit = {},
    onUpdateExcludedIngredients: (String) -> Unit = {},
    onOpenMensaBuilder: () -> Unit = {},
    onOpenNextMealAi: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onLogPlannedMeal: (PlannedMeal) -> Unit
) {
    val s = LocalAppStrings.current
    var mode by remember { mutableStateOf(PlannerMode.REMAINING_TODAY) }
    var cuisine by remember { mutableStateOf(PlannerCuisine.ALL) }
    var seed by remember { mutableIntStateOf(0) }
    var halfHalfSides by remember { mutableStateOf(false) }
    var excludedText by remember(excludedIngredients) { mutableStateOf(excludedIngredients.joinToString(", ")) }
    val excludedSet = remember(excludedText) {
        excludedText.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    }

    LaunchedEffect(includeIndian) {
        if (!includeIndian && cuisine == PlannerCuisine.INDIAN_KITCHEN) {
            cuisine = PlannerCuisine.ALL
        }
    }

    val remainingSuggestions = remember(mode, cuisine, seed, remainingKcal, remainingProtein, pantryFoods, loggedSlots, includeIndian, excludedSet, halfHalfSides) {
        if (mode == PlannerMode.REMAINING_TODAY) {
            PantryMealPlanner.suggestForRemainingBudget(
                remainingKcal = remainingKcal,
                remainingProtein = remainingProtein,
                foods = pantryFoods,
                cuisine = cuisine,
                seed = seed,
                loggedSlots = loggedSlots,
                includeIndian = includeIndian,
                excludedIngredients = excludedSet,
                halfHalfSides = halfHalfSides
            )
        } else {
            emptyList()
        }
    }

    val multiDayPlan = remember(mode, cuisine, seed, goal, pantryFoods, includeIndian, excludedSet, halfHalfSides) {
        when (mode) {
            PlannerMode.THREE_DAY -> PantryMealPlanner.generateMultiDayPlan(
                days = 3,
                goal = goal,
                foods = pantryFoods,
                cuisine = cuisine,
                seed = seed,
                includeIndian = includeIndian,
                excludedIngredients = excludedSet,
                halfHalfSides = halfHalfSides
            )
            PlannerMode.SEVEN_DAY -> PantryMealPlanner.generateMultiDayPlan(
                days = 7,
                goal = goal,
                foods = pantryFoods,
                cuisine = cuisine,
                seed = seed,
                includeIndian = includeIndian,
                excludedIngredients = excludedSet,
                halfHalfSides = halfHalfSides
            )
            else -> emptyList()
        }
    }

    val breakfastIdeas = remember(mode, cuisine, seed, goal, pantryFoods, includeIndian, excludedSet) {
        if (mode == PlannerMode.BREAKFAST) {
            PantryMealPlanner.suggestBreakfastIdeas(
                goal = goal,
                foods = pantryFoods,
                cuisine = cuisine,
                seed = seed,
                count = 3,
                includeIndian = includeIndian,
                excludedIngredients = excludedSet
            )
        } else {
            emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.mealPlannerTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 450.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.mealPlannerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = mode == PlannerMode.REMAINING_TODAY,
                        onClick = { mode = PlannerMode.REMAINING_TODAY },
                        label = {
                            val remInt = remainingKcal.roundToInt()
                            val suffix = if (remInt >= 0) {
                                "$remInt kcal"
                            } else if (s.isItalian) {
                                "+${-remInt} oltre"
                            } else {
                                "+${-remInt} over"
                            }
                            Text(
                                if (s.isItalian) "Oggi" + hideable(" ($suffix)")
                                else "Rest of today" + hideable(" ($suffix)")
                            )
                        }
                    )
                    FilterChip(
                        selected = mode == PlannerMode.BREAKFAST,
                        onClick = { mode = PlannerMode.BREAKFAST },
                        label = { Text(s.breakfastPlanChip) }
                    )
                    FilterChip(
                        selected = mode == PlannerMode.THREE_DAY,
                        onClick = { mode = PlannerMode.THREE_DAY },
                        label = { Text(if (s.isItalian) "Piano 3 Giorni" else "3-Day Plan") }
                    )
                    FilterChip(
                        selected = mode == PlannerMode.SEVEN_DAY,
                        onClick = { mode = PlannerMode.SEVEN_DAY },
                        label = { Text(if (s.isItalian) "Piano 7 Giorni" else "7-Day Plan") }
                    )
                }

                if (mode == PlannerMode.REMAINING_TODAY && onOpenNextMealAi != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenNextMealAi()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (s.isItalian) "✨ Chiedi all'AI il prossimo pasto" else "✨ Ask AI for Next Meal")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PlannerCuisine.entries
                        .filter { includeIndian || it != PlannerCuisine.INDIAN_KITCHEN }
                        .forEach { c ->
                            FilterChip(
                                selected = cuisine == c,
                                onClick = { cuisine = c },
                                label = { Text(c.localizedLabel(s.isItalian)) }
                            )
                        }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        s.plannerIncludeIndianLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeIndian,
                        onCheckedChange = onToggleIncludeIndian
                    )
                }

                if (mode != PlannerMode.BREAKFAST) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (s.isItalian) "Contorni Metà e Metà (½ + ½)" else "Half & Half Veg Sides (½ + ½)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = halfHalfSides,
                            onCheckedChange = { halfHalfSides = it }
                        )
                    }
                }

                OutlinedTextField(
                    value = excludedText,
                    onValueChange = {
                        excludedText = it
                        onUpdateExcludedIngredients(it)
                    },
                    label = { Text(s.plannerExcludeLabel) },
                    placeholder = { Text(s.plannerExcludePlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val showMensaCard = mode != PlannerMode.BREAKFAST &&
                    cuisine != PlannerCuisine.INDIAN_KITCHEN &&
                    (mode != PlannerMode.REMAINING_TODAY || MealSlot.LUNCH !in loggedSlots)
                if (showMensaCard) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                s.plannerMensaCardTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                s.plannerMensaCardBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenMensaBuilder()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.plannerMensaCardCta)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { seed += 1 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.shuffleIdeasBtn)
                }

                if (pantryFoods.isEmpty()) {
                    Text(
                        if (s.isItalian) "Caricamento dispensa in corso..." else "Loading pantry catalog...",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (mode == PlannerMode.REMAINING_TODAY) {
                    remainingSuggestions.forEach { meal ->
                        PlannedMealCard(
                            meal = meal,
                            slotLabel = meal.slot.localizedLabel(s),
                            logLabel = s.logPresetBtn,
                            onLog = { onLogPlannedMeal(meal) }
                        )
                    }
                } else if (mode == PlannerMode.BREAKFAST) {
                    breakfastIdeas.forEach { meal ->
                        PlannedMealCard(
                            meal = meal,
                            slotLabel = meal.slot.localizedLabel(s),
                            logLabel = s.logPresetBtn,
                            onLog = { onLogPlannedMeal(meal) }
                        )
                    }
                } else {
                    multiDayPlan.forEach { day ->
                        Text(
                            if (s.isItalian) {
                                "Giorno ${day.dayIndex}" + hideable(" • ${day.totalKcal.roundToInt()} kcal • P ${day.totalProtein.roundToInt()}g · Fib ${day.totalFiber.roundToInt()}g")
                            } else {
                                "Day ${day.dayIndex}" + hideable(" • ${day.totalKcal.roundToInt()} kcal • P ${day.totalProtein.roundToInt()}g · Fib ${day.totalFiber.roundToInt()}g")
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        day.meals.forEach { meal ->
                            PlannedMealCard(
                                meal = meal,
                                slotLabel = meal.slot.localizedLabel(s),
                                logLabel = s.logPresetBtn,
                                onLog = { onLogPlannedMeal(meal) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun PlannedMealCard(
    meal: PlannedMeal,
    slotLabel: String,
    logLabel: String,
    onLog: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                slotLabel + hideable(" • ${meal.totalKcal.roundToInt()} kcal"),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                hideable("P ${meal.totalProtein.roundToInt()}g · C ${meal.totalCarbs.roundToInt()}g · F ${meal.totalFat.roundToInt()}g"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            meal.items.forEach { p ->
                Text(
                    "• ${p.food.name.substringBefore(" (")} (${p.grams.roundToInt()} g${hideable(" — ${p.kcal.roundToInt()} kcal")})",
                    style = MaterialTheme.typography.bodySmall
                )
                FoodWarningChips(p.food.name, p.food.tags)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(onClick = onLog) {
                    Text(logLabel)
                }
            }
        }
    }
}

private fun PlannerCuisine.localizedLabel(isItalian: Boolean): String = when (this) {
    PlannerCuisine.ALL -> if (isItalian) "Tutto" else "All Pantry"
    PlannerCuisine.ITALIAN_BOLOGNA -> if (isItalian) "Italiano & Bologna" else "Italian & Bologna"
    PlannerCuisine.INDIAN_KITCHEN -> if (isItalian) "Cucina Indiana" else "Indian Kitchen"
    PlannerCuisine.HIGH_PROTEIN -> if (isItalian) "Alto Proteico" else "High Protein"
}
