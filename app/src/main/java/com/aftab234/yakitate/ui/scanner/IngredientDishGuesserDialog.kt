package com.aftab234.yakitate.ui.scanner

import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.ui.components.LogWhenRow
import com.aftab234.yakitate.ui.components.rememberLogWhenState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.DishInferenceEngine
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IngredientDishGuesserDialog(
    initialIngredientsText: String,
    defaultMealSlot: MealSlot,
    referenceFoods: List<FoodItemEntity>,
    recipes: List<RecipeWithIngredients> = emptyList(),
    hasReadyAiProvider: Boolean = false,
    onAskAiInfer: (suspend (String) -> Result<List<DishGuess>>)? = null,
    onDismiss: () -> Unit,
    onLogGuess: (DishGuess, Double, MealSlot, LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var ingredientsText by remember(initialIngredientsText) { mutableStateOf(initialIngredientsText) }
    var aiGuesses by remember { mutableStateOf<List<DishGuess>>(emptyList()) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }

    val offlineGuesses = remember(ingredientsText, referenceFoods, recipes) {
        DishInferenceEngine.inferFromIngredientText(ingredientsText, referenceFoods, recipes, limit = 4)
    }
    val combinedGuesses = remember(offlineGuesses, aiGuesses) {
        (offlineGuesses + aiGuesses).distinctBy { it.dishName.lowercase() }
    }

    var selectedGuess by remember(combinedGuesses) { mutableStateOf(combinedGuesses.firstOrNull()) }
    var gramsStr by remember(selectedGuess) {
        mutableStateOf((selectedGuess?.suggestedGrams ?: 200.0).roundToInt().toString())
    }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    if (s.isItalian) "Indovina Piatto dagli Ingredienti" else "Guess Dish from Ingredients",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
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
                OutlinedTextField(
                    value = ingredientsText,
                    onValueChange = { ingredientsText = it },
                    label = {
                        Text(
                            if (s.isItalian) {
                                "Ingredienti scansionati o digitati (es. besan, cipolla, pomodoro)"
                            } else {
                                "Scanned or typed ingredients (e.g. lentils, pumpkin, potato)"
                            }
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                if (onAskAiInfer != null) {
                    OutlinedButton(
                        enabled = !aiBusy && hasReadyAiProvider && ingredientsText.isNotBlank(),
                        onClick = {
                            scope.launch {
                                aiBusy = true
                                aiError = null
                                onAskAiInfer(ingredientsText)
                                    .onSuccess { list -> aiGuesses = list }
                                    .onFailure { err -> aiError = err.message ?: "AI inference failed" }
                                aiBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (aiBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            when {
                                !hasReadyAiProvider -> if (s.isItalian) "AI non configurata (solo offline)" else "AI not configured (offline active)"
                                s.isItalian -> "Chiedi all'AI di indovinare il piatto"
                                else -> "Ask AI to Guess Dish"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                aiError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (combinedGuesses.isEmpty()) {
                    Text(
                        if (s.isItalian) {
                            "Nessuna corrispondenza offline chiara ancora. Aggiungi ingredienti principali (es. lenticchie, zucca, besan, paneer, riso) o usa l'AI."
                        } else {
                            "No strong offline match yet. Add key ingredients (e.g. dal, pumpkin, besan, paneer, rice) or tap Ask AI."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    combinedGuesses.forEach { guess ->
                        val isSelected = selectedGuess?.dishName == guess.dishName && selectedGuess?.isAiGuess == guess.isAiGuess
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedGuess = guess }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        guess.dishName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (guess.isAiGuess) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            if (guess.isAiGuess) "AI ~${guess.confidencePct}%" else "${guess.cuisineTag} • ${guess.confidencePct}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    "${guess.kcalPer100g.roundToInt()} kcal/100g • P ${guess.proteinPer100g.roundToInt()}g • C ${guess.carbsPer100g.roundToInt()}g • F ${guess.fatPer100g.roundToInt()}g",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (guess.matchedIngredients.isNotEmpty()) {
                                    Text(
                                        guess.matchedIngredients.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    selectedGuess?.let { g ->
                        val portionG = gramsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: g.suggestedGrams
                        val portionKcal = (g.kcalPer100g * (portionG / 100.0)).roundToInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = gramsStr,
                                onValueChange = { gramsStr = it },
                                label = { Text(if (s.isItalian) "Porzione (g)" else "Portion (g)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "= $portionKcal kcal",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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
                }
            }
        },
        confirmButton = {
            val active = selectedGuess
            if (active != null) {
                val portionG = gramsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: active.suggestedGrams
                Button(onClick = { onLogGuess(active, portionG, mealSlot, logWhen.moment) }) {
                    Text(if (s.isItalian) "Registra Piatto" else "Log Dish")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}
