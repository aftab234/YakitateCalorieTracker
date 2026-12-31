package com.aftab234.yakitate.ui.diary

import androidx.compose.ui.text.input.KeyboardCapitalization
import com.aftab234.yakitate.ui.components.DiaryRenameCheckbox
import com.aftab234.yakitate.domain.nutrition.EntryRenamer
import com.aftab234.yakitate.ui.components.AiErrorText
import com.aftab234.yakitate.domain.nutrition.HalfwayCheck
import com.aftab234.yakitate.ui.components.HalfwayCheckedLabel
import com.aftab234.yakitate.ui.components.HalfwayCheckChip
import com.aftab234.yakitate.ui.components.HalfwayCheckDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.MoreVert
import com.aftab234.yakitate.ui.components.formatLogDateLabel
import com.aftab234.yakitate.ui.i18n.LocalUse24HourClock
import com.aftab234.yakitate.ui.i18n.formatClockTime
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.ui.components.LogWhenRow
import com.aftab234.yakitate.ui.components.rememberLogWhenState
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FastingSessionEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealPresetEntity
import com.aftab234.yakitate.data.db.MealPresetWithItems
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.data.vision.PlateEstimateItem
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.SkillAssistantReply
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.NutrientTotal
import com.aftab234.yakitate.domain.wellness.LimitTracker
import com.aftab234.yakitate.domain.nutrition.NutrientCategory
import com.aftab234.yakitate.domain.nutrition.NutrientExtrapolator
import com.aftab234.yakitate.domain.nutrition.PortionFractionParser
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import com.aftab234.yakitate.domain.wellness.CoffeeCaffeineCatalog
import com.aftab234.yakitate.domain.wellness.CoffeeDrinkSpec
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.DailyActivitySnapshot
import com.aftab234.yakitate.domain.wellness.HealthConnectMapper
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.domain.wellness.ParsedDishLine
import com.aftab234.yakitate.domain.wellness.ParsedMealClause
import com.aftab234.yakitate.domain.wellness.PlannedMeal
import com.aftab234.yakitate.domain.wellness.PreviousFoodMatch
import com.aftab234.yakitate.domain.wellness.PreviousMealMatcher
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.domain.wellness.SugarLevel
import com.aftab234.yakitate.ui.ScanMode
import com.aftab234.yakitate.ui.components.AiSkillsHubDialog
import com.aftab234.yakitate.ui.components.DailyLimitsCard
import com.aftab234.yakitate.ui.components.FoodWarningChips
import com.aftab234.yakitate.ui.components.LocalWellness
import com.aftab234.yakitate.ui.components.hideable
import com.aftab234.yakitate.ui.components.AnimeHeroHeader
import com.aftab234.yakitate.ui.components.AnimeStickerIcon
import com.aftab234.yakitate.ui.components.CalendarOverviewDialog
import com.aftab234.yakitate.ui.components.CalorieArcGauge
import com.aftab234.yakitate.ui.components.CoffeeCounterDialog
import com.aftab234.yakitate.ui.components.ExtrapolateNutrientsDialog
import com.aftab234.yakitate.ui.components.ImportAiMealBlockDialog
import com.aftab234.yakitate.ui.components.LogWorkoutDialog
import com.aftab234.yakitate.ui.components.MacroChipRow
import com.aftab234.yakitate.ui.components.MacroProgressTile
import com.aftab234.yakitate.ui.components.MascotCheerStudioDialog
import com.aftab234.yakitate.ui.components.MealPlannerDialog
import com.aftab234.yakitate.ui.components.MealPresetsDialog
import com.aftab234.yakitate.ui.components.MensaTrayBuilderDialog
import com.aftab234.yakitate.ui.components.NextMealSuggestDialog
import com.aftab234.yakitate.ui.components.ProgressInsightsDialog
import com.aftab234.yakitate.ui.components.SavePresetNameDialog
import com.aftab234.yakitate.ui.components.avatarRes
import com.aftab234.yakitate.ui.i18n.LocalAppLocale
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.scanner.PlateResultDialog
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.AmberWarning
import com.aftab234.yakitate.ui.theme.AppThemeStyle
import com.aftab234.yakitate.ui.theme.CarbsColor
import com.aftab234.yakitate.ui.theme.FatColor
import com.aftab234.yakitate.ui.theme.FiberColor
import com.aftab234.yakitate.ui.theme.LocalAppThemeStyle
import com.aftab234.yakitate.ui.theme.ProteinColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@DrawableRes
private fun mealIconRes(slot: MealSlot): Int = when (slot) {
    MealSlot.BREAKFAST -> R.drawable.icon_meal_breakfast
    MealSlot.LUNCH -> R.drawable.icon_meal_lunch
    MealSlot.DINNER -> R.drawable.icon_meal_dinner
    MealSlot.SNACK -> R.drawable.icon_meal_snack
    MealSlot.BEVERAGES -> R.drawable.icon_meal_beverages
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
    mascotVoiceEnabled: Boolean = false,
    mascotName: String = "Yakitate",
    onToggleMascotVoice: (Boolean) -> Unit = {},
    plannerIncludeIndian: Boolean = true,
    onTogglePlannerIncludeIndian: (Boolean) -> Unit = {},
    plannerExcludedIngredients: List<String> = emptyList(),
    onUpdatePlannerExcludedIngredients: (String) -> Unit = {},
    aiSkills: List<AiSkillPlugin> = emptyList(),
    activeSkillIds: Set<String> = emptySet(),
    externalAiUrl: String = "",
    onSaveExternalAiUrl: (String) -> Unit = {},
    onSetSkillActive: (id: String, active: Boolean) -> Unit = { _, _ -> },
    onRunSkillAssistant: (suspend (String, String, ByteArray?) -> Result<SkillAssistantReply>)? = null,
    onSuggestNextMealWithAi: (suspend (String, String) -> Result<SkillAssistantReply>)? = null,
    onLogStructuredMealDishes: (List<ParsedDishLine>, MealSlot, Boolean, LogMoment?, String?) -> Unit = { _, _, _, _, _ -> },
    onLogCoffeeDrink: (CoffeeDrinkSpec, SugarLevel, Boolean, LogMoment?) -> Unit = { _, _, _, _ -> },
    onDescribeMensaTrayWithAi: (suspend (String) -> Result<MensaTrayGuess>)? = null,
    todayWorkouts: List<WorkoutLogEntity> = emptyList(),
    recentWorkouts: List<WorkoutLogEntity> = emptyList(),
    hcDailyActivity: DailyActivitySnapshot = DailyActivitySnapshot(""),
    hcConnected: Boolean = false,
    hcSyncBusy: Boolean = false,
    eatBackExerciseKcal: Boolean = false,
    onSyncHealthConnect: () -> Unit = {},
    onLogManualWorkout: (String, Double, Double, Int, Double) -> Unit = { _, _, _, _, _ -> },
    onDeleteWorkout: (WorkoutLogEntity) -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    calendarMonth: YearMonth,
    monthSummaries: Map<String, DailySummaryRow>,
    last30DaysSummaries: List<DailySummaryRow>,
    last30DaysLogs: List<FoodLogEntity> = emptyList(),
    mealPresets: List<MealPresetWithItems> = emptyList(),
    weightEntries: List<WeightEntryEntity>,
    mensaFoods: List<FoodItemEntity>,
    previousFoods: List<PreviousFoodMatch>,
    referenceFoods: List<FoodItemEntity>,
    recipes: List<RecipeWithIngredients> = emptyList(),
    openMensaRequest: Boolean = false,
    onConsumeOpenMensaRequest: () -> Unit = {},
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
    onQuickAdd: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot, at: LogMoment) -> Unit,
    onLogPreviousFood: (PreviousFoodMatch, Double, MealSlot, LogMoment) -> Unit,
    onLogMensaTray: (List<FoodItemEntity>, MealSlot, LogMoment) -> Unit,
    onParseNaturalMeal: suspend (String) -> List<ParsedMealClause>,
    onLogParsedMealClauses: (List<ParsedMealClause>, MealSlot, LogMoment) -> Unit,
    onAnalyzeMealDescription: (String) -> Unit,
    onDismissDescribeMealDialogs: () -> Unit,
    onLogDescribedMealItems: (List<PlateEstimateItem>, MealSlot, Boolean, String?, LogMoment) -> Unit,
    onAskAiExtrapolate: suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>,
    onGuessMensaTray: (suspend (ByteArray) -> Result<MensaTrayGuess>)? = null,
    onAddWater: (Int) -> Unit,
    onStartFast: (Int) -> Unit,
    onEndFast: () -> Unit,
    onSaveWeight: (Double, String) -> Unit,
    onDeleteWeight: (WeightEntryEntity) -> Unit,
    onSelectOutfit: (CompanionOutfit) -> Unit,
    onExportCsvToUri: (android.net.Uri) -> Unit,
    onExportPdfReportUri: ((android.net.Uri, Int) -> Unit)? = null,
    onSaveLogsAsPreset: (String, MealSlot, List<FoodLogEntity>) -> Unit = { _, _, _ -> },
    onSaveFoodsAsPreset: (String, MealSlot, List<FoodItemEntity>) -> Unit = { _, _, _ -> },
    onLogMealPreset: (MealPresetWithItems, MealSlot, LogMoment?) -> Unit = { _, _, _ -> },
    onDeleteMealPreset: (MealPresetEntity) -> Unit = {},
    onLogPlannedMeal: (PlannedMeal) -> Unit = {},
    onUpdateLog: (FoodLogEntity) -> Unit,
    countLogsNamed: suspend (String) -> Int = { 0 },
    onUpdateLogAndRenameOthers: (updated: FoodLogEntity, oldName: String) -> Unit = { updated, _ -> onUpdateLog(updated) },
    onDeleteLog: (FoodLogEntity) -> Unit,
    onDeleteLogGroup: (List<FoodLogEntity>) -> Unit = {},
    onMoveLogsToMealSlot: (List<FoodLogEntity>, MealSlot) -> Unit = { _, _ -> },
    onCopyLogsTo: (List<FoodLogEntity>, String?, MealSlot, LogMoment, Boolean, Double) -> Unit = { _, _, _, _, _, _ -> },
    onHalfwayAnalyze: suspend (ByteArray, List<FoodLogEntity>, String) -> Result<PlateVisionResult> = { _, _, _ ->
        Result.failure(IllegalStateException("Half-way check unavailable"))
    },
    onApplyHalfwayCheck: (List<FoodLogEntity>, List<FoodLogEntity>) -> Unit = { _, _ -> },
    onReverifyLabel: (FoodLogEntity, FoodItemEntity) -> Unit = { _, _ -> }
) {
    val s = LocalAppStrings.current
    val appLocale = LocalAppLocale.current
    val use24HourClock = LocalUse24HourClock.current
    val todayIso = LocalDate.now().toString()
    val wellness = LocalWellness.current
    val hideNumbers = wellness.hideNumbers
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showCalendarDialog by remember { mutableStateOf(false) }
    var showInsightsDialog by remember { mutableStateOf(false) }
    var insightsInitialTab by remember { mutableIntStateOf(0) }
    var showQuickAddDialog by remember { mutableStateOf(false) }
    var showDescribeAiDialog by remember { mutableStateOf(false) }
    var showMensaBuilderDialog by remember { mutableStateOf(false) }
    var showPresetsDialog by remember { mutableStateOf(false) }
    var showPlannerDialog by remember { mutableStateOf(false) }
    var showCheerStudio by remember { mutableStateOf(false) }
    var showCoffeeCounterDialog by remember { mutableStateOf(false) }
    var showSkillsHubDialog by remember { mutableStateOf(false) }
    var showNextMealAiDialog by remember { mutableStateOf(false) }
    var showLogWorkoutDialog by remember { mutableStateOf(false) }
    var copyPreviousInitialSlot by remember { mutableStateOf<MealSlot?>(null) }
    var pasteMealDialogPrefill by remember { mutableStateOf<String?>(null) }
    var presetToSaveSlot by remember { mutableStateOf<Pair<MealSlot, List<FoodLogEntity>>?>(null) }
    var describeAiPrefill by remember { mutableStateOf("") }
    var editingLog by remember { mutableStateOf<FoodLogEntity?>(null) }
    var copyRequest by remember { mutableStateOf<CopyRequest?>(null) }
    var halfwayRequest by remember { mutableStateOf<Pair<List<FoodLogEntity>, String>?>(null) }
    val expandedMealGroups = remember { mutableStateMapOf<String, Boolean>() }
    val coffeeSummary = remember(logs) { CoffeeCaffeineCatalog.summarizeTodayCoffeeLogs(logs) }

    LaunchedEffect(openMensaRequest) {
        if (openMensaRequest) {
            showMensaBuilderDialog = true
            onConsumeOpenMensaRequest()
        }
    }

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
    val totalSodiumMg = logs.sumOf {
        if (it.sodiumMg > 0.0) it.sodiumMg else NutrientCatalog.saltGramsToSodiumMg(it.salt)
    }
    val tagsByFoodId = remember(referenceFoods) { referenceFoods.filter { it.tags.isNotEmpty() }.associate { it.id to it.tags } }
    val displayedSteps = remember(hcDailyActivity, todayWorkouts) {
        HealthConnectMapper.resolveDisplayedSteps(hcDailyActivity.steps, todayWorkouts)
    }
    val displayedBurnedKcal = remember(hcDailyActivity, todayWorkouts) {
        HealthConnectMapper.resolveDisplayedBurnedKcal(hcDailyActivity.activeKcal, todayWorkouts)
    }
    val effectiveBaseGoal = remember(goal, wellness) { wellness.applyLimitsToGoal(goal) }
    val effectiveKcalTarget = remember(effectiveBaseGoal.kcalTarget, displayedBurnedKcal, eatBackExerciseKcal) {
        HealthConnectMapper.effectiveCalorieTarget(effectiveBaseGoal.kcalTarget, displayedBurnedKcal, eatBackExerciseKcal)
    }

    val today = LocalDate.now()
    val yesterdayWord = if (s.isItalian) "Ieri" else "Yesterday"
    val dateLabel = when (selectedDate) {
        today -> "${s.today}, ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM", appLocale))}"
        today.minusDays(1) -> "$yesterdayWord, ${selectedDate.format(DateTimeFormatter.ofPattern("d MMM", appLocale))}"
        else -> selectedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", appLocale))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val isNewYearTheme = LocalAppThemeStyle.current == AppThemeStyle.NEW_YEAR
            AnimeHeroHeader(
                bannerRes = if (isNewYearTheme) R.drawable.diary_hero_banner_new_year else R.drawable.diary_hero_banner,
                title = "Yakitate",
                subtitle = if (selectedDate == today) {
                    s.diarySubtitle
                } else {
                    if (s.isItalian) "Storico giornaliero" else "Backlog entry view"
                },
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

        if (!hideNumbers) item {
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
                        targetKcal = effectiveKcalTarget,
                        size = 138.dp,
                        burnedBonusKcal = (effectiveKcalTarget - effectiveBaseGoal.kcalTarget).coerceAtLeast(0),
                        minKcal = wellness.calorieMinKcal
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroProgressTile(
                                label = s.protein,
                                grams = totalProtein,
                                targetGrams = effectiveBaseGoal.proteinTarget.toDouble(),
                                accentColor = ProteinColor,
                                modifier = Modifier.weight(1f)
                            )
                            MacroProgressTile(
                                label = s.carbs,
                                grams = totalCarbs,
                                targetGrams = effectiveBaseGoal.carbsTarget.toDouble(),
                                accentColor = CarbsColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MacroProgressTile(
                                label = s.fat,
                                grams = totalFat,
                                targetGrams = effectiveBaseGoal.fatTarget.toDouble(),
                                accentColor = FatColor,
                                modifier = Modifier.weight(1f)
                            )
                            MacroProgressTile(
                                label = s.fiber,
                                grams = totalFiber,
                                targetGrams = effectiveBaseGoal.fiberTarget.takeIf { it > 0 }?.toDouble(),
                                accentColor = FiberColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item {
            val effectiveGoal = remember(effectiveBaseGoal, effectiveKcalTarget) {
                effectiveBaseGoal.copy(kcalTarget = effectiveKcalTarget)
            }
            val companionStatus = remember(totalKcal, totalProtein, totalFiber, totalSodiumMg, waterMl, effectiveGoal, streakStats, s.isItalian, hideNumbers, wellness.limits, wellness.settings.waterTrackingEnabled, wellness.calorieMinKcal) {
                BakeryCompanionEngine.evaluateDailyCompanion(
                    totalKcal = totalKcal,
                    totalProtein = totalProtein,
                    totalFiber = totalFiber,
                    totalSodiumMg = totalSodiumMg,
                    waterMl = waterMl,
                    goal = effectiveGoal,
                    streak = streakStats,
                    isItalian = s.isItalian,
                    sodiumLimitMg = wellness.limits["sodium_mg"]?.max ?: BakeryCompanionEngine.DEFAULT_SODIUM_LIMIT_MG,
                    hideNumbers = hideNumbers,
                    waterTrackingEnabled = wellness.settings.waterTrackingEnabled,
                    calorieMinKcal = wellness.calorieMinKcal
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
                        painter = painterResource(id = selectedOutfit.avatarRes()),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(2.dp, outfitAccent, CircleShape)
                            .clickable {
                                insightsInitialTab = 3
                                showInsightsDialog = true
                            }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (mascotName != "Yakitate") "${selectedOutfit.emoji} $mascotName • ${companionStatus.moodTitle}"
                            else "${selectedOutfit.emoji} ${companionStatus.moodTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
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
                            if (streakStats.availableFreezes > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF29B6F6).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        "❄️ ${streakStats.availableFreezes}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0277BD),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            companionStatus.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { showCheerStudio = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            if (mascotVoiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = s.mascotStudioTitle,
                            tint = outfitAccent,
                            modifier = Modifier.size(20.dp)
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

        if (wellness.settings.waterTrackingEnabled || wellness.settings.fastingEnabled) {
            item {
                HydrationAndFastingRow(
                    waterMl = waterMl,
                    waterTargetMl = effectiveBaseGoal.waterTargetMl,
                    showWater = wellness.settings.waterTrackingEnabled,
                    showFasting = wellness.settings.fastingEnabled,
                    activeFast = activeFast,
                    defaultFastingHours = goal.fastingTargetHours,
                    onAddWater = onAddWater,
                    onStartFast = onStartFast,
                    onEndFast = onEndFast
                )
            }
        }

        if (wellness.limits.limits.isNotEmpty() || wellness.limits.needsWeight.isNotEmpty()) {
            item { DailyLimitsCard(logs = logs, waterMl = waterMl) }
        }

        item {
            val espressoDrink = remember { CoffeeCaffeineCatalog.findById("bean_11")!! }
            val cappuccinoDrink = remember { CoffeeCaffeineCatalog.findById("bean_14")!! }
            val cafMg = coffeeSummary.totalCaffeineMg.roundToInt()
            val cafLimit = wellness.caffeineLimitMg.roundToInt()
            val cafRatio = (coffeeSummary.totalCaffeineMg / wellness.caffeineLimitMg.coerceAtLeast(1.0))
                .toFloat().coerceIn(0f, 1f)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCoffeeCounterDialog = true }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.LocalCafe,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (s.isItalian) "Caffè & Caffeina" else "Coffee & Caffeine Counter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "$cafMg / $cafLimit mg",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (cafMg > cafLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { cafRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    if (coffeeSummary.countsByCategory.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            coffeeSummary.countsByCategory.forEach { (cat, count) ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(cat.badgeColorHex).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        "${cat.localizedShort(s.isItalian)}: $count",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(cat.badgeColorHex),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onLogCoffeeDrink(espressoDrink, SugarLevel.NONE, false, null) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ Espresso", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { onLogCoffeeDrink(cappuccinoDrink, SugarLevel.NONE, false, null) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ Cappuccino", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { showCoffeeCounterDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (s.isItalian) "Menu (32)" else "Menu (32)", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        insightsInitialTab = 1
                        showInsightsDialog = true
                    }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (s.isItalian) "Attività e Allenamenti" else "Activity & Workouts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (eatBackExerciseKcal && displayedBurnedKcal > 0.0 && !hideNumbers) {
                            Text(
                                "+${displayedBurnedKcal.roundToInt()} kcal",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val burnTarget = goal.activeBurnTargetKcal.coerceAtLeast(1)
                        val burnRemaining = (burnTarget - displayedBurnedKcal.roundToInt()).coerceAtLeast(0)
                        val stepsTarget = goal.dailyStepsTarget.coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                if (s.isItalian) "$displayedSteps / $stepsTarget passi" else "$displayedSteps / $stepsTarget steps",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (!hideNumbers) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    if (s.isItalian) {
                                        "${displayedBurnedKcal.roundToInt()} / $burnTarget kcal attive"
                                    } else {
                                        "${displayedBurnedKcal.roundToInt()} / $burnTarget active kcal"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (burnRemaining == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    if (burnRemaining > 0) {
                                        if (s.isItalian) "Mancano $burnRemaining kcal" else "$burnRemaining kcal left to burn"
                                    } else {
                                        if (s.isItalian) "Obiettivo raggiunto" else "Burn goal reached!"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                if (s.isItalian) "${todayWorkouts.size} allenam." else "${todayWorkouts.size} workout(s)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (!hideNumbers) LinearProgressIndicator(
                        progress = {
                            (displayedBurnedKcal.toFloat() / goal.activeBurnTargetKcal.coerceAtLeast(1).toFloat())
                                .coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showLogWorkoutDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isItalian) "Allenamento" else "Log Workout", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            enabled = !hcSyncBusy,
                            onClick = {
                                if (hcConnected) onSyncHealthConnect() else onOpenHealthConnectSettings()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (hcSyncBusy) {
                                    if (s.isItalian) "Sinc…" else "Syncing…"
                                } else if (hcConnected) {
                                    "Health Connect"
                                } else {
                                    if (s.isItalian) "Collega HC" else "Connect HC"
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (!hideNumbers) {
            item { DailyHealthNutrientsCard(logs = logs) }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiaryActionTile(s.actionBarcode, Icons.Default.QrCodeScanner, Modifier.weight(1f)) {
                        onOpenScanner(ScanMode.BARCODE)
                    }
                    DiaryActionTile(s.actionLabelOcr, Icons.Default.DocumentScanner, Modifier.weight(1f)) {
                        onOpenScanner(ScanMode.LABEL_OCR)
                    }
                    DiaryActionTile(s.actionPlateAi, Icons.Default.CameraAlt, Modifier.weight(1f)) {
                        onOpenScanner(ScanMode.PLATE_AI)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiaryActionTile(s.actionSearchFoods, Icons.Default.Search, Modifier.weight(1f)) {
                        onOpenPantrySearch()
                    }
                    DiaryActionTile(s.actionDescribeAi, Icons.Default.AutoAwesome, Modifier.weight(1f)) {
                        describeAiPrefill = ""
                        showDescribeAiDialog = true
                    }
                    DiaryActionTile(s.actionQuickAdd, Icons.Default.Add, Modifier.weight(1f)) {
                        showQuickAddDialog = true
                    }
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showMensaBuilderDialog = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                s.mensaCardTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                s.mensaCardSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                s.mensaCardCta,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPresetsDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Bookmarks, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.savedPresetsBtn, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showPlannerDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarViewWeek, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.mealPlannerBtn, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSkillsHubDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (s.isItalian) "Skill AI" else "AI Skills",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            pasteMealDialogPrefill = clipboard.getText()?.text.orEmpty()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (s.isItalian) "Incolla Pasto AI" else "Paste AI Meal",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyPreviousInitialSlot = defaultMealSlot },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (s.isItalian) "Copia Precedente" else "Copy Previous",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showNextMealAiDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (s.isItalian) "Prossimo Pasto AI" else "Next Meal AI",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        MealSlot.entries.forEach { slot ->
            val slotLogs = logs.filter { it.mealSlot == slot.name }
            val slotKcal = slotLogs.sumOf { it.kcal }.roundToInt()
            val slotTitle = slot.localizedLabel(s)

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
                            contentDescription = slotTitle,
                            size = 32.dp
                        )
                        Text(
                            slotTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { copyPreviousInitialSlot = slot },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = if (s.isItalian) "Copia alimento precedente in $slotTitle" else "Copy previous food to $slotTitle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (slotLogs.isNotEmpty()) {
                            IconButton(
                                onClick = { copyRequest = CopyRequest(slotLogs, wholeMealOf = slot) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = if (s.isItalian) "Copia $slotTitle in…" else "Copy $slotTitle to…",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (slotLogs.isNotEmpty()) {
                            IconButton(
                                onClick = { presetToSaveSlot = slot to slotLogs },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.BookmarkAdd,
                                    contentDescription = s.saveFavoritePresetTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (!hideNumbers) Surface(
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
            }

            if (slotLogs.isEmpty()) {
                item(key = "empty_${slot.name}") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val emptySlotMsg = if (s.isItalian) {
                            "Nessun alimento in ${slotTitle.lowercase()}"
                        } else {
                            "No ${slotTitle.lowercase()} entries yet"
                        }
                        Text(
                            emptySlotMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            } else {
                val slotEntries = buildSlotEntries(slotLogs)
                items(
                    slotEntries,
                    key = { entry ->
                        when (entry) {
                            is DiarySlotEntry.Single -> "single_${entry.log.id}"
                            is DiarySlotEntry.Group -> "grp_${slot.name}_${entry.groupId}"
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is DiarySlotEntry.Single -> {
                            val log = entry.log
                            val timeLabel = formatLogTime(log.loggedAtEpochMs, use24HourClock, appLocale)
                            val subMeta = if (timeLabel.isNotBlank()) "${log.grams.roundToInt()} ${log.unit} • $timeLabel" else "${log.grams.roundToInt()} ${log.unit}"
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
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            subMeta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MacroChipRow(
                                            protein = log.protein,
                                            carbs = log.carbs,
                                            fat = log.fat,
                                            fiber = log.fiber.takeIf { it > 0.0 }
                                        )
                                        FoodWarningChips(log.name, tagsOf(log, tagsByFoodId))
                                        if (HalfwayCheck.shouldSuggest(listOf(log), todayIso)) {
                                            HalfwayCheckChip(onClick = { halfwayRequest = listOf(log) to log.name })
                                        } else if (HalfwayCheck.wasApplied(listOf(log))) {
                                            HalfwayCheckedLabel()
                                        }
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            hideable("${log.kcal.roundToInt()} kcal"),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = { copyRequest = CopyRequest(listOf(log)) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.ContentCopy,
                                                    contentDescription = if (s.isItalian) "Copia in…" else "Copy to…",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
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
                        is DiarySlotEntry.Group -> {
                            val expanded = expandedMealGroups[entry.groupId] == true
                            val groupKcal = entry.logs.sumOf { it.kcal }.roundToInt()
                            val groupP = entry.logs.sumOf { it.protein }
                            val groupC = entry.logs.sumOf { it.carbs }
                            val groupF = entry.logs.sumOf { it.fat }
                            val groupFib = entry.logs.sumOf { it.fiber }
                            val timeLabel = formatLogTime(entry.logs.first().loggedAtEpochMs, use24HourClock, appLocale)
                            val countText = if (s.isItalian) "${entry.logs.size} elementi" else "${entry.logs.size} items"
                            val metaText = if (timeLabel.isNotBlank()) "$countText • $timeLabel" else countText
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedMealGroups[entry.groupId] = !expanded }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                entry.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                metaText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            MacroChipRow(
                                                protein = groupP,
                                                carbs = groupC,
                                                fat = groupF,
                                                fiber = groupFib.takeIf { it > 0.0 }
                                            )
                                            if (!expanded) {
                                                entry.logs.forEach { FoodWarningChips(it.name, tagsOf(it, tagsByFoodId)) }
                                            }
                                            if (HalfwayCheck.shouldSuggest(entry.logs, todayIso)) {
                                                HalfwayCheckChip(onClick = { halfwayRequest = entry.logs to entry.title })
                                            } else if (HalfwayCheck.wasApplied(entry.logs)) {
                                                HalfwayCheckedLabel()
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                hideable("$groupKcal kcal"),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                IconButton(
                                                    onClick = { expandedMealGroups[entry.groupId] = !expanded },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = if (expanded) "Collapse" else "Expand",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { copyRequest = CopyRequest(entry.logs, entry.title) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.ContentCopy,
                                                        contentDescription = if (s.isItalian) "Copia gruppo in…" else "Copy group to…",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                Box {
                                                    var showMoveMenu by remember { mutableStateOf(false) }
                                                    IconButton(
                                                        onClick = { showMoveMenu = true },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.MoreVert,
                                                            contentDescription = if (s.isItalian) "Altre azioni per il gruppo" else "More actions for this group",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                    DropdownMenu(
                                                        expanded = showMoveMenu,
                                                        onDismissRequest = { showMoveMenu = false }
                                                    ) {
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(if (s.isItalian) "🔍 Controllo a metà pasto (AI)…" else "🔍 Half-way check (AI)…")
                                                            },
                                                            onClick = {
                                                                showMoveMenu = false
                                                                halfwayRequest = entry.logs to entry.title
                                                            }
                                                        )
                                                        HorizontalDivider()
                                                        MealSlot.entries.filter { it != slot }.forEach { target ->
                                                            DropdownMenuItem(
                                                                text = {
                                                                    Text(
                                                                        if (s.isItalian) "Sposta in ${target.localizedLabel(s)}"
                                                                        else "Move to ${target.localizedLabel(s)}"
                                                                    )
                                                                },
                                                                onClick = {
                                                                    showMoveMenu = false
                                                                    onMoveLogsToMealSlot(entry.logs, target)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                IconButton(
                                                    onClick = { onDeleteLogGroup(entry.logs) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.DeleteOutline,
                                                        contentDescription = "Delete group",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (expanded) {
                                        entry.logs.forEach { subLog ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { editingLog = subLog }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            subLog.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "${subLog.grams.roundToInt()} ${subLog.unit}" +
                                                                hideable(" • P ${subLog.protein.roundToInt()}g C ${subLog.carbs.roundToInt()}g F ${subLog.fat.roundToInt()}g"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        FoodWarningChips(subLog.name, tagsOf(subLog, tagsByFoodId))
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            hideable("${subLog.kcal.roundToInt()} kcal"),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        IconButton(
                                                            onClick = { onDeleteLog(subLog) },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.DeleteOutline,
                                                                contentDescription = "Delete item",
                                                                modifier = Modifier.size(16.dp)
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
                }
            }
        }
    }

    if (showCalendarDialog) {
        CalendarOverviewDialog(
            selectedDate = selectedDate,
            calendarMonth = calendarMonth,
            monthSummaries = monthSummaries,
            goal = effectiveBaseGoal,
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
            last30DaysLogs = last30DaysLogs,
            recentWorkouts = recentWorkouts,
            dailySteps = displayedSteps,
            dailyActiveKcal = displayedBurnedKcal,
            hcConnected = hcConnected,
            goal = effectiveBaseGoal,
            streakStats = streakStats,
            weightEntries = weightEntries,
            selectedOutfit = selectedOutfit,
            onSaveWeight = onSaveWeight,
            onDeleteWeight = onDeleteWeight,
            onOpenLogWorkout = { showLogWorkoutDialog = true },
            onDeleteWorkout = onDeleteWorkout,
            onSyncHealthConnect = onSyncHealthConnect,
            onSelectOutfit = onSelectOutfit,
            onExportPdfReportUri = onExportPdfReportUri,
            onDismiss = { showInsightsDialog = false }
        )
    }

    if (showLogWorkoutDialog) {
        LogWorkoutDialog(
            onDismiss = { showLogWorkoutDialog = false },
            onConfirm = { type, mins, kcalBurn, steps, dist ->
                onLogManualWorkout(type, mins, kcalBurn, steps, dist)
                showLogWorkoutDialog = false
            }
        )
    }

    copyPreviousInitialSlot?.let { targetSlot ->
        CopyPreviousFoodDialog(
            initialSlot = targetSlot,
            previousFoods = previousFoods,
            onDismiss = { copyPreviousInitialSlot = null },
            onCopyFood = { match, grams, chosenSlot, at ->
                onLogPreviousFood(match, grams, chosenSlot, at)
                copyPreviousInitialSlot = null
            }
        )
    }

    if (showQuickAddDialog) {
        QuickAddDialog(
            initialSlot = defaultMealSlot,
            previousFoods = previousFoods,
            onDismiss = { showQuickAddDialog = false },
            onParseSentence = onParseNaturalMeal,
            onLogParsedClauses = { clauses, slot, at ->
                onLogParsedMealClauses(clauses, slot, at)
                showQuickAddDialog = false
            },
            onReusePreviousFood = { match, grams, slot, at ->
                onLogPreviousFood(match, grams, slot, at)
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
            onSave = { name, kcal, p, c, f, grams, slot, at ->
                onQuickAdd(name, kcal, p, c, f, grams, slot, at)
                showQuickAddDialog = false
            }
        )
    }

    if (showMensaBuilderDialog) {
        MensaTrayBuilderDialog(
            mensaFoods = mensaFoods,
            defaultMealSlot = defaultMealSlot,
            hasReadyAiProvider = hasReadyVisionProvider,
            onGuessTrayWithAi = onGuessMensaTray,
            onDescribeTrayWithAi = onDescribeMensaTrayWithAi,
            onOpenAiMealImport = {
                pasteMealDialogPrefill = clipboard.getText()?.text.orEmpty()
            },
            onDismiss = { showMensaBuilderDialog = false },
            onSavePreset = { name, slot, items ->
                onSaveFoodsAsPreset(name, slot, items)
            },
            onConfirmLogTray = { items, slot, at ->
                onLogMensaTray(items, slot, at)
                showMensaBuilderDialog = false
            }
        )
    }

    if (showCoffeeCounterDialog) {
        CoffeeCounterDialog(
            summary = coffeeSummary,
            onDismiss = { showCoffeeCounterDialog = false },
            onLogCoffee = { drink, sugar, cafOnly, at ->
                onLogCoffeeDrink(drink, sugar, cafOnly, at)
            }
        )
    }

    if (showSkillsHubDialog) {
        AiSkillsHubDialog(
            skills = aiSkills,
            activeSkillIds = activeSkillIds,
            externalAiUrl = externalAiUrl,
            hasReadyAiProvider = hasReadyVisionProvider,
            defaultMealSlot = defaultMealSlot,
            onSaveExternalAiUrl = onSaveExternalAiUrl,
            onSetSkillActive = onSetSkillActive,
            onOpenSettings = onOpenAiSettings,
            onRunSkillAssistant = { sys, prompt, jpg ->
                onRunSkillAssistant?.invoke(sys, prompt, jpg)
                    ?: Result.failure(IllegalStateException("Skill assistant unavailable"))
            },
            onOpenPasteImport = { prefill -> pasteMealDialogPrefill = prefill },
            onLogStructuredDishes = { dishes, slot, asMensa, at, groupTitle ->
                onLogStructuredMealDishes(dishes, slot, asMensa, at, groupTitle)
            },
            onDismiss = { showSkillsHubDialog = false }
        )
    }

    pasteMealDialogPrefill?.let { initialText ->
        ImportAiMealBlockDialog(
            initialText = initialText,
            defaultMealSlot = defaultMealSlot,
            onDismiss = { pasteMealDialogPrefill = null },
            onConfirmLog = { dishes, slot, asMensa, at, groupTitle ->
                onLogStructuredMealDishes(dishes, slot, asMensa, at, groupTitle)
                pasteMealDialogPrefill = null
            }
        )
    }

    if (showPresetsDialog) {
        MealPresetsDialog(
            presets = mealPresets,
            defaultSlot = defaultMealSlot,
            onDismiss = { showPresetsDialog = false },
            onLogPreset = onLogMealPreset,
            onDeletePreset = onDeleteMealPreset
        )
    }

    if (showPlannerDialog) {
        val loggedSlotsToday = remember(logs) {
            logs.mapNotNull { runCatching { MealSlot.valueOf(it.mealSlot) }.getOrNull() }.toSet()
        }
        MealPlannerDialog(
            remainingKcal = effectiveKcalTarget - totalKcal,
            remainingProtein = effectiveBaseGoal.proteinTarget - totalProtein,
            goal = effectiveBaseGoal,
            pantryFoods = referenceFoods,
            loggedSlots = loggedSlotsToday,
            includeIndian = plannerIncludeIndian,
            excludedIngredients = plannerExcludedIngredients,
            onToggleIncludeIndian = onTogglePlannerIncludeIndian,
            onUpdateExcludedIngredients = onUpdatePlannerExcludedIngredients,
            onOpenMensaBuilder = { showMensaBuilderDialog = true },
            onOpenNextMealAi = { showNextMealAiDialog = true },
            onDismiss = { showPlannerDialog = false },
            onLogPlannedMeal = { planned ->
                onLogPlannedMeal(planned)
                showPlannerDialog = false
            }
        )
    }

    if (showCheerStudio) {
        MascotCheerStudioDialog(
            streakStats = streakStats,
            selectedOutfit = selectedOutfit,
            mascotName = mascotName,
            voiceEnabled = mascotVoiceEnabled,
            onToggleVoice = onToggleMascotVoice,
            onOpenWardrobe = {
                insightsInitialTab = 3
                showInsightsDialog = true
            },
            onDismiss = { showCheerStudio = false }
        )
    }

    presetToSaveSlot?.let { (slot, logsForSlot) ->
        SavePresetNameDialog(
            initialName = "${slot.localizedLabel(s)} Combo",
            itemCount = logsForSlot.size,
            onDismiss = { presetToSaveSlot = null },
            onSave = { name ->
                onSaveLogsAsPreset(name, slot, logsForSlot)
                presetToSaveSlot = null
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
            previousFoods = previousFoods,
            referenceFoods = referenceFoods,
            recipes = recipes,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            dialogTitle = s.aiMealEstimateTitle,
            onDismiss = onDismissDescribeMealDialogs,
            onConfirmLog = onLogDescribedMealItems
        )
    }

    describeMealError?.let { err ->
        AlertDialog(
            onDismissRequest = onDismissDescribeMealDialogs,
            title = { Text(s.aiMealEstimateErrorTitle) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AiErrorText(err)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onDismissDescribeMealDialogs()
                    onOpenAiSettings()
                }) {
                    Text(s.openAiSettingsBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDescribeMealDialogs) { Text(s.close) }
            }
        )
    }

    editingLog?.let { log ->
        EditLogDialog(
            log = log,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAskAiExtrapolate = onAskAiExtrapolate,
            onDismiss = { editingLog = null },
            countLogsNamed = countLogsNamed,
            onSave = { updated, renameOthers ->
                if (renameOthers && updated.name != log.name) {
                    onUpdateLogAndRenameOthers(updated, log.name)
                } else {
                    onUpdateLog(updated)
                }
                editingLog = null
            },
            onHalfwayCheck = if (HalfwayCheck.isAiEstimate(log)) {
                {
                    halfwayRequest = listOf(log) to log.name
                    editingLog = null
                }
            } else {
                null
            },
            onReverifyLabel = packagedFoodOf(log, referenceFoods)?.let { food ->
                {
                    editingLog = null
                    onReverifyLabel(log, food)
                }
            }
        )
    }

    halfwayRequest?.let { (halfwayLogs, halfwayTitle) ->
        HalfwayCheckDialog(
            logs = halfwayLogs,
            title = halfwayTitle,
            hasReadyAiProvider = hasReadyVisionProvider,
            onAnalyze = { jpeg, note -> onHalfwayAnalyze(jpeg, halfwayLogs, note) },
            onApply = { updated, extras ->
                onApplyHalfwayCheck(updated, extras)
                halfwayRequest = null
            },
            onDismiss = { halfwayRequest = null }
        )
    }

    if (showNextMealAiDialog) {
        val nextMealGoal = remember(effectiveBaseGoal, effectiveKcalTarget) {
            effectiveBaseGoal.copy(kcalTarget = effectiveKcalTarget)
        }
        NextMealSuggestDialog(
            logs = logs,
            goal = nextMealGoal,
            waterMl = waterMl,
            externalAiUrl = externalAiUrl,
            hasReadyAiProvider = hasReadyVisionProvider,
            onRunWithApiKey = onSuggestNextMealWithAi,
            onOpenPasteMeal = { prefill ->
                showNextMealAiDialog = false
                pasteMealDialogPrefill = prefill
            },
            onLogSuggestedDishes = onLogStructuredMealDishes,
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = { showNextMealAiDialog = false }
        )
    }

    copyRequest?.let { request ->
        CopyLogsDialog(
            request = request,
            onDismiss = { copyRequest = null },
            onCopy = { slot, at, scale ->
                onCopyLogsTo(request.logs, request.groupTitle, slot, at, request.wholeMealOf != null, scale)
                copyRequest = null
            }
        )
    }
}

/**
 * "Copy to…" for one entry or a whole AI meal group: pre-filled with Today, the original meal and
 * that meal's default time, each one tap to change.
 */
/** What a copy button copies: one entry, an AI meal group, or a whole meal ([wholeMealOf]). */
private data class CopyRequest(
    val logs: List<FoodLogEntity>,
    val groupTitle: String? = null,
    val wholeMealOf: MealSlot? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CopyLogsDialog(
    request: CopyRequest,
    onDismiss: () -> Unit,
    onCopy: (MealSlot, LogMoment, Double) -> Unit
) {
    val logs = request.logs
    val groupTitle = request.groupTitle
    if (logs.isEmpty()) return
    val s = LocalAppStrings.current
    val locale = LocalAppLocale.current
    var slot by remember(logs) {
        mutableStateOf(MealSlot.entries.firstOrNull { it.name == logs.first().mealSlot } ?: MealSlot.SNACK)
    }
    val logWhen = rememberLogWhenState(slot, key = logs, initialDate = LocalDate.now())
    val isSingle = logs.size == 1
    val singleItem = if (isSingle) logs.first() else null
    val baseServingG = singleItem?.let {
        it.servingSizeGrams.takeIf { g -> g > 0.0 } ?: it.grams.takeIf { g -> g > 0.0 } ?: 100.0
    } ?: 100.0
    val singleOriginalG = singleItem?.grams?.takeIf { it > 0.0 } ?: baseServingG
    val unitLabel = singleItem?.unit?.ifBlank { "g" } ?: "g"

    var portionsText by remember(logs) {
        mutableStateOf(
            if (isSingle) PortionFractionParser.format(singleOriginalG / baseServingG) else "1"
        )
    }
    var amountText by remember(logs) {
        mutableStateOf(if (isSingle) PortionFractionParser.formatGrams(singleOriginalG) else "")
    }

    val parsedScale: Double? = if (isSingle) {
        val rawAmt = amountText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
        rawAmt?.let { it / singleOriginalG }
    } else {
        PortionFractionParser.parse(portionsText)
    }
    val previewScale = parsedScale ?: 1.0
    val scaledKcal = (logs.sumOf { it.kcal } * previewScale).roundToInt()

    val uniformUnit = if (!isSingle) {
        val units = logs.map { it.unit.ifBlank { "g" } }.distinct()
        units.singleOrNull()
    } else {
        unitLabel
    }
    val totalAmountLabel = if (uniformUnit != null) {
        " • ${PortionFractionParser.formatGrams(logs.sumOf { it.grams } * previewScale)} $uniformUnit"
    } else {
        ""
    }

    val count = if (s.isItalian) "${logs.size} alimenti" else "${logs.size} items"
    val what = when {
        request.wholeMealOf != null -> "${request.wholeMealOf.localizedLabel(s)} ($count)"
        isSingle -> logs.first().name
        else -> groupTitle?.let { "$it ($count)" } ?: count
    }
    val dayLabel = formatLogDateLabel(logWhen.date, s.isItalian, locale)
    val slotLabel = slot.localizedLabel(s)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (s.isItalian) "Copia in…" else "Copy to…") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    what + totalAmountLabel + hideable(" • $scaledKcal kcal"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (isSingle) {
                    Text(
                        if (s.isItalian) {
                            "1 porzione = ${PortionFractionParser.formatGrams(baseServingG)} $unitLabel"
                        } else {
                            "1 portion = ${PortionFractionParser.formatGrams(baseServingG)} $unitLabel"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = portionsText,
                            onValueChange = { input ->
                                portionsText = input
                                PortionFractionParser.parse(input)?.let { p ->
                                    amountText = PortionFractionParser.formatGrams(p * baseServingG)
                                }
                            },
                            label = { Text(if (s.isItalian) "Porzioni (×)" else "Portions (×)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { input ->
                                amountText = input
                                input.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }?.let { g ->
                                    portionsText = PortionFractionParser.format(g / baseServingG)
                                }
                            },
                            label = { Text(if (s.isItalian) "Quantità ($unitLabel)" else "Amount ($unitLabel)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5, 1.0, 1.5, 2.0).forEach { preset ->
                            val label = PortionFractionParser.format(preset)
                            val curP = PortionFractionParser.parse(portionsText)
                            FilterChip(
                                selected = curP != null && kotlin.math.abs(curP - preset) < 0.02,
                                onClick = {
                                    portionsText = label
                                    amountText = PortionFractionParser.formatGrams(preset * baseServingG)
                                },
                                label = { Text("${label}×") }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = portionsText,
                        onValueChange = { portionsText = it },
                        label = { Text(if (s.isItalian) "Porzioni / Scala (×)" else "Portions / Scale (×)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5, 0.75, 1.0, 1.5, 2.0).forEach { preset ->
                            val label = PortionFractionParser.format(preset)
                            val curS = PortionFractionParser.parse(portionsText)
                            FilterChip(
                                selected = curS != null && kotlin.math.abs(curS - preset) < 0.02,
                                onClick = { portionsText = label },
                                label = { Text("${label}×") }
                            )
                        }
                    }
                }
                Text(
                    if (s.isItalian) "Pasto" else "Meal",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { option ->
                        FilterChip(
                            selected = slot == option,
                            onClick = { slot = option },
                            label = { Text(option.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)
            }
        },
        confirmButton = {
            Button(
                enabled = parsedScale != null && parsedScale > 0.0,
                onClick = { onCopy(slot, logWhen.moment, parsedScale ?: 1.0) }
            ) {
                Text(if (s.isItalian) "Copia: $dayLabel · $slotLabel" else "Copy to $dayLabel · $slotLabel")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (s.isItalian) "Annulla" else "Cancel") }
        }
    )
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
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddDialog(
    initialSlot: MealSlot,
    previousFoods: List<PreviousFoodMatch>,
    onDismiss: () -> Unit,
    onParseSentence: suspend (String) -> List<ParsedMealClause>,
    onLogParsedClauses: (List<ParsedMealClause>, MealSlot, LogMoment) -> Unit,
    onReusePreviousFood: (PreviousFoodMatch, Double, MealSlot, LogMoment) -> Unit,
    onBrowsePantry: () -> Unit,
    onAskAi: (String) -> Unit,
    onSave: (name: String, kcal: Double, p: Double, c: Double, f: Double, grams: Double, slot: MealSlot, at: LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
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
    val logWhen = rememberLogWhenState(slot)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.quickLogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(s.tabVoiceSentence, s.tabManualMacros).forEachIndexed { idx, label ->
                        val selected = modeTab == idx
                        Surface(
                            onClick = { modeTab = idx },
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
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                if (modeTab == 0) {
                    OutlinedTextField(
                        value = sentence,
                        onValueChange = { sentence = it },
                        label = {
                            Text(
                                if (s.isItalian) "Descrivi pasto (es. 200g besan chilla e cappuccino)"
                                else "Describe meal (e.g. 200g besan chilla and cappuccino)"
                            )
                        },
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
                                            "✓ ${matched.name} (${clause.estimatedGrams.roundToInt()} g${hideable(" • $estKcal kcal")})",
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
                            if (s.isItalian) {
                                "Tocca il microfono o scrivi gli ingredienti separati da virgole o 'e'. Funziona 100% offline."
                            } else {
                                "Tap the mic or type ingredients separated by commas or 'and'. Works 100% offline against your pantry."
                            },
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
                            Text(s.searchPantryBtn)
                        }
                        if (sentence.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onAskAi(sentence.trim()) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.askAiInsteadBtn)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (s.isItalian) "Nome cibo / pasto" else "Food / Meal Name") },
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
                            label = { Text(if (s.isItalian) "Grammi" else "Grams") },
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

                val historySuggestions = remember(modeTab, sentence, name, previousFoods) {
                    val q = if (modeTab == 0) sentence else name
                    PreviousMealMatcher.searchHistory(q, previousFoods, limit = 3)
                }
                if (historySuggestions.isNotEmpty()) {
                    Text(
                        s.reuseMealQuestion,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    historySuggestions.forEach { prev ->
                        val prevKcal = (prev.kcalPer100g * prev.typicalGrams / 100.0).roundToInt()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReusePreviousFood(prev, prev.typicalGrams, slot, logWhen.moment) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Column {
                                        Text(
                                            prev.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${prev.typicalGrams.roundToInt()} g" + hideable(" • $prevKcal kcal"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    "${prev.timesEaten}×",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slotOption ->
                        FilterChip(
                            selected = slot == slotOption,
                            onClick = { slot = slotOption },
                            label = { Text(slotOption.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)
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
                            onLogParsedClauses(latest, slot, logWhen.moment)
                        }
                    }
                ) {
                    Text(
                        if (validMatches > 0) "${s.logKcalPrefix} ($validMatches)"
                        else s.logKcalPrefix
                    )
                }
            } else {
                Button(onClick = {
                    val p = pText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val c = cText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val f = fText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val kcal = kcalText.replace(',', '.').toDoubleOrNull() ?: (4 * p + 4 * c + 9 * f)
                    val g = gramsText.replace(',', '.').toDoubleOrNull() ?: 100.0
                    onSave(name.ifBlank { if (s.isItalian) "Voce rapida" else "Quick Entry" }, kcal, p, c, f, g, slot, logWhen.moment)
                }) {
                    Text(s.add)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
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
    val s = LocalAppStrings.current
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
        title = { Text(s.describeMealAiTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.describeMealAiHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    enabled = !busy,
                    minLines = 3,
                    label = { Text(s.describeMealPromptLabel) },
                    placeholder = { Text(s.describeMealPlaceholder) },
                    trailingIcon = {
                        IconButton(
                            enabled = !busy,
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, s.describeMealPromptLabel)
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
                                s.noAiProviderBanner,
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = onOpenAiSettings) {
                                Text(s.configureAiKeyBtn)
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
                            s.estimatingViaAi,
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
                Text(s.estimateMealBtn)
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
private fun HydrationAndFastingRow(
    waterMl: Int,
    waterTargetMl: Int,
    showWater: Boolean,
    showFasting: Boolean,
    activeFast: FastingSessionEntity?,
    defaultFastingHours: Int,
    onAddWater: (Int) -> Unit,
    onStartFast: (Int) -> Unit,
    onEndFast: () -> Unit
) {
    val s = LocalAppStrings.current
    var selectedTargetHours by remember(defaultFastingHours) {
        mutableIntStateOf(defaultFastingHours.coerceIn(8, 36))
    }
    val fastingPresetChips = remember(defaultFastingHours) {
        val clamped = defaultFastingHours.coerceIn(8, 36)
        if (clamped in listOf(14, 16, 18)) listOf(14, 16, 18) else listOf(clamped, 14, 16, 18)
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
        if (showWater) Card(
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
                    Text(s.hydrationTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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

        if (showFasting) Card(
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
                    Text(s.fastingTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                            s.endFast,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Text(
                        "${s.planPrefix} ${selectedTargetHours}:${(24 - selectedTargetHours).coerceAtLeast(0)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        fastingPresetChips.forEach { hrs ->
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
                            s.startFast,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLogDialog(
    log: FoodLogEntity,
    referenceFoods: List<FoodItemEntity>,
    hasReadyAiProvider: Boolean,
    onAskAiExtrapolate: suspend (String, MajorNutrientsPer100g, Set<MajorNutrientKey>) -> Result<ExtrapolationProposal>,
    onDismiss: () -> Unit,
    countLogsNamed: suspend (String) -> Int,
    onSave: (FoodLogEntity, renameOthers: Boolean) -> Unit,
    onHalfwayCheck: (() -> Unit)? = null,
    onReverifyLabel: (() -> Unit)? = null
) {
    val s = LocalAppStrings.current
    var activeLog by remember(log) { mutableStateOf(log) }
    var nameText by remember(log) { mutableStateOf(log.name) }
    var renameOthers by remember(log) { mutableStateOf(false) }
    var sameNameCount by remember(log) { mutableIntStateOf(0) }
    LaunchedEffect(log) { sameNameCount = runCatching { countLogsNamed(log.name) }.getOrDefault(0) }
    val cleanName = EntryRenamer.clean(nameText)
    val nameChanged = cleanName.isNotEmpty() && cleanName != log.name
    val otherSameName = (sameNameCount - 1).coerceAtLeast(0)
    val baseServingG = activeLog.servingSizeGrams.takeIf { it > 0.0 }
        ?: referenceFoods.firstOrNull { it.id == activeLog.foodItemId }?.servingSizeGrams?.takeIf { it > 0.0 }
        ?: activeLog.grams.coerceAtLeast(1.0)
    var unitChoice by remember(log) {
        mutableStateOf(
            if (log.unit.equals(MeasurementUnit.ML, true)) MeasurementUnit.ML
            else MeasurementUnit.inferFromLabelOrName(name = log.name, mealSlot = log.mealSlot, origin = log.entryOrigin)
        )
    }
    var portionsText by remember(log) {
        mutableStateOf(PortionFractionParser.format(log.grams / baseServingG))
    }
    var gramsText by remember(log) { mutableStateOf(PortionFractionParser.formatGrams(log.grams)) }
    var kcalText by remember(log) { mutableStateOf(log.kcal.roundToInt().toString()) }
    val logWhen = rememberLogWhenState(existingLogMoment(log, LocalWellness.current.settings.mealSchedule), key = log)
    var mealSlotChoice by remember(log) {
        mutableStateOf(MealSlot.entries.firstOrNull { it.name == log.mealSlot } ?: MealSlot.SNACK)
    }
    var showExtrapolateDialog by remember { mutableStateOf(false) }
    val hideNumbers = LocalWellness.current.hideNumbers
    val existingExtrasMap = remember(activeLog.extraNutrientsJson) {
        NutrientCatalog.decodeNutrientMap(activeLog.extraNutrientsJson)
    }
    var manualCaffeineAdded by remember(log) { mutableStateOf((existingExtrasMap["caffeine_mg"] ?: 0.0) > 0.0) }
    val caffeineEstForLog = remember(activeLog.name, gramsText, unitChoice, manualCaffeineAdded) {
        if (manualCaffeineAdded) null
        else {
            val gNow = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: activeLog.grams
            CaffeineEstimator.estimate(activeLog.name, gNow, unitChoice)
        }
    }

    // Sugars, saturated fat and sodium per gram, null while unknown: they follow the portion, and a typed value stays exact.
    val sideKeys = listOf(NutrientKnowledge.SUGARS, NutrientKnowledge.SATURATED_FAT, NutrientKnowledge.SODIUM)
    val sidePerGram = remember(log) {
        mutableStateMapOf<String, Double>().apply {
            sideKeys.forEach { key -> NutrientKnowledge.amountOf(log, key)?.let { put(key, it / log.grams.coerceAtLeast(1.0)) } }
        }
    }
    val sideTexts = remember(log) {
        mutableStateMapOf<String, String>().apply {
            sideKeys.forEach { key -> put(key, NutrientKnowledge.amountOf(log, key)?.let { LimitTracker.number(it) }.orEmpty()) }
        }
    }
    fun currentGrams(): Double = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: activeLog.grams.coerceAtLeast(1.0)
    fun rescaleTo(newGrams: Double) {
        kcalText = (activeLog.kcal * newGrams / activeLog.grams.coerceAtLeast(1.0)).roundToInt().toString()
        sideKeys.forEach { key -> sidePerGram[key]?.let { sideTexts[key] = LimitTracker.number(it * newGrams) } }
    }

    val baseGrams = activeLog.grams.coerceAtLeast(1.0)
    val baseFactor100 = 100.0 / baseGrams
    val baseNaMg = if (activeLog.sodiumMg > 0.0) activeLog.sodiumMg else NutrientCatalog.saltGramsToSodiumMg(activeLog.salt)
    val knownZeroMajors = buildSet {
        if (NutrientKnowledge.SUGARS in existingExtrasMap) add(MajorNutrientKey.SUGARS)
        if (NutrientKnowledge.SATURATED_FAT in existingExtrasMap) add(MajorNutrientKey.SATURATED_FAT)
        if (NutrientKnowledge.SODIUM in existingExtrasMap) add(MajorNutrientKey.SODIUM_MG)
    }
    val per100Current = MajorNutrientsPer100g(
        kcal = activeLog.kcal * baseFactor100,
        protein = activeLog.protein * baseFactor100,
        carbs = activeLog.carbs * baseFactor100,
        fat = activeLog.fat * baseFactor100,
        fiber = activeLog.fiber * baseFactor100,
        sodiumMg = baseNaMg * baseFactor100,
        sugars = (NutrientKnowledge.amountOf(activeLog, NutrientKnowledge.SUGARS) ?: 0.0) * baseFactor100,
        saturatedFat = (NutrientKnowledge.amountOf(activeLog, NutrientKnowledge.SATURATED_FAT) ?: 0.0) * baseFactor100,
        knownZeroKeys = knownZeroMajors
    )
    val missingMajor = remember(activeLog) {
        NutrientExtrapolator.detectMissingMajorKeys(activeLog.name, per100Current)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${if (s.isItalian) "Modifica" else "Edit"} ${activeLog.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text(if (s.isItalian) "Nome" else "Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                if (nameChanged && otherSameName > 0) {
                    DiaryRenameCheckbox(
                        checked = renameOthers,
                        onCheckedChange = { renameOthers = it },
                        label = when {
                            s.isItalian && otherSameName == 1 -> "Rinomina anche l'altra voce chiamata “${log.name}”"
                            s.isItalian -> "Rinomina anche le altre $otherSameName voci chiamate “${log.name}”"
                            otherSameName == 1 -> "Also rename the other entry named “${log.name}”"
                            else -> "Also rename all $otherSameName other entries named “${log.name}”"
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (s.isItalian) {
                            "1 porzione = ${PortionFractionParser.formatGrams(baseServingG)} $unitChoice"
                        } else {
                            "1 portion = ${PortionFractionParser.formatGrams(baseServingG)} $unitChoice"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = portionsText,
                        onValueChange = { input ->
                            portionsText = input
                            PortionFractionParser.parse(input)?.let { portion ->
                                val newG = (portion * baseServingG).coerceAtLeast(1.0)
                                gramsText = PortionFractionParser.formatGrams(newG)
                                rescaleTo(newG)
                            }
                        },
                        label = { Text(if (s.isItalian) "Porzioni" else "Portions (1/2)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { newText ->
                            gramsText = newText
                            val newG = newText.replace(',', '.').toDoubleOrNull()
                            if (newG != null && activeLog.grams > 0.0) {
                                portionsText = PortionFractionParser.format(newG / baseServingG)
                                rescaleTo(newG)
                            }
                        },
                        label = { Text(MeasurementUnit.longLabel(unitChoice, s.isItalian)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (caffeineEstForLog != null) {
                    OutlinedButton(
                        onClick = {
                            val updatedExtras = NutrientCatalog.decodeNutrientMap(activeLog.extraNutrientsJson).toMutableMap()
                            updatedExtras["caffeine_mg"] = caffeineEstForLog.caffeineMg
                            activeLog = activeLog.copy(extraNutrientsJson = NutrientCatalog.encodeNutrientMap(updatedExtras))
                            manualCaffeineAdded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (s.isItalian) {
                                "☕ Aggiungi caffeina stimata (~${caffeineEstForLog.caffeineMg.roundToInt()} mg)"
                            } else {
                                "☕ Add estimated caffeine (~${caffeineEstForLog.caffeineMg.roundToInt()} mg)"
                            }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "¼" to 0.25,
                        "⅓" to (1.0 / 3.0),
                        "½" to 0.5,
                        "¾" to 0.75,
                        "1" to 1.0,
                        "1½" to 1.5,
                        "2" to 2.0
                    ).forEach { (chipLabel, mult) ->
                        val targetG = (baseServingG * mult).coerceAtLeast(1.0)
                        FilterChip(
                            selected = portionsText.trim() == chipLabel,
                            onClick = {
                                portionsText = chipLabel
                                gramsText = PortionFractionParser.formatGrams(targetG)
                                rescaleTo(targetG)
                            },
                            label = { Text("${chipLabel}×") }
                        )
                    }
                }
                if (!hideNumbers) {
                    OutlinedTextField(
                        value = kcalText,
                        onValueChange = { kcalText = it },
                        label = { Text(if (s.isItalian) "Calorie (kcal)" else "Calories (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            NutrientKnowledge.SUGARS to "${s.sugarsLabel} (g)",
                            NutrientKnowledge.SATURATED_FAT to if (s.isItalian) "Saturi (g)" else "Sat. fat (g)",
                            NutrientKnowledge.SODIUM to "${s.sodiumLabel} (mg)"
                        ).forEach { (key, label) ->
                            OutlinedTextField(
                                value = sideTexts[key].orEmpty(),
                                onValueChange = { input ->
                                    sideTexts[key] = input
                                    val typed = input.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                                    if (typed != null) sidePerGram[key] = typed / currentGrams() else if (input.isBlank()) sidePerGram.remove(key)
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                placeholder = { Text("?") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (sideKeys.any { sideTexts[it].isNullOrBlank() }) {
                        Text(
                            if (s.isItalian) "Vuoto = non noto. Scrivi 0 solo se non ne contiene." else "Blank means unknown. Type 0 only if it has none.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    if (s.isItalian) "Pasto" else "Meal",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slotOption ->
                        FilterChip(
                            selected = mealSlotChoice == slotOption,
                            onClick = { mealSlotChoice = slotOption },
                            label = { Text(slotOption.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)
                if (onReverifyLabel != null) {
                    OutlinedButton(onClick = onReverifyLabel, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.isItalian) "Ri-verifica etichetta via OCR" else "Re-verify label via OCR")
                    }
                }
                if (onHalfwayCheck != null) {
                    OutlinedButton(onClick = onHalfwayCheck, modifier = Modifier.fillMaxWidth()) {
                        Text(if (s.isItalian) "🔍 Controllo a metà pasto (AI)" else "🔍 Half-way check (AI)")
                    }
                }
                if (!hideNumbers) Text(
                    "P ${String.format("%.1f", activeLog.protein)}g • C ${String.format("%.1f", activeLog.carbs)}g • F ${String.format("%.1f", activeLog.fat)}g • ${s.fiber} ${String.format("%.1f", activeLog.fiber)}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (missingMajor.isNotEmpty()) {
                    TextButton(onClick = { showExtrapolateDialog = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.estimateMissingBtn)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val newG = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: activeLog.grams
                val factor = if (activeLog.grams > 0.0) newG / activeLog.grams else 1.0
                val newKcal = kcalText.replace(',', '.').toDoubleOrNull() ?: (activeLog.kcal * factor)
                val scaledExtraJson = NutrientCatalog.encodeNutrientMap(
                    NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(activeLog.extraNutrientsJson), factor)
                )
                val moment = logWhen.moment
                onSave(
                    NutrientKnowledge.withAmounts(activeLog.copy(
                        name = if (nameChanged) cleanName else activeLog.name,
                        grams = newG,
                        kcal = newKcal,
                        protein = activeLog.protein * factor,
                        carbs = activeLog.carbs * factor,
                        fat = activeLog.fat * factor,
                        fiber = activeLog.fiber * factor,
                        extraNutrientsJson = scaledExtraJson,
                        dateIso = moment.dateIso,
                        mealSlot = mealSlotChoice.name,
                        loggedAtEpochMs = moment.epochMs(),
                        unit = unitChoice,
                        servingSizeGrams = baseServingG
                    ),
                        sugars = sidePerGram[NutrientKnowledge.SUGARS]?.times(newG),
                        saturatedFat = sidePerGram[NutrientKnowledge.SATURATED_FAT]?.times(newG),
                        sodiumMg = sidePerGram[NutrientKnowledge.SODIUM]?.times(newG)
                    ),
                    nameChanged && renameOthers && otherSameName > 0
                )
            }) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )

    if (showExtrapolateDialog) {
        ExtrapolateNutrientsDialog(
            foodName = activeLog.name,
            currentPer100g = per100Current,
            referenceFoods = referenceFoods,
            hasReadyAiProvider = hasReadyAiProvider,
            onAskAi = onAskAiExtrapolate,
            onApply = { updatedPer100 ->
                val curG = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: activeLog.grams
                val scale = curG / 100.0
                val newKcal = updatedPer100.kcal * scale
                if (updatedPer100.sodiumMg > 0.0) sidePerGram[NutrientKnowledge.SODIUM] = updatedPer100.sodiumMg / 100.0
                if (updatedPer100.sugars > 0.0 || MajorNutrientKey.SUGARS in updatedPer100.knownZeroKeys) {
                    sidePerGram[NutrientKnowledge.SUGARS] = updatedPer100.sugars / 100.0
                }
                if (updatedPer100.saturatedFat > 0.0 || MajorNutrientKey.SATURATED_FAT in updatedPer100.knownZeroKeys) {
                    sidePerGram[NutrientKnowledge.SATURATED_FAT] = updatedPer100.saturatedFat / 100.0
                }
                activeLog = activeLog.copy(
                    grams = curG,
                    kcal = newKcal,
                    protein = updatedPer100.protein * scale,
                    carbs = updatedPer100.carbs * scale,
                    fat = updatedPer100.fat * scale,
                    fiber = updatedPer100.fiber * scale,
                    sugars = updatedPer100.sugars * scale,
                    saturatedFat = updatedPer100.saturatedFat * scale,
                    sodiumMg = updatedPer100.sodiumMg * scale,
                    salt = NutrientCatalog.sodiumMgToSaltGrams(updatedPer100.sodiumMg * scale),
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                        NutrientCatalog.scaleNutrientMap(
                            NutrientCatalog.decodeNutrientMap(activeLog.extraNutrientsJson),
                            curG / activeLog.grams.coerceAtLeast(1.0)
                        )
                    )
                )
                gramsText = curG.roundToInt().toString()
                rescaleTo(curG)
                showExtrapolateDialog = false
            },
            onDismiss = { showExtrapolateDialog = false }
        )
    }
}

/** What an entry's food contains, when it came from a stored food that says so. */
private fun tagsOf(log: FoodLogEntity, tagsByFoodId: Map<Long, String>): String =
    log.foodItemId?.let { tagsByFoodId[it] }.orEmpty()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyHealthNutrientsCard(logs: List<FoodLogEntity>) {
    val s = LocalAppStrings.current
    val limits = LocalWellness.current.limits
    var expanded by remember { mutableStateOf(false) }

    val totals: Map<String, NutrientTotal> = remember(logs) {
        NutrientCatalog.allSpecs.associate { it.key to NutrientKnowledge.total(logs, it.key) }
    }
    val allTracked: Map<String, Double> = remember(totals) {
        totals.filterValues { it.amount > 0.0 }.mapValues { it.value.amount }
    }
    val headline = listOf(
        NutrientKnowledge.SODIUM to s.sodiumLabel,
        NutrientKnowledge.SUGARS to s.sugarsLabel,
        NutrientKnowledge.SATURATED_FAT to if (s.isItalian) "Grassi saturi" else "Sat. fat"
    )
    val anyUnknown = logs.isNotEmpty() && headline.any { (key, _) -> totals[key]?.isComplete == false }

    fun ceilingOf(key: String): Double? = limits[key]?.max ?: NutrientCatalog.allSpecs.firstOrNull { it.key == key }?.dailyReference
    val anyHigh = headline.any { (key, _) -> ceilingOf(key)?.let { (totals[key]?.amount ?: 0.0) > it } == true }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (anyHigh) AmberBorder else MaterialTheme.colorScheme.outlineVariant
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
                        s.healthNutrientsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "${allTracked.size} ${s.trackedSuffix}",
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
                headline.forEach { (key, label) ->
                    val total = totals.getValue(key)
                    val ceiling = ceilingOf(key)
                    val high = ceiling != null && total.amount > ceiling
                    val unit = if (key == NutrientKnowledge.SODIUM) "mg" else "g"
                    val amount = when {
                        logs.isNotEmpty() && total.isFullyUnknown -> if (s.isItalian) "non noto" else "unknown"
                        logs.isNotEmpty() && !total.isComplete -> "≥ ${total.amount.roundToInt()}"
                        else -> total.amount.roundToInt().toString()
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (high) AmberWarning else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            "$label $amount" + if (ceiling != null) " / ${ceiling.roundToInt()} $unit" else " $unit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (high) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (high) AmberText else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (anyUnknown) {
                Text(
                    if (s.isItalian) "≥ almeno: alcuni cibi non riportano questo dato. Tocca una voce per aggiungerlo."
                    else "≥ at least: some foods here don't say how much they have. Tap an entry to add it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                                val ref = if (spec.isUpperLimit) ceilingOf(spec.key) else spec.dailyReference
                                val atLeast = if (totals[spec.key]?.isComplete == false) "≥ " else ""
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(spec.label, style = MaterialTheme.typography.bodySmall)
                                        val refText = if (ref != null) {
                                            val pct = ((value / ref) * 100.0).roundToInt()
                                            "$atLeast${NutrientCatalog.formatAmount(value, spec.unit)} ($pct%)"
                                        } else {
                                            atLeast + NutrientCatalog.formatAmount(value, spec.unit)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CopyPreviousFoodDialog(
    initialSlot: MealSlot,
    previousFoods: List<PreviousFoodMatch>,
    onDismiss: () -> Unit,
    onCopyFood: (PreviousFoodMatch, Double, MealSlot, LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var chosenSlot by remember(initialSlot) { mutableStateOf(initialSlot) }
    val logWhen = rememberLogWhenState(chosenSlot)
    var selectedMatch by remember { mutableStateOf<PreviousFoodMatch?>(null) }
    var gramsStr by remember { mutableStateOf("100") }

    val filtered = remember(query, previousFoods) {
        if (query.isBlank()) {
            previousFoods.sortedByDescending { it.lastDateIso }.take(40)
        } else {
            PreviousMealMatcher.searchHistory(query, previousFoods, limit = 30)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    if (s.isItalian) "Copia Alimento Precedente" else "Copy Previous Food",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(if (s.isItalian) "Cerca alimenti precedenti" else "Search previous foods") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = chosenSlot == slot,
                            onClick = { chosenSlot = slot },
                            label = { Text(slot.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)
                if (filtered.isEmpty()) {
                    Text(
                        if (s.isItalian) {
                            "Nessun alimento precedente trovato. Registra qualche pasto prima!"
                        } else {
                            "No previous foods found yet. Log some meals first!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    filtered.forEach { match ->
                        val isSelected = selectedMatch?.name == match.name && selectedMatch?.lastDateIso == match.lastDateIso
                        val kcalForTypical = (match.kcalPer100g * (match.typicalGrams / 100.0)).roundToInt()
                        val pTypical = (match.proteinPer100g * (match.typicalGrams / 100.0)).roundToInt()
                        val cTypical = (match.carbsPer100g * (match.typicalGrams / 100.0)).roundToInt()
                        val fTypical = (match.fatPer100g * (match.typicalGrams / 100.0)).roundToInt()
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedMatch = match
                                    gramsStr = match.typicalGrams.roundToInt().toString()
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            match.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${match.typicalGrams.roundToInt()}g • " + hideable("$kcalForTypical kcal • P${pTypical} C${cTypical} F${fTypical} • ") + "${match.lastDateIso} (×${match.timesEaten})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onCopyFood(match, match.typicalGrams, chosenSlot, logWhen.moment) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = if (s.isItalian) "Aggiungi subito" else "Quick copy",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (isSelected) {
                                    val editedG = gramsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: match.typicalGrams
                                    val liveKcal = (match.kcalPer100g * (editedG / 100.0)).roundToInt()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = gramsStr,
                                            onValueChange = { gramsStr = it },
                                            label = { Text(if (s.isItalian) "Grammi" else "Grams") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { onCopyFood(match, editedG, chosenSlot, logWhen.moment) }
                                        ) {
                                            Text(hideable("${liveKcal} kcal"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val active = selectedMatch
            if (active != null) {
                val editedG = gramsStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: active.typicalGrams
                Button(onClick = { onCopyFood(active, editedG, chosenSlot, logWhen.moment) }) {
                    Text(
                        if (s.isItalian) "Copia in ${chosenSlot.localizedLabel(s)}" else "Copy to ${chosenSlot.label}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

private sealed interface DiarySlotEntry {
    data class Single(val log: FoodLogEntity) : DiarySlotEntry
    data class Group(val groupId: String, val title: String, val logs: List<FoodLogEntity>) : DiarySlotEntry
}

private fun buildSlotEntries(slotLogs: List<FoodLogEntity>): List<DiarySlotEntry> {
    val groupCounts = slotLogs
        .mapNotNull { it.mealGroupId?.takeIf(String::isNotBlank) }
        .groupingBy { it }
        .eachCount()
    val seenGroups = mutableSetOf<String>()
    val result = mutableListOf<DiarySlotEntry>()
    for (log in slotLogs) {
        val gid = log.mealGroupId?.takeIf { it.isNotBlank() }
        if (gid != null && (groupCounts[gid] ?: 0) >= 2) {
            if (seenGroups.add(gid)) {
                val members = slotLogs.filter { it.mealGroupId == gid }
                val title = members.firstNotNullOfOrNull { it.mealGroupTitle?.takeIf(String::isNotBlank) }
                    ?: members.first().name
                result.add(DiarySlotEntry.Group(gid, title, members))
            }
        } else {
            result.add(DiarySlotEntry.Single(log))
        }
    }
    return result
}

private fun formatLogTime(epochMs: Long, use24Hour: Boolean, locale: java.util.Locale): String {
    if (epochMs <= 0L) return ""
    return runCatching {
        val lt = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalTime()
        formatClockTime(lt, use24Hour, locale)
    }.getOrDefault("")
}

/**
 * The packaged food behind an entry, when it has a label worth re-verifying: a barcode, a verified
 * label, or Open Food Facts data.
 */
private fun packagedFoodOf(log: FoodLogEntity, foods: List<FoodItemEntity>): FoodItemEntity? {
    val id = log.foodItemId ?: return null
    val food = foods.firstOrNull { it.id == id } ?: return null
    val packaged = !food.barcode.isNullOrBlank() || food.isVerifiedPantry ||
        food.source in setOf("OFF_LIVE", "OFF_BUNDLE", "LABEL_OCR")
    return food.takeIf { packaged }
}

/** An entry's stored day with its stored clock time (or the slot's typical time if it has none). */
private fun existingLogMoment(
    log: FoodLogEntity,
    schedule: com.aftab234.yakitate.domain.nutrition.MealSchedule = com.aftab234.yakitate.domain.nutrition.MealSchedule.ITALY_DEFAULT
): LogMoment {
    val date = runCatching { LocalDate.parse(log.dateIso) }.getOrDefault(LocalDate.now())
    val slot = MealSlot.entries.firstOrNull { it.name == log.mealSlot } ?: MealSlot.SNACK
    val time = if (log.loggedAtEpochMs > 0L) {
        LogMoment.fromEpochMs(log.loggedAtEpochMs).time
    } else {
        com.aftab234.yakitate.domain.nutrition.LogTimeDefaults.typicalTime(slot, schedule)
    }
    return LogMoment(date, time)
}
