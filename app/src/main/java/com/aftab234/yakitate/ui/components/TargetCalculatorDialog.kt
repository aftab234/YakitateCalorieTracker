package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.domain.nutrition.ActivityLevel
import com.aftab234.yakitate.domain.nutrition.BiologicalSex
import com.aftab234.yakitate.domain.nutrition.GoalDirection
import com.aftab234.yakitate.domain.nutrition.GoalPace
import com.aftab234.yakitate.domain.nutrition.MacroStyle
import com.aftab234.yakitate.domain.nutrition.NutritionTargetCalculator
import com.aftab234.yakitate.domain.nutrition.TargetCalculatorInput
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TargetCalculatorDialog(
    initialCurrentWeightKg: Double?,
    initialGoalWeightKg: Double?,
    currentGoal: DailyGoalEntity,
    onDismiss: () -> Unit,
    onApplyGoal: (DailyGoalEntity) -> Unit
) {
    val s = LocalAppStrings.current

    fun formatKg(kg: Double?): String {
        if (kg == null || kg <= 0.0) return ""
        val asLong = kg.toLong()
        return if (abs(kg - asLong) < 0.05) asLong.toString() else "%.1f".format(java.util.Locale.US, kg)
    }

    var sex by remember { mutableStateOf(BiologicalSex.MALE) }
    var ageStr by remember { mutableStateOf("25") }
    var heightStr by remember { mutableStateOf("172") }
    var currentWeightStr by remember(initialCurrentWeightKg) {
        mutableStateOf(formatKg(initialCurrentWeightKg))
    }
    var goalWeightStr by remember(initialGoalWeightKg, initialCurrentWeightKg) {
        mutableStateOf(formatKg(initialGoalWeightKg ?: initialCurrentWeightKg))
    }
    var activity by remember { mutableStateOf(ActivityLevel.LIGHT) }
    var pace by remember { mutableStateOf(GoalPace.STEADY) }
    var macroStyle by remember { mutableStateOf(MacroStyle.BALANCED) }

    val parsedAge = ageStr.trim().toIntOrNull()
    val parsedHeight = heightStr.trim().replace(',', '.').toDoubleOrNull()
    val parsedCurrentWeight = currentWeightStr.trim().replace(',', '.').toDoubleOrNull()
    val parsedGoalWeight = goalWeightStr.trim().replace(',', '.').toDoubleOrNull() ?: parsedCurrentWeight

    val showPaceRow = parsedCurrentWeight != null &&
        parsedGoalWeight != null &&
        abs(parsedGoalWeight - parsedCurrentWeight) > 0.5
    val isGainDirection = (parsedGoalWeight ?: 0.0) > (parsedCurrentWeight ?: 0.0) + 0.5

    val calculated = if (
        parsedAge != null &&
        parsedHeight != null &&
        parsedCurrentWeight != null &&
        parsedGoalWeight != null
    ) {
        NutritionTargetCalculator.calculateOrNull(
            TargetCalculatorInput(
                sex = sex,
                ageYears = parsedAge,
                heightCm = parsedHeight,
                currentWeightKg = parsedCurrentWeight,
                goalWeightKg = parsedGoalWeight,
                activityLevel = activity,
                pace = pace,
                macroStyle = macroStyle
            )
        )
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.targetCalculatorTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.targetCalculatorSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(s.sexLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = sex == BiologicalSex.MALE,
                        onClick = { sex = BiologicalSex.MALE },
                        label = { Text(s.sexMale) }
                    )
                    FilterChip(
                        selected = sex == BiologicalSex.FEMALE,
                        onClick = { sex = BiologicalSex.FEMALE },
                        label = { Text(s.sexFemale) }
                    )
                    FilterChip(
                        selected = sex == BiologicalSex.UNSPECIFIED,
                        onClick = { sex = BiologicalSex.UNSPECIFIED },
                        label = { Text(s.sexUnspecified) }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageStr,
                        onValueChange = { ageStr = it },
                        label = { Text(s.ageYearsLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it },
                        label = { Text(s.heightCmLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentWeightStr,
                        onValueChange = { currentWeightStr = it },
                        label = { Text(s.currentWeightKg) },
                        placeholder = { Text("70") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = goalWeightStr,
                        onValueChange = { goalWeightStr = it },
                        label = { Text(s.goalWeightKgLabel) },
                        placeholder = { Text("65") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(s.activityLevelLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ActivityLevel.entries.forEach { level ->
                        FilterChip(
                            selected = activity == level,
                            onClick = { activity = level },
                            label = { Text(level.localizedLabel(s.isItalian)) }
                        )
                    }
                }

                if (showPaceRow) {
                    Text(s.weeklyPaceLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GoalPace.entries.forEach { option ->
                            FilterChip(
                                selected = pace == option,
                                onClick = { pace = option },
                                label = { Text(option.localizedLabel(s.isItalian, isGainDirection)) }
                            )
                        }
                    }
                }

                Text(s.macroStyleLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MacroStyle.entries.forEach { styleOption ->
                        FilterChip(
                            selected = macroStyle == styleOption,
                            onClick = { macroStyle = styleOption },
                            label = { Text(styleOption.localizedLabel(s.isItalian)) }
                        )
                    }
                }

                if (calculated != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val directionBadge = when (calculated.direction) {
                                GoalDirection.LOSE -> if (s.isItalian) "Dimagrimento" else "Lose Weight"
                                GoalDirection.MAINTAIN -> if (s.isItalian) "Mantenimento" else "Maintain"
                                GoalDirection.GAIN -> if (s.isItalian) "Aumento Massa" else "Gain Weight"
                            }
                            val weeksPart = calculated.estimatedWeeksToGoal?.let { wks ->
                                if (s.isItalian) " · ~$wks settimane" else " · ~$wks weeks"
                            }.orEmpty()
                            Text(
                                "$directionBadge$weeksPart",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                if (s.isItalian) "${calculated.targetKcal} kcal / giorno"
                                else "${calculated.targetKcal} kcal / day",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "BMR ${calculated.bmrKcal} · TDEE ${calculated.tdeeKcal} · BMI ${calculated.currentBmi} → ${calculated.goalBmi}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                MetricChip(
                                    label = if (s.isItalian) "Prot ${calculated.proteinG}g" else "Protein ${calculated.proteinG}g"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Carb ${calculated.carbsG}g" else "Carbs ${calculated.carbsG}g"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Grassi ${calculated.fatG}g" else "Fat ${calculated.fatG}g"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Fibre ${calculated.fiberG}g" else "Fiber ${calculated.fiberG}g"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Acqua ${calculated.waterMl}ml" else "Water ${calculated.waterMl}ml"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Attività ${calculated.activeBurnTargetKcal} kcal" else "Burn ${calculated.activeBurnTargetKcal} kcal"
                                )
                                MetricChip(
                                    label = if (s.isItalian) "Passi ${calculated.dailyStepsTarget}" else "Steps ${calculated.dailyStepsTarget}"
                                )
                            }
                            if (calculated.hitSafetyFloor) {
                                Text(
                                    s.safetyFloorNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            s.enterValidMeasurementsHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = calculated != null && parsedGoalWeight != null,
                onClick = {
                    val targets = calculated ?: return@Button
                    val goalKg = parsedGoalWeight ?: return@Button
                    onApplyGoal(
                        currentGoal.copy(
                            id = 1,
                            kcalTarget = targets.targetKcal,
                            proteinTarget = targets.proteinG,
                            carbsTarget = targets.carbsG,
                            fatTarget = targets.fatG,
                            fiberTarget = targets.fiberG,
                            waterTargetMl = targets.waterMl,
                            activeBurnTargetKcal = targets.activeBurnTargetKcal,
                            dailyStepsTarget = targets.dailyStepsTarget,
                            targetWeightKg = goalKg
                        )
                    )
                }
            ) {
                Text(s.applyCalculatedTargetsBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
private fun MetricChip(label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun ActivityLevel.localizedLabel(isItalian: Boolean): String = when (this) {
    ActivityLevel.SEDENTARY -> if (isItalian) "Sedentario" else "Sedentary"
    ActivityLevel.LIGHT -> if (isItalian) "Leggero (1–3g)" else "Light (1–3d)"
    ActivityLevel.MODERATE -> if (isItalian) "Moderato (3–5g)" else "Moderate (3–5d)"
    ActivityLevel.VERY_ACTIVE -> if (isItalian) "Molto attivo (6–7g)" else "Very Active (6–7d)"
    ActivityLevel.ATHLETE -> if (isItalian) "Atleta (2×/g)" else "Athlete (2×/d)"
}

private fun GoalPace.localizedLabel(isItalian: Boolean, isGain: Boolean): String = when (this) {
    GoalPace.GENTLE -> if (isItalian) "Dolce (${if (isGain) "+0.25" else "0.25"} kg/sett)" else "Gentle (${if (isGain) "+0.25" else "0.25"} kg/wk)"
    GoalPace.STEADY -> if (isItalian) "Costante (${if (isGain) "+0.4" else "0.5"} kg/sett)" else "Steady (${if (isGain) "+0.4" else "0.5"} kg/wk)"
    GoalPace.FOCUSED -> if (isItalian) "Deciso (${if (isGain) "+0.5" else "0.75"} kg/sett)" else "Focused (${if (isGain) "+0.5" else "0.75"} kg/wk)"
}

private fun MacroStyle.localizedLabel(isItalian: Boolean): String = when (this) {
    MacroStyle.BALANCED -> if (isItalian) "Bilanciato" else "Balanced"
    MacroStyle.HIGH_PROTEIN -> if (isItalian) "Alto Proteico" else "High Protein"
    MacroStyle.LOWER_CARB -> if (isItalian) "Meno Carboidrati" else "Lower Carb"
}
