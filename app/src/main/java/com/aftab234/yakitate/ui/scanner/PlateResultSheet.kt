package com.aftab234.yakitate.ui.scanner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.domain.wellness.PreviousFoodMatch
import com.aftab234.yakitate.domain.wellness.PreviousMealMatcher
import com.aftab234.yakitate.ui.components.ExtrapolateNutrientsDialog
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateResultDialog(
    result: PlateVisionResult,
    defaultMealSlot: MealSlot,
    capturedPreview: ImageBitmap? = null,
    previousFoods: List<PreviousFoodMatch> = emptyList(),
    referenceFoods: List<FoodItemEntity> = emptyList(),
    hasReadyAiProvider: Boolean = false,
    onAskAiExtrapolate: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)? = null,
    dialogTitle: String? = null,
    onDismiss: () -> Unit,
    onConfirmLog: (List<PlateEstimateItem>, MealSlot, Boolean) -> Unit
) {
    val s = LocalAppStrings.current
    val items = remember(result) { mutableStateListOf<PlateEstimateItem>().apply { addAll(result.items) } }
    val reusedIndices = remember(result) { mutableStateMapOf<Int, String>() }
    var extrapolatingIndex by remember { mutableStateOf<Int?>(null) }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    var asMensaTray by remember { mutableStateOf(false) }

    val totalKcal = items.sumOf { it.totalKcal }.roundToInt()
    val totalP = items.sumOf { it.totalProtein }.roundToInt()
    val totalC = items.sumOf { it.totalCarbs }.roundToInt()
    val totalF = items.sumOf { it.totalFat }.roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(dialogTitle ?: s.plateEstimateTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                    val historyMatch = remember(item.name, previousFoods) {
                        PreviousMealMatcher.findBestMatch(item.name, previousFoods)
                    }
                    val reusedName = reusedIndices[index]
                    val itemMajor = MajorNutrientsPer100g(
                        kcal = item.kcalPer100g,
                        protein = item.proteinPer100g,
                        carbs = item.carbsPer100g,
                        fat = item.fatPer100g,
                        fiber = item.fiberPer100g,
                        sodiumMg = item.sodiumMgPer100g
                    )
                    val itemMissing = remember(item) {
                        NutrientExtrapolator.detectMissingMajorKeys(item.name, itemMajor)
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                    val extraPart = buildString {
                                        if (item.totalFiber > 0.0) append(" • Fib ${String.format("%.1f", item.totalFiber)}g")
                                        if (item.totalSodiumMg > 0.0) append(" • Na ${item.totalSodiumMg.roundToInt()}mg")
                                    }
                                    Text(
                                        "${item.estimatedGrams.roundToInt()} g  →  ${item.totalKcal.roundToInt()} kcal " +
                                            "(P ${item.totalProtein.roundToInt()}g C ${item.totalCarbs.roundToInt()}g F ${item.totalFat.roundToInt()}g$extraPart)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                                }
                            }
                            if (itemMissing.isNotEmpty()) {
                                TextButton(onClick = { extrapolatingIndex = index }) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.estimateMissingBtn)
                                }
                            }
                            if (historyMatch != null && reusedName == null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.History, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${s.sameAsPreviouslyEaten} \"${historyMatch.name}\" (${historyMatch.kcalPer100g.roundToInt()} kcal/100g • ${historyMatch.timesEaten}×)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                items[index] = PlateEstimateItem(
                                                    name = historyMatch.name,
                                                    estimatedGrams = historyMatch.typicalGrams,
                                                    kcalPer100g = historyMatch.kcalPer100g,
                                                    proteinPer100g = historyMatch.proteinPer100g,
                                                    carbsPer100g = historyMatch.carbsPer100g,
                                                    fatPer100g = historyMatch.fatPer100g,
                                                    fiberPer100g = historyMatch.fiberPer100g,
                                                    sodiumMgPer100g = historyMatch.sodiumMgPer100g
                                                )
                                                reusedIndices[index] = historyMatch.name
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("${s.reuseMacrosBtn} (${historyMatch.typicalGrams.roundToInt()} g)")
                                        }
                                    }
                                }
                            } else if (reusedName != null) {
                                Text(
                                    "✓ ${s.reuseSavedMacros}: $reusedName",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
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

                Text(s.mealLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.localizedLabel(s)) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = asMensaTray,
                        onCheckedChange = { asMensaTray = it }
                    )
                    Text(
                        if (s.isItalian) "Registra come Vassoio Mensa" else "Log as Mensa Tray",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = items.isNotEmpty(),
                onClick = { onConfirmLog(items.toList(), mealSlot, asMensaTray) }
            ) {
                Text("${s.logKcalPrefix} $totalKcal kcal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )

    extrapolatingIndex?.let { idx ->
        val targetItem = items.getOrNull(idx)
        if (targetItem != null) {
            val currentMajor = MajorNutrientsPer100g(
                kcal = targetItem.kcalPer100g,
                protein = targetItem.proteinPer100g,
                carbs = targetItem.carbsPer100g,
                fat = targetItem.fatPer100g,
                fiber = targetItem.fiberPer100g,
                sodiumMg = targetItem.sodiumMgPer100g
            )
            ExtrapolateNutrientsDialog(
                foodName = targetItem.name,
                currentPer100g = currentMajor,
                referenceFoods = referenceFoods,
                hasReadyAiProvider = hasReadyAiProvider,
                onAskAi = onAskAiExtrapolate,
                onApply = { updated ->
                    items[idx] = targetItem.copy(
                        kcalPer100g = updated.kcal,
                        proteinPer100g = updated.protein,
                        carbsPer100g = updated.carbs,
                        fatPer100g = updated.fat,
                        fiberPer100g = updated.fiber,
                        sodiumMgPer100g = updated.sodiumMg
                    )
                    extrapolatingIndex = null
                },
                onDismiss = { extrapolatingIndex = null }
            )
        }
    }
}
