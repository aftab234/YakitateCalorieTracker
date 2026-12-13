package com.aftab234.yakitate.ui.scanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateResultDialog(
    result: PlateVisionResult,
    defaultMealSlot: MealSlot,
    capturedPreview: ImageBitmap? = null,
    dialogTitle: String = "Plate Estimate",
    onDismiss: () -> Unit,
    onConfirmLog: (List<PlateEstimateItem>, MealSlot) -> Unit
) {
    val items = remember(result) { mutableStateListOf<PlateEstimateItem>().apply { addAll(result.items) } }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }

    val totalKcal = items.sumOf { it.totalKcal }.roundToInt()
    val totalP = items.sumOf { it.totalProtein }.roundToInt()
    val totalC = items.sumOf { it.totalCarbs }.roundToInt()
    val totalF = items.sumOf { it.totalFat }.roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(dialogTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${result.providerUsed.displayName} • ${result.modelUsed}",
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
                capturedPreview?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "Captured plate photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Total: $totalKcal kcal  •  P ${totalP}g  C ${totalC}g  F ${totalF}g",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (result.fallbackNotes.isNotEmpty()) {
                    Text(
                        "Fallback used: ${result.fallbackNotes.joinToString("; ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items.forEachIndexed { index, item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${item.estimatedGrams.roundToInt()} g  →  ${item.totalKcal.roundToInt()} kcal " +
                                            "(P ${item.totalProtein.roundToInt()}g C ${item.totalCarbs.roundToInt()}g F ${item.totalFat.roundToInt()}g)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove item")
                                }
                            }
                            Slider(
                                value = item.estimatedGrams.toFloat().coerceIn(10f, 600f),
                                onValueChange = { newG ->
                                    items[index] = item.copy(estimatedGrams = newG.roundToInt().toDouble())
                                },
                                valueRange = 10f..600f
                            )
                        }
                    }
                }

                Text("Log to meal", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = items.isNotEmpty(),
                onClick = { onConfirmLog(items.toList(), mealSlot) }
            ) {
                Text("Log $totalKcal kcal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
