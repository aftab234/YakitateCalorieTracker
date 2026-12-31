package com.aftab234.yakitate.ui

import com.aftab234.yakitate.domain.ocr.AiLabelReader
import com.aftab234.yakitate.domain.ocr.LostDecimalRepair
import com.aftab234.yakitate.domain.nutrition.EntryRenamer
import com.aftab234.yakitate.domain.nutrition.FoodLogBuilder
import kotlin.math.roundToInt
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.i18n.TimeFormatPref
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.domain.nutrition.LogTimeDefaults
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FastingSessionEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealPresetEntity
import com.aftab234.yakitate.data.db.MealPresetItemEntity
import com.aftab234.yakitate.data.db.MealPresetWithItems
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.data.remote.AppUpdateChecker
import com.aftab234.yakitate.data.remote.PluginListClient
import com.aftab234.yakitate.data.remote.AppUpdateInfo
import com.aftab234.yakitate.data.remote.ImportedRecipeDraft
import com.aftab234.yakitate.data.remote.UpdateCheckResult
import com.aftab234.yakitate.data.repository.BarcodeLookupResult
import com.aftab234.yakitate.data.repository.FoodRepository
import com.aftab234.yakitate.data.repository.OnlineFoodSource
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.data.vision.SkillAssistantReply
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.MeasurementUnit
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.PortionFractionParser
import com.aftab234.yakitate.domain.ocr.NutritionLabelParser
import com.aftab234.yakitate.domain.ocr.ParsedNutritionLabel
import com.aftab234.yakitate.domain.ocr.TextElementBox
import com.aftab234.yakitate.domain.wellness.AiSkillParser
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import com.aftab234.yakitate.domain.wellness.DayContext
import com.aftab234.yakitate.domain.wellness.WellnessSettings
import com.aftab234.yakitate.domain.wellness.WellnessState
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.domain.wellness.CoffeeDrinkSpec
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.DailyActivitySnapshot
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.HealthConnectAvailability
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.domain.wellness.ParsedDishLine
import com.aftab234.yakitate.domain.wellness.ParsedMealClause
import com.aftab234.yakitate.domain.wellness.PlannedMeal
import com.aftab234.yakitate.domain.wellness.PreviousFoodMatch
import com.aftab234.yakitate.domain.wellness.PreviousMealMatcher
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.domain.wellness.SugarLevel
import com.aftab234.yakitate.ui.components.MascotCelebrationEvent
import com.aftab234.yakitate.ui.components.MascotMomentKind
import com.aftab234.yakitate.ui.i18n.AppLanguage
import com.aftab234.yakitate.ui.i18n.isItalianResolved
import com.aftab234.yakitate.work.ReminderSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class ScanMode(val label: String) {
    BARCODE("Barcode"),
    LABEL_OCR("Label OCR"),
    PLATE_AI("Plate AI")
}

data class LabelVerificationContext(
    val parsed: ParsedNutritionLabel,
    val existingFood: FoodItemEntity? = null,
    val prefilledBarcode: String? = null,
    /** The label photo, kept so an AI can read the same picture offline OCR read. */
    val photoJpeg: ByteArray? = null,
    /** What offline OCR read, kept for comparison once an AI has read the label. */
    val ocrBaseline: ParsedNutritionLabel? = null,
    /** Same for one scan, even when its values are replaced by an AI reading. */
    val sessionId: Long = System.nanoTime()
)

