package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ExtrapolateNutrientsDialog(
    foodName: String,
    currentPer100g: MajorNutrientsPer100g,
    referenceFoods: List<FoodItemEntity>,
    hasReadyAiProvider: Boolean,
    onAskAi: (suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>)?,
    onApply: (MajorNutrientsPer100g) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()

    var proposal by remember(foodName, currentPer100g, referenceFoods) {
        mutableStateOf(NutrientExtrapolator.proposeOffline(foodName, currentPer100g, referenceFoods))
    }
    val selectedKeys = remember(proposal) {
        mutableStateMapOf<MajorNutrientKey, Boolean>().apply {
            proposal.fields.forEach { put(it.key, true) }
        }
    }
    var aiBusy by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }

    val missingKeys = remember(foodName, currentPer100g) {
        NutrientExtrapolator.detectMissingMajorKeys(foodName, currentPer100g)
    }

    AlertDialog(
        onDismissRequest = { if (!aiBusy) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(s.extrapolateTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    s.extrapolateSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        if (s.isItalian) proposal.sourceLabelIt else proposal.sourceLabelEn,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (proposal.fields.isEmpty()) {
                    Text(
                        s.noMissingMajorNutrients,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    proposal.fields.forEach { field ->
                        val checked = selectedKeys[field.key] != false
                        val unitLabel = when (field.key) {
                            MajorNutrientKey.KCAL -> if (s.isItalian) "Calorie (kcal)" else "Calories (kcal)"
                            MajorNutrientKey.PROTEIN -> "${s.protein} (g)"
                            MajorNutrientKey.CARBS -> "${s.carbs} (g)"
                            MajorNutrientKey.FAT -> "${s.fat} (g)"
                            MajorNutrientKey.FIBER -> "${s.fiber} (g)"
                            MajorNutrientKey.SUGARS -> "${s.sugarsLabel} (g)"
                            MajorNutrientKey.SATURATED_FAT -> if (s.isItalian) "Grassi saturi (g)" else "Sat. fat (g)"
                            MajorNutrientKey.SODIUM_MG -> "${s.sodiumLabel} (mg)"
                        }
                        val beforeTxt = if (field.key == MajorNutrientKey.KCAL || field.key == MajorNutrientKey.SODIUM_MG) {
                            field.currentValue.roundToInt().toString()
                        } else {
                            String.format("%.1f", field.currentValue)
                        }
                        val afterTxt = if (field.key == MajorNutrientKey.KCAL || field.key == MajorNutrientKey.SODIUM_MG) {
                            field.proposedValue.roundToInt().toString()
                        } else {
                            String.format("%.1f", field.proposedValue)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (checked) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedKeys[field.key] = !checked }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedKeys[field.key] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "$unitLabel: $beforeTxt → $afterTxt",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        if (s.isItalian) field.reasonIt else field.reasonEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasReadyAiProvider && onAskAi != null && missingKeys.isNotEmpty()) {
                    OutlinedButton(
                        enabled = !aiBusy,
                        onClick = {
                            aiBusy = true
                            aiError = null
                            scope.launch {
                                val res = onAskAi(foodName, currentPer100g, missingKeys)
                                res.onSuccess { aiProposal ->
                                    if (aiProposal.fields.isNotEmpty()) {
                                        val byKey = proposal.fields.associateBy { it.key }.toMutableMap()
                                        aiProposal.fields.forEach { byKey[it.key] = it }
                                        proposal = ExtrapolationProposal(
                                            fields = MajorNutrientKey.entries.mapNotNull { byKey[it] },
                                            sourceLabelEn = aiProposal.sourceLabelEn,
                                            sourceLabelIt = aiProposal.sourceLabelIt
                                        )
                                        aiProposal.fields.forEach { selectedKeys[it.key] = true }
                                    } else {
                                        aiError = if (s.isItalian) "L'AI non ha restituito nuovi valori." else "AI returned no new values."
                                    }
                                }.onFailure { err ->
                                    aiError = err.message ?: "AI error"
                                }
                                aiBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (aiBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(s.askingAi)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.askAiRefineBtn)
                        }
                    }
                }

                aiError?.let { err ->
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !aiBusy && proposal.fields.any { selectedKeys[it.key] != false },
                onClick = {
                    val checkedFields = proposal.fields.filter { selectedKeys[it.key] != false }
                    val updated = NutrientExtrapolator.applySelected(currentPer100g, checkedFields)
                    onApply(updated)
                }
            ) {
                Text(s.applySelectedBtn)
            }
        },
        dismissButton = {
            TextButton(enabled = !aiBusy, onClick = onDismiss) {
                Text(s.cancel)
            }
        }
    )
}
