package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickLogFoodDialog(
    food: FoodItemEntity,
    initialMealSlot: MealSlot,
    badgeLabel: String? = null,
    onDismiss: () -> Unit,
    onVerifyLabel: (() -> Unit)? = null,
    onConfirmLog: (grams: Double, mealSlot: MealSlot) -> Unit
) {
    val defaultGrams = food.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
    var grams by remember { mutableDoubleStateOf(defaultGrams) }
    var gramsText by remember { mutableStateOf(defaultGrams.roundToInt().toString()) }
    var mealSlot by remember { mutableStateOf(initialMealSlot) }

    val ratio = grams / 100.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(food.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (food.brand.isNotBlank() || badgeLabel != null) {
                    Text(
                        listOfNotNull(food.brand.takeIf { it.isNotBlank() }, badgeLabel).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MacroPill("Kcal", "${(food.kcalPer100g * ratio).roundToInt()}")
                        MacroPill("P", "${String.format("%.1f", food.proteinPer100g * ratio)}g")
                        MacroPill("C", "${String.format("%.1f", food.carbsPer100g * ratio)}g")
                        MacroPill("F", "${String.format("%.1f", food.fatPer100g * ratio)}g")
                    }
                }

                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { input ->
                        gramsText = input
                        input.replace(',', '.').toDoubleOrNull()?.let { parsed ->
                            if (parsed >= 0.0) grams = parsed
                        }
                    },
                    label = { Text("Portion (g / ml)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Slider(
                    value = grams.toFloat().coerceIn(5f, 500f),
                    onValueChange = {
                        grams = it.roundToInt().toDouble()
                        gramsText = it.roundToInt().toString()
                    },
                    valueRange = 5f..500f
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { mult ->
                        val target = (defaultGrams * mult).roundToInt()
                        AssistChip(
                            onClick = {
                                grams = target.toDouble()
                                gramsText = target.toString()
                            },
                            label = { Text("${mult}x (${target}g)") }
                        )
                    }
                }

                Text("Meal", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.label) }
                        )
                    }
                }

                if (onVerifyLabel != null) {
                    Spacer(Modifier.height(2.dp))
                    OutlinedButton(
                        onClick = onVerifyLabel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (food.isVerifiedPantry) "Re-verify Label via OCR"
                            else "Verify / Override Label via OCR"
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmLog(grams.coerceAtLeast(1.0), mealSlot) }
            ) {
                Text("Log ${(food.kcalPer100g * ratio).roundToInt()} kcal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun MacroPill(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
