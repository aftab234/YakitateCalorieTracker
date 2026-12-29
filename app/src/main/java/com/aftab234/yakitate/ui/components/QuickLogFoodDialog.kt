package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.domain.nutrition.LogMoment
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.PortionFractionParser
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickLogFoodDialog(
    food: FoodItemEntity,
    initialMealSlot: MealSlot,
    badgeLabel: String? = null,
    referenceFoods: List<FoodItemEntity> = emptyList(),
    hasReadyAiProvider: Boolean = false,
    onAskAiExtrapolate: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)? = null,
    onDismiss: () -> Unit,
    onVerifyLabel: (() -> Unit)? = null,
    onUpdateDefaultServing: ((FoodItemEntity) -> Unit)? = null,
    onConfirmLog: (FoodItemEntity, grams: Double, mealSlot: MealSlot, at: LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    val wellness = LocalWellness.current
    val setFoodTags = LocalWellnessActions.current.setFoodTags
    // Keyed by id: correcting what a food contains updates the stored food, which must not reset a typed portion.
    var activeFood by remember(food.id, food.name) { mutableStateOf(food) }
    val defaultGrams = activeFood.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
    var grams by remember(food.id, food.name) { mutableDoubleStateOf(defaultGrams) }
    var gramsText by remember(food.id, food.name) { mutableStateOf(PortionFractionParser.formatGrams(defaultGrams)) }
    var portionsText by remember(food.id, food.name) { mutableStateOf("1") }
    var unitChoice by remember(food.id, food.name) {
        mutableStateOf(
            if (food.unit.equals(MeasurementUnit.ML, true)) MeasurementUnit.ML
            else MeasurementUnit.inferFromLabelOrName(food.servingLabel, food.name, initialMealSlot.name)
        )
    }
    var mealSlot by remember(food.id, food.name) { mutableStateOf(initialMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot, key = food.id to food.name)
    var showExtrapolateDialog by remember(food.id, food.name) { mutableStateOf(false) }
    var servingSavedNotice by remember(food.id, food.name) { mutableStateOf(false) }

    val existingExtras = remember(activeFood.extraNutrientsJson) {
        NutrientCatalog.decodeNutrientMap(activeFood.extraNutrientsJson)
    }
    val hasStoredCaffeine = (existingExtras["caffeine_mg"] ?: 0.0) > 0.0
    val autoCaffeineEstimate = remember(activeFood.name, grams, unitChoice, hasStoredCaffeine) {
        if (hasStoredCaffeine) null else CaffeineEstimator.estimate(activeFood.name, grams, unitChoice)
    }
    var applyAutoCaffeine by remember(food.id, food.name) { mutableStateOf(true) }

    val ratio = grams / 100.0
    val effectiveSodium100 = if (activeFood.sodiumMgPer100g > 0.0) {
        activeFood.sodiumMgPer100g
    } else {
        NutrientCatalog.saltGramsToSodiumMg(activeFood.saltPer100g)
    }
    val knownZeroMajors = buildSet {
        if (NutrientKnowledge.SUGARS in existingExtras) add(MajorNutrientKey.SUGARS)
        if (NutrientKnowledge.SATURATED_FAT in existingExtras) add(MajorNutrientKey.SATURATED_FAT)
        if (NutrientKnowledge.SODIUM in existingExtras) add(MajorNutrientKey.SODIUM_MG)
    }
    val currentMajor = MajorNutrientsPer100g(
        kcal = activeFood.kcalPer100g,
        protein = activeFood.proteinPer100g,
        carbs = activeFood.carbsPer100g,
        fat = activeFood.fatPer100g,
        fiber = activeFood.fiberPer100g,
        sodiumMg = effectiveSodium100,
        sugars = activeFood.sugarsPer100g,
        saturatedFat = activeFood.saturatedFatPer100g,
        knownZeroKeys = knownZeroMajors
    )
    val missingMajor = remember(activeFood) {
        NutrientExtrapolator.detectMissingMajorKeys(activeFood.name, currentMajor)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(activeFood.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (activeFood.brand.isNotBlank() || badgeLabel != null) {
                    Text(
                        listOfNotNull(activeFood.brand.takeIf { it.isNotBlank() }, badgeLabel).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!wellness.hideNumbers) Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MacroPill("Kcal", "${(activeFood.kcalPer100g * ratio).roundToInt()}")
                            MacroPill("P", "${String.format("%.1f", activeFood.proteinPer100g * ratio)}g")
                            MacroPill("C", "${String.format("%.1f", activeFood.carbsPer100g * ratio)}g")
                            MacroPill("F", "${String.format("%.1f", activeFood.fatPer100g * ratio)}g")
                        }
                        if (activeFood.fiberPer100g > 0.0) {
                            Text(
                                "${s.fiber}: ${String.format("%.1f", activeFood.fiberPer100g * ratio)}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SideNutrientsLine { key -> NutrientKnowledge.amountPer100g(activeFood, key)?.times(ratio) }
                        if (activeFood.source == "CURATED") {
                            Text(
                                if (s.isItalian) "Valori stimati per un prodotto tipico" else "Estimated values for a typical product",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                FoodContainsSection(activeFood) { tags ->
                    activeFood = activeFood.copy(tags = tags)
                    setFoodTags(activeFood, tags)
                }

                if (missingMajor.isNotEmpty()) {
                    TextButton(onClick = { showExtrapolateDialog = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.estimateMissingBtn)
                    }
                }

                val servingDisplay = activeFood.servingLabel.takeIf { it.isNotBlank() }
                    ?: "${PortionFractionParser.formatGrams(defaultGrams)} $unitChoice"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        if (s.isItalian) {
                            "Porzione default: $servingDisplay (${PortionFractionParser.formatGrams(defaultGrams)} $unitChoice)"
                        } else {
                            "Default serving: $servingDisplay (${PortionFractionParser.formatGrams(defaultGrams)} $unitChoice)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(MeasurementUnit.GRAMS, MeasurementUnit.ML).forEach { u ->
                            FilterChip(
                                selected = unitChoice == u,
                                onClick = { unitChoice = u },
                                label = { Text(u) }
                            )
                        }
                    }
                }
                if (autoCaffeineEstimate != null) {
                    FilterChip(
                        selected = applyAutoCaffeine,
                        onClick = { applyAutoCaffeine = !applyAutoCaffeine },
                        label = {
                            Text(
                                if (s.isItalian) {
                                    "☕ ~${autoCaffeineEstimate.caffeineMg.roundToInt()} mg caffeina (${autoCaffeineEstimate.reasonIt})"
                                } else {
                                    "☕ ~${autoCaffeineEstimate.caffeineMg.roundToInt()} mg caffeine (${autoCaffeineEstimate.reasonEn})"
                                }
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = portionsText,
                        onValueChange = { input ->
                            portionsText = input
                            PortionFractionParser.parse(input)?.let { p ->
                                val nextG = (p * defaultGrams).coerceAtLeast(1.0)
                                grams = nextG
                                gramsText = PortionFractionParser.formatGrams(nextG)
                                servingSavedNotice = false
                            }
                        },
                        label = { Text(if (s.isItalian) "Porzioni (1/2, 1.5)" else "Portions (1/2, 1.5)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { input ->
                            gramsText = input
                            input.replace(',', '.').toDoubleOrNull()?.let { parsed ->
                                if (parsed >= 0.0) {
                                    grams = parsed
                                    portionsText = PortionFractionParser.format(parsed / defaultGrams)
                                    servingSavedNotice = false
                                }
                            }
                        },
                        label = { Text(MeasurementUnit.longLabel(unitChoice, s.isItalian)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Slider(
                    value = grams.toFloat().coerceIn(5f, 500f),
                    onValueChange = {
                        val next = it.roundToInt().toDouble()
                        grams = next
                        gramsText = PortionFractionParser.formatGrams(next)
                        portionsText = PortionFractionParser.format(next / defaultGrams)
                        servingSavedNotice = false
                    },
                    valueRange = 5f..500f
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "¼" to 0.25,
                        "⅓" to (1.0 / 3.0),
                        "½" to 0.5,
                        "⅔" to (2.0 / 3.0),
                        "¾" to 0.75,
                        "1" to 1.0,
                        "1½" to 1.5,
                        "2" to 2.0
                    ).forEach { (chipLabel, mult) ->
                        val target = (defaultGrams * mult).coerceAtLeast(1.0)
                        AssistChip(
                            onClick = {
                                grams = target
                                gramsText = PortionFractionParser.formatGrams(target)
                                portionsText = chipLabel
                                servingSavedNotice = false
                            },
                            label = { Text("${chipLabel}× (${target.roundToInt()}$unitChoice)") }
                        )
                    }
                }

                if (onUpdateDefaultServing != null && grams >= 1.0 && kotlin.math.abs(grams - defaultGrams) > 0.5) {
                    TextButton(
                        onClick = {
                            val updated = activeFood.copy(
                                servingSizeGrams = grams,
                                servingLabel = "${grams.roundToInt()} $unitChoice",
                                unit = unitChoice
                            )
                            activeFood = updated
                            portionsText = "1"
                            servingSavedNotice = true
                            onUpdateDefaultServing(updated)
                        }
                    ) {
                        Text(
                            if (s.isItalian) {
                                "Salva ${grams.roundToInt()} $unitChoice come porzione default"
                            } else {
                                "Save ${grams.roundToInt()}$unitChoice as default serving"
                            }
                        )
                    }
                } else if (servingSavedNotice) {
                    Text(
                        if (s.isItalian) "Porzione default salvata." else "Default serving saved.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (onVerifyLabel != null) {
                    OutlinedButton(
                        onClick = onVerifyLabel,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val verifyLabel = if (s.isItalian) {
                            if (activeFood.isVerifiedPantry) "Ri-verifica Etichetta via OCR"
                            else "Verifica / Correggi Etichetta via OCR"
                        } else {
                            if (activeFood.isVerifiedPantry) "Re-verify Label via OCR"
                            else "Verify / Override Label via OCR"
                        }
                        Text(verifyLabel)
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeGrams = grams.coerceAtLeast(1.0)
                    val updatedExtras = NutrientCatalog.decodeNutrientMap(activeFood.extraNutrientsJson).toMutableMap()
                    if (applyAutoCaffeine && autoCaffeineEstimate != null && !hasStoredCaffeine) {
                        updatedExtras["caffeine_mg"] = autoCaffeineEstimate.caffeineMg * (100.0 / safeGrams)
                    }
                    val finalFood = activeFood.copy(
                        unit = unitChoice,
                        extraNutrientsJson = NutrientCatalog.encodeNutrientMap(updatedExtras)
                    )
                    onConfirmLog(finalFood, safeGrams, mealSlot, logWhen.moment)
                }
            ) {
                Text(s.logKcalPrefix + hideable(" ${(activeFood.kcalPer100g * ratio).roundToInt()} kcal"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )

    if (showExtrapolateDialog) {
        ExtrapolateNutrientsDialog(
            foodName = activeFood.name,
            currentPer100g = currentMajor,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyAiProvider,
            onAskAi = onAskAiExtrapolate,
            onApply = { updated ->
                val updatedExtras = NutrientCatalog.decodeNutrientMap(activeFood.extraNutrientsJson).toMutableMap()
                val newZeroKeys = buildSet {
                    if (MajorNutrientKey.SUGARS in updated.knownZeroKeys) add(NutrientKnowledge.SUGARS)
                    if (MajorNutrientKey.SATURATED_FAT in updated.knownZeroKeys) add(NutrientKnowledge.SATURATED_FAT)
                    if (MajorNutrientKey.SODIUM_MG in updated.knownZeroKeys) add(NutrientKnowledge.SODIUM)
                }
                activeFood = activeFood.copy(
                    kcalPer100g = updated.kcal,
                    proteinPer100g = updated.protein,
                    carbsPer100g = updated.carbs,
                    fatPer100g = updated.fat,
                    fiberPer100g = updated.fiber,
                    sugarsPer100g = updated.sugars,
                    saturatedFatPer100g = updated.saturatedFat,
                    sodiumMgPer100g = updated.sodiumMg,
                    saltPer100g = NutrientCatalog.sodiumMgToSaltGrams(updated.sodiumMg),
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(NutrientKnowledge.withKnownZeros(updatedExtras, newZeroKeys))
                )
                showExtrapolateDialog = false
            },
            onDismiss = { showExtrapolateDialog = false }
        )
    }
}

@Composable
private fun MacroPill(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
