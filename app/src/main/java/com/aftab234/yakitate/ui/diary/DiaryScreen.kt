package com.aftab234.yakitate.ui.diary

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.ui.ScanMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { onShiftDate(-1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { showDatePicker = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (selectedDate != today) {
                        Spacer(Modifier.width(6.dp))
                        Badge { Text("Backlog") }
                    }
                }
                IconButton(onClick = { onShiftDate(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("Calories", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${totalKcal.roundToInt()} / ${goal.kcalTarget} kcal",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val remaining = goal.kcalTarget - totalKcal.roundToInt()
                        Text(
                            if (remaining >= 0) "$remaining left" else "${-remaining} over",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (totalKcal / goal.kcalTarget.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MacroBar("Protein", totalProtein, goal.proteinTarget.toDouble(), Modifier.weight(1f))
                        MacroBar("Carbs", totalCarbs, goal.carbsTarget.toDouble(), Modifier.weight(1f))
                        MacroBar("Fat", totalFat, goal.fatTarget.toDouble(), Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(onClick = { onOpenScanner(ScanMode.BARCODE) }) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Barcode")
                }
                FilledTonalButton(onClick = { onOpenScanner(ScanMode.LABEL_OCR) }) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Label OCR")
                }
                FilledTonalButton(onClick = { onOpenScanner(ScanMode.PLATE_AI) }) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Plate AI")
                }
                FilledTonalButton(onClick = { showQuickAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Quick Add")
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
                    Text(slot.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$slotKcal kcal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            if (slotLogs.isEmpty()) {
                item(key = "empty_${slot.name}") {
                    Text(
                        "No entries yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            } else {
                items(slotLogs, key = { it.id }) { log ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingLog = log }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    "${log.grams.roundToInt()} g  •  P ${log.protein.roundToInt()}g  C ${log.carbs.roundToInt()}g  F ${log.fat.roundToInt()}g",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${log.kcal.roundToInt()} kcal",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(onClick = { onDeleteLog(log) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete log")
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
private fun MacroBar(label: String, actual: Double, target: Double, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$label ${actual.roundToInt()}/${target.roundToInt()}g",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { (actual / target.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth()
        )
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
                onSave(
                    log.copy(
                        grams = newG,
                        kcal = newKcal,
                        protein = log.protein * factor,
                        carbs = log.carbs * factor,
                        fat = log.fat * factor,
                        fiber = log.fiber * factor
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
