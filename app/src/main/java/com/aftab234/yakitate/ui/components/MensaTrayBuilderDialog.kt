package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlin.math.roundToInt

enum class MensaTrayMode {
    COMPLETO,
    RIDOTTO_PRIMO,
    RIDOTTO_SECONDO
}

private enum class CoursePickerTarget {
    PRIMO,
    SECONDO,
    CONTORNO
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MensaTrayBuilderDialog(
    mensaFoods: List<FoodItemEntity>,
    defaultMealSlot: MealSlot,
    onDismiss: () -> Unit,
    onSavePreset: ((String, MealSlot, List<FoodItemEntity>) -> Unit)? = null,
    onConfirmLogTray: (List<FoodItemEntity>, MealSlot) -> Unit
) {
    val s = LocalAppStrings.current

    val primi = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Primi", ignoreCase = true) }
    }
    val secondi = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Secondi", ignoreCase = true) }
    }
    val contorni = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Contorni", ignoreCase = true) }
    }
    val extras = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Extra", ignoreCase = true) }
    }

    var trayMode by remember { mutableStateOf(MensaTrayMode.COMPLETO) }
    var selectedPrimo by remember { mutableStateOf<FoodItemEntity?>(null) }
    var selectedSecondo by remember { mutableStateOf<FoodItemEntity?>(null) }
    var selectedContorno by remember { mutableStateOf<FoodItemEntity?>(null) }
    val selectedExtraIds = remember { mutableStateMapOf<Long, Boolean>() }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    var activePicker by remember { mutableStateOf<CoursePickerTarget?>(null) }
    var showSaveTrayDialog by remember { mutableStateOf(false) }

    val chosenItems = remember(trayMode, selectedPrimo, selectedSecondo, selectedContorno, selectedExtraIds.toMap(), extras) {
        buildList {
            if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_PRIMO) {
                selectedPrimo?.let(::add)
            }
            if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_SECONDO) {
                selectedSecondo?.let(::add)
            }
            selectedContorno?.let(::add)
            extras.forEach { extra ->
                if (selectedExtraIds[extra.id] == true) add(extra)
            }
        }
    }

    val totalKcal = chosenItems.sumOf { it.kcalPer100g * (it.servingSizeGrams.takeIf { g -> g > 0 } ?: 100.0) / 100.0 }.roundToInt()
    val totalP = chosenItems.sumOf { it.proteinPer100g * (it.servingSizeGrams.takeIf { g -> g > 0 } ?: 100.0) / 100.0 }.roundToInt()
    val totalC = chosenItems.sumOf { it.carbsPer100g * (it.servingSizeGrams.takeIf { g -> g > 0 } ?: 100.0) / 100.0 }.roundToInt()
    val totalF = chosenItems.sumOf { it.fatPer100g * (it.servingSizeGrams.takeIf { g -> g > 0 } ?: 100.0) / 100.0 }.roundToInt()
    val totalFib = chosenItems.sumOf { it.fiberPer100g * (it.servingSizeGrams.takeIf { g -> g > 0 } ?: 100.0) / 100.0 }.roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(s.mensaBuilderTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.mensaBuilderSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(s.trayTypeLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = trayMode == MensaTrayMode.COMPLETO,
                        onClick = { trayMode = MensaTrayMode.COMPLETO },
                        label = { Text(s.menuCompleto) }
                    )
                    FilterChip(
                        selected = trayMode == MensaTrayMode.RIDOTTO_PRIMO,
                        onClick = { trayMode = MensaTrayMode.RIDOTTO_PRIMO },
                        label = { Text(s.ridottoPrimo) }
                    )
                    FilterChip(
                        selected = trayMode == MensaTrayMode.RIDOTTO_SECONDO,
                        onClick = { trayMode = MensaTrayMode.RIDOTTO_SECONDO },
                        label = { Text(s.ridottoSecondo) }
                    )
                }

                if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_PRIMO) {
                    MensaCourseSelectorCard(
                        courseLabel = s.primoPiatto,
                        selected = selectedPrimo,
                        placeholder = s.tapToChoose,
                        fullPortionHint = s.fullPortionHint,
                        onClick = { activePicker = CoursePickerTarget.PRIMO }
                    )
                }

                if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_SECONDO) {
                    MensaCourseSelectorCard(
                        courseLabel = s.secondoPiatto,
                        selected = selectedSecondo,
                        placeholder = s.tapToChoose,
                        fullPortionHint = s.fullPortionHint,
                        onClick = { activePicker = CoursePickerTarget.SECONDO }
                    )
                }

                MensaCourseSelectorCard(
                    courseLabel = s.contorno,
                    selected = selectedContorno,
                    placeholder = s.tapToChoose,
                    fullPortionHint = s.fullPortionHint,
                    onClick = { activePicker = CoursePickerTarget.CONTORNO }
                )

                if (extras.isNotEmpty()) {
                    Text(s.paneAndExtra, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        extras.forEach { extra ->
                            val checked = selectedExtraIds[extra.id] == true
                            val grams = (extra.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0)
                            val kcal = (extra.kcalPer100g * grams / 100.0).roundToInt()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedExtraIds[extra.id] = !checked }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedExtraIds[extra.id] = it }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            extra.name.removeSuffix(" (Mensa UniBo)"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${grams.roundToInt()} g • $kcal kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${s.traySummaryLabel} (${chosenItems.size}): $totalKcal kcal",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "P ${totalP}g • C ${totalC}g • F ${totalF}g • ${s.fiber} ${totalFib}g",
                            style = MaterialTheme.typography.bodySmall
                        )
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
            }
        },
        confirmButton = {
            Button(
                enabled = chosenItems.isNotEmpty(),
                onClick = { onConfirmLogTray(chosenItems, mealSlot) }
            ) {
                Text("${s.logMensaTrayBtn} ($totalKcal kcal)")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onSavePreset != null && chosenItems.isNotEmpty()) {
                    TextButton(onClick = { showSaveTrayDialog = true }) {
                        Text(if (s.isItalian) "Salva Preferito" else "Save Favorite")
                    }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        }
    )

    if (showSaveTrayDialog && onSavePreset != null) {
        SavePresetNameDialog(
            initialName = "Mensa ${trayMode.name.lowercase().replace('_', ' ')}",
            itemCount = chosenItems.size,
            onDismiss = { showSaveTrayDialog = false },
            onSave = { name ->
                onSavePreset(name, mealSlot, chosenItems)
                showSaveTrayDialog = false
            }
        )
    }

    activePicker?.let { target ->
        val (title, list) = when (target) {
            CoursePickerTarget.PRIMO -> s.primoPiatto to primi
            CoursePickerTarget.SECONDO -> s.secondoPiatto to secondi
            CoursePickerTarget.CONTORNO -> s.contorno to contorni
        }
        MensaCoursePickerDialog(
            title = title,
            items = list,
            searchHint = s.searchMensaDish,
            noneLabel = s.optionalNone,
            cancelLabel = s.cancel,
            onSelect = { picked ->
                when (target) {
                    CoursePickerTarget.PRIMO -> selectedPrimo = picked
                    CoursePickerTarget.SECONDO -> selectedSecondo = picked
                    CoursePickerTarget.CONTORNO -> selectedContorno = picked
                }
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}

@Composable
private fun MensaCourseSelectorCard(
    courseLabel: String,
    selected: FoodItemEntity?,
    placeholder: String,
    fullPortionHint: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected != null) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    courseLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (selected != null) {
                    val g = selected.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                    val kcal = (selected.kcalPer100g * g / 100.0).roundToInt()
                    val p = (selected.proteinPer100g * g / 100.0).roundToInt()
                    Text(
                        selected.name.removeSuffix(" (Mensa UniBo)"),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "$fullPortionHint (${g.roundToInt()} g) • $kcal kcal • P ${p}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (selected != null) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            } else {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MensaCoursePickerDialog(
    title: String,
    items: List<FoodItemEntity>,
    searchHint: String,
    noneLabel: String,
    cancelLabel: String,
    onSelect: (FoodItemEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) items else items.filter { it.name.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(searchHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(noneLabel)
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { food ->
                        val g = food.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                        val kcal = (food.kcalPer100g * g / 100.0).roundToInt()
                        val p = (food.proteinPer100g * g / 100.0).roundToInt()
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(food) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    food.name.removeSuffix(" (Mensa UniBo)"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "${g.roundToInt()} g • $kcal kcal • P ${p}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}
