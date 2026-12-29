package com.aftab234.yakitate.ui.scanner

import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.ui.components.LogWhenRow
import com.aftab234.yakitate.ui.components.rememberLogWhenState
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restaurant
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
import androidx.compose.material3.OutlinedTextField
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
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import com.aftab234.yakitate.domain.wellness.CrossCheckVerdict
import com.aftab234.yakitate.domain.wellness.DishInferenceEngine
import com.aftab234.yakitate.domain.wellness.DualSourceCrossChecker
import com.aftab234.yakitate.domain.wellness.PreviousFoodMatch
import com.aftab234.yakitate.domain.wellness.PreviousMealMatcher
import com.aftab234.yakitate.ui.components.ExtrapolateNutrientsDialog
import com.aftab234.yakitate.ui.components.FoodWarningChips
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberWarning
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateResultDialog(
    result: PlateVisionResult,
    defaultMealSlot: MealSlot,
    capturedPreview: ImageBitmap? = null,
    previousFoods: List<PreviousFoodMatch> = emptyList(),
    referenceFoods: List<FoodItemEntity> = emptyList(),
    recipes: List<RecipeWithIngredients> = emptyList(),
    hasReadyAiProvider: Boolean = false,
    onAskAiExtrapolate: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)? = null,
    dialogTitle: String? = null,
    onDismiss: () -> Unit,
    onConfirmLog: (List<PlateEstimateItem>, MealSlot, Boolean, String?, LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    val items = remember(result) { mutableStateListOf<PlateEstimateItem>().apply { addAll(result.items) } }
    val reusedIndices = remember(result) { mutableStateMapOf<Int, String>() }
    val skippedCaffeineIndices = remember(result) { mutableStateMapOf<Int, Boolean>() }
    var extrapolatingIndex by remember { mutableStateOf<Int?>(null) }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)
    var asMensaTray by remember { mutableStateOf(false) }
    var mealGroupTitle by remember(result) {
        mutableStateOf(
            result.userNote.trim().takeIf { it.isNotBlank() }?.take(40)
                ?: result.items.firstOrNull()?.name?.take(36)
                ?: "AI Meal"
        )
    }
    var dismissedDishGuess by remember(result) { mutableStateOf(false) }

    val dishGuesses = remember(items.toList(), referenceFoods, recipes) {
        DishInferenceEngine.inferFromPlateItems(items.toList(), referenceFoods, recipes, limit = 3)
    }
    val crossCheck = remember(result, referenceFoods, previousFoods, s.isItalian) {
        if (result.crossCheckResult != null) {
            DualSourceCrossChecker.buildDualAiCrossCheck(result, result.crossCheckResult, s.isItalian)
        } else {
            DualSourceCrossChecker.buildOfflineCrossCheck(
                aiItems = result.items,
                userNote = result.userNote,
                referenceFoods = referenceFoods,
                previousFoods = previousFoods,
                isItalian = s.isItalian
            )
        }
    }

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
                    val totalSug = items.sumOf { it.totalSugars }
                    val totalSat = items.sumOf { it.totalSaturatedFat }
                    val extraTotals = buildString {
                        if (totalSug > 0.0) append(" • Sug ${String.format("%.1f", totalSug)}g")
                        if (totalSat > 0.0) append(" • Sat ${String.format("%.1f", totalSat)}g")
                    }
                    Text(
                        "Total: $totalKcal kcal  •  P ${totalP}g  C ${totalC}g  F ${totalF}g$extraTotals",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (items.size > 1) {
                    OutlinedTextField(
                        value = mealGroupTitle,
                        onValueChange = { mealGroupTitle = it },
                        label = { Text(if (s.isItalian) "Nome gruppo pasto" else "Meal group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (result.fallbackNotes.isNotEmpty()) {
                    Text(
                        "Fallback used: ${result.fallbackNotes.joinToString("; ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Dual-Source Cross-Check Card
                if (crossCheck != null) {
                    val bgColor = when (crossCheck.verdict) {
                        CrossCheckVerdict.ALIGNED -> MaterialTheme.colorScheme.secondaryContainer
                        CrossCheckVerdict.MODERATE_DIFF -> MaterialTheme.colorScheme.surfaceVariant
                        CrossCheckVerdict.LARGE_DIFF -> AmberWarning
                    }
                    val border = if (crossCheck.verdict == CrossCheckVerdict.LARGE_DIFF) BorderStroke(1.dp, AmberBorder) else null
                    Card(
                        colors = CardDefaults.cardColors(containerColor = bgColor),
                        border = border,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    if (s.isItalian) "Verifica Doppio Riscontro" else "Dual-Source Cross-Check",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "${crossCheck.primaryLabel}: ${crossCheck.primaryKcal} kcal vs ${crossCheck.secondaryLabel}: ${crossCheck.secondaryKcal} kcal (Δ ${crossCheck.deltaKcal} kcal / ${crossCheck.deltaPct}%)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        items.clear()
                                        items.addAll(result.items)
                                    }
                                ) {
                                    Text("${crossCheck.primaryKcal} kcal (${if (s.isItalian) "AI" else "Photo/AI"})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        items.clear()
                                        items.addAll(crossCheck.secondaryItems)
                                    }
                                ) {
                                    Text("${crossCheck.secondaryKcal} kcal (${if (s.isItalian) "Locale/Nota" else "2nd Source"})")
                                }
                                OutlinedButton(
                                    onClick = {
                                        items.clear()
                                        items.addAll(crossCheck.mergedItems)
                                    }
                                ) {
                                    Text(if (s.isItalian) "Media" else "Average")
                                }
                            }
                        }
                    }
                }

                // Ingredient -> Prepared Dish Guesswork Banner inside Plate AI
                if (!dismissedDishGuess && dishGuesses.isNotEmpty()) {
                    val topGuess = dishGuesses.first()
                    val topKcal = (topGuess.kcalPer100g * (topGuess.suggestedGrams / 100.0)).roundToInt()
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        if (s.isItalian) {
                                            "Sembra: ${topGuess.dishName} (${topGuess.confidencePct}%)"
                                        } else {
                                            "Looks like: ${topGuess.dishName} (${topGuess.confidencePct}%)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = { dismissedDishGuess = true },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = s.close, modifier = Modifier.size(15.dp))
                                }
                            }
                            if (topGuess.matchedIngredients.isNotEmpty()) {
                                Text(
                                    topGuess.matchedIngredients.joinToString(" + ") +
                                        " → ${topGuess.suggestedGrams.roundToInt()} g ($topKcal kcal)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                dishGuesses.forEach { guess ->
                                    FilterChip(
                                        selected = items.size == 1 && items.first().name == guess.dishName,
                                        onClick = {
                                            items.clear()
                                            items.add(
                                                PlateEstimateItem(
                                                    name = guess.dishName,
                                                    estimatedGrams = guess.suggestedGrams,
                                                    kcalPer100g = guess.kcalPer100g,
                                                    proteinPer100g = guess.proteinPer100g,
                                                    carbsPer100g = guess.carbsPer100g,
                                                    fatPer100g = guess.fatPer100g,
                                                    fiberPer100g = guess.fiberPer100g,
                                                    sodiumMgPer100g = guess.sodiumMgPer100g
                                                )
                                            )
                                        },
                                        label = { Text("${if (s.isItalian) "Usa" else "Use"} ${guess.dishName}") }
                                    )
                                }
                            }
                        }
                    }
                }

                items.forEachIndexed { index, item ->
                    val historyMatch = remember(item.name, previousFoods) {
                        PreviousMealMatcher.findBestMatch(item.name, previousFoods)
                    }
                    val reusedName = reusedIndices[index]
                    val itemKnownZeroMajors = buildSet {
                        if (NutrientKnowledge.SUGARS in item.knownZeroKeys) add(MajorNutrientKey.SUGARS)
                        if (NutrientKnowledge.SATURATED_FAT in item.knownZeroKeys) add(MajorNutrientKey.SATURATED_FAT)
                        if (NutrientKnowledge.SODIUM in item.knownZeroKeys) add(MajorNutrientKey.SODIUM_MG)
                    }
                    val itemMajor = MajorNutrientsPer100g(
                        kcal = item.kcalPer100g,
                        protein = item.proteinPer100g,
                        carbs = item.carbsPer100g,
                        fat = item.fatPer100g,
                        fiber = item.fiberPer100g,
                        sodiumMg = item.sodiumMgPer100g,
                        sugars = item.sugarsPer100g,
                        saturatedFat = item.saturatedFatPer100g,
                        knownZeroKeys = itemKnownZeroMajors
                    )
                    val itemMissing = remember(item) {
                        NutrientExtrapolator.detectMissingMajorKeys(item.name, itemMajor)
                    }
                    val autoCafEst = remember(item.name, item.estimatedGrams, item.unit, item.caffeineMgPer100g) {
                        if (item.caffeineMgPer100g > 0.0) null
                        else CaffeineEstimator.estimate(item.name, item.estimatedGrams, item.unit)
                    }
                    val activeCafMg = when {
                        skippedCaffeineIndices[index] == true -> 0.0
                        item.totalCaffeineMg > 0.0 -> item.totalCaffeineMg
                        autoCafEst != null -> autoCafEst.caffeineMg
                        else -> 0.0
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
                                        if (item.totalSugars > 0.0) append(" • Sug ${String.format("%.1f", item.totalSugars)}g")
                                        if (item.totalSaturatedFat > 0.0) append(" • Sat ${String.format("%.1f", item.totalSaturatedFat)}g")
                                        if (item.totalSodiumMg > 0.0) append(" • Na ${item.totalSodiumMg.roundToInt()}mg")
                                        if (activeCafMg > 0.0) append(" • ☕ ${activeCafMg.roundToInt()}mg")
                                    }
                                    Text(
                                        "${item.estimatedGrams.roundToInt()} ${item.unit}  →  ${item.totalKcal.roundToInt()} kcal " +
                                            "(P ${item.totalProtein.roundToInt()}g C ${item.totalCarbs.roundToInt()}g F ${item.totalFat.roundToInt()}g$extraPart)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = { items.removeAt(index) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                                }
                            }
                            if (item.totalCaffeineMg > 0.0 || autoCafEst != null) {
                                val cafDisplay = if (item.totalCaffeineMg > 0.0) item.totalCaffeineMg else autoCafEst!!.caffeineMg
                                FilterChip(
                                    selected = skippedCaffeineIndices[index] != true,
                                    onClick = { skippedCaffeineIndices[index] = skippedCaffeineIndices[index] != true },
                                    label = {
                                        Text(
                                            if (s.isItalian) "☕ ${cafDisplay.roundToInt()} mg caffeina"
                                            else "☕ ${cafDisplay.roundToInt()} mg caffeine"
                                        )
                                    }
                                )
                            }
                            FoodWarningChips(item.name)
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
                                                    sodiumMgPer100g = historyMatch.sodiumMgPer100g,
                                                    sugarsPer100g = historyMatch.sugarsPer100g ?: 0.0,
                                                    saturatedFatPer100g = historyMatch.saturatedFatPer100g ?: 0.0,
                                                    knownZeroKeys = NutrientKnowledge.readAsZero(
                                                        historyMatch.sugarsPer100g,
                                                        historyMatch.saturatedFatPer100g,
                                                        historyMatch.knownSodiumMgPer100g
                                                    )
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
                LogWhenRow(logWhen)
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
                onClick = {
                    val finalized = items.mapIndexed { idx, it ->
                        when {
                            skippedCaffeineIndices[idx] == true -> it.copy(caffeineMgPer100g = 0.0)
                            it.caffeineMgPer100g > 0.0 -> it
                            else -> {
                                val est = CaffeineEstimator.estimate(it.name, it.estimatedGrams, it.unit)
                                if (est != null && est.caffeineMg > 0.0 && it.estimatedGrams > 0.0) {
                                    it.copy(caffeineMgPer100g = est.caffeineMg * 100.0 / it.estimatedGrams)
                                } else {
                                    it
                                }
                            }
                        }
                    }
                    val groupName = if (finalized.size > 1) mealGroupTitle.trim().takeIf { it.isNotBlank() } else null
                    onConfirmLog(finalized, mealSlot, asMensaTray, groupName, logWhen.moment)
                }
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
                sodiumMg = targetItem.sodiumMgPer100g,
                sugars = targetItem.sugarsPer100g,
                saturatedFat = targetItem.saturatedFatPer100g
            )
            ExtrapolateNutrientsDialog(
                foodName = targetItem.name,
                currentPer100g = currentMajor,
                referenceFoods = referenceFoods,
                hasReadyAiProvider = hasReadyAiProvider,
                onAskAi = onAskAiExtrapolate,
                onApply = { updated ->
                    val newKnownZeros = buildSet {
                        addAll(targetItem.knownZeroKeys)
                        if (MajorNutrientKey.SUGARS in updated.knownZeroKeys) add(NutrientKnowledge.SUGARS)
                        if (MajorNutrientKey.SATURATED_FAT in updated.knownZeroKeys) add(NutrientKnowledge.SATURATED_FAT)
                        if (MajorNutrientKey.SODIUM_MG in updated.knownZeroKeys) add(NutrientKnowledge.SODIUM)
                    }
                    items[idx] = targetItem.copy(
                        kcalPer100g = updated.kcal,
                        proteinPer100g = updated.protein,
                        carbsPer100g = updated.carbs,
                        fatPer100g = updated.fat,
                        fiberPer100g = updated.fiber,
                        sugarsPer100g = updated.sugars,
                        saturatedFatPer100g = updated.saturatedFat,
                        sodiumMgPer100g = updated.sodiumMg,
                        knownZeroKeys = newKnownZeros,
                        sugarsKnown = targetItem.sugarsKnown || updated.sugars > 0.0 || MajorNutrientKey.SUGARS in updated.knownZeroKeys,
                        saturatedFatKnown = targetItem.saturatedFatKnown || updated.saturatedFat > 0.0 || MajorNutrientKey.SATURATED_FAT in updated.knownZeroKeys,
                        sodiumKnown = targetItem.sodiumKnown || updated.sodiumMg > 0.0 || MajorNutrientKey.SODIUM_MG in updated.knownZeroKeys
                    )
                    extrapolatingIndex = null
                },
                onDismiss = { extrapolatingIndex = null }
            )
        }
    }
}
