package com.aftab234.yakitate.ui.diary

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FastingSessionEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientCategory
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.ParsedMealClause
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.ui.ScanMode
import com.aftab234.yakitate.ui.components.AnimeHeroHeader
import com.aftab234.yakitate.ui.components.AnimeStickerIcon
import com.aftab234.yakitate.ui.components.CalendarOverviewDialog
import com.aftab234.yakitate.ui.components.CalorieArcGauge
import com.aftab234.yakitate.ui.components.MacroChipRow
import com.aftab234.yakitate.ui.components.MacroProgressTile
import com.aftab234.yakitate.ui.components.ProgressInsightsDialog
import com.aftab234.yakitate.ui.scanner.PlateResultDialog
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.AmberWarning
import com.aftab234.yakitate.ui.theme.CarbsColor
import com.aftab234.yakitate.ui.theme.FatColor
import com.aftab234.yakitate.ui.theme.FiberColor
import com.aftab234.yakitate.ui.theme.ProteinColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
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
    waterMl: Int,
    activeFast: FastingSessionEntity?,
    streakStats: StreakStats,
    selectedOutfit: CompanionOutfit,
    calendarMonth: YearMonth,
    monthSummaries: Map<String, DailySummaryRow>,
    last30DaysSummaries: List<DailySummaryRow>,
    weightEntries: List<WeightEntryEntity>,
    describeMealBusy: Boolean,
    describeMealResult: PlateVisionResult?,
    describeMealError: String?,
    hasReadyVisionProvider: Boolean,
    onShiftDate: (Long) -> Unit,
    onPickDate: (LocalDate) -> Unit,
    onShiftCalendarMonth: (Long) -> Unit,
    onSetCalendarMonth: (YearMonth) -> Unit,
    onOpenScanner: (ScanMode) -> Unit,
    onOpenPantrySearch: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onQuickAdd: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot) -> Unit,
    onParseNaturalMeal: suspend (String) -> List<ParsedMealClause>,
    onLogParsedMealClauses: (List<ParsedMealClause>, MealSlot) -> Unit,
    onAnalyzeMealDescription: (String) -> Unit,
    onDismissDescribeMealDialogs: () -> Unit,
    onLogDescribedMealItems: (List<PlateEstimateItem>, MealSlot) -> Unit,
    onAddWater: (Int) -> Unit,
    onStartFast: (Int) -> Unit,
    onEndFast: () -> Unit,
    onSaveWeight: (Double, String) -> Unit,
    onDeleteWeight: (WeightEntryEntity) -> Unit,
    onSelectOutfit: (CompanionOutfit) -> Unit,
    onExportCsvToUri: (android.net.Uri) -> Unit,
    onUpdateLog: (FoodLogEntity) -> Unit,
    onDeleteLog: (FoodLogEntity) -> Unit
) {
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showInsightsDialog by remember { mutableStateOf(false) }
    var insightsInitialTab by remember { mutableIntStateOf(0) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showDescribeAiDialog by remember { mutableStateOf(false) }
    var describeAiPrefill by remember { mutableStateOf("") }
    var editingLog by remember { mutableStateOf<FoodLogEntity?>(null) }

    LaunchedEffect(describeMealResult) {
        if (describeMealResult != null) {
            showDescribeAiDialog = false
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvToUri(uri)
    }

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
                                .clickable {
                                    onSetCalendarMonth(YearMonth.from(selectedDate))
                                    showCalendarDialog = true
                                }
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
                        IconButton(
                            onClick = {
                                onSetCalendarMonth(YearMonth.from(selectedDate))
                                showCalendarDialog = true
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = "Open monthly calendar",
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
            val companionStatus = remember(totalKcal, totalProtein, totalFiber, totalSodiumMg, waterMl, goal, streakStats) {
                BakeryCompanionEngine.evaluateDailyCompanion(
                    totalKcal = totalKcal,
                    totalProtein = totalProtein,
                    totalFiber = totalFiber,
                    totalSodiumMg = totalSodiumMg,
                    waterMl = waterMl,
                    goal = goal,
                    streak = streakStats
                )
            }
            val outfitAccent = Color(selectedOutfit.accentHex)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, outfitAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        insightsInitialTab = 0
                        showInsightsDialog = true
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_avatar),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(2.dp, outfitAccent, CircleShape)
                            .clickable {
                                insightsInitialTab = 2
                                showInsightsDialog = true
                            }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "${selectedOutfit.emoji} ${companionStatus.moodTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = outfitAccent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                companionStatus.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = outfitAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            companionStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = "Open Insights",
                        tint = outfitAccent
                    )
                }
            }
        }

        item {
            HydrationAndFastingRow(
                waterMl = waterMl,
                waterTargetMl = goal.waterTargetMl,
                activeFast = activeFast,
                defaultFastingHours = goal.fastingTargetHours,
                onAddWater = onAddWater,
                onStartFast = onStartFast,
                onEndFast = onEndFast
            )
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiaryActionTile("Search Foods", Icons.Default.Search, Modifier.weight(1f)) {
                        onOpenPantrySearch()
                    }
                    DiaryActionTile("Describe AI", Icons.Default.AutoAwesome, Modifier.weight(1f)) {
                        describeAiPrefill = ""
                        showDescribeAiDialog = true
                    }
                    DiaryActionTile("Quick Add", Icons.Default.Add, Modifier.weight(1f)) {
                        showQuickAddDialog = true
                    }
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

    if (showCalendarDialog) {
        CalendarOverviewDialog(
            selectedDate = selectedDate,
            calendarMonth = calendarMonth,
            monthSummaries = monthSummaries,
            goal = goal,
            streakStats = streakStats,
            onShiftMonth = onShiftCalendarMonth,
            onJumpToDate = onPickDate,
            onExportCsvClick = {
                exportCsvLauncher.launch("yakitate-meals-${LocalDate.now()}.csv")
            },
            onDismiss = { showCalendarDialog = false }
        )
    }

    if (showInsightsDialog) {
        ProgressInsightsDialog(
            initialTab = insightsInitialTab,
            last30DaysSummaries = last30DaysSummaries,
            goal = goal,
            streakStats = streakStats,
            weightEntries = weightEntries,
            selectedOutfit = selectedOutfit,
            onSaveWeight = onSaveWeight,
            onDeleteWeight = onDeleteWeight,
            onSelectOutfit = onSelectOutfit,
            onDismiss = { showInsightsDialog = false }
        )
    }

    if (showQuickAddDialog) {
        QuickAddDialog(
            initialSlot = defaultMealSlot,
            onDismiss = { showQuickAddDialog = false },
            onParseSentence = onParseNaturalMeal,
            onLogParsedClauses = { clauses, slot ->
                onLogParsedMealClauses(clauses, slot)
                showQuickAddDialog = false
            },
            onBrowsePantry = {
                showQuickAddDialog = false
                onOpenPantrySearch()
            },
            onAskAi = { text ->
                showQuickAddDialog = false
                describeAiPrefill = text
                showDescribeAiDialog = true
                onAnalyzeMealDescription(text)
            },
            onSave = { name, kcal, p, c, f, grams, slot ->
                onQuickAdd(name, kcal, p, c, f, grams, slot)
                showQuickAddDialog = false
            }
        )
    }

    if (showDescribeAiDialog) {
        DescribeMealAiDialog(
            initialText = describeAiPrefill,
            busy = describeMealBusy,
            hasReadyVisionProvider = hasReadyVisionProvider,
            onDismiss = { if (!describeMealBusy) showDescribeAiDialog = false },
            onOpenAiSettings = {
                showDescribeAiDialog = false
                onOpenAiSettings()
            },
            onEstimate = { promptText ->
                describeAiPrefill = promptText
                onAnalyzeMealDescription(promptText)
            }
        )
    }

    describeMealResult?.let { result ->
        PlateResultDialog(
            result = result,
            defaultMealSlot = defaultMealSlot,
            dialogTitle = "AI Meal Estimate",
            onDismiss = onDismissDescribeMealDialogs,
            onConfirmLog = onLogDescribedMealItems
        )
    }

    describeMealError?.let { err ->
        AlertDialog(
            onDismissRequest = onDismissDescribeMealDialogs,
            title = { Text("AI Meal Estimate Error") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(err, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onDismissDescribeMealDialogs()
                    onOpenAiSettings()
                }) {
                    Text("Open AI Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDescribeMealDialogs) { Text("Close") }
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
    onParseSentence: suspend (String) -> List<ParsedMealClause>,
    onLogParsedClauses: (List<ParsedMealClause>, MealSlot) -> Unit,
    onBrowsePantry: () -> Unit,
    onAskAi: (String) -> Unit,
    onSave: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot) -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Sentence / Voice, 1 = Manual Macros
    var sentence by remember { mutableStateOf("") }
    var parsedPreview by remember { mutableStateOf<List<ParsedMealClause>>(emptyList()) }
    val scope = rememberCoroutineScope()

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                sentence = spoken
            }
        }
    }

    LaunchedEffect(sentence, modeTab) {
        if (modeTab == 0 && sentence.isNotBlank()) {
            parsedPreview = onParseSentence(sentence)
        } else if (sentence.isBlank()) {
            parsedPreview = emptyList()
        }
    }

    var name by remember { mutableStateOf("") }
    var kcalText by remember { mutableStateOf("") }
    var pText by remember { mutableStateOf("0") }
    var cText by remember { mutableStateOf("0") }
    var fText by remember { mutableStateOf("0") }
    var gramsText by remember { mutableStateOf("100") }
    var slot by remember { mutableStateOf(initialSlot) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Log") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabRow(selectedTabIndex = modeTab) {
                    Tab(selected = modeTab == 0, onClick = { modeTab = 0 }, text = { Text("Voice / Sentence") })
                    Tab(selected = modeTab == 1, onClick = { modeTab = 1 }, text = { Text("Manual Macros") })
                }

                if (modeTab == 0) {
                    OutlinedTextField(
                        value = sentence,
                        onValueChange = { sentence = it },
                        label = { Text("Describe meal (e.g. 200g besan chilla and cappuccino)") },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your meal…")
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                }
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Voice input")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (parsedPreview.isNotEmpty()) {
                        Text("Matched Pantry Items:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        parsedPreview.forEach { clause ->
                            val matched = clause.matchedFood
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    if (matched != null) {
                                        val estKcal = (matched.kcalPer100g * clause.estimatedGrams / 100.0).roundToInt()
                                        Text(
                                            "✓ ${matched.name} (${clause.estimatedGrams.roundToInt()} g • $estKcal kcal)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    } else {
                                        Text(
                                            "No pantry match for \"${clause.queryText}\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            "Tap the mic or type ingredients separated by commas or 'and'. Works 100% offline against your pantry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBrowsePantry,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Search Pantry")
                        }
                        if (sentence.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onAskAi(sentence.trim()) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ask AI Instead")
                            }
                        }
                    }
                } else {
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
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { s ->
                        FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(s.label) })
                    }
                }
            }
        },
        confirmButton = {
            if (modeTab == 0) {
                val validMatches = parsedPreview.count { it.matchedFood != null }
                Button(
                    enabled = sentence.isNotBlank() && validMatches > 0,
                    onClick = {
                        scope.launch {
                            val latest = onParseSentence(sentence)
                            onLogParsedClauses(latest, slot)
                        }
                    }
                ) {
                    Text(if (validMatches > 0) "Log $validMatches Item(s)" else "Log Items")
                }
            } else {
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
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DescribeMealAiDialog(
    initialText: String,
    busy: Boolean,
    hasReadyVisionProvider: Boolean,
    onDismiss: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onEstimate: (String) -> Unit
) {
    var description by remember(initialText) { mutableStateOf(initialText) }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotBlank()) {
                description = if (description.isBlank()) spoken else "${description.trim()}, $spoken"
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Describe Meal to AI", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Describe homemade dishes, restaurant meals, or mixed plates in your own words. Uses your configured BYOK AI provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    enabled = !busy,
                    minLines = 3,
                    label = { Text("What did you eat?") },
                    placeholder = { Text("e.g. 2 homemade chitou pitha, 1 bowl chicken curry, and 1 oat cappuccino") },
                    trailingIcon = {
                        IconButton(
                            enabled = !busy,
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe your meal…")
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            }
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice describe")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (!hasReadyVisionProvider) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "No BYOK AI provider is enabled yet. Add an OpenRouter, Cloudflare, or Groq key in Settings first.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = onOpenAiSettings) {
                                Text("Configure AI Key")
                            }
                        }
                    }
                }

                if (busy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            "Estimating meal nutrition via BYOK AI...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && description.isNotBlank() && hasReadyVisionProvider,
                onClick = { onEstimate(description.trim()) }
            ) {
                Text("Estimate Meal")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun HydrationAndFastingRow(
    waterMl: Int,
    waterTargetMl: Int,
    activeFast: FastingSessionEntity?,
    defaultFastingHours: Int,
    onAddWater: (Int) -> Unit,
    onStartFast: (Int) -> Unit,
    onEndFast: () -> Unit
) {
    var selectedTargetHours by remember(defaultFastingHours) {
        mutableIntStateOf(defaultFastingHours.coerceIn(8, 24))
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeFast?.id) {
        if (activeFast != null) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(30_000L)
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Water Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.WaterDrop,
                        contentDescription = "Water",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Hydration", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                val safeTarget = waterTargetMl.coerceAtLeast(250)
                Text(
                    "$waterMl / $safeTarget ml",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = { (waterMl.toFloat() / safeTarget.toFloat()).coerceIn(0f, 1f) },
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable { onAddWater(250) }
                    ) {
                        Text(
                            "+250",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable { onAddWater(500) }
                    ) {
                        Text(
                            "+500",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    if (waterMl >= 250) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { onAddWater(-250) }
                        ) {
                            Text(
                                "-250",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Fasting Card
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Timer,
                        contentDescription = "Fasting",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Fasting", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }

                if (activeFast != null) {
                    val elapsedMin = ((nowMs - activeFast.startEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
                    val h = elapsedMin / 60
                    val m = elapsedMin % 60
                    val targetMin = (activeFast.targetHours * 60).coerceAtLeast(60)
                    Text(
                        "${h}h ${m}m / ${activeFast.targetHours}h",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { (elapsedMin.toFloat() / targetMin.toFloat()).coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.clickable { onEndFast() }
                    ) {
                        Text(
                            "End Fast",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        "Plan: ${selectedTargetHours}:${24 - selectedTargetHours}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(14, 16, 18).forEach { hrs ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selectedTargetHours == hrs) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.clickable { selectedTargetHours = hrs }
                            ) {
                                Text(
                                    "${hrs}h",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onStartFast(selectedTargetHours) }
                    ) {
                        Text(
                            "Start Fast",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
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
