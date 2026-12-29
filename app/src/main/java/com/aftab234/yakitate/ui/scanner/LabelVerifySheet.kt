package com.aftab234.yakitate.ui.scanner

import com.aftab234.yakitate.ui.components.AiErrorText
import com.aftab234.yakitate.domain.ocr.ParsedNutritionLabel
import androidx.compose.material3.Switch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.Color
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.ui.components.LogWhenRow
import com.aftab234.yakitate.ui.components.rememberLogWhenState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.domain.ocr.AtwaterValidator
import com.aftab234.yakitate.domain.ocr.NutritionDiff
import com.aftab234.yakitate.domain.ocr.NutritionField
import com.aftab234.yakitate.ui.LabelVerificationContext
import com.aftab234.yakitate.ui.components.ExtrapolateNutrientsDialog
import com.aftab234.yakitate.ui.components.FoodWarningChips
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.AmberWarning
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LabelVerifyDialog(
    context: LabelVerificationContext,
    defaultMealSlot: MealSlot,
    referenceFoods: List<FoodItemEntity> = emptyList(),
    hasReadyAiProvider: Boolean = false,
    onAskAiExtrapolate: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)? = null,
    aiBusy: Boolean = false,
    aiError: String? = null,
    autoAi: Boolean = false,
    onReadWithAi: () -> Unit = {},
    onAutoAiChange: (Boolean) -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity, gramsToLog: Double?, mealSlot: MealSlot, at: LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    val parsed = context.parsed
    val existing = context.existingFood
    var showExtrapolateDialog by remember(context) { mutableStateOf(false) }

    val initialBasis = parsed.detectedBasisGrams.takeIf { it > 0.0 } ?: 100.0
    val initialDisplayScale = initialBasis / 100.0
    var basisUnit by remember(context) {
        mutableStateOf(
            when {
                parsed.basisUnit.equals(MeasurementUnit.ML, true) -> MeasurementUnit.ML
                existing?.unit.equals(MeasurementUnit.ML, true) -> MeasurementUnit.ML
                else -> MeasurementUnit.inferFromLabelOrName(existing?.servingLabel, existing?.name)
            }
        )
    }
    fun fmtScaled(per100: Double?): String = fmt(per100?.let { it * initialDisplayScale })

    var name by remember(context.sessionId) { mutableStateOf(existing?.name ?: "") }
    var brand by remember(context.sessionId) { mutableStateOf(existing?.brand ?: "") }
    var barcode by remember(context.sessionId) { mutableStateOf(context.prefilledBarcode ?: existing?.barcode.orEmpty()) }
    var basisStr by remember(context) { mutableStateOf(fmt(initialBasis)) }
    var kcalStr by remember(context) { mutableStateOf(fmtScaled(parsed.kcalPer100g ?: existing?.kcalPer100g)) }
    var proteinStr by remember(context) { mutableStateOf(fmtScaled(parsed.proteinPer100g ?: existing?.proteinPer100g)) }
    var carbsStr by remember(context) { mutableStateOf(fmtScaled(parsed.carbsPer100g ?: existing?.carbsPer100g)) }
    var fatStr by remember(context) { mutableStateOf(fmtScaled(parsed.fatPer100g ?: existing?.fatPer100g)) }
    var fiberStr by remember(context) { mutableStateOf(fmtScaled(parsed.fiberPer100g ?: existing?.fiberPer100g ?: 0.0)) }
    var sugarsStr by remember(context) { mutableStateOf(fmtScaled(parsed.sugarsPer100g ?: existing?.let { NutrientKnowledge.amountPer100g(it, NutrientKnowledge.SUGARS) })) }
    var satFatStr by remember(context) { mutableStateOf(fmtScaled(parsed.saturatedFatPer100g ?: existing?.let { NutrientKnowledge.amountPer100g(it, NutrientKnowledge.SATURATED_FAT) })) }
    // Blank means "not on the label", which is different from a printed 0.
    val initialSodiumMg = parsed.sodiumMgPer100g
        ?: parsed.saltPer100g?.let { NutrientCatalog.saltGramsToSodiumMg(it) }
        ?: existing?.let { NutrientKnowledge.amountPer100g(it, NutrientKnowledge.SODIUM) }
    val initialSalt = parsed.saltPer100g ?: initialSodiumMg?.let { NutrientCatalog.sodiumMgToSaltGrams(it) }
    var sodiumMgStr by remember(context) { mutableStateOf(fmtScaled(initialSodiumMg)) }
    var saltStr by remember(context) { mutableStateOf(fmtScaled(initialSalt)) }

    val mergedInitialExtras = remember(context) {
        buildMap {
            if (existing != null) putAll(NutrientCatalog.decodeNutrientMap(existing.extraNutrientsJson))
            putAll(parsed.extraNutrientsPer100g)
            keys.removeAll(NutrientCatalog.dedicatedColumnKeys)
        }
    }
    val extraFieldValues = remember(context) {
        mutableStateMapOf<String, String>().apply {
            mergedInitialExtras.forEach { (k, v) -> put(k, fmtMicro(v * initialDisplayScale)) }
        }
    }
    var showMicrosSection by remember(context) { mutableStateOf(mergedInitialExtras.isNotEmpty()) }
    var showAddMicroPicker by remember(context) { mutableStateOf(false) }

    var servingStr by remember(context) {
        mutableStateOf(fmt(parsed.servingSizeGrams ?: existing?.servingSizeGrams ?: 100.0))
    }
    var logGramsStr by remember(context) {
        mutableStateOf(fmt(parsed.servingSizeGrams ?: existing?.servingSizeGrams ?: 100.0))
    }
    var logGramsEdited by remember(context) { mutableStateOf(false) }
    var mealSlot by remember(context.sessionId) { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot, key = context.sessionId)

    val basisGrams = basisStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 100.0
    val scaleTo100g = 100.0 / basisGrams
    val isNon100Basis = kotlin.math.abs(basisGrams - 100.0) > 0.01

    val kcal = kcalStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val protein = proteinStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val carbs = carbsStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val fat = fatStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val fiber = fiberStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val sugars = sugarsStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val satFat = satFatStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val salt = saltStr.replace(',', '.').toDoubleOrNull() ?: 0.0
    val sodiumMg = sodiumMgStr.replace(',', '.').toDoubleOrNull()
        ?: NutrientCatalog.saltGramsToSodiumMg(salt)

    val knownZeroKeys = NutrientKnowledge.readAsZero(
        sugars = sugarsStr.replace(',', '.').toDoubleOrNull(),
        saturatedFat = satFatStr.replace(',', '.').toDoubleOrNull(),
        sodiumMg = sodiumMgStr.replace(',', '.').toDoubleOrNull() ?: saltStr.replace(',', '.').toDoubleOrNull()
    )

    val kcal100 = kcal * scaleTo100g
    val protein100 = protein * scaleTo100g
    val carbs100 = carbs * scaleTo100g
    val fat100 = fat * scaleTo100g
    val fiber100 = fiber * scaleTo100g
    val sugars100 = sugars * scaleTo100g
    val satFat100 = satFat * scaleTo100g
    val salt100 = salt * scaleTo100g
    val sodiumMg100 = sodiumMg * scaleTo100g

    val atwater = AtwaterValidator.validate(kcal100, protein100, carbs100, fat100, fiber100)
    val warnedFields = atwater.warnings.map { it.field }.toSet()

    val diffs = remember(existing, parsed) {
        if (existing != null) NutritionDiff.compute(existing, parsed) else emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (existing != null) "Verify & Override Label" else "Verify Nutrition Label",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (context.photoJpeg != null) {
                    LabelAiCard(
                        parsed = parsed,
                        busy = aiBusy,
                        error = aiError,
                        hasReadyAiProvider = hasReadyAiProvider,
                        autoAi = autoAi,
                        onReadWithAi = onReadWithAi,
                        onAutoAiChange = onAutoAiChange,
                        onOpenAiSettings = onOpenAiSettings
                    )
                }
                if (kotlin.math.abs(initialBasis - 100.0) > 0.01) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (s.isItalian) {
                                "Etichetta rilevata per ${fmt(initialBasis)} $basisUnit — verrà normalizzata per 100 g al salvataggio."
                            } else {
                                "Auto-detected per ${fmt(initialBasis)} $basisUnit label — will normalize to per 100g on save."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (parsed.usedKjFallback) {
                    Text(
                        "Converted from kJ to kcal automatically (÷ 4.184).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Values fixed because text recognition likely missed a decimal comma ("3,9" read as "39")
                if (parsed.decimalFixes.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AmberWarning),
                        border = BorderStroke(1.dp, AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            parsed.decimalFixes.forEach { fix ->
                                Text(
                                    "✏️ $fix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF5C3A00)
                                )
                            }
                        }
                    }
                }

                // Atwater guardrail banner
                if (atwater.isValid) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "Atwater check OK (expected ~${atwater.expectedKcal.roundToInt()} kcal)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AmberWarning),
                        border = BorderStroke(1.dp, AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            atwater.warnings.forEach { warning ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = AmberBorder)
                                    Text(
                                        warning.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmberText
                                    )
                                }
                                warning.suggestedValue?.let { suggested100 ->
                                    val suggestedInBasis = suggested100 * (basisGrams / 100.0)
                                    OutlinedButton(
                                        onClick = {
                                            when (warning.field) {
                                                NutritionField.KCAL -> kcalStr = fmt(suggestedInBasis)
                                                NutritionField.PROTEIN -> proteinStr = fmt(suggestedInBasis)
                                                NutritionField.CARBS -> carbsStr = fmt(suggestedInBasis)
                                                NutritionField.FAT -> fatStr = fmt(suggestedInBasis)
                                            }
                                        }
                                    ) {
                                        Text("One-tap fix ${warning.field.name.lowercase()}: ${fmt(suggestedInBasis)}")
                                    }
                                }
                            }
                        }
                    }
                }

                // Side-by-side Diff Card when comparing against an existing barcode DB record
                if (diffs.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Diff vs. Database Record",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            diffs.forEach { d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(d.label, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "DB: ${fmt(d.dbValue)}${d.unit}  →  Scan: ${fmt(d.scannedValue)}${d.unit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FoodWarningChips("$name $brand", context.existingFood?.tags.orEmpty())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Brand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Basis selector: allows entering per 100g or any custom per XX g / ml
                val parsedServingQuick = servingStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && kotlin.math.abs(it - 100.0) > 0.01 }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HighlightedNumberField(
                                value = basisStr,
                                onValueChange = { basisStr = it },
                                label = if (s.isItalian) "Valori per ($basisUnit)" else "Values are per ($basisUnit)",
                                isWarning = false,
                                modifier = Modifier.weight(1f)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = !isNon100Basis,
                                    onClick = { basisStr = "100" },
                                    label = { Text("100$basisUnit") }
                                )
                                if (parsedServingQuick != null) {
                                    FilterChip(
                                        selected = kotlin.math.abs(basisGrams - parsedServingQuick) <= 0.01,
                                        onClick = { basisStr = fmt(parsedServingQuick) },
                                        label = { Text("${fmt(parsedServingQuick)}$basisUnit") }
                                    )
                                }
                                listOf(MeasurementUnit.GRAMS, MeasurementUnit.ML).forEach { u ->
                                    FilterChip(
                                        selected = basisUnit == u,
                                        onClick = { basisUnit = u },
                                        label = { Text(u) }
                                    )
                                }
                            }
                        }
                        if (isNon100Basis) {
                            Text(
                                if (s.isItalian) {
                                    "Per ${fmt(basisGrams)}$basisUnit → Per 100$basisUnit: ${kcal100.roundToInt()} kcal • P ${fmt(protein100)}g • C ${fmt(carbs100)}g • G ${fmt(fat100)}g"
                                } else {
                                    "Per ${fmt(basisGrams)}$basisUnit → Per 100$basisUnit: ${kcal100.roundToInt()} kcal • P ${fmt(protein100)}g • C ${fmt(carbs100)}g • F ${fmt(fat100)}g"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightedNumberField(
                        value = kcalStr,
                        onValueChange = { kcalStr = it },
                        label = if (!isNon100Basis) "kcal / 100$basisUnit" else "kcal / ${fmt(basisGrams)}$basisUnit",
                        isWarning = NutritionField.KCAL in warnedFields,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedNumberField(
                        value = proteinStr,
                        onValueChange = { proteinStr = it },
                        label = "Protein (g)",
                        isWarning = NutritionField.PROTEIN in warnedFields,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightedNumberField(
                        value = carbsStr,
                        onValueChange = { carbsStr = it },
                        label = "Carbs (g)",
                        isWarning = NutritionField.CARBS in warnedFields,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedNumberField(
                        value = fatStr,
                        onValueChange = { fatStr = it },
                        label = "Fat (g)",
                        isWarning = NutritionField.FAT in warnedFields,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightedNumberField(
                        value = fiberStr,
                        onValueChange = { fiberStr = it },
                        label = "Fiber (g)",
                        isWarning = false,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedNumberField(
                        value = servingStr,
                        onValueChange = { next ->
                            servingStr = next
                            if (!logGramsEdited) {
                                logGramsStr = next
                            }
                        },
                        label = "Serving ($basisUnit)",
                        isWarning = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightedNumberField(
                        value = sugarsStr,
                        onValueChange = { sugarsStr = it },
                        label = "Sugars (g)",
                        isWarning = false,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedNumberField(
                        value = satFatStr,
                        onValueChange = { satFatStr = it },
                        label = "Sat. Fat (g)",
                        isWarning = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightedNumberField(
                        value = sodiumMgStr,
                        onValueChange = { v ->
                            sodiumMgStr = v
                            v.replace(',', '.').toDoubleOrNull()?.let { mg ->
                                saltStr = fmt(NutrientCatalog.sodiumMgToSaltGrams(mg))
                            }
                        },
                        label = "Sodium (mg)",
                        isWarning = sodiumMg100 > 800.0,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightedNumberField(
                        value = saltStr,
                        onValueChange = { v ->
                            saltStr = v
                            v.replace(',', '.').toDoubleOrNull()?.let { g ->
                                sodiumMgStr = fmt(NutrientCatalog.saltGramsToSodiumMg(g))
                            }
                        },
                        label = "Salt (g)",
                        isWarning = salt100 > 2.0,
                        modifier = Modifier.weight(1f)
                    )
                }

                val currentMajor = MajorNutrientsPer100g(
                    kcal = kcal,
                    protein = protein,
                    carbs = carbs,
                    fat = fat,
                    fiber = fiber,
                    sodiumMg = sodiumMg,
                    sugars = sugars,
                    saturatedFat = satFat
                )
                val missingMajor = remember(name, kcal, protein, carbs, fat, fiber, sugars, satFat, sodiumMg) {
                    NutrientExtrapolator.detectMissingMajorKeys(name, currentMajor)
                }
                if (missingMajor.isNotEmpty()) {
                    TextButton(onClick = { showExtrapolateDialog = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.estimateMissingBtn)
                    }
                }

                // Vitamins, Minerals & Extended Health Nutrients
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            Text(
                                "Vitamins & Minerals (${extraFieldValues.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { showMicrosSection = !showMicrosSection }) {
                                Text(if (showMicrosSection) "Hide" else "Edit / Add")
                                Icon(
                                    if (showMicrosSection) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }

                        if (showMicrosSection) {
                            extraFieldValues.entries.toList().forEach { (key, strVal) ->
                                val spec = NutrientCatalog.byKey[key]
                                if (spec != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        HighlightedNumberField(
                                            value = strVal,
                                            onValueChange = { extraFieldValues[key] = it },
                                            label = "${spec.label} (${spec.unit.symbol})",
                                            isWarning = false,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { extraFieldValues.remove(key) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove ${spec.label}")
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { showAddMicroPicker = !showAddMicroPicker },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text(if (showAddMicroPicker) "Close Nutrient Picker" else "Add Vitamin / Mineral")
                            }

                            if (showAddMicroPicker) {
                                val available = NutrientCatalog.micronutrientSpecs.filter { it.key !in extraFieldValues }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    available.forEach { spec ->
                                        AssistChip(
                                            onClick = { extraFieldValues[spec.key] = "" },
                                            label = { Text("+ ${spec.label}") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                HighlightedNumberField(
                    value = logGramsStr,
                    onValueChange = { next ->
                        logGramsEdited = true
                        logGramsStr = next
                    },
                    label = "Log Portion Now ($basisUnit, blank to save only)",
                    isWarning = false,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.label) }
                        )
                    }
                }
                LogWhenRow(logWhen)
            }
        },
        confirmButton = {
            Button(onClick = {
                val servingG = servingStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 100.0
                val logG = logGramsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                val cleanName = name.trim().ifBlank {
                    if (barcode.isNotBlank()) "Verified Item ($barcode)" else "Verified Label Food"
                }
                val parsedExtras = extraFieldValues.mapNotNull { (key, strVal) ->
                    val v = strVal.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
                    key to (v * scaleTo100g)
                }.toMap()
                val item = (existing ?: FoodItemEntity(
                    name = cleanName,
                    kcalPer100g = kcal100,
                    proteinPer100g = protein100,
                    carbsPer100g = carbs100,
                    fatPer100g = fat100
                )).copy(
                    barcode = barcode.trim().takeIf { it.isNotEmpty() },
                    name = cleanName,
                    brand = brand.trim(),
                    kcalPer100g = kcal100,
                    proteinPer100g = protein100,
                    carbsPer100g = carbs100,
                    fatPer100g = fat100,
                    fiberPer100g = fiber100,
                    sugarsPer100g = sugars100,
                    saturatedFatPer100g = satFat100,
                    saltPer100g = salt100,
                    sodiumMgPer100g = sodiumMg100,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(NutrientKnowledge.withKnownZeros(parsedExtras, knownZeroKeys)),
                    servingSizeGrams = servingG,
                    servingLabel = "${servingG.roundToInt()} $basisUnit",
                    unit = basisUnit,
                    isVerifiedPantry = true,
                    source = "LABEL_OCR"
                )
                onSave(item, logG, mealSlot, logWhen.moment)
            }) {
                Text("Verify & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showExtrapolateDialog) {
        val currentMajor = MajorNutrientsPer100g(
            kcal = kcal100,
            protein = protein100,
            carbs = carbs100,
            fat = fat100,
            fiber = fiber100,
            sodiumMg = sodiumMg100,
            sugars = sugars100,
            saturatedFat = satFat100
        )
        ExtrapolateNutrientsDialog(
            foodName = name.ifBlank { existing?.name.orEmpty() },
            currentPer100g = currentMajor,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyAiProvider,
            onAskAi = onAskAiExtrapolate,
            onApply = { updated ->
                val toBasis = basisGrams / 100.0
                kcalStr = fmt(updated.kcal * toBasis)
                proteinStr = fmt(updated.protein * toBasis)
                carbsStr = fmt(updated.carbs * toBasis)
                fatStr = fmt(updated.fat * toBasis)
                fiberStr = fmt(updated.fiber * toBasis)
                sugarsStr = fmt(updated.sugars * toBasis)
                satFatStr = fmt(updated.saturatedFat * toBasis)
                sodiumMgStr = fmt(updated.sodiumMg * toBasis)
                saltStr = fmt(NutrientCatalog.sodiumMgToSaltGrams(updated.sodiumMg * toBasis))
                showExtrapolateDialog = false
            },
            onDismiss = { showExtrapolateDialog = false }
        )
    }
}

@Composable
private fun HighlightedNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isWarning: Boolean,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = if (isWarning) {
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AmberWarning,
                unfocusedContainerColor = AmberWarning,
                focusedBorderColor = AmberBorder,
                unfocusedBorderColor = AmberBorder
            )
        } else {
            OutlinedTextFieldDefaults.colors()
        },
        modifier = modifier
    )
}

private fun fmt(v: Double?): String {
    if (v == null) return ""
    return if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
}

private fun fmtMicro(v: Double): String = when {
    v % 1.0 == 0.0 -> v.toInt().toString()
    v >= 10.0 -> String.format("%.1f", v)
    else -> String.format("%.2f", v)
}

/** "Inaccurate? Read with AI": reads the same label photo with the user's AI and shows what changed. */
@Composable
private fun LabelAiCard(
    parsed: ParsedNutritionLabel,
    busy: Boolean,
    error: String?,
    hasReadyAiProvider: Boolean,
    autoAi: Boolean,
    onReadWithAi: () -> Unit,
    onAutoAiChange: (Boolean) -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val isIt = LocalAppStrings.current.isItalian
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when {
                busy -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        if (isIt) "Lettura dell'etichetta con AI…" else "Reading the label with AI…",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                parsed.readBy != null -> {
                    Text(
                        (if (isIt) "✨ Letta con AI: " else "✨ Read with AI: ") + parsed.readBy,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (parsed.ocrDifferences.isEmpty()) {
                        Text(
                            if (isIt) "L'OCR offline aveva letto gli stessi valori." else "Offline OCR had read the same values.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            if (isIt) "Diverso dall'OCR offline:" else "Different from offline OCR:",
                            style = MaterialTheme.typography.bodySmall
                        )
                        parsed.ocrDifferences.forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(
                        if (isIt) "Controlla comunque i valori con l'etichetta." else "Still check the values against the label.",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                else -> {
                    Button(
                        onClick = onReadWithAi,
                        enabled = hasReadyAiProvider,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isIt) "Valori sbagliati? Leggi con AI" else "Inaccurate? Read with AI")
                    }
                    Text(
                        if (isIt) {
                            "Usa 1 richiesta AI con la tua chiave API (BYOK). Più affidabile dell'OCR offline con decimali piccoli come 0,7."
                        } else {
                            "Uses 1 AI request on your own API key (BYOK). More reliable than offline OCR with small decimals like 0,7."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!hasReadyAiProvider) {
                        TextButton(onClick = onOpenAiSettings) {
                            Text(if (isIt) "Aggiungi una chiave AI nelle Impostazioni" else "Add an AI key in Settings")
                        }
                    }
                }
            }
            error?.let {
                AiErrorText(it)
            }
            if (hasReadyAiProvider) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = autoAi, onCheckedChange = onAutoAiChange)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isIt) "Leggi sempre le etichette con AI" else "Always read labels with AI",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
