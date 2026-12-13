package com.aftab234.yakitate.ui.diary

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientCategory
import com.aftab234.yakitate.ui.ScanMode
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.AmberWarning
import com.aftab234.yakitate.ui.components.AnimeHeroHeader
import com.aftab234.yakitate.ui.components.AnimeStickerIcon
import com.aftab234.yakitate.ui.components.CalorieArcGauge
import com.aftab234.yakitate.ui.components.MacroChipRow
import com.aftab234.yakitate.ui.components.MacroProgressTile
import com.aftab234.yakitate.ui.theme.CarbsColor
import com.aftab234.yakitate.ui.theme.FatColor
import com.aftab234.yakitate.ui.theme.FiberColor
import com.aftab234.yakitate.ui.theme.ProteinColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@DrawableRes
private fun mealIconRes(slot: MealSlot): Int = when (slot) {
    MealSlot.BREAKFAST -> R.drawable.icon_meal_breakfast
    MealSlot.LUNCH -> R.drawable.icon_meal_lunch
    MealSlot.DINNER -> R.drawable.icon_meal_dinner
    MealSlot.SNACK -> R.drawable.icon_meal_snack
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DiaryScreen(
    selectedDate: LocalDate,
    logs: List<FoodLogEntity>,
    goal: DailyGoalEntity,
    defaultMealSlot: MealSlot,
    onShiftDate: (Long) -> Unit,
    onPickDate: (LocalDate) -> Unit,
    onOpenScanner: (ScanMode) -> Unit,
    onQuickAdd: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot) -> Unit,
    onUpdateLog: (FoodLogEntity) -> Unit,
    onDeleteLog: (FoodLogEntity) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var editingLog by remember { mutableStateOf<FoodLogEntity?>(null) }

    val totalKcal = logs.sumOf { it.kcal }
    val totalProtein = logs.sumOf { it.protein }
    val totalCarbs = logs.sumOf { it.carbs }
    val totalFat = logs.sumOf { it.fat }
    val totalFiber = logs.sumOf { it.fiber }
    val totalSugars = logs.sumOf { it.sugars }
    val totalSatFat = logs.sumOf { it.saturatedFat }
    val totalSodiumMg = logs.sumOf {
        if (it.sodiumMg > 0.0) it.sodiumMg else NutrientCatalog.saltGramsToSodiumMg(it.salt)
    }
    val totalSaltG = logs.sumOf {
        if (it.salt > 0.0) it.salt else NutrientCatalog.sodiumMgToSaltGrams(it.sodiumMg)
    }
    val extraNutrientTotals = remember(logs) {
        NutrientCatalog.mergeNutrientMaps(logs.map { NutrientCatalog.decodeNutrientMap(it.extraNutrientsJson) })
    }

    val today = LocalDate.now()
    val dateLabel = when (selectedDate) {
        today -> "Today, ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM"))}"
        today.minusDays(1) -> "Yesterday, ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM"))}"
        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AnimeHeroHeader(
                bannerRes = R.drawable.diary_hero_banner,
                title = "Yakitate",
                subtitle = if (selectedDate == today) "Freshly baked calorie & macro diary" else "Backlog entry view",
                height = 156.dp
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xD824170E),
                    border = BorderStroke(1.dp, Color(0x66FFE2C2)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.ChevronLeft,
                                contentDescription = "Previous day",
                                tint = Color(0xFFFFE2C2)
                            )
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFF8EE),
                            modifier = Modifier
                                .clickable { showDatePicker = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        IconButton(
                            onClick = { onShiftDate(1) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = "Next day",
                                tint = Color(0xFFFFE2C2)
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalorieArcGauge(
                        consumedKcal = totalKcal,
                        targetKcal = goal.kcalTarget,
                        size = 138.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroProgressTile(
                                label = "Protein",
                                grams = totalProtein,
                                targetGrams = goal.proteinTarget.toDouble(),
                                accentColor = ProteinColor,
                                modifier = Modifier.weight(1f)
                            )
                            MacroProgressTile(
                                label = "Carbs",
                                grams = totalCarbs,
                                targetGrams = goal.carbsTarget.toDouble(),
                                accentColor = CarbsColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroProgressTile(
                                label = "Fat",
                                grams = totalFat,
                                targetGrams = goal.fatTarget.toDouble(),
                                accentColor = FatColor,
                                modifier = Modifier.weight(1f)
                            )
                            MacroProgressTile(
                                label = "Fiber",
                                grams = totalFiber,
                                targetGrams = null,
                                accentColor = FiberColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            DailyHealthNutrientsCard(
                totalSodiumMg = totalSodiumMg,
                totalSaltG = totalSaltG,
                totalSugarsG = totalSugars,
                totalSatFatG = totalSatFat,
                extraTotals = extraNutrientTotals
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiaryActionTile("Barcode", Icons.Default.QrCodeScanner, Modifier.weight(1f)) {
                    onOpenScanner(ScanMode.BARCODE)
                }
                DiaryActionTile("Label OCR", Icons.Default.DocumentScanner, Modifier.weight(1f)) {
                    onOpenScanner(ScanMode.LABEL_OCR)
                }
                DiaryActionTile("Plate AI", Icons.Default.CameraAlt, Modifier.weight(1f)) {
                    onOpenScanner(ScanMode.PLATE_AI)
                }
                DiaryActionTile("Quick Add", Icons.Default.Add, Modifier.weight(1f)) {
                    showQuickAddDialog = true
                }
            }
        }

        MealSlot.entries.forEach { slot ->
            val slotLogs = logs.filter { it.mealSlot == slot.name }
            val slotKcal = slotLogs.sumOf { it.kcal }.roundToInt()

            item(key = "header_${slot.name}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimeStickerIcon(
                            resId = mealIconRes(slot),
                            contentDescription = slot.label,
                            size = 32.dp
                        )
                        Text(
                            slot.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "$slotKcal kcal",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (slotLogs.isEmpty()) {
                item(key = "empty_${slot.name}") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No ${slot.label.lowercase()} entries yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            } else {
                items(slotLogs, key = { it.id }) { log ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingLog = log }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    log.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${log.grams.roundToInt()} g",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                MacroChipRow(
                                    protein = log.protein,
                                    carbs = log.carbs,
                                    fat = log.fat,
                                    fiber = log.fiber.takeIf { it > 0.0 }
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    "${log.kcal.roundToInt()} kcal",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { onDeleteLog(log) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Delete log",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onPickDate(picked)
                    }
                    showDatePicker = false
                }) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showQuickAddDialog) {
        QuickAddDialog(
            initialSlot = defaultMealSlot,
            onDismiss = { showQuickAddDialog = false },
            onSave = { name, kcal, p, c, f, grams, slot ->
                onQuickAdd(name, kcal, p, c, f, grams, slot)
                showQuickAddDialog = false
            }
        )
    }

    editingLog?.let { log ->
        EditLogDialog(
            log = log,
            onDismiss = { editingLog = null },
            onSave = { updated ->
                onUpdateLog(updated)
                editingLog = null
            }
        )
    }
}

@Composable
private fun DiaryActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddDialog(
    initialSlot: MealSlot,
    onDismiss: () -> Unit,
    onSave: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var kcalText by remember { mutableStateOf("") }
    var pText by remember { mutableStateOf("0") }
    var cText by remember { mutableStateOf("0") }
    var fText by remember { mutableStateOf("0") }
    var gramsText by remember { mutableStateOf("100") }
    var slot by remember { mutableStateOf(initialSlot) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Food / Meal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kcalText,
                        onValueChange = { kcalText = it },
                        label = { Text("kcal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { gramsText = it },
                        label = { Text("Grams") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pText,
                        onValueChange = { pText = it },
                        label = { Text("P (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = cText,
                        onValueChange = { cText = it },
                        label = { Text("C (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fText,
                        onValueChange = { fText = it },
                        label = { Text("F (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { s ->
                        FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(s.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = pText.replace(',', '.').toDoubleOrNull() ?: 0.0
                val c = cText.replace(',', '.').toDoubleOrNull() ?: 0.0
                val f = fText.replace(',', '.').toDoubleOrNull() ?: 0.0
                val kcal = kcalText.replace(',', '.').toDoubleOrNull() ?: (4 * p + 4 * c + 9 * f)
                val g = gramsText.replace(',', '.').toDoubleOrNull() ?: 100.0
                onSave(name.ifBlank { "Quick Entry" }, kcal, p, c, f, g, slot)
            }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditLogDialog(
    log: FoodLogEntity,
    onDismiss: () -> Unit,
    onSave: (FoodLogEntity) -> Unit
) {
    var gramsText by remember { mutableStateOf(log.grams.roundToInt().toString()) }
    var kcalText by remember { mutableStateOf(log.kcal.roundToInt().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${log.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { newText ->
                        gramsText = newText
                        val newG = newText.replace(',', '.').toDoubleOrNull()
                        if (newG != null && log.grams > 0.0) {
                            val factor = newG / log.grams
                            kcalText = (log.kcal * factor).roundToInt().toString()
                        }
                    },
                    label = { Text("Grams (scales macros proportionally)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kcalText,
                    onValueChange = { kcalText = it },
                    label = { Text("Calories (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val newG = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: log.grams
                val factor = if (log.grams > 0.0) newG / log.grams else 1.0
                val newKcal = kcalText.replace(',', '.').toDoubleOrNull() ?: (log.kcal * factor)
                val scaledExtraJson = NutrientCatalog.encodeNutrientMap(
                    NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson), factor)
                )
                onSave(
                    log.copy(
                        grams = newG,
                        kcal = newKcal,
                        protein = log.protein * factor,
                        carbs = log.carbs * factor,
                        fat = log.fat * factor,
                        fiber = log.fiber * factor,
                        sugars = log.sugars * factor,
                        saturatedFat = log.saturatedFat * factor,
                        salt = log.salt * factor,
                        sodiumMg = log.sodiumMg * factor,
                        extraNutrientsJson = scaledExtraJson
                    )
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyHealthNutrientsCard(
    totalSodiumMg: Double,
    totalSaltG: Double,
    totalSugarsG: Double,
    totalSatFatG: Double,
    extraTotals: Map<String, Double>
) {
    var expanded by remember { mutableStateOf(false) }

    val allTracked: Map<String, Double> = remember(totalSodiumMg, totalSaltG, totalSugarsG, totalSatFatG, extraTotals) {
        buildMap {
            if (totalSodiumMg > 0.0) put("sodium_mg", totalSodiumMg)
            if (totalSaltG > 0.0) put("salt_g", totalSaltG)
            if (totalSugarsG > 0.0) put("sugars_g", totalSugarsG)
            if (totalSatFatG > 0.0) put("saturated_fat_g", totalSatFatG)
            extraTotals.forEach { (k, v) -> if (v > 0.0) put(k, v) }
        }
    }
    val sodiumHigh = totalSodiumMg > 2000.0

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (sodiumHigh) AmberBorder else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Sodium, Vitamins & Health",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "${allTracked.size} tracked",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse nutrients" else "Expand nutrients"
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (sodiumHigh) AmberWarning else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "Sodium ${totalSodiumMg.roundToInt()} / 2300 mg",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (sodiumHigh) AmberText else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "Sugars ${totalSugarsG.roundToInt()} / 50 g",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "Sat Fat ${totalSatFatG.roundToInt()} / 20 g",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (expanded) {
                if (allTracked.isEmpty()) {
                    Text(
                        "Scan a nutrition label or barcode to capture sodium, vitamins (A, C, D, B12…), minerals, cholesterol, and fatty acids.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    NutrientCategory.entries.forEach { category ->
                        val itemsInCategory = NutrientCatalog.allSpecs.mapNotNull { spec ->
                            val value = allTracked[spec.key] ?: return@mapNotNull null
                            if (spec.category != category) return@mapNotNull null
                            spec to value
                        }
                        if (itemsInCategory.isNotEmpty()) {
                            Text(
                                category.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            itemsInCategory.forEach { (spec, value) ->
                                val ref = spec.dailyReference
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(spec.label, style = MaterialTheme.typography.bodySmall)
                                        val refText = if (ref != null) {
                                            val pct = ((value / ref) * 100.0).roundToInt()
                                            "${NutrientCatalog.formatAmount(value, spec.unit)} ($pct%)"
                                        } else {
                                            NutrientCatalog.formatAmount(value, spec.unit)
                                        }
                                        Text(
                                            refText,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (ref != null && ref > 0.0) {
                                        val pctRatio = (value / ref).toFloat().coerceIn(0f, 1f)
                                        val barColor = if (spec.isUpperLimit && value > ref) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        }
                                        LinearProgressIndicator(
                                            progress = { pctRatio },
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(999.dp))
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
