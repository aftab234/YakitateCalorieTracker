package com.aftab234.yakitate.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.NutritionTrendsAnalyzer
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.domain.wellness.TopContributor
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun ProgressInsightsDialog(
    initialTab: Int = 0,
    last30DaysSummaries: List<DailySummaryRow>,
    last30DaysLogs: List<FoodLogEntity> = emptyList(),
    recentWorkouts: List<WorkoutLogEntity> = emptyList(),
    dailySteps: Long = 0L,
    dailyActiveKcal: Double = 0.0,
    hcConnected: Boolean = false,
    goal: DailyGoalEntity,
    streakStats: StreakStats,
    weightEntries: List<WeightEntryEntity>,
    selectedOutfit: CompanionOutfit,
    onSaveWeight: (Double, String) -> Unit,
    onDeleteWeight: (WeightEntryEntity) -> Unit,
    onOpenLogWorkout: () -> Unit = {},
    onDeleteWorkout: (WorkoutLogEntity) -> Unit = {},
    onSyncHealthConnect: () -> Unit = {},
    onSelectOutfit: (CompanionOutfit) -> Unit,
    onExportPdfReportUri: ((Uri, Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var activeTab by remember { mutableIntStateOf(initialTab) }

    val activityTabLabel = if (s.isItalian) "Attività" else "Activity"
    val stylesTabLabel = if (s.isItalian) "Stili" else "Styles"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.insightsAndCompanionTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(s.tabInsights, activityTabLabel, s.tabWeight, stylesTabLabel).forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Surface(
                            onClick = { activeTab = idx },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(370.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        0 -> InsightsTabContent(
                            last30DaysSummaries = last30DaysSummaries,
                            last30DaysLogs = last30DaysLogs,
                            goal = goal,
                            streakStats = streakStats,
                            latestWeightKg = weightEntries.firstOrNull()?.weightKg,
                            onExportPdfReportUri = onExportPdfReportUri
                        )
                        1 -> ActivityTabContent(
                            workouts = recentWorkouts,
                            dailySteps = dailySteps,
                            dailyActiveKcal = dailyActiveKcal,
                            goal = goal,
                            hcConnected = hcConnected,
                            onOpenLogWorkout = onOpenLogWorkout,
                            onDeleteWorkout = onDeleteWorkout,
                            onSyncHealthConnect = onSyncHealthConnect
                        )
                        2 -> WeightTabContent(
                            entries = weightEntries,
                            targetWeightKg = goal.targetWeightKg,
                            onSaveWeight = onSaveWeight,
                            onDeleteWeight = onDeleteWeight
                        )
                        3 -> WardrobeTabContent(
                            streakStats = streakStats,
                            selectedOutfit = selectedOutfit,
                            onSelectOutfit = onSelectOutfit
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

private enum class ContributorDimension {
    CALORIES,
    SODIUM,
    PROTEIN
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsightsTabContent(
    last30DaysSummaries: List<DailySummaryRow>,
    last30DaysLogs: List<FoodLogEntity>,
    goal: DailyGoalEntity,
    streakStats: StreakStats,
    latestWeightKg: Double?,
    onExportPdfReportUri: ((Uri, Int) -> Unit)?
) {
    val s = LocalAppStrings.current
    var daysWindow by remember { mutableIntStateOf(7) }
    var contributorDim by remember { mutableStateOf(ContributorDimension.CALORIES) }
    val cutoff = remember(daysWindow) { LocalDate.now().minusDays((daysWindow - 1).toLong()).toString() }
    val windowRows = remember(last30DaysSummaries, cutoff) {
        last30DaysSummaries.filter { it.dateIso >= cutoff }
    }
    val windowLogs = remember(last30DaysLogs, cutoff) {
        last30DaysLogs.filter { it.dateIso >= cutoff }
    }
    val insights = remember(windowRows, goal, s.isItalian) {
        BakeryCompanionEngine.computeInsights(windowRows, goal, isItalian = s.isItalian)
    }
    val trends = remember(windowLogs, windowRows, goal, latestWeightKg, daysWindow) {
        NutritionTrendsAnalyzer.analyze(
            logsInWindow = windowLogs,
            summariesInWindow = windowRows,
            goal = goal,
            latestWeightKg = latestWeightKg,
            daysWindow = daysWindow
        )
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportPdfReportUri?.invoke(uri, daysWindow)
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilterChip(
            selected = daysWindow == 7,
            onClick = { daysWindow = 7 },
            label = { Text(s.range7Days) }
        )
        FilterChip(
            selected = daysWindow == 30,
            onClick = { daysWindow = 30 },
            label = { Text(s.range30Days) }
        )
        if (onExportPdfReportUri != null) {
            TextButton(onClick = { pdfLauncher.launch("yakitate-report-${daysWindow}d-${LocalDate.now()}.pdf") }) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (s.isItalian) "PDF" else "PDF")
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MetricBox(s.avgCalories, "${insights.avgKcal.roundToInt()} kcal", Modifier.weight(1f))
        MetricBox(s.goalHitDays, "${insights.goalHitDays} / ${insights.daysLogged}", Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val protVal = trends.proteinPerKg?.let { "${insights.avgProtein.roundToInt()}g ($it/kg)" }
            ?: "${insights.avgProtein.roundToInt()} g"
        MetricBox(s.avgProtein, protVal, Modifier.weight(1f))
        MetricBox(s.avgFiber, "${insights.avgFiber.roundToInt()} g", Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val cfLabel = if (s.isItalian) "Media C / G" else "Avg Carbs / Fat"
        MetricBox(cfLabel, "${insights.avgCarbs.roundToInt()}g / ${insights.avgFat.roundToInt()}g", Modifier.weight(1f))
        MetricBox(s.avgSodium, "${insights.avgSodiumMg.roundToInt()} mg", Modifier.weight(1f))
    }

    if (trends.dailyBars.isNotEmpty()) {
        TrendsBarChart(bars = trends.dailyBars, kcalTarget = goal.kcalTarget, isItalian = s.isItalian)
    }

    if (windowLogs.isNotEmpty()) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(s.topContributorsTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = contributorDim == ContributorDimension.CALORIES,
                        onClick = { contributorDim = ContributorDimension.CALORIES },
                        label = { Text("kcal") }
                    )
                    FilterChip(
                        selected = contributorDim == ContributorDimension.SODIUM,
                        onClick = { contributorDim = ContributorDimension.SODIUM },
                        label = { Text(if (s.isItalian) "Sodio" else "Sodium") }
                    )
                    FilterChip(
                        selected = contributorDim == ContributorDimension.PROTEIN,
                        onClick = { contributorDim = ContributorDimension.PROTEIN },
                        label = { Text(s.protein) }
                    )
                }
                val (list, unit) = when (contributorDim) {
                    ContributorDimension.CALORIES -> trends.topCalories to "kcal"
                    ContributorDimension.SODIUM -> trends.topSodium to "mg"
                    ContributorDimension.PROTEIN -> trends.topProtein to "g"
                }
                if (list.isEmpty()) {
                    Text("—", style = MaterialTheme.typography.bodySmall)
                } else {
                    list.forEachIndexed { idx, item ->
                        ContributorRow(index = idx + 1, item = item, unit = unit)
                    }
                }
            }
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val headerStr = if (s.isItalian) {
                "Serie: ${streakStats.currentStreak}d • Record: ${streakStats.bestStreak}d • Migliore: ${insights.bestDayIso ?: "—"}"
            } else {
                "Streak: ${streakStats.currentStreak}d • Best: ${streakStats.bestStreak}d • Best Day: ${insights.bestDayIso ?: "—"}"
            }
            Text(
                headerStr,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            insights.tips.forEach { tip ->
                Text("• $tip", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ContributorRow(index: Int, item: TopContributor, unit: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$index. ${item.name.substringBefore(" (")}",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${item.totalValue.roundToInt()} $unit (${item.sharePercent}%)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun TrendsBarChart(bars: List<DailySummaryRow>, kcalTarget: Int, isItalian: Boolean) {
    val barColor = MaterialTheme.colorScheme.primary
    val overColor = MaterialTheme.colorScheme.error
    val targetLineColor = MaterialTheme.colorScheme.tertiary
    val recent = remember(bars) { bars.takeLast(14) }
    val maxVal = remember(recent, kcalTarget) {
        maxOf(kcalTarget.toDouble() * 1.15, recent.maxOfOrNull { it.totalKcal } ?: 2000.0, 500.0)
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (isItalian) "Calorie giornaliere (ultimi ${recent.size} giorni)" else "Daily Calories (last ${recent.size} logged days)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
            ) {
                val count = recent.size.coerceAtLeast(1)
                val slotW = size.width / count
                val barW = (slotW * 0.62f).coerceAtLeast(4f)
                val targetY = size.height - ((kcalTarget.toDouble() / maxVal).toFloat().coerceIn(0f, 1f) * size.height)
                drawLine(
                    color = targetLineColor,
                    start = Offset(0f, targetY),
                    end = Offset(size.width, targetY),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                )
                recent.forEachIndexed { i, row ->
                    val frac = (row.totalKcal / maxVal).toFloat().coerceIn(0.03f, 1f)
                    val h = frac * size.height
                    val left = i * slotW + (slotW - barW) / 2f
                    val color = if (row.totalKcal > kcalTarget * 1.15) overColor else barColor
                    drawRect(
                        color = color,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barW, h)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityTabContent(
    workouts: List<WorkoutLogEntity>,
    dailySteps: Long,
    dailyActiveKcal: Double,
    goal: DailyGoalEntity,
    hcConnected: Boolean,
    onOpenLogWorkout: () -> Unit,
    onDeleteWorkout: (WorkoutLogEntity) -> Unit,
    onSyncHealthConnect: () -> Unit
) {
    val s = LocalAppStrings.current
    val burnTarget = goal.activeBurnTargetKcal.coerceAtLeast(1)
    val burnRemaining = (burnTarget - dailyActiveKcal.roundToInt()).coerceAtLeast(0)
    val stepsTarget = goal.dailyStepsTarget.coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MetricBox(
            label = if (s.isItalian) "Passi (${stepsTarget} ob.)" else "Steps (${stepsTarget} goal)",
            value = dailySteps.toString(),
            modifier = Modifier.weight(1f)
        )
        MetricBox(
            label = if (s.isItalian) "Attive / Mancano" else "Burned / Left",
            value = "${dailyActiveKcal.roundToInt()} / $burnTarget kcal",
            modifier = Modifier.weight(1f)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { (dailyActiveKcal.toFloat() / burnTarget.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            if (burnRemaining > 0) {
                if (s.isItalian) {
                    "Mancano $burnRemaining kcal attive all'obiettivo ($burnTarget kcal)"
                } else {
                    "$burnRemaining active kcal left to burn (goal $burnTarget kcal)"
                }
            } else {
                if (s.isItalian) "Obiettivo attivo raggiunto ($burnTarget kcal)!" else "Daily burn goal reached ($burnTarget kcal)!"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onOpenLogWorkout,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                if (s.isItalian) "Allenamento" else "Log Workout",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hcConnected) {
            OutlinedButton(
                onClick = onSyncHealthConnect,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (s.isItalian) "Sincronizza" else "Sync HC",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (workouts.isEmpty()) {
        Text(
            if (s.isItalian) {
                "Nessun allenamento registrato. Aggiungine uno manualmente, importa CSV esterni o collega Health Connect in Impostazioni."
            } else {
                "No workouts logged yet. Add one manually, import external CSVs, or connect Health Connect in Settings."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        workouts.take(25).forEach { w ->
            val srcBadge = when (w.source) {
                "HEALTH_CONNECT" -> "Health Connect"
                "EXTERNAL_IMPORT" -> if (s.isItalian) "CSV Importato" else "Imported CSV"
                else -> if (s.isItalian) "Manuale" else "Manual"
            }
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.FitnessCenter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                "${w.workoutType} • ${w.dateIso}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val extras = buildList {
                                add("${w.durationMinutes.roundToInt()} min")
                                if (w.caloriesBurned > 0.0) add("${w.caloriesBurned.roundToInt()} kcal")
                                if (w.steps > 0) add("${w.steps} steps")
                                if (w.distanceKm > 0.0) add("${String.format("%.1f", w.distanceKm)} km")
                                add(srcBadge)
                            }
                            Text(
                                extras.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteWorkout(w) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = s.delete)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightTabContent(
    entries: List<WeightEntryEntity>,
    targetWeightKg: Double?,
    onSaveWeight: (Double, String) -> Unit,
    onDeleteWeight: (WeightEntryEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var weightInput by remember(entries.firstOrNull()?.weightKg) {
        mutableStateOf(entries.firstOrNull()?.weightKg?.toString() ?: "")
    }
    var noteInput by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = weightInput,
            onValueChange = { weightInput = it },
            label = { Text(s.currentWeightKg) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(
            enabled = (weightInput.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0,
            onClick = {
                val w = weightInput.replace(',', '.').toDoubleOrNull() ?: return@Button
                onSaveWeight(w, noteInput)
                noteInput = ""
            }
        ) {
            Text(s.saveWeightBtn)
        }
    }
    OutlinedTextField(
        value = noteInput,
        onValueChange = { noteInput = it },
        label = { Text(s.noteOptional) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    val orderedAsc = remember(entries) { entries.sortedBy { it.dateIso }.takeLast(21) }
    if (orderedAsc.isNotEmpty()) {
        WeightTrendChart(entriesAsc = orderedAsc, targetWeightKg = targetWeightKg)
    } else {
        Text(
            if (s.isItalian) {
                "Nessuna pesata salvata. Registra il primo peso sopra per vedere il grafico."
            } else {
                "No weigh-ins yet. Log your first weight above to see your moving-average trend."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    entries.take(8).forEach { entry ->
        Card(
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "${String.format("%.1f", entry.weightKg)} kg • ${entry.dateIso}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (entry.note.isNotBlank()) {
                        Text(
                            entry.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { onDeleteWeight(entry) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete weight")
                }
            }
        }
    }
}

@Composable
private fun WeightTrendChart(
    entriesAsc: List<WeightEntryEntity>,
    targetWeightKg: Double?
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val avgColor = MaterialTheme.colorScheme.secondary
    val targetColor = MaterialTheme.colorScheme.tertiary

    val allVals = buildList {
        entriesAsc.forEach { add(it.weightKg) }
        if (targetWeightKg != null && targetWeightKg > 0.0) add(targetWeightKg)
    }
    val minV = (allVals.minOrNull() ?: 60.0) - 1.5
    val maxV = (allVals.maxOrNull() ?: 70.0) + 1.5
    val span = (maxV - minV).coerceAtLeast(1.0)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Weight Trend (${entriesAsc.size} check-ins)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            ) {
                val w = size.width
                val h = size.height
                val count = entriesAsc.size

                if (targetWeightKg != null && targetWeightKg > 0.0) {
                    val ty = (h - ((targetWeightKg - minV) / span) * h).toFloat()
                    drawLine(
                        color = targetColor,
                        start = Offset(0f, ty),
                        end = Offset(w, ty),
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }

                val path = Path()
                val avgPath = Path()
                entriesAsc.forEachIndexed { idx, entry ->
                    val x = if (count == 1) w / 2f else (idx.toFloat() / (count - 1).toFloat()) * w
                    val y = (h - ((entry.weightKg - minV) / span) * h).toFloat()
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)

                    // 3-point trailing moving average
                    val startIdx = (idx - 2).coerceAtLeast(0)
                    val avg = entriesAsc.subList(startIdx, idx + 1).map { it.weightKg }.average()
                    val avgY = (h - ((avg - minV) / span) * h).toFloat()
                    if (idx == 0) avgPath.moveTo(x, avgY) else avgPath.lineTo(x, avgY)
                }

                if (count > 1) {
                    drawPath(path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
                    drawPath(avgPath, color = avgColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                }
                entriesAsc.forEachIndexed { idx, entry ->
                    val x = if (count == 1) w / 2f else (idx.toFloat() / (count - 1).toFloat()) * w
                    val y = (h - ((entry.weightKg - minV) / span) * h).toFloat()
                    drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
                }
            }
            Text(
                buildString {
                    append("Primary: actual • Green: moving avg")
                    if (targetWeightKg != null && targetWeightKg > 0.0) {
                        append(" • Dashed: target (${String.format("%.1f", targetWeightKg)} kg)")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WardrobeTabContent(
    streakStats: StreakStats,
    selectedOutfit: CompanionOutfit,
    onSelectOutfit: (CompanionOutfit) -> Unit
) {
    val s = LocalAppStrings.current
    val daysLabel = if (s.isItalian) "Giorni registrati" else "Logged Days"
    Text(
        "$daysLabel: ${streakStats.totalLoggedDays} • ${s.wardrobeHint}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    CompanionOutfit.entries.forEach { outfit ->
        val unlocked = outfit.isUnlocked(streakStats.totalLoggedDays)
        val active = selectedOutfit == outfit
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = if (active) 2.dp else 1.dp,
                color = Color(outfit.accentHex).copy(alpha = if (unlocked) 0.8f else 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = unlocked) { onSelectOutfit(outfit) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = outfit.avatarRes()),
                    contentDescription = outfit.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color(outfit.accentHex), CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("${outfit.emoji} ${outfit.label}", fontWeight = FontWeight.Bold)
                    Text(
                        outfit.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!unlocked) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (active) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color(outfit.accentHex)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
