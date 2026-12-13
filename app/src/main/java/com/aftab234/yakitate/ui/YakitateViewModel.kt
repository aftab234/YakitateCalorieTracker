package com.aftab234.yakitate.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.remote.AppUpdateChecker
import com.aftab234.yakitate.data.remote.AppUpdateInfo
import com.aftab234.yakitate.data.remote.UpdateCheckResult
import com.aftab234.yakitate.data.repository.BarcodeLookupResult
import com.aftab234.yakitate.data.repository.FoodRepository
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.domain.ocr.NutritionLabelParser
import com.aftab234.yakitate.domain.ocr.ParsedNutritionLabel
import com.aftab234.yakitate.domain.ocr.TextElementBox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class ScanMode(val label: String) {
    BARCODE("Barcode"),
    LABEL_OCR("Label OCR"),
    PLATE_AI("Plate AI")
}

data class LabelVerificationContext(
    val parsed: ParsedNutritionLabel,
    val existingFood: FoodItemEntity? = null,
    val prefilledBarcode: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class YakitateViewModel(
    private val repository: FoodRepository,
    private val updateChecker: AppUpdateChecker = AppUpdateChecker()
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _selectedMealSlot = MutableStateFlow(defaultMealSlot())
    val selectedMealSlot: StateFlow<MealSlot> = _selectedMealSlot.asStateFlow()

    private val _scanMode = MutableStateFlow(ScanMode.BARCODE)
    val scanMode: StateFlow<ScanMode> = _scanMode.asStateFlow()

    private val _pendingBarcodeForOcr = MutableStateFlow<String?>(null)
    val pendingBarcodeForOcr: StateFlow<String?> = _pendingBarcodeForOcr.asStateFlow()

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

    private val _plateBusy = MutableStateFlow(false)
    val plateBusy: StateFlow<Boolean> = _plateBusy.asStateFlow()

    private val _plateResult = MutableStateFlow<PlateVisionResult?>(null)
    val plateResult: StateFlow<PlateVisionResult?> = _plateResult.asStateFlow()

    private val _plateError = MutableStateFlow<String?>(null)
    val plateError: StateFlow<String?> = _plateError.asStateFlow()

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

    init {
        checkForUpdates(manual = false)
    }

    val dailyLogs: StateFlow<List<FoodLogEntity>> = _selectedDate
        .flatMapLatest { date -> repository.observeLogsForDate(date.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dailyGoal: StateFlow<DailyGoalEntity> = repository.observeDailyGoal()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyGoalEntity())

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

    fun setDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun shiftDate(days: Long) {
        _selectedDate.value = _selectedDate.value.plusDays(days)
    }

    fun setScanMode(mode: ScanMode) {
        _scanMode.value = mode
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

    fun startLabelVerifyForExisting(food: FoodItemEntity) {
        _scannedFoodForLog.value = null
        _pendingBarcodeForOcr.value = food.barcode
        _labelVerification.value = LabelVerificationContext(
            parsed = ParsedNutritionLabel(
                kcalPer100g = food.kcalPer100g,
                proteinPer100g = food.proteinPer100g,
                carbsPer100g = food.carbsPer100g,
                fatPer100g = food.fatPer100g,
                fiberPer100g = food.fiberPer100g,
                servingSizeGrams = food.servingSizeGrams
            ),
            existingFood = food,
            prefilledBarcode = food.barcode
        )
        _scanMode.value = ScanMode.LABEL_OCR
    }

    fun switchToOcrForMissingBarcode(barcode: String) {
        _missingBarcodePrompt.value = null
        _pendingBarcodeForOcr.value = barcode
        _scanMode.value = ScanMode.LABEL_OCR
    }

    fun openBlankLabelVerify(barcode: String? = null) {
        _missingBarcodePrompt.value = null
        _labelVerification.value = LabelVerificationContext(
            parsed = ParsedNutritionLabel(),
            existingFood = null,
            prefilledBarcode = barcode ?: _pendingBarcodeForOcr.value
        )
    }

    fun processOcrBoxes(boxes: List<TextElementBox>, existingFoodToCompare: FoodItemEntity? = null) {
        val parsed = NutritionLabelParser.parse(boxes)
        val existing = existingFoodToCompare ?: _labelVerification.value?.existingFood
        val barcode = _pendingBarcodeForOcr.value ?: existing?.barcode
        _labelVerification.value = LabelVerificationContext(
            parsed = parsed,
            existingFood = existing,
            prefilledBarcode = barcode
        )
    }

    fun dismissLabelVerification() {
        _labelVerification.value = null
        _pendingBarcodeForOcr.value = null
    }

    fun saveVerifiedLabelAndOptionallyLog(
        food: FoodItemEntity,
        gramsToLog: Double?,
        mealSlot: MealSlot
    ) {
        viewModelScope.launch {
            val saved = repository.saveFoodToPantry(
                food.copy(
                    isVerifiedPantry = true,
                    source = "LABEL_OCR"
                )
            )
            if (gramsToLog != null && gramsToLog > 0.0) {
                repository.logFood(
                    dateIso = _selectedDate.value.toString(),
                    mealSlot = mealSlot.name,
                    food = saved,
                    grams = gramsToLog,
                    origin = "LABEL_OCR"
                )
                _statusBanner.value = "Verified & logged ${saved.name}"
            } else {
                _statusBanner.value = "Saved ${saved.name} to Verified Pantry"
            }
            _labelVerification.value = null
            _pendingBarcodeForOcr.value = null
        }
    }

    fun analyzePlatePhoto(jpegBytes: ByteArray) {
        _plateBusy.value = true
        _plateError.value = null
        viewModelScope.launch {
            val res = repository.analyzePlateJpeg(jpegBytes)
            res.onSuccess { result ->
                _plateResult.value = result
            }.onFailure { err ->
                _plateError.value = err.message ?: "Plate analysis failed"
            }
            _plateBusy.value = false
        }
    }

    fun dismissPlateDialogs() {
        _plateResult.value = null
        _plateError.value = null
    }

    fun logPlateItems(
        items: List<com.aftab234.yakitate.data.vision.PlateEstimateItem>,
        mealSlot: MealSlot
    ) {
        viewModelScope.launch {
            val dateIso = _selectedDate.value.toString()
            items.filter { it.estimatedGrams > 0.0 }.forEach { item ->
                repository.insertDirectLog(
                    FoodLogEntity(
                        dateIso = dateIso,
                        mealSlot = mealSlot.name,
                        foodItemId = null,
                        name = item.name,
                        grams = item.estimatedGrams,
                        kcal = item.totalKcal,
                        protein = item.totalProtein,
                        carbs = item.totalCarbs,
                        fat = item.totalFat,
                        entryOrigin = "PLATE_AI"
                    )
                )
            }
            _plateResult.value = null
            _statusBanner.value = "Logged ${items.size} plate item(s) to ${mealSlot.label}"
        }
    }

    fun logFood(food: FoodItemEntity, grams: Double, mealSlot: MealSlot, origin: String) {
        viewModelScope.launch {
            repository.logFood(
                dateIso = _selectedDate.value.toString(),
                mealSlot = mealSlot.name,
                food = food,
                grams = grams,
                origin = origin
            )
            _scannedFoodForLog.value = null
            _statusBanner.value = "Logged ${food.name} (${grams.toInt()} g)"
        }
    }

    fun quickAddDirect(
        name: String,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
        grams: Double,
        mealSlot: MealSlot
    ) {
        viewModelScope.launch {
            repository.insertDirectLog(
                FoodLogEntity(
                    dateIso = _selectedDate.value.toString(),
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = name,
                    grams = grams,
                    kcal = kcal,
                    protein = protein,
                    carbs = carbs,
                    fat = fat,
                    entryOrigin = "QUICK_ADD"
                )
            )
            _statusBanner.value = "Quick-added $name"
        }
    }

    fun updateLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repository.updateLog(log)
        }
    }

    fun deleteLog(log: FoodLogEntity) {
        viewModelScope.launch {
            repository.deleteLog(log)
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

    fun logRecipeServings(recipeWith: RecipeWithIngredients, servings: Double, mealSlot: MealSlot) {
        viewModelScope.launch {
            val baseServings = recipeWith.recipe.servings.coerceAtLeast(0.1)
            val ratio = servings / baseServings
            repository.insertDirectLog(
                FoodLogEntity(
                    dateIso = _selectedDate.value.toString(),
                    mealSlot = mealSlot.name,
                    foodItemId = null,
                    name = "${recipeWith.recipe.name} (${String.format("%.1f", servings)} srv)",
                    grams = recipeWith.totalGrams * ratio,
                    kcal = recipeWith.totalKcal * ratio,
                    protein = recipeWith.totalProtein * ratio,
                    carbs = recipeWith.totalCarbs * ratio,
                    fat = recipeWith.totalFat * ratio,
                    fiber = recipeWith.totalFiber * ratio,
                    entryOrigin = "RECIPE"
                )
            )
            _statusBanner.value = "Logged ${recipeWith.recipe.name}"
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

    fun importBitePalCsv(uri: Uri) {
        if (_bitePalImportBusy.value) return
        viewModelScope.launch {
            _bitePalImportBusy.value = true
            runCatching {
                repository.importBitePalCsv(uri)
            }.onSuccess { result ->
                val parts = mutableListOf("${result.importedLogs} meals")
                if (result.addedPantryFoods > 0) parts += "${result.addedPantryFoods} pantry items"
                if (result.skippedDuplicates > 0) parts += "${result.skippedDuplicates} duplicates skipped"
                _statusBanner.value = "External import: ${parts.joinToString(", ")}"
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

    private fun defaultMealSlot(): MealSlot {
        val hour = java.time.LocalTime.now().hour
        return when {
            hour < 11 -> MealSlot.BREAKFAST
            hour < 15 -> MealSlot.LUNCH
            hour < 18 -> MealSlot.SNACK
            else -> MealSlot.DINNER
        }
    }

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
