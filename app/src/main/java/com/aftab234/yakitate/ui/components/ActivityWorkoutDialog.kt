package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.aftab234.yakitate.ui.i18n.LocalAppStrings

private data class WorkoutPresetChip(
    val titleEn: String,
    val titleIt: String
)

private val WORKOUT_PRESET_CHIPS = listOf(
    WorkoutPresetChip("Walking", "Camminata"),
    WorkoutPresetChip("Running", "Corsa"),
    WorkoutPresetChip("Strength / Gym", "Palestra / Pesi"),
    WorkoutPresetChip("Cycling", "Ciclismo"),
    WorkoutPresetChip("Yoga", "Yoga"),
    WorkoutPresetChip("Swimming", "Nuoto"),
    WorkoutPresetChip("Football", "Calcio")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogWorkoutDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        workoutType: String,
        durationMinutes: Double,
        caloriesBurned: Double,
        steps: Int,
        distanceKm: Double
    ) -> Unit
) {
    val s = LocalAppStrings.current
    var typeText by remember { mutableStateOf(if (s.isItalian) "Camminata" else "Walking") }
    var durationStr by remember { mutableStateOf("30") }
    var kcalStr by remember { mutableStateOf("180") }
    var stepsStr by remember { mutableStateOf("") }
    var distanceStr by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (s.isItalian) "Registra Allenamento" else "Log Workout",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WORKOUT_PRESET_CHIPS.forEach { preset ->
                        val label = if (s.isItalian) preset.titleIt else preset.titleEn
                        FilterChip(
                            selected = typeText.equals(label, ignoreCase = true),
                            onClick = { typeText = label },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = typeText,
                    onValueChange = { typeText = it },
                    label = { Text(if (s.isItalian) "Tipo attività" else "Activity type") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it },
                        label = { Text(if (s.isItalian) "Durata (min)" else "Duration (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = kcalStr,
                        onValueChange = { kcalStr = it },
                        label = { Text(if (s.isItalian) "Bruciate (kcal)" else "Burned (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stepsStr,
                        onValueChange = { stepsStr = it },
                        label = { Text(if (s.isItalian) "Passi (opz.)" else "Steps (opt.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = distanceStr,
                        onValueChange = { distanceStr = it },
                        label = { Text(if (s.isItalian) "Distanza km" else "Distance km") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = typeText.isNotBlank() && (durationStr.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                    onConfirm(
                        typeText.trim(),
                        (durationStr.replace(',', '.').toDoubleOrNull() ?: 30.0).coerceAtLeast(1.0),
                        (kcalStr.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        (stepsStr.toIntOrNull() ?: 0).coerceAtLeast(0),
                        (distanceStr.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    )
                }
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