@OptIn(ExperimentalCoroutinesApi::class)
class YakitateViewModel(
    private val repository: FoodRepository,
    private val updateChecker: AppUpdateChecker = AppUpdateChecker(),
    private val pluginListClient: PluginListClient = PluginListClient()
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _wellnessSettings = MutableStateFlow(repository.loadWellnessSettings())

    private val _selectedMealSlot = MutableStateFlow(defaultMealSlot())
    val selectedMealSlot: StateFlow<MealSlot> = _selectedMealSlot.asStateFlow()

    private val _scanMode = MutableStateFlow(ScanMode.BARCODE)
    val scanMode: StateFlow<ScanMode> = _scanMode.asStateFlow()

    private val _pendingBarcodeForOcr = MutableStateFlow<String?>(null)
    val pendingBarcodeForOcr: StateFlow<String?> = _pendingBarcodeForOcr.asStateFlow()

    private val _pendingFoodForOcr = MutableStateFlow<FoodItemEntity?>(null)
    val pendingFoodForOcr: StateFlow<FoodItemEntity?> = _pendingFoodForOcr.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _verifiedOnly = MutableStateFlow(false)
    val verifiedOnly: StateFlow<Boolean> = _verifiedOnly.asStateFlow()

    private val _visionProviders = MutableStateFlow(repository.loadVisionProviders())
    val visionProviders: StateFlow<List<ProviderConfig>> = _visionProviders.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Scanner dialog/sheet states
    private val _barcodeBusy = MutableStateFlow(false)
    val barcodeBusy: StateFlow<Boolean> = _barcodeBusy.asStateFlow()

    private val _scannedFoodForLog = MutableStateFlow<Pair<FoodItemEntity, Boolean>?>(null)
    val scannedFoodForLog: StateFlow<Pair<FoodItemEntity, Boolean>?> = _scannedFoodForLog.asStateFlow()

    private val _missingBarcodePrompt = MutableStateFlow<String?>(null)
    val missingBarcodePrompt: StateFlow<String?> = _missingBarcodePrompt.asStateFlow()

    private val _labelVerification = MutableStateFlow<LabelVerificationContext?>(null)
    val labelVerification: StateFlow<LabelVerificationContext?> = _labelVerification.asStateFlow()

    private val _labelAiBusy = MutableStateFlow(false)
    val labelAiBusy: StateFlow<Boolean> = _labelAiBusy.asStateFlow()
    private val _labelAiError = MutableStateFlow<String?>(null)
    val labelAiError: StateFlow<String?> = _labelAiError.asStateFlow()
    private val _autoAiLabelReading = MutableStateFlow(repository.loadAutoAiLabelReading())
    val autoAiLabelReading: StateFlow<Boolean> = _autoAiLabelReading.asStateFlow()

    private val _plateBusy = MutableStateFlow(false)
    val plateBusy: StateFlow<Boolean> = _plateBusy.asStateFlow()

    private val _plateResult = MutableStateFlow<PlateVisionResult?>(null)
    val plateResult: StateFlow<PlateVisionResult?> = _plateResult.asStateFlow()

    private val _plateError = MutableStateFlow<String?>(null)
    val plateError: StateFlow<String?> = _plateError.asStateFlow()

    private val _lastPlateJpeg = MutableStateFlow<ByteArray?>(null)
    val lastPlateJpeg: StateFlow<ByteArray?> = _lastPlateJpeg.asStateFlow()

    private val _describeMealBusy = MutableStateFlow(false)
    val describeMealBusy: StateFlow<Boolean> = _describeMealBusy.asStateFlow()

    private val _describeMealResult = MutableStateFlow<PlateVisionResult?>(null)
    val describeMealResult: StateFlow<PlateVisionResult?> = _describeMealResult.asStateFlow()

    private val _describeMealError = MutableStateFlow<String?>(null)
    val describeMealError: StateFlow<String?> = _describeMealError.asStateFlow()

    private val _bitePalImportBusy = MutableStateFlow(false)
    val bitePalImportBusy: StateFlow<Boolean> = _bitePalImportBusy.asStateFlow()

    private val _updateCheckBusy = MutableStateFlow(false)
    val updateCheckBusy: StateFlow<Boolean> = _updateCheckBusy.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _updateStatusText = MutableStateFlow("Installed: v${BuildConfig.VERSION_NAME}")
    val updateStatusText: StateFlow<String> = _updateStatusText.asStateFlow()

    private val _calendarMonth = MutableStateFlow(YearMonth.now())
    val calendarMonth: StateFlow<YearMonth> = _calendarMonth.asStateFlow()

    private val _selectedOutfit = MutableStateFlow(repository.loadSelectedOutfit())
    val selectedOutfit: StateFlow<CompanionOutfit> = _selectedOutfit.asStateFlow()

    private val _appLanguage = MutableStateFlow(repository.loadAppLanguage())
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _timeFormat = MutableStateFlow(repository.loadTimeFormat())
    val timeFormat: StateFlow<TimeFormatPref> = _timeFormat.asStateFlow()

    private val _reminderSettings = MutableStateFlow(repository.loadReminderSettings())
    val reminderSettings: StateFlow<ReminderSettings> = _reminderSettings.asStateFlow()

    private val _exportBusy = MutableStateFlow(false)
    val exportBusy: StateFlow<Boolean> = _exportBusy.asStateFlow()

    private val _restoreBusy = MutableStateFlow(false)
    val restoreBusy: StateFlow<Boolean> = _restoreBusy.asStateFlow()

    private val _hcAvailability = MutableStateFlow(repository.checkHealthConnectAvailability())
    val hcAvailability: StateFlow<HealthConnectAvailability> = _hcAvailability.asStateFlow()

    private val _hcConnected = MutableStateFlow(false)
    val hcConnected: StateFlow<Boolean> = _hcConnected.asStateFlow()

    private val _hcSyncBusy = MutableStateFlow(false)
    val hcSyncBusy: StateFlow<Boolean> = _hcSyncBusy.asStateFlow()

    private val _hcWriteEnabled = MutableStateFlow(repository.loadHcWriteEnabled())
    val hcWriteEnabled: StateFlow<Boolean> = _hcWriteEnabled.asStateFlow()

    private val _eatBackExerciseKcal = MutableStateFlow(repository.loadEatBackExerciseKcal())
    val eatBackExerciseKcal: StateFlow<Boolean> = _eatBackExerciseKcal.asStateFlow()

    private val _hcDailyActivity = MutableStateFlow(DailyActivitySnapshot(dateIso = LocalDate.now().toString()))
    val hcDailyActivity: StateFlow<DailyActivitySnapshot> = _hcDailyActivity.asStateFlow()

    private val _mascotVoiceEnabled = MutableStateFlow(repository.loadMascotVoiceEnabled())
    val mascotVoiceEnabled: StateFlow<Boolean> = _mascotVoiceEnabled.asStateFlow()

    private val _showMascotVoicePrompt = MutableStateFlow(!repository.hasAnsweredMascotVoicePrompt())
    val showMascotVoicePrompt: StateFlow<Boolean> = _showMascotVoicePrompt.asStateFlow()

    private val _pendingCelebration = MutableStateFlow<MascotCelebrationEvent?>(null)
    val pendingCelebration: StateFlow<MascotCelebrationEvent?> = _pendingCelebration.asStateFlow()

    private val _plannerIncludeIndian = MutableStateFlow(repository.loadPlannerIncludeIndian())
    val plannerIncludeIndian: StateFlow<Boolean> = _plannerIncludeIndian.asStateFlow()

    private val _mascotName = MutableStateFlow(repository.loadMascotName())
    val mascotName: StateFlow<String> = _mascotName.asStateFlow()

    private val _plannerExcludedIngredients = MutableStateFlow(repository.loadPlannerExcludedIngredients())
    val plannerExcludedIngredients: StateFlow<List<String>> = _plannerExcludedIngredients.asStateFlow()

    private val _aiSkills = MutableStateFlow(repository.loadAiSkills())
    val aiSkills: StateFlow<List<AiSkillPlugin>> = _aiSkills.asStateFlow()

    private val _activeSkillIds = MutableStateFlow(repository.loadActiveSkillIds(_aiSkills.value))
    val activeSkillIds: StateFlow<Set<String>> = _activeSkillIds.asStateFlow()

    /** A plugin file the user picked, waiting for them to see what it changes and confirm. */
    private val _pendingPluginImport = MutableStateFlow<AiSkillPlugin?>(null)
    val pendingPluginImport: StateFlow<AiSkillPlugin?> = _pendingPluginImport.asStateFlow()

    private val _pluginCatalog = MutableStateFlow<List<AiSkillPlugin>>(emptyList())
    val pluginCatalog: StateFlow<List<AiSkillPlugin>> = _pluginCatalog.asStateFlow()

    private val _pluginListBusy = MutableStateFlow(false)
    val pluginListBusy: StateFlow<Boolean> = _pluginListBusy.asStateFlow()

    private val _usageCountEnabled = MutableStateFlow(updateChecker.isUsageCountEnabled())
    val usageCountEnabled: StateFlow<Boolean> = _usageCountEnabled.asStateFlow()

    fun setUsageCountEnabled(enabled: Boolean) {
        updateChecker.setUsageCountEnabled(enabled)
        _usageCountEnabled.value = enabled
    }

    private val _externalAiUrl = MutableStateFlow(repository.loadExternalAiUrl())
    val externalAiUrl: StateFlow<String> = _externalAiUrl.asStateFlow()

    private val _usdaApiKey = MutableStateFlow(repository.loadUsdaApiKey())
    val usdaApiKey: StateFlow<String> = _usdaApiKey.asStateFlow()

    private val _onlineSearchResults = MutableStateFlow<List<FoodItemEntity>>(emptyList())
    val onlineSearchResults: StateFlow<List<FoodItemEntity>> = _onlineSearchResults.asStateFlow()

    private val _onlineSearchBusy = MutableStateFlow(false)
    val onlineSearchBusy: StateFlow<Boolean> = _onlineSearchBusy.asStateFlow()

    private val _onlineSearchError = MutableStateFlow<String?>(null)
    val onlineSearchError: StateFlow<String?> = _onlineSearchError.asStateFlow()

    init {
        viewModelScope.launch { _pluginCatalog.value = repository.loadPluginCatalog() }
        rescheduleReminders()
        checkForUpdates(manual = false)
        refreshHealthConnectStatus(syncIfConnected = true)
    }

    val selectedDateWorkouts: StateFlow<List<WorkoutLogEntity>> = _selectedDate
        .flatMapLatest { date ->
            val iso = date.toString()
            if (_hcConnected.value) {
                viewModelScope.launch {
                    _hcDailyActivity.value = repository.readHealthConnectDailySnapshot(date)
                }
            } else {
                _hcDailyActivity.value = DailyActivitySnapshot(dateIso = iso)
            }
            repository.observeWorkoutsForDate(iso)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentWorkouts: StateFlow<List<WorkoutLogEntity>> = repository.observeRecentWorkouts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selectedDateWaterMl: StateFlow<Int> = _selectedDate
        .flatMapLatest { date -> repository.observeWaterForDate(date.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val monthSummaries: StateFlow<Map<String, DailySummaryRow>> = _calendarMonth
        .flatMapLatest { ym ->
            repository.observeDailySummaries(ym.atDay(1).toString(), ym.atEndOfMonth().toString())
        }
        .map { rows -> rows.associateBy { it.dateIso } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val last30DaysSummaries: StateFlow<List<DailySummaryRow>> = repository
        .observeDailySummaries(LocalDate.now().minusDays(29).toString(), LocalDate.now().toString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val last30DaysLogs: StateFlow<List<FoodLogEntity>> = repository
        .observeLogsInRange(LocalDate.now().minusDays(29).toString(), LocalDate.now().toString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mealPresets: StateFlow<List<MealPresetWithItems>> = repository.observeMealPresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val streakStats: StateFlow<StreakStats> = repository.observeAllLoggedDates()
        .map { dates -> BakeryCompanionEngine.computeStreaks(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StreakStats(0, 0, 0))

    val activeFast: StateFlow<FastingSessionEntity?> = repository.observeActiveFast()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentFasts: StateFlow<List<FastingSessionEntity>> = repository.observeRecentFasts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mensaFoods: StateFlow<List<FoodItemEntity>> = repository.observeMensaFoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val referenceFoods: StateFlow<List<FoodItemEntity>> = repository.observeAllFoodsForReference()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val previousFoods: StateFlow<List<PreviousFoodMatch>> = repository.observeRecentLogsForHistory()
        .map { logs -> PreviousMealMatcher.buildHistory(logs) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val weightEntries: StateFlow<List<WeightEntryEntity>> = repository.observeWeightEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyLogs: StateFlow<List<FoodLogEntity>> = _selectedDate
        .flatMapLatest { date -> repository.observeLogsForDate(date.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyGoal: StateFlow<DailyGoalEntity> = repository.observeDailyGoal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyGoalEntity())

    /** The user's own settings and every switched-on plugin, combined. */
    val wellness: StateFlow<WellnessState> =
        combine(_wellnessSettings, _aiSkills, _activeSkillIds, dailyGoal, weightEntries) { settings, skills, active, goal, weights ->
            WellnessState.build(settings, skills, active, goal.kcalTarget, weights.firstOrNull()?.weightKg)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            WellnessState.build(_wellnessSettings.value, _aiSkills.value, _activeSkillIds.value, DailyGoalEntity().kcalTarget, null)
        )

    val searchResults: StateFlow<List<FoodItemEntity>> = combine(_searchQuery, _verifiedOnly) { q, v ->
        q to v
    }.flatMapLatest { (q, v) ->
        repository.searchFoods(q, v)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recipes: StateFlow<List<RecipeWithIngredients>> = repository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val verifiedCount: StateFlow<Int> = repository.observeVerifiedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val sourceCounts: StateFlow<List<SourceCount>> = repository.observeSourceCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The day and time to log for: what the dialog chose, else the Diary's day at a slot-appropriate time. */
    private fun momentFor(at: LogMoment?, slot: MealSlot): LogMoment =
        at ?: LogTimeDefaults.defaultMoment(_selectedDate.value, slot, schedule = _wellnessSettings.value.mealSchedule)

    /** " (yesterday)" / " (Thu 17 Dec)" so a banner says where a backdated entry went; empty for today. */
    private fun loggedDaySuffix(moment: LogMoment): String {
        val today = LocalDate.now()
        val isIt = _appLanguage.value.isItalianResolved()
        return when (moment.date) {
            today -> ""
            today.minusDays(1) -> if (isIt) " (ieri)" else " (yesterday)"
            else -> " (" + moment.date.format(
                java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", if (isIt) java.util.Locale.ITALIAN else java.util.Locale.ENGLISH)
            ) + ")"
        }
    }

    /** After an AI estimate logged for today: points at the half-way check on its Diary card. */
    private fun halfwayTip(moment: LogMoment): String {
        if (moment.date != LocalDate.now()) return ""
        return if (_appLanguage.value.isItalianResolved()) {
            " • A metà pasto tocca 🔍 sulla card"
        } else {
            " • Halfway through, tap 🔍 on its card"
        }
    }

    fun setDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun shiftDate(days: Long) {
        _selectedDate.value = _selectedDate.value.plusDays(days)
    }

    fun setScanMode(mode: ScanMode) {
        _scanMode.value = mode
        if (mode != ScanMode.LABEL_OCR) {
            _pendingFoodForOcr.value = null
            _pendingBarcodeForOcr.value = null
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setVerifiedOnly(v: Boolean) {
        _verifiedOnly.value = v
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun onBarcodeDetected(barcode: String) {
        if (_barcodeBusy.value || _scannedFoodForLog.value != null || _missingBarcodePrompt.value != null) {
            return
        }
        _pendingFoodForOcr.value = null
        _pendingBarcodeForOcr.value = null
        _barcodeBusy.value = true
        viewModelScope.launch {
            when (val res = repository.lookupBarcode(barcode)) {
                is BarcodeLookupResult.Hit -> {
                    _scannedFoodForLog.value = res.food to res.fromLocalCache
                }
                is BarcodeLookupResult.NotFound -> {
                    _missingBarcodePrompt.value = res.barcode
                }
            }
            _barcodeBusy.value = false
        }
    }

    fun dismissBarcodeDialogs() {
        _scannedFoodForLog.value = null
        _missingBarcodePrompt.value = null
    }

    /** Diary entry whose packaged food is being re-verified; its numbers are updated on save. */
    private var pendingReverifyLog: FoodLogEntity? = null

    /** Edit Log → "Re-verify label via OCR": verify [food]'s label, then update [log] in place. */
    fun startLabelReverifyForLog(log: FoodLogEntity, food: FoodItemEntity) {
        startLabelVerifyForExisting(food)
        pendingReverifyLog = log
    }

    fun startLabelVerifyForExisting(food: FoodItemEntity) {
        pendingReverifyLog = null
        _scannedFoodForLog.value = null
        _missingBarcodePrompt.value = null
        _labelVerification.value = null
        _pendingFoodForOcr.value = food
        _pendingBarcodeForOcr.value = food.barcode
        _scanMode.value = ScanMode.LABEL_OCR
    }

    fun switchToOcrForMissingBarcode(barcode: String) {
        _missingBarcodePrompt.value = null
        _labelVerification.value = null
        _pendingFoodForOcr.value = null
        _pendingBarcodeForOcr.value = barcode
        _scanMode.value = ScanMode.LABEL_OCR
    }

    fun openBlankLabelVerify(barcode: String? = null) {
        _missingBarcodePrompt.value = null
        val stagedFood = _pendingFoodForOcr.value
        val parsedPrefill = if (stagedFood != null) {
            ParsedNutritionLabel(
                kcalPer100g = stagedFood.kcalPer100g,
                proteinPer100g = stagedFood.proteinPer100g,
                carbsPer100g = stagedFood.carbsPer100g,
                fatPer100g = stagedFood.fatPer100g,
                fiberPer100g = stagedFood.fiberPer100g,
                servingSizeGrams = stagedFood.servingSizeGrams
            )
        } else {
            ParsedNutritionLabel()
        }
        _labelVerification.value = LabelVerificationContext(
            parsed = parsedPrefill,
            existingFood = stagedFood,
            prefilledBarcode = barcode ?: stagedFood?.barcode ?: _pendingBarcodeForOcr.value
        )
    }

    fun processOcrBoxes(
        boxes: List<TextElementBox>,
        existingFoodToCompare: FoodItemEntity? = null,
        photoJpeg: ByteArray? = null
    ) {
        val parsed = LostDecimalRepair.repair(
            NutritionLabelParser.parse(boxes),
            isItalian = _appLanguage.value.isItalianResolved()
        )
        val existing = existingFoodToCompare
            ?: _pendingFoodForOcr.value
            ?: _labelVerification.value?.existingFood
        val barcode = _pendingBarcodeForOcr.value ?: existing?.barcode
        _labelAiError.value = null
        _labelVerification.value = LabelVerificationContext(
            parsed = parsed,
            existingFood = existing,
            prefilledBarcode = barcode,
            photoJpeg = photoJpeg
        )
        if (photoJpeg != null && _autoAiLabelReading.value && hasReadyVisionProvider()) {
            readLabelWithAi()
        }
    }

    /**
     * Reads the current label photo with the user's AI provider and puts its values in the verify
     * sheet, listing where they differ from offline OCR. Uses one AI request.
     */
    fun readLabelWithAi() {
        val ctx = _labelVerification.value ?: return
        val jpeg = ctx.photoJpeg ?: return
        if (_labelAiBusy.value) return
        _labelAiBusy.value = true
        _labelAiError.value = null
        val isItalian = _appLanguage.value.isItalianResolved()
        viewModelScope.launch {
            val result = repository.readNutritionLabelJpeg(jpeg)
            _labelAiBusy.value = false
            val current = _labelVerification.value
            if (current == null || current.sessionId != ctx.sessionId) return@launch
            result.onSuccess { reading ->
                val baseline = current.ocrBaseline ?: current.parsed
                val ai = LostDecimalRepair.repair(reading.label, isItalian)
                _labelVerification.value = current.copy(
                    parsed = ai.copy(
                        readBy = "${reading.providerUsed.displayName} · ${reading.modelUsed}",
                        ocrDifferences = AiLabelReader.differences(baseline, ai, isItalian)
                    ),
                    ocrBaseline = baseline
                )
            }.onFailure { err ->
                _labelAiError.value = err.message ?: if (isItalian) "Lettura AI non riuscita" else "AI reading failed"
            }
        }
    }

    fun setAutoAiLabelReading(enabled: Boolean) {
        _autoAiLabelReading.value = enabled
        repository.saveAutoAiLabelReading(enabled)
    }

    fun dismissLabelVerification() {
        pendingReverifyLog = null
        _labelAiError.value = null
        _labelVerification.value = null
    }

    fun clearPendingOcrTarget() {
        _pendingFoodForOcr.value = null
        _pendingBarcodeForOcr.value = null
    }

    fun saveVerifiedLabelAndOptionallyLog(
        food: FoodItemEntity,
        gramsToLog: Double?,
        mealSlot: MealSlot,
        at: LogMoment? = null
    ) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val saved = repository.saveFoodToPantry(
                food.copy(
                    isVerifiedPantry = true,
                    source = "LABEL_OCR"
                )
            )
            val reverifyTarget = pendingReverifyLog?.takeIf { it.foodItemId == saved.id }
            pendingReverifyLog = null
            if (reverifyTarget != null) {
                val grams = gramsToLog?.takeIf { it > 0.0 } ?: reverifyTarget.grams
                repository.updateLog(FoodLogBuilder.recalculated(reverifyTarget, saved, grams))
                _statusBanner.value = if (_appLanguage.value.isItalianResolved()) {
                    "Etichetta verificata: voce del Diario aggiornata (${saved.name})"
                } else {
                    "Verified ${saved.name} and updated its Diary entry"
                }
            } else if (gramsToLog != null && gramsToLog > 0.0) {
                repository.logFood(
                    dateIso = moment.dateIso,
                    mealSlot = mealSlot.name,
                    food = saved,
                    grams = gramsToLog,
                    origin = "LABEL_OCR",
                    loggedAtEpochMs = moment.epochMs()
                )
                _statusBanner.value = "Verified & logged ${saved.name}${loggedDaySuffix(moment)}"
                checkMealCelebrationsIfToday(moment.date)
            } else {
                _statusBanner.value = "Saved ${saved.name} to Verified Pantry"
            }
            _labelVerification.value = null
            _pendingFoodForOcr.value = null
            _pendingBarcodeForOcr.value = null
        }
    }

    fun analyzePlatePhoto(
        jpegBytes: ByteArray,
        userNote: String = "",
        dualCrossCheck: Boolean = false
    ) {
        _lastPlateJpeg.value = jpegBytes
        _plateBusy.value = true
        _plateError.value = null
        viewModelScope.launch {
            val res = repository.analyzePlateJpeg(jpegBytes, userNote, dualCrossCheck)
            res.onSuccess { result ->
                _plateResult.value = result
            }.onFailure { err ->
                _plateError.value = err.message ?: "Plate analysis failed"
            }
            _plateBusy.value = false
        }
    }

    suspend fun analyzeHalfwayCheck(jpegBytes: ByteArray, logs: List<FoodLogEntity>, userNote: String): Result<PlateVisionResult> =
        repository.analyzeHalfwayJpeg(jpegBytes, logs, userNote)

    fun applyHalfwayCheck(updated: List<FoodLogEntity>, extras: List<FoodLogEntity>) {
        if (updated.isEmpty() && extras.isEmpty()) return
        viewModelScope.launch {
            repository.applyHalfwayCheck(updated, extras)
            val isIt = _appLanguage.value.isItalianResolved()
            val kcal = (updated.sumOf { it.kcal } + extras.sumOf { it.kcal }).roundToInt()
            _statusBanner.value = when {
                _wellnessSettings.value.hideNumbers -> if (isIt) "Controllo a metà applicato" else "Half-way check applied"
                isIt -> "Controllo a metà applicato: ora $kcal kcal"
                else -> "Half-way check applied: now $kcal kcal"
            }
        }
    }

    suspend fun inferDishFromIngredientsWithAi(ingredientsText: String): Result<List<DishGuess>> =
        repository.inferDishFromIngredientsWithAi(ingredientsText)

    fun logDishGuess(guess: DishGuess, grams: Double, slot: MealSlot, at: LogMoment? = null) {
        val g = grams.coerceAtLeast(1.0)
        viewModelScope.launch {
            val moment = momentFor(at, slot)
            val dateIso = moment.dateIso
            if (guess.matchedFood != null) {
                repository.logFood(
                    dateIso = dateIso,
                    mealSlot = slot.name,
                    food = guess.matchedFood,
                    grams = g,
                    origin = "DISH_GUESS",
                    loggedAtEpochMs = moment.epochMs()
                )
            } else {
                val factor = g / 100.0
                val sodiumMg = guess.sodiumMgPer100g * factor
                val cafMg = CaffeineEstimator.estimate(guess.dishName, g, guess.unit)?.caffeineMg
                val extraJson = if (cafMg != null && cafMg > 0.0) {
                    NutrientCatalog.encodeNutrientMap(mapOf("caffeine_mg" to cafMg))
                } else "{}"
                repository.insertDirectLog(
                    NutrientKnowledge.withAmounts(
                        FoodLogEntity(
                            dateIso = dateIso,
                            mealSlot = slot.name,
                            foodItemId = null,
                            name = guess.dishName,
                            grams = g,
                            kcal = guess.kcalPer100g * factor,
                            protein = guess.proteinPer100g * factor,
                            carbs = guess.carbsPer100g * factor,
                            fat = guess.fatPer100g * factor,
                            fiber = guess.fiberPer100g * factor,
                            extraNutrientsJson = extraJson,
                            loggedAtEpochMs = moment.epochMs(),
                            entryOrigin = "DISH_GUESS",
                            unit = guess.unit,
                            servingSizeGrams = guess.suggestedGrams.takeIf { it > 0.0 } ?: g
                        ),
                        sugars = guess.sugarsPer100g.takeIf { it > 0.0 }?.times(factor),
                        saturatedFat = guess.saturatedFatPer100g.takeIf { it > 0.0 }?.times(factor),
                        sodiumMg = sodiumMg.takeIf { it > 0.0 }
                    )
                )
            }
            _statusBanner.value = "Logged ${guess.dishName} (${g.toInt()} g) to ${slot.label}${loggedDaySuffix(moment)}${halfwayTip(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun dismissPlateDialogs() {
        _plateResult.value = null
        _plateError.value = null
        _lastPlateJpeg.value = null
    }

    fun logPlateItems(
        items: List<com.aftab234.yakitate.data.vision.PlateEstimateItem>,
        mealSlot: MealSlot,
        asMensaTray: Boolean = false,
        groupTitle: String? = null,
        at: LogMoment? = null
    ) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val dateIso = moment.dateIso
            val loggedItems = items.filter { it.estimatedGrams > 0.0 }
            val origin = if (asMensaTray) "MENSA_TRAY" else "PLATE_AI"
            val groupId = if (loggedItems.size > 1) {
                "grp_${java.util.UUID.randomUUID().toString().take(8)}"
            } else {
                null
            }
            val effectiveGroupTitle = if (groupId != null) {
                groupTitle?.trim()?.takeIf { it.isNotBlank() } ?: loggedItems.first().name
            } else {
                null
            }
            loggedItems.forEach { item ->
                val baseExtras = NutrientCatalog.decodeNutrientMap(item.knownZerosJson).toMutableMap()
                val baseLog = FoodLogEntity(
                    dateIso = dateIso,
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = item.name,
                    grams = item.estimatedGrams,
                    kcal = item.totalKcal,
                    protein = item.totalProtein,
                    carbs = item.totalCarbs,
                    fat = item.totalFat,
                    fiber = item.totalFiber,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(baseExtras),
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = origin,
                    mealGroupId = groupId,
                    mealGroupTitle = effectiveGroupTitle,
                    unit = item.unit,
                    servingSizeGrams = item.estimatedGrams
                )
                repository.insertDirectLog(
                    NutrientKnowledge.withAmounts(
                        baseLog,
                        sugars = item.totalSugars.takeIf { it > 0.0 || item.sugarsKnown || NutrientKnowledge.SUGARS in item.knownZeroKeys },
                        saturatedFat = item.totalSaturatedFat.takeIf { it > 0.0 || item.saturatedFatKnown || NutrientKnowledge.SATURATED_FAT in item.knownZeroKeys },
                        sodiumMg = item.totalSodiumMg.takeIf { it > 0.0 || item.sodiumKnown || NutrientKnowledge.SODIUM in item.knownZeroKeys }
                    )
                )
            }
            _plateResult.value = null
            _lastPlateJpeg.value = null
            _statusBanner.value = "Logged ${loggedItems.size} plate item(s) to ${mealSlot.label}${loggedDaySuffix(moment)}" +
                if (asMensaTray) "" else halfwayTip(moment)
            if (loggedItems.isNotEmpty()) {
                checkMealCelebrationsIfToday(moment.date)
            }
        }
    }

    fun analyzeMealDescription(description: String) {
        _describeMealBusy.value = true
        _describeMealError.value = null
        viewModelScope.launch {
            val res = repository.analyzeMealDescription(description)
            res.onSuccess { result ->
                _describeMealResult.value = result
            }.onFailure { err ->
                _describeMealError.value = err.message ?: "AI meal analysis failed"
            }
            _describeMealBusy.value = false
        }
    }

    fun dismissDescribeMealDialogs() {
        _describeMealResult.value = null
        _describeMealError.value = null
    }

    fun logDescribedMealItems(
        items: List<com.aftab234.yakitate.data.vision.PlateEstimateItem>,
        mealSlot: MealSlot,
        asMensaTray: Boolean = false,
        groupTitle: String? = null,
        at: LogMoment? = null
    ) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val dateIso = moment.dateIso
            val loggedItems = items.filter { it.estimatedGrams > 0.0 }
            val origin = if (asMensaTray) "MENSA_TRAY" else "AI_DESCRIBE"
            val groupId = if (loggedItems.size > 1) {
                "grp_${java.util.UUID.randomUUID().toString().take(8)}"
            } else {
                null
            }
            val effectiveGroupTitle = if (groupId != null) {
                groupTitle?.trim()?.takeIf { it.isNotBlank() } ?: loggedItems.first().name
            } else {
                null
            }
            loggedItems.forEach { item ->
                val baseExtras = NutrientCatalog.decodeNutrientMap(item.knownZerosJson).toMutableMap()
                val baseLog = FoodLogEntity(
                    dateIso = dateIso,
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = item.name,
                    grams = item.estimatedGrams,
                    kcal = item.totalKcal,
                    protein = item.totalProtein,
                    carbs = item.totalCarbs,
                    fat = item.totalFat,
                    fiber = item.totalFiber,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(baseExtras),
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = origin,
                    mealGroupId = groupId,
                    mealGroupTitle = effectiveGroupTitle,
                    unit = item.unit,
                    servingSizeGrams = item.estimatedGrams
                )
                repository.insertDirectLog(
                    NutrientKnowledge.withAmounts(
                        baseLog,
                        sugars = item.totalSugars.takeIf { it > 0.0 || item.sugarsKnown || NutrientKnowledge.SUGARS in item.knownZeroKeys },
                        saturatedFat = item.totalSaturatedFat.takeIf { it > 0.0 || item.saturatedFatKnown || NutrientKnowledge.SATURATED_FAT in item.knownZeroKeys },
                        sodiumMg = item.totalSodiumMg.takeIf { it > 0.0 || item.sodiumKnown || NutrientKnowledge.SODIUM in item.knownZeroKeys }
                    )
                )
            }
            _describeMealResult.value = null
            _statusBanner.value = "Logged ${loggedItems.size} AI-estimated item(s) to ${mealSlot.label}${loggedDaySuffix(moment)}" +
                if (asMensaTray) "" else halfwayTip(moment)
            if (loggedItems.isNotEmpty()) {
                checkMealCelebrationsIfToday(moment.date)
            }
        }
    }

    fun logFood(food: FoodItemEntity, grams: Double, mealSlot: MealSlot, origin: String, at: LogMoment? = null) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            repository.logFood(
                dateIso = moment.dateIso,
                mealSlot = mealSlot.name,
                food = food,
                grams = grams,
                origin = origin,
                loggedAtEpochMs = moment.epochMs()
            )
            _scannedFoodForLog.value = null
            _statusBanner.value = "Logged ${food.name} (${grams.toInt()} g)${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun quickAddDirect(
        name: String,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        grams: Double,
        mealSlot: MealSlot,
        at: LogMoment? = null
    ) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            repository.insertDirectLog(
                FoodLogEntity(
                    dateIso = moment.dateIso,
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = name,
                    grams = grams,
                    kcal = kcal,
                    protein = protein,
                    carbs = carbs,
                    fat = fat,
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = "QUICK_ADD"
                )
            )
            _statusBanner.value = "Quick-added $name${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun updateLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repository.updateLog(log)
        }
    }

    suspend fun countLogsNamed(name: String): Int = repository.countLogsNamed(name)

    suspend fun countDiaryEntriesOfFood(food: FoodItemEntity): Int = repository.countDiaryEntriesOfFood(food)

    suspend fun countDiaryEntriesOfRecipe(recipe: RecipeEntity): Int = repository.countDiaryEntriesOfRecipe(recipe)

    /** Edit Log with "Also rename the other entries": saves [updated], then renames every entry still called [oldName]. */
    fun updateLogAndRenameOthers(updated: FoodLogEntity, oldName: String) {
        viewModelScope.launch {
            repository.updateLog(updated)
            val others = repository.renameLogsNamed(oldName, updated.name)
            val total = others + 1
            _statusBanner.value = if (_appLanguage.value.isItalianResolved()) {
                "$total voci rinominate in ${updated.name}"
            } else {
                "Renamed $total entries to ${updated.name}"
            }
        }
    }

    fun renameFood(food: FoodItemEntity, newName: String, alsoInDiary: Boolean) {
        viewModelScope.launch {
            val n = repository.renameFood(food, newName, alsoInDiary)
            _statusBanner.value = renamedBanner(EntryRenamer.clean(newName), n)
        }
    }

    fun renameRecipe(recipe: RecipeEntity, newName: String, alsoInDiary: Boolean) {
        viewModelScope.launch {
            val n = repository.renameRecipe(recipe, newName, alsoInDiary)
            _statusBanner.value = renamedBanner(EntryRenamer.clean(newName), n)
        }
    }

    private fun renamedBanner(newName: String, diaryEntries: Int): String {
        val it = _appLanguage.value.isItalianResolved()
        return when {
            diaryEntries == 0 && it -> "Rinominato in $newName"
            diaryEntries == 0 -> "Renamed to $newName"
            it -> "Rinominato in $newName (anche $diaryEntries ${if (diaryEntries == 1) "voce" else "voci"} del diario)"
            else -> "Renamed to $newName (and $diaryEntries diary ${if (diaryEntries == 1) "entry" else "entries"})"
        }
    }

    fun deleteLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repository.deleteLog(log)
        }
    }

    fun deleteLogGroup(logs: List<FoodLogEntity>) {
        if (logs.isEmpty()) return
        viewModelScope.launch {
            repository.deleteLogGroup(logs)
        }
    }

    fun saveFood(item: FoodItemEntity) {
        viewModelScope.launch {
            repository.saveFoodToPantry(item)
            _statusBanner.value = "Saved ${item.name}"
        }
    }

    fun deleteFood(item: FoodItemEntity) {
        viewModelScope.launch {
            repository.deleteFood(item)
        }
    }

    fun saveRecipe(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>) {
        viewModelScope.launch {
            repository.saveRecipe(recipe, ingredients)
            _statusBanner.value = "Saved recipe ${recipe.name}"
        }
    }

    fun deleteRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            repository.deleteRecipe(recipe)
        }
    }

    fun logRecipeServings(recipeWith: RecipeWithIngredients, servings: Double, mealSlot: MealSlot, at: LogMoment? = null) {
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val baseServings = recipeWith.recipe.servings.coerceAtLeast(0.1)
            val ratio = servings / baseServings
            suspend fun amount(key: String): Double? = repository.recipeAmount(recipeWith, key)?.times(ratio)
            repository.insertDirectLog(
                NutrientKnowledge.withAmounts(FoodLogEntity(
                    dateIso = moment.dateIso,
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = "${recipeWith.recipe.name} (${String.format("%.1f", servings)} srv)",
                    grams = recipeWith.totalGrams * ratio,
                    kcal = recipeWith.totalKcal * ratio,
                    protein = recipeWith.totalProtein * ratio,
                    carbs = recipeWith.totalCarbs * ratio,
                    fat = recipeWith.totalFat * ratio,
                    fiber = recipeWith.totalFiber * ratio,
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = "RECIPE",
                    unit = MeasurementUnit.inferFromLabelOrName(name = recipeWith.recipe.name),
                    servingSizeGrams = (recipeWith.totalGrams / baseServings).coerceAtLeast(1.0)
                ),
                    sugars = amount(NutrientKnowledge.SUGARS),
                    saturatedFat = amount(NutrientKnowledge.SATURATED_FAT),
                    sodiumMg = amount(NutrientKnowledge.SODIUM)
                )
            )
            _statusBanner.value = "Logged ${recipeWith.recipe.name}${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun saveDailyGoal(goal: DailyGoalEntity) {
        viewModelScope.launch {
            repository.saveDailyGoal(goal)
            _statusBanner.value = "Updated daily goals"
        }
    }

    fun updateVisionProviders(configs: List<ProviderConfig>) {
        val reindexed = configs.mapIndexed { idx, cfg -> cfg.copy(priority = idx) }
        _visionProviders.value = reindexed
        repository.saveVisionProviders(reindexed)
    }

    fun importOfflineBundle(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.importOfflineBundle(uri)
            }.onSuccess { result ->
                _statusBanner.value = "Imported ${result.importedCount} foods (${result.skippedVerifiedCount} verified kept)"
            }.onFailure { err ->
                _statusBanner.value = "Import failed: ${err.message}"
            }
        }
    }

    fun importBitePalCsv(uri: Uri) = importBitePalCsvs(listOf(uri))

    fun importBitePalCsvs(uris: List<Uri>) {
        if (_bitePalImportBusy.value || uris.isEmpty()) return
        viewModelScope.launch {
            _bitePalImportBusy.value = true
            runCatching {
                repository.importBitePalCsvs(uris)
            }.onSuccess { result ->
                _mascotName.value = repository.loadMascotName()
                _plannerExcludedIngredients.value = repository.loadPlannerExcludedIngredients()
                val parts = mutableListOf<String>()
                if (result.importedLogs > 0) parts += "${result.importedLogs} meals"
                if (result.addedPantryFoods > 0) parts += "${result.addedPantryFoods} pantry items"
                if (result.importedWeights > 0) parts += "${result.importedWeights} weights"
                if (result.importedProfile != null) parts += "profile applied"
                if (result.importedWorkouts > 0) parts += "${result.importedWorkouts} workouts"
                if (result.skippedDuplicates > 0) parts += "${result.skippedDuplicates} duplicates skipped"
                val summary = if (parts.isNotEmpty()) parts.joinToString(", ") else "processed ${result.detectedSchemas.size} file(s) (0 new rows)"
                _statusBanner.value = "External import: $summary"
            }.onFailure { err ->
                _statusBanner.value = "External import failed: ${err.message}"
            }
            _bitePalImportBusy.value = false
        }
    }

    fun hasReadyVisionProvider(): Boolean = _visionProviders.value.any { it.isReady() }

    fun checkForUpdates(manual: Boolean = true) {
        if (_updateCheckBusy.value) return
        viewModelScope.launch {
            _updateCheckBusy.value = true
            if (manual) {
                _updateStatusText.value = "Checking for updates…"
            }
            when (val res = updateChecker.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _availableUpdate.value = res.info
                    _updateStatusText.value = "Update available: v${res.info.version}"
                    val skipped = updateChecker.getSkippedVersion()
                    if (manual || res.info.version != skipped) {
                        _showUpdateDialog.value = true
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _availableUpdate.value = null
                    _updateStatusText.value = "Up to date (v${res.currentVersion})"
                    if (manual) {
                        _statusBanner.value = "You're on the latest version (v${res.currentVersion})"
                    }
                }
                is UpdateCheckResult.Failed -> {
                    _updateStatusText.value = if (manual) {
                        "Update check unavailable (offline or unreachable)"
                    } else {
                        "Installed: v${BuildConfig.VERSION_NAME}"
                    }
                    if (manual) {
                        _statusBanner.value = "Could not check for updates (${res.message})"
                    }
                }
            }
            _updateCheckBusy.value = false
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun skipAvailableUpdate() {
        val version = _availableUpdate.value?.version
        if (!version.isNullOrBlank()) {
            updateChecker.setSkippedVersion(version)
        }
        _showUpdateDialog.value = false
        _statusBanner.value = if (version != null) "Skipped v$version update prompt" else null
    }

    fun shiftCalendarMonth(months: Long) {
        _calendarMonth.value = _calendarMonth.value.plusMonths(months)
    }

    fun setCalendarMonth(ym: YearMonth) {
        _calendarMonth.value = ym
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            val date = _selectedDate.value
            val dateIso = date.toString()
            val updated = repository.addWaterMl(dateIso, deltaMl)
            _statusBanner.value = "Hydration updated: $updated ml"
            if (deltaMl > 0 && date == LocalDate.now()) {
                val goal = repository.getDailyGoalSnapshot()
                if (updated >= goal.waterTargetMl && repository.getLastCelebratedDate("hydration") != dateIso) {
                    repository.setLastCelebratedDate("hydration", dateIso)
                    _pendingCelebration.value = MascotCelebrationEvent(
                        kind = MascotMomentKind.HYDRATION_GOAL,
                        streakStats = repository.getStreakStatsSnapshot(),
                        detailMetric = "$updated / ${goal.waterTargetMl} ml"
                    )
                }
            }
        }
    }

    fun startFast(targetHours: Int) {
        viewModelScope.launch {
            repository.startFast(targetHours)
            _statusBanner.value = "Started ${targetHours}h fasting timer"
        }
    }

    fun endActiveFast() {
        viewModelScope.launch {
            val ended = repository.endActiveFast() ?: return@launch
            _statusBanner.value = "Completed fasting session"
            val endMs = ended.endEpochMs ?: System.currentTimeMillis()
            val elapsedMs = (endMs - ended.startEpochMs).coerceAtLeast(0L)
            if (elapsedMs >= ended.targetHours * 3_600_000L) {
                val hoursStr = String.format("%.1f", elapsedMs / 3_600_000.0)
                _pendingCelebration.value = MascotCelebrationEvent(
                    kind = MascotMomentKind.FASTING_COMPLETE,
                    streakStats = repository.getStreakStatsSnapshot(),
                    detailMetric = "${hoursStr}h / ${ended.targetHours}h"
                )
            }
        }
    }

    fun saveWeight(weightKg: Double, note: String = "") {
        if (weightKg <= 0.0) return
        viewModelScope.launch {
            repository.saveWeightEntry(_selectedDate.value.toString(), weightKg, note)
            _statusBanner.value = "Logged weight: ${String.format("%.1f", weightKg)} kg"
        }
    }

    fun deleteWeight(entry: WeightEntryEntity) {
        viewModelScope.launch {
            repository.deleteWeightEntry(entry)
        }
    }

    fun selectOutfit(outfit: CompanionOutfit) {
        _selectedOutfit.value = outfit
        repository.saveSelectedOutfit(outfit)
    }

    fun setTimeFormat(format: TimeFormatPref) {
        _timeFormat.value = format
        repository.saveTimeFormat(format)
    }

    fun moveLogsToMealSlot(logs: List<FoodLogEntity>, mealSlot: MealSlot) {
        if (logs.isEmpty()) return
        viewModelScope.launch {
            repository.moveLogsToMealSlot(logs, mealSlot.name)
            val isIt = _appLanguage.value.isItalianResolved()
            val what = if (logs.size == 1) logs.first().name else "${logs.size} items"
            _statusBanner.value = if (isIt) "Spostato $what in ${mealSlot.label}" else "Moved $what to ${mealSlot.label}"
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        _appLanguage.value = language
        repository.saveAppLanguage(language)
    }

    fun updateReminderSettings(settings: ReminderSettings) {
        _reminderSettings.value = settings
        repository.saveReminderSettings(settings)
        _statusBanner.value = "Updated local notification reminders"
    }

    fun saveLogsAsPreset(name: String, slot: MealSlot, slotLogs: List<FoodLogEntity>) {
        if (slotLogs.isEmpty()) return
        viewModelScope.launch {
            val items = slotLogs.map { log ->
                MealPresetItemEntity(
                    foodItemId = log.foodItemId,
                    name = log.name,
                    grams = log.grams,
                    kcal = log.kcal,
                    protein = log.protein,
                    carbs = log.carbs,
                    fat = log.fat,
                    fiber = log.fiber,
                    sugars = log.sugars,
                    saturatedFat = log.saturatedFat,
                    salt = log.salt,
                    sodiumMg = log.sodiumMg,
                    extraNutrientsJson = log.extraNutrientsJson
                )
            }
            repository.saveMealPreset(name, slot.name, items)
            _statusBanner.value = "Saved favorite preset: ${name.trim()}"
        }
    }

    fun saveFoodsAsPreset(name: String, slot: MealSlot, foods: List<FoodItemEntity>) {
        if (foods.isEmpty()) return
        viewModelScope.launch {
            val items = foods.map { f ->
                val g = f.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                val factor = g / 100.0
                MealPresetItemEntity(
                    foodItemId = f.id.takeIf { it > 0L },
                    name = if (f.brand.isNotBlank()) "${f.name} (${f.brand})" else f.name,
                    grams = g,
                    kcal = f.kcalPer100g * factor,
                    protein = f.proteinPer100g * factor,
                    carbs = f.carbsPer100g * factor,
                    fat = f.fatPer100g * factor,
                    fiber = f.fiberPer100g * factor,
                    sugars = f.sugarsPer100g * factor,
                    saturatedFat = f.saturatedFatPer100g * factor,
                    salt = f.saltPer100g * factor,
                    sodiumMg = f.sodiumMgPer100g * factor,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                        NutrientCatalog.scaleNutrientMap(NutrientCatalog.decodeNutrientMap(f.extraNutrientsJson), factor)
                    )
                )
            }
            repository.saveMealPreset(name, slot.name, items)
            _statusBanner.value = "Saved favorite tray: ${name.trim()}"
        }
    }

    fun deleteMealPreset(preset: MealPresetEntity) {
        viewModelScope.launch {
            repository.deleteMealPreset(preset)
        }
    }

    fun logMealPreset(preset: MealPresetWithItems, slot: MealSlot, at: LogMoment? = null) {
        viewModelScope.launch {
            val moment = momentFor(at, slot)
            val count = repository.logMealPreset(moment.dateIso, slot.name, preset, moment.epochMs())
            if (count > 0) {
                _statusBanner.value = "Logged ${preset.preset.name} ($count items) to ${slot.label}${loggedDaySuffix(moment)}"
                checkMealCelebrationsIfToday(moment.date)
            }
        }
    }

    fun copyLogsTo(
        logs: List<FoodLogEntity>,
        groupTitle: String?,
        slot: MealSlot,
        at: LogMoment,
        wholeMeal: Boolean = false,
        scale: Double = 1.0
    ) {
        if (logs.isEmpty()) return
        val safeScale = scale.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        viewModelScope.launch {
            repository.copyLogsTo(logs, at.dateIso, slot.name, at.epochMs(), groupTitle, wholeMeal, safeScale)
            val isIt = _appLanguage.value.isItalianResolved()
            val strings = if (isIt) com.aftab234.yakitate.ui.i18n.ItalianStrings else com.aftab234.yakitate.ui.i18n.EnglishStrings
            val what = when {
                logs.size == 1 -> logs.first().name
                wholeMeal || groupTitle == null -> if (isIt) "${logs.size} alimenti" else "${logs.size} items"
                else -> groupTitle
            }
            val scaleSuffix = if (kotlin.math.abs(safeScale - 1.0) > 0.005) {
                " (${PortionFractionParser.format(safeScale)}×)"
            } else {
                ""
            }
            val day = com.aftab234.yakitate.ui.components.formatLogDateLabel(
                at.date, isIt, if (isIt) java.util.Locale.ITALIAN else java.util.Locale.ENGLISH
            )
            val slotName = slot.localizedLabel(strings)
            _statusBanner.value = if (isIt) {
                "Copiato $what$scaleSuffix: $day · $slotName"
            } else {
                "Copied $what$scaleSuffix to $day · $slotName"
            }
            checkMealCelebrationsIfToday(at.date)
        }
    }

    fun logPlannedMeal(planned: PlannedMeal, targetSlot: MealSlot = planned.slot, at: LogMoment? = null) {
        if (planned.items.isEmpty()) return
        viewModelScope.launch {
            val moment = momentFor(at, targetSlot)
            val dateIso = moment.dateIso
            planned.items.forEach { p ->
                repository.logFood(
                    dateIso = dateIso,
                    mealSlot = targetSlot.name,
                    food = p.food,
                    grams = p.grams,
                    origin = "MEAL_PLANNER",
                    loggedAtEpochMs = moment.epochMs()
                )
            }
            _statusBanner.value = "Logged planned ${targetSlot.label} (${planned.items.size} items)${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun exportPdfReportToUri(context: Context, uri: Uri, daysWindow: Int, isItalian: Boolean) {
        if (_exportBusy.value) return
        viewModelScope.launch {
            _exportBusy.value = true
            runCatching {
                repository.exportTrendsPdfReport(context, uri, daysWindow, isItalian)
            }.onSuccess { ok ->
                _statusBanner.value = if (ok) {
                    "Exported ${daysWindow}-day nutrition PDF report"
                } else {
                    "Could not write PDF report"
                }
            }.onFailure { err ->
                _statusBanner.value = "PDF export failed: ${err.message}"
            }
            _exportBusy.value = false
        }
    }

    fun logMensaTray(items: List<FoodItemEntity>, mealSlot: MealSlot, at: LogMoment? = null) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val dateIso = moment.dateIso
            items.forEach { food ->
                val grams = food.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                repository.logFood(
                    dateIso = dateIso,
                    mealSlot = mealSlot.name,
                    food = food,
                    grams = grams,
                    origin = "MENSA_TRAY",
                    loggedAtEpochMs = moment.epochMs()
                )
            }
            _statusBanner.value = "Logged Mensa tray (${items.size} items) to ${mealSlot.label}${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun logPreviousFood(match: PreviousFoodMatch, grams: Double, mealSlot: MealSlot, at: LogMoment? = null) {
        val g = grams.coerceAtLeast(1.0)
        val factor = g / 100.0
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            repository.insertDirectLog(
                NutrientKnowledge.withAmounts(FoodLogEntity(
                    dateIso = moment.dateIso,
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = match.name,
                    grams = g,
                    kcal = match.kcalPer100g * factor,
                    protein = match.proteinPer100g * factor,
                    carbs = match.carbsPer100g * factor,
                    fat = match.fatPer100g * factor,
                    fiber = match.fiberPer100g * factor,
                    extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                        NutrientCatalog.scaleNutrientMap(match.extrasPer100g, factor)
                    ),
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = "PREVIOUS_REUSE",
                    unit = MeasurementUnit.inferFromLabelOrName(name = match.name, mealSlot = mealSlot.name),
                    servingSizeGrams = match.typicalGrams.takeIf { it > 0.0 } ?: g
                ),
                    sugars = match.sugarsPer100g?.times(factor),
                    saturatedFat = match.saturatedFatPer100g?.times(factor),
                    sodiumMg = match.knownSodiumMgPer100g?.times(factor)
                )
            )
            _statusBanner.value = "Reused ${match.name} (${g.toInt()} g) in ${mealSlot.label}${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    suspend fun extrapolateMissingWithAi(
        foodName: String,
        current: MajorNutrientsPer100g,
        missingKeys: Set<MajorNutrientKey>
    ): Result<ExtrapolationProposal> =
        repository.extrapolateMissingWithAi(foodName, current, missingKeys)

    suspend fun guessMensaTrayWithAi(jpegBytes: ByteArray): Result<MensaTrayGuess> =
        repository.guessMensaTrayFromJpeg(jpegBytes, mensaFoods.value)

    suspend fun guessMensaTrayFromDescriptionWithAi(description: String): Result<MensaTrayGuess> =
        repository.guessMensaTrayFromDescription(description, mensaFoods.value)

    suspend fun runSkillAssistant(
        systemInstructions: String,
        userPrompt: String,
        jpegBytes: ByteArray?
    ): Result<SkillAssistantReply> {
        val prompt = if (_wellnessSettings.value.shareDayWithSkills) {
            val today = LocalDate.now().toString()
            val day = DayContext.describe(
                state = wellness.value,
                logs = repository.getLogsForDateSnapshot(today),
                waterMl = repository.getWaterForDateSnapshot(today),
                kcalTarget = wellness.value.applyLimitsToGoal(repository.getDailyGoalSnapshot()).kcalTarget,
                now = java.time.LocalDateTime.now()
            )
            "$userPrompt\n\n$day".trim()
        } else {
            userPrompt
        }
        return repository.runSkillAssistant(systemInstructions, prompt, jpegBytes)
    }

    /** Calls the configured AI provider for a next-meal suggestion without double-appending DayContext. */
    suspend fun runNextMealSuggestionWithAi(
        systemInstructions: String,
        userPrompt: String
    ): Result<SkillAssistantReply> =
        repository.runSkillAssistant(systemInstructions, userPrompt, null)

    /** Reads a plugin file and holds it for the user to look over: nothing changes until [confirmPluginImport]. */
    fun importAiSkillMarkdown(rawText: String, fileName: String) {
        val cleanFallback = fileName.substringBeforeLast('.').ifBlank { "Custom Skill" }
        val skill = AiSkillParser.parseMarkdown(rawText, fallbackName = cleanFallback)
        // A file counts as the user's own even if it was copied from the list, so its numbers rank first.
        _pendingPluginImport.value = if (skill.isFromList) skill.copy(id = "file-${skill.id}", catalogId = "") else skill
    }

    fun cancelPluginImport() {
        _pendingPluginImport.value = null
    }

    fun confirmPluginImport() {
        val skill = _pendingPluginImport.value ?: return
        _pendingPluginImport.value = null
        val replaced = _aiSkills.value.filter { !it.isFromList && it.name.equals(skill.name, ignoreCase = true) }.map { it.id }.toSet()
        saveSkills(
            skills = _aiSkills.value.filterNot { it.id in replaced } + skill,
            active = _activeSkillIds.value - replaced + skill.id
        )
        _statusBanner.value = if (isItalianUi()) "Plugin importato e attivo: ${skill.name}" else "Imported and switched on: ${skill.name}"
    }

    /** Installs or updates a plugin from the app's list and switches it on. */
    fun installPlugin(plugin: AiSkillPlugin) {
        val current = _aiSkills.value
        val known = current.any { it.id == plugin.id }
        saveSkills(
            skills = if (known) current.map { if (it.id == plugin.id) plugin else it } else current + plugin,
            active = if (known) _activeSkillIds.value else _activeSkillIds.value + plugin.id
        )
        val title = plugin.title(isItalianUi())
        _statusBanner.value = when {
            known -> if (isItalianUi()) "Plugin aggiornato: $title" else "Updated plugin: $title"
            else -> if (isItalianUi()) "Plugin installato e attivo: $title" else "Installed and switched on: $title"
        }
    }

    fun setSkillActive(id: String, active: Boolean) {
        saveSkills(_aiSkills.value, if (active) _activeSkillIds.value + id else _activeSkillIds.value - id)
    }

    fun deleteAiSkill(id: String) {
        saveSkills(_aiSkills.value.filterNot { it.id == id }, _activeSkillIds.value - id)
    }

    private fun saveSkills(skills: List<AiSkillPlugin>, active: Set<String>) {
        _aiSkills.value = skills
        _activeSkillIds.value = active
        repository.saveAiSkills(skills)
        repository.saveActiveSkillIds(active)
        rescheduleReminders()
    }

    fun checkForNewPlugins() {
        if (_pluginListBusy.value) return
        viewModelScope.launch {
            _pluginListBusy.value = true
            val before = _pluginCatalog.value.associate { it.catalogId to it.version }
            val isIt = isItalianUi()
            _statusBanner.value = pluginListClient.fetch().fold(
                onSuccess = { raw ->
                    if (raw != null) {
                        repository.savePublishedPlugins(raw)
                        _pluginCatalog.value = repository.loadPluginCatalog()
                    }
                    val fresh = _pluginCatalog.value.count { it.version > (before[it.catalogId] ?: 0) }
                    when {
                        fresh == 0 -> if (isIt) "Nessun plugin nuovo" else "No new plugins"
                        isIt -> "$fresh plugin nuovi o aggiornati"
                        else -> "$fresh new or updated plugin(s)"
                    }
                },
                onFailure = { if (isIt) "Impossibile controllare i plugin: ${it.message}" else "Couldn't check for plugins: ${it.message}" }
            )
            _pluginListBusy.value = false
        }
    }

    fun updateWellness(change: (WellnessSettings) -> WellnessSettings) {
        val before = _wellnessSettings.value
        val after = change(before)
        if (after == before) return
        _wellnessSettings.value = after
        repository.saveWellnessSettings(after)
        if (after.mealSchedule != before.mealSchedule) _selectedMealSlot.value = defaultMealSlot()
        if (after.reminders != before.reminders || after.mutedPluginReminders != before.mutedPluginReminders) rescheduleReminders()
    }

    private fun rescheduleReminders() {
        val state = WellnessState.build(_wellnessSettings.value, _aiSkills.value, _activeSkillIds.value, kcalTarget = 0, weightKg = null)
        repository.scheduleCustomReminders(state.reminders)
    }

    /** Saves what a food contains, as corrected by the user. */
    fun setFoodTags(food: FoodItemEntity, tags: String) {
        if (food.id <= 0L) return
        viewModelScope.launch { repository.setFoodTags(food, tags) }
    }

    private fun isItalianUi(): Boolean = _appLanguage.value.isItalianResolved()

    fun saveExternalAiUrl(url: String) {
        val clean = url.trim()
        _externalAiUrl.value = clean
        repository.saveExternalAiUrl(clean)
        _statusBanner.value = if (clean.isNotEmpty()) "Saved AI Skill shortcut URL" else "Cleared AI Skill URL"
    }

    fun logCoffeeDrink(drink: CoffeeDrinkSpec, sugarLevel: SugarLevel, caffeineOnly: Boolean, at: LogMoment? = null) {
        viewModelScope.launch {
            val moment = momentFor(at, MealSlot.BEVERAGES)
            val dateIso = moment.dateIso
            val extraJson = NutrientCatalog.encodeNutrientMap(
                NutrientKnowledge.withKnownZeros(
                    mapOf("caffeine_mg" to drink.caffeineMg),
                    // The drink itself is logged elsewhere, so this entry really adds nothing but caffeine.
                    if (caffeineOnly) NutrientKnowledge.ambiguousZeroKeys.toSet() else emptySet()
                )
            )
            val displayName = if (caffeineOnly) {
                "${drink.name} (caffeine only)"
            } else if (sugarLevel == SugarLevel.NONE) {
                drink.name
            } else {
                "${drink.name} • ${sugarLevel.localizedLabel(_appLanguage.value.isItalianResolved())}"
            }
            repository.insertDirectLog(
                FoodLogEntity(
                    dateIso = dateIso,
                    mealSlot = MealSlot.BEVERAGES.name,
                    foodItemId = null,
                    name = displayName,
                    grams = drink.servingMl,
                    kcal = if (caffeineOnly) 0.0 else drink.kcalWithSugar(sugarLevel),
                    protein = if (caffeineOnly) 0.0 else drink.protein,
                    carbs = if (caffeineOnly) 0.0 else drink.carbs + sugarLevel.carbsAdded,
                    fat = if (caffeineOnly) 0.0 else drink.fat,
                    sugars = if (caffeineOnly) 0.0 else drink.sugars + sugarLevel.sugarsAdded,
                    saturatedFat = if (caffeineOnly) 0.0 else drink.saturatedFat,
                    sodiumMg = if (caffeineOnly) 0.0 else drink.sodiumMg,
                    salt = if (caffeineOnly) 0.0 else NutrientCatalog.sodiumMgToSaltGrams(drink.sodiumMg),
                    extraNutrientsJson = extraJson,
                    loggedAtEpochMs = moment.epochMs(),
                    entryOrigin = "COFFEE:${drink.category.id}",
                    unit = MeasurementUnit.ML,
                    servingSizeGrams = drink.servingMl
                )
            )
            _statusBanner.value = "Logged ${drink.name} (${drink.caffeineMg.toInt()} mg caf)${loggedDaySuffix(moment)}"
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun logStructuredMealDishes(
        dishes: List<ParsedDishLine>,
        mealSlot: MealSlot,
        asMensaTray: Boolean,
        at: LogMoment? = null,
        groupTitle: String? = null
    ) {
        if (dishes.isEmpty()) return
        viewModelScope.launch {
            val moment = momentFor(at, mealSlot)
            val dateIso = moment.dateIso
            val origin = if (asMensaTray) "MENSA_TRAY" else "AI_SKILL_IMPORT"
            val groupId = if (dishes.size > 1 && !groupTitle.isNullOrBlank()) {
                "grp_${java.util.UUID.randomUUID().toString().take(8)}"
            } else {
                null
            }
            val effectiveGroupTitle = if (groupId != null) groupTitle?.trim()?.takeIf { it.isNotBlank() } else null
            dishes.forEach { dish ->
                val extras = if (dish.caffeineMg != null && dish.caffeineMg > 0.0) {
                    NutrientCatalog.encodeNutrientMap(mapOf("caffeine_mg" to dish.caffeineMg))
                } else {
                    "{}"
                }
                repository.insertDirectLog(
                    NutrientKnowledge.withAmounts(FoodLogEntity(
                        dateIso = dateIso,
                        mealSlot = mealSlot.name,
                        foodItemId = null,
                        name = dish.name,
                        grams = dish.grams,
                        kcal = dish.kcal,
                        protein = dish.protein,
                        carbs = dish.carbs,
                        fat = dish.fat,
                        fiber = dish.fiber,
                        extraNutrientsJson = extras,
                        loggedAtEpochMs = moment.epochMs(),
                        entryOrigin = origin,
                        mealGroupId = groupId,
                        mealGroupTitle = effectiveGroupTitle,
                        unit = dish.unit,
                        servingSizeGrams = dish.grams
                    ),
                        sugars = dish.sugars,
                        saturatedFat = dish.saturatedFat,
                        sodiumMg = dish.sodiumMg.takeIf { it > 0.0 }
                    )
                )
            }
            _statusBanner.value = "Logged ${dishes.size} dish(es) to ${mealSlot.label}${loggedDaySuffix(moment)}" +
                if (asMensaTray) "" else halfwayTip(moment)
            checkMealCelebrationsIfToday(moment.date)
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        if (_exportBusy.value) return
        viewModelScope.launch {
            _exportBusy.value = true
            runCatching {
                repository.exportMealHistoryCsv(context, uri)
            }.onSuccess { count ->
                _statusBanner.value = "Exported $count meal log(s) to CSV"
            }.onFailure { err ->
                _statusBanner.value = "CSV export failed: ${err.message}"
            }
            _exportBusy.value = false
        }
    }

    fun exportJsonBackupToUri(context: Context, uri: Uri, includePlugins: Boolean) {
        if (_exportBusy.value) return
        viewModelScope.launch {
            _exportBusy.value = true
            runCatching {
                repository.exportFullBackupJson(context, uri, includePlugins)
            }.onSuccess { count ->
                _statusBanner.value = "Exported full backup ($count logs)"
            }.onFailure { err ->
                _statusBanner.value = "Backup export failed: ${err.message}"
            }
            _exportBusy.value = false
        }
    }

    fun restoreJsonBackupFromUri(context: Context, uri: Uri) {
        if (_restoreBusy.value) return
        viewModelScope.launch {
            _restoreBusy.value = true
            runCatching {
                repository.restoreFullBackupJson(context, uri)
            }.onSuccess { res ->
                _aiSkills.value = repository.loadAiSkills()
                _activeSkillIds.value = repository.loadActiveSkillIds(_aiSkills.value)
                _wellnessSettings.value = repository.loadWellnessSettings()
                rescheduleReminders()
                _statusBanner.value = "Restored ${res.restoredLogs} meal(s), ${res.restoredWorkouts} workout(s), ${res.restoredWeights} weight(s)" +
                    if (res.restoredPlugins > 0) ", ${res.restoredPlugins} plugin(s), switched off until you turn them on" else ""
            }.onFailure { err ->
                _statusBanner.value = "Backup restore failed: ${err.message}"
            }
            _restoreBusy.value = false
        }
    }

    fun healthConnectPermissions(): Set<String> = repository.healthConnectPermissions()

    fun buildHealthConnectManageIntent(): android.content.Intent? =
        repository.buildHealthConnectManageIntent()

    fun refreshHealthConnectStatus(syncIfConnected: Boolean = false) {
        viewModelScope.launch {
            val availability = repository.checkHealthConnectAvailability()
            _hcAvailability.value = availability
            val connected = if (availability == HealthConnectAvailability.AVAILABLE) {
                repository.isHealthConnectConnected()
            } else {
                false
            }
            _hcConnected.value = connected
            if (connected) {
                if (syncIfConnected) {
                    val summary = repository.syncHealthConnect(
                        selectedDate = _selectedDate.value,
                        isItalian = _appLanguage.value.isItalianResolved()
                    )
                    _hcDailyActivity.value = summary.activity
                } else {
                    _hcDailyActivity.value = repository.readHealthConnectDailySnapshot(_selectedDate.value)
                }
            }
        }
    }

    fun syncHealthConnect(showBanner: Boolean = true) {
        if (_hcSyncBusy.value) return
        viewModelScope.launch {
            _hcSyncBusy.value = true
            runCatching {
                repository.syncHealthConnect(
                    selectedDate = _selectedDate.value,
                    isItalian = _appLanguage.value.isItalianResolved()
                )
            }.onSuccess { res ->
                _hcAvailability.value = res.availability
                _hcConnected.value = res.connected
                _hcDailyActivity.value = res.activity
                if (showBanner) {
                    _statusBanner.value = if (res.connected) {
                        "Health Connect synced: ${res.activity.steps} steps, ${res.syncedWorkouts} workout(s)"
                    } else {
                        "Grant Health Connect permissions in Settings to sync"
                    }
                }
            }.onFailure { err ->
                if (showBanner) _statusBanner.value = "Health Connect sync error: ${err.message}"
            }
            _hcSyncBusy.value = false
        }
    }

    fun setHcWriteEnabled(enabled: Boolean) {
        _hcWriteEnabled.value = enabled
        repository.saveHcWriteEnabled(enabled)
    }

    fun setEatBackExerciseKcal(enabled: Boolean) {
        _eatBackExerciseKcal.value = enabled
        repository.saveEatBackExerciseKcal(enabled)
    }

    fun logManualWorkout(
        workoutType: String,
        durationMinutes: Double,
        caloriesBurned: Double,
        steps: Int = 0,
        distanceKm: Double = 0.0
    ) {
        viewModelScope.launch {
            repository.saveManualWorkout(
                dateIso = _selectedDate.value.toString(),
                workoutType = workoutType,
                durationMinutes = durationMinutes,
                caloriesBurned = caloriesBurned,
                steps = steps,
                distanceKm = distanceKm
            )
            _statusBanner.value = "Logged workout: $workoutType (${caloriesBurned.toInt()} kcal)"
        }
    }

    fun deleteWorkout(entry: WorkoutLogEntity) {
        viewModelScope.launch {
            repository.deleteWorkout(entry)
        }
    }

    suspend fun parseNaturalMeal(sentence: String): List<ParsedMealClause> =
        repository.parseNaturalMealSentence(sentence)

    fun logParsedMealClauses(clauses: List<ParsedMealClause>, slot: MealSlot, at: LogMoment? = null) {
        viewModelScope.launch {
            val moment = momentFor(at, slot)
            val dateIso = moment.dateIso
            var loggedCount = 0
            clauses.forEach { clause ->
                val food = clause.matchedFood ?: return@forEach
                val grams = clause.estimatedGrams.coerceAtLeast(1.0)
                repository.logFood(
                    dateIso = dateIso,
                    mealSlot = slot.name,
                    food = food,
                    grams = grams,
                    origin = "VOICE_TEXT",
                    loggedAtEpochMs = moment.epochMs()
                )
                loggedCount++
            }
            if (loggedCount > 0) {
                _statusBanner.value = "Logged $loggedCount item(s) to ${slot.label}${loggedDaySuffix(moment)}"
                checkMealCelebrationsIfToday(moment.date)
            } else {
                _statusBanner.value = "No matching foods found in pantry for that sentence"
            }
        }
    }

    fun completeMascotVoiceOnboarding(enableVoice: Boolean) {
        _mascotVoiceEnabled.value = enableVoice
        repository.saveMascotVoiceEnabled(enableVoice)
        repository.markMascotVoicePromptAnswered()
        _showMascotVoicePrompt.value = false
    }

    fun setMascotVoiceEnabled(enabled: Boolean) {
        _mascotVoiceEnabled.value = enabled
        repository.saveMascotVoiceEnabled(enabled)
    }

    fun dismissCelebration() {
        _pendingCelebration.value = null
    }

    fun setPlannerIncludeIndian(include: Boolean) {
        _plannerIncludeIndian.value = include
        repository.savePlannerIncludeIndian(include)
    }

    fun setMascotName(name: String) {
        val clean = name.trim().ifBlank { "Yakitate" }
        _mascotName.value = clean
        repository.saveMascotName(clean)
    }

    fun saveUsdaApiKey(key: String) {
        val clean = key.trim()
        _usdaApiKey.value = clean
        repository.saveUsdaApiKey(clean)
        _statusBanner.value = if (_appLanguage.value.isItalianResolved()) {
            if (clean.isBlank()) "Chiave USDA rimossa (userà DEMO_KEY)" else "Chiave USDA salvata"
        } else {
            if (clean.isBlank()) "USDA key cleared (will use DEMO_KEY)" else "USDA API key saved"
        }
    }

    fun searchOnlineFoods(query: String, source: OnlineFoodSource) {
        val clean = query.trim()
        if (clean.length < 2) {
            _onlineSearchResults.value = emptyList()
            _onlineSearchError.value = null
            return
        }
        viewModelScope.launch {
            _onlineSearchBusy.value = true
            _onlineSearchError.value = null
            repository.searchOnlineFoods(clean, source)
                .onSuccess { list ->
                    _onlineSearchResults.value = list
                    if (list.isEmpty()) {
                        _onlineSearchError.value = if (_appLanguage.value.isItalianResolved()) {
                            "Nessun risultato online trovato per \"$clean\" su ${source.labelIt}."
                        } else {
                            "No online results found for \"$clean\" on ${source.labelEn}."
                        }
                    }
                }
                .onFailure { err ->
                    _onlineSearchResults.value = emptyList()
                    _onlineSearchError.value = err.message ?: if (_appLanguage.value.isItalianResolved()) {
                        "Ricerca online non riuscita."
                    } else {
                        "Online search failed."
                    }
                }
            _onlineSearchBusy.value = false
        }
    }

    fun clearOnlineSearch() {
        _onlineSearchResults.value = emptyList()
        _onlineSearchError.value = null
        _onlineSearchBusy.value = false
    }

    suspend fun cacheOnlineFood(food: FoodItemEntity): FoodItemEntity =
        repository.cacheOnlineFood(food)

    fun setPlannerExcludedIngredients(rawCommaSeparated: String) {
        val parsed = rawCommaSeparated
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        _plannerExcludedIngredients.value = parsed
        repository.savePlannerExcludedIngredients(parsed)
    }

    private suspend fun checkMealCelebrationsIfToday(loggedDate: LocalDate = _selectedDate.value) {
        if (loggedDate != LocalDate.now()) return
        val todayIso = LocalDate.now().toString()
        val stats = repository.getStreakStatsSnapshot()
        val isIt = _appLanguage.value.isItalianResolved()

        if (repository.getLastCelebratedDate("streak") != todayIso && stats.currentStreak >= 1) {
            repository.setLastCelebratedDate("streak", todayIso)
            val unlocked = CompanionOutfit.entries.firstOrNull {
                it.requiredLoggedDays > 0 && it.requiredLoggedDays == stats.totalLoggedDays
            }
            val detail = when {
                stats.usedFreezeYesterday && isIt ->
                    "❄️ Un Congelamento Serie ha protetto la tua serie di ${stats.currentStreak} giorni!"
                stats.usedFreezeYesterday ->
                    "❄️ An Oven Rest Day protected your ${stats.currentStreak}-day streak!"
                isIt ->
                    "Serie attuale: ${stats.currentStreak}g • Record: ${stats.bestStreak}g"
                else ->
                    "Current streak: ${stats.currentStreak}d • Best: ${stats.bestStreak}d"
            }
            _pendingCelebration.value = MascotCelebrationEvent(
                kind = if (unlocked != null) MascotMomentKind.MILESTONE_UNLOCKED else MascotMomentKind.STREAK_KEPT,
                streakStats = stats,
                unlockedOutfit = unlocked,
                detailMetric = detail
            )
            return
        }

        if (repository.getLastCelebratedDate("goal") != todayIso) {
            val todayLogs = repository.getLogsForDateSnapshot(todayIso)
            val goal = repository.getDailyGoalSnapshot()
            val effectiveGoal = wellness.value.applyLimitsToGoal(goal)
            val waterMl = repository.getWaterForDateSnapshot(todayIso)
            val totalKcal = todayLogs.sumOf { it.kcal }
            val totalProtein = todayLogs.sumOf { it.protein }
            val totalFiber = todayLogs.sumOf { it.fiber }
            val totalSodiumMg = todayLogs.sumOf {
                if (it.sodiumMg > 0.0) it.sodiumMg else it.salt * 400.0
            }
            val status = BakeryCompanionEngine.evaluateDailyCompanion(
                totalKcal = totalKcal,
                totalProtein = totalProtein,
                totalFiber = totalFiber,
                totalSodiumMg = totalSodiumMg,
                waterMl = waterMl,
                goal = effectiveGoal,
                streak = stats,
                isItalian = isIt,
                sodiumLimitMg = wellness.value.limits["sodium_mg"]?.max ?: BakeryCompanionEngine.DEFAULT_SODIUM_LIMIT_MG,
                waterTrackingEnabled = _wellnessSettings.value.waterTrackingEnabled,
                calorieMinKcal = wellness.value.calorieMinKcal
            )
            if (status.balanceScore >= 85) {
                repository.setLastCelebratedDate("goal", todayIso)
                _pendingCelebration.value = MascotCelebrationEvent(
                    kind = MascotMomentKind.GOLDEN_CRUST_GOAL,
                    streakStats = stats,
                    detailMetric = if (_wellnessSettings.value.hideNumbers) {
                        status.badgeLabel
                    } else {
                        "${status.badgeLabel} • ${totalKcal.toInt()} / ${effectiveGoal.kcalTarget} kcal"
                    }
                )
            }
        }
    }

    suspend fun importRecipeUrl(url: String): Result<ImportedRecipeDraft> =
        repository.importRecipeFromUrl(url)

    suspend fun parsePastedRecipe(title: String, servings: Double, rawLines: String): ImportedRecipeDraft =
        repository.parseRecipeIngredientText(title, servings, rawLines)

    private fun defaultMealSlot(): MealSlot =
        _wellnessSettings.value.mealSchedule.slotForTime(java.time.LocalTime.now())

    class Factory(
        private val repository: FoodRepository,
        private val updateChecker: AppUpdateChecker = AppUpdateChecker()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return YakitateViewModel(repository, updateChecker) as T
        }
    }
}
