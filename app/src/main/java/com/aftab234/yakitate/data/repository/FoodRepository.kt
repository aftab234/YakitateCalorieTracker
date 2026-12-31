package com.aftab234.yakitate.data.repository

import com.aftab234.yakitate.data.vision.AiLabelReading
import com.aftab234.yakitate.domain.nutrition.EntryRenamer
import com.aftab234.yakitate.domain.nutrition.FoodLogBuilder
import com.aftab234.yakitate.domain.nutrition.HalfwayCheck
import com.aftab234.yakitate.domain.nutrition.LogCopier
import com.aftab234.yakitate.ui.i18n.TimeFormatPref
import android.content.Context
import android.net.Uri
import com.aftab234.yakitate.data.db.CuratedFoodSeeder
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FastingSessionEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.ImportResult
import com.aftab234.yakitate.data.db.MealPresetEntity
import com.aftab234.yakitate.data.db.MealPresetItemEntity
import com.aftab234.yakitate.data.db.MealPresetWithItems
import com.aftab234.yakitate.data.db.OfflineBundleImporter
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.data.db.YakitateDao
import com.aftab234.yakitate.data.exporter.YakitateExporter
import com.aftab234.yakitate.data.health.HealthConnectManager
import com.aftab234.yakitate.data.importer.BitePalImportResult
import com.aftab234.yakitate.data.importer.BitePalImporter
import com.aftab234.yakitate.data.importer.ExternalWorkoutEntry
import com.aftab234.yakitate.data.remote.ImportedRecipeDraft
import com.aftab234.yakitate.data.remote.OffRegion
import com.aftab234.yakitate.data.remote.OpenFoodFactsClient
import com.aftab234.yakitate.data.remote.RecipeUrlImporter
import com.aftab234.yakitate.data.remote.UsdaFoodDataClient
import com.aftab234.yakitate.data.security.SecureKeyStore
import com.aftab234.yakitate.data.vision.PlateVisionAnalyzer
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.data.vision.SkillAssistantReply
import com.aftab234.yakitate.data.exporter.NutritionPdfReportExporter
import com.aftab234.yakitate.domain.nutrition.ActivityLevel
import com.aftab234.yakitate.domain.nutrition.BiologicalSex
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.GoalPace
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutritionTargetCalculator
import com.aftab234.yakitate.domain.nutrition.TargetCalculatorInput
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.CustomReminder
import com.aftab234.yakitate.domain.wellness.DailyActivitySnapshot
import com.aftab234.yakitate.domain.wellness.DishGuess
import com.aftab234.yakitate.domain.wellness.HealthConnectAvailability
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.domain.wellness.NaturalMealParser
import com.aftab234.yakitate.domain.wellness.NutritionTrendsAnalyzer
import com.aftab234.yakitate.domain.wellness.ParsedMealClause
import com.aftab234.yakitate.domain.wellness.PluginCatalog
import com.aftab234.yakitate.domain.wellness.SkillStack
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.domain.wellness.WellnessSettings
import com.aftab234.yakitate.ui.i18n.AppLanguage
import com.aftab234.yakitate.ui.widget.YakitateWidgetProvider
import com.aftab234.yakitate.work.ReminderSettings
import com.aftab234.yakitate.work.YakitateReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

sealed interface BarcodeLookupResult {
    data class Hit(val food: FoodItemEntity, val fromLocalCache: Boolean) : BarcodeLookupResult
    data class NotFound(val barcode: String, val errorMessage: String? = null) : BarcodeLookupResult
}

data class BackupRestoreSummary(
    val restoredLogs: Int,
    val skippedDuplicateLogs: Int,
    val restoredWeights: Int,
    val restoredWaterDays: Int,
    val restoredFoods: Int,
    val restoredRecipes: Int,
    val restoredWorkouts: Int,
    val restoredPlugins: Int = 0
)

data class HealthConnectSyncSummary(
    val availability: HealthConnectAvailability,
    val connected: Boolean,
    val activity: DailyActivitySnapshot,
    val syncedWorkouts: Int,
    val syncedWeights: Int
)

enum class OnlineFoodSource(val labelEn: String, val labelIt: String) {
    OFF_ITALY("OFF Italy", "OFF Italia"),
    OFF_INDIA("OFF India", "OFF India"),
    OFF_GLOBAL("OFF Global", "OFF Globale"),
    USDA("USDA", "USDA")
}

class FoodRepository(
    private val dao: YakitateDao,
    private val seeder: CuratedFoodSeeder,
    private val bundleImporter: OfflineBundleImporter,
    private val bitePalImporter: BitePalImporter,
    private val offClient: OpenFoodFactsClient,
    private val keyStore: SecureKeyStore,
    private val plateVision: PlateVisionAnalyzer,
    private val recipeUrlImporter: RecipeUrlImporter = RecipeUrlImporter(),
    private val healthConnect: HealthConnectManager? = null,
    appContext: Context? = null,
    private val usdaClient: UsdaFoodDataClient = UsdaFoodDataClient()
) {
    private val appCtx: Context? = appContext?.applicationContext
    private val companionPrefs = appCtx?.getSharedPreferences("yakitate_companion_prefs", Context.MODE_PRIVATE)
    private val skillJson = Json { ignoreUnknownKeys = true }

    suspend fun initializeDatabase() {
        seeder.seedIfEmpty()
        bundleImporter.importFromAssetIfPresent()
        migrateLegacyImportedWorkoutsIfAny()
    }

    fun loadUsdaApiKey(): String = companionPrefs?.getString("usda_api_key", null).orEmpty()

    fun saveUsdaApiKey(key: String) {
        companionPrefs?.edit()?.putString("usda_api_key", key.trim())?.apply()
    }

    suspend fun searchOnlineFoods(query: String, source: OnlineFoodSource): Result<List<FoodItemEntity>> {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return Result.success(emptyList())
        return when (source) {
            OnlineFoodSource.OFF_ITALY -> offClient.searchProducts(cleanQuery, OffRegion.ITALY)
            OnlineFoodSource.OFF_INDIA -> offClient.searchProducts(cleanQuery, OffRegion.INDIA)
            OnlineFoodSource.OFF_GLOBAL -> offClient.searchProducts(cleanQuery, OffRegion.GLOBAL)
            OnlineFoodSource.USDA -> usdaClient.searchFoods(cleanQuery, loadUsdaApiKey())
        }
    }

    suspend fun cacheOnlineFood(food: FoodItemEntity): FoodItemEntity {
        val existingByBarcode = food.barcode?.takeIf { it.isNotBlank() }?.let { dao.findByBarcode(it) }
        if (existingByBarcode != null) return existingByBarcode
        val existingByName = dao.findFoodByName(food.name)
        if (existingByName != null && existingByName.source == food.source) return existingByName
        val id = dao.upsertFood(food.copy(updatedAtEpochMs = System.currentTimeMillis()))
        return food.copy(id = id)
    }

    private suspend fun migrateLegacyImportedWorkoutsIfAny() {
        val raw = companionPrefs?.getString("external_imported_workouts", null) ?: return
        val legacyList = runCatching {
            skillJson.decodeFromString<List<ExternalWorkoutEntry>>(raw)
        }.getOrDefault(emptyList())
        if (legacyList.isNotEmpty()) {
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis()
            val entities = legacyList.map { w ->
                val startMs = runCatching {
                    LocalDateTime.parse(w.startAt.replace(' ', 'T')).atZone(zone).toInstant().toEpochMilli()
                }.getOrElse {
                    runCatching { LocalDate.parse(w.dateIso).atStartOfDay(zone).toInstant().toEpochMilli() }.getOrDefault(now)
                }
                WorkoutLogEntity(
                    dateIso = w.dateIso,
                    startEpochMs = startMs,
                    workoutType = w.workoutType,
                    durationMinutes = w.durationMinutes,
                    caloriesBurned = w.calories,
                    steps = w.steps,
                    distanceKm = w.distanceKm,
                    source = "EXTERNAL_IMPORT",
                    externalKey = "ext_${w.startAt}_${w.workoutType}"
                )
            }
            dao.upsertWorkouts(entities)
        }
        companionPrefs?.edit()?.remove("external_imported_workouts")?.apply()
    }

    fun observeLogsForDate(dateIso: String): Flow<List<FoodLogEntity>> =
        dao.observeLogsForDate(dateIso)

    fun observeDailyGoal(): Flow<DailyGoalEntity> =
        dao.observeDailyGoal().map { it ?: DailyGoalEntity() }

    suspend fun saveDailyGoal(goal: DailyGoalEntity) {
        dao.upsertDailyGoal(goal.copy(id = 1))
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    fun searchFoods(query: String, verifiedOnly: Boolean): Flow<List<FoodItemEntity>> {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) {
            return dao.observeFoods(verifiedOnly)
        }
        val tokens = cleaned
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .trim()
            .split(Regex("""\s+"""))
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) return dao.observeFoods(verifiedOnly)
        val ftsQuery = tokens.joinToString(" ") { "$it*" }
        return dao.searchFoodsFts(ftsQuery).map { list ->
            if (verifiedOnly) list.filter { it.isVerifiedPantry } else list
        }
    }

    fun observeRecipes(): Flow<List<RecipeWithIngredients>> = dao.observeRecipesWithIngredients()

    fun observeVerifiedCount(): Flow<Int> = dao.observeVerifiedCount()

    fun observeSourceCounts(): Flow<List<SourceCount>> = dao.observeSourceCounts()

    suspend fun lookupBarcode(barcode: String): BarcodeLookupResult {
        val clean = barcode.trim()
        val local = dao.findByBarcode(clean)
        if (local != null) {
            return BarcodeLookupResult.Hit(local, fromLocalCache = true)
        }

        val remote = offClient.fetchProduct(clean)
        remote.onSuccess { fetched ->
            if (fetched != null) {
                val id = dao.upsertFood(fetched)
                val saved = dao.findFoodById(id) ?: fetched.copy(id = id)
                return BarcodeLookupResult.Hit(saved, fromLocalCache = false)
            }
        }
        return BarcodeLookupResult.NotFound(
            barcode = clean,
            errorMessage = remote.exceptionOrNull()?.message
        )
    }

    suspend fun saveFoodToPantry(item: FoodItemEntity): FoodItemEntity {
        val cleanBarcode = item.barcode?.trim()?.takeIf { it.isNotEmpty() }
        val existingByBarcode = if (cleanBarcode != null) dao.findByBarcode(cleanBarcode) else null
        val targetId = when {
            item.id > 0L -> item.id
            existingByBarcode != null -> existingByBarcode.id
            else -> 0L
        }
        val entity = item.copy(
            id = targetId,
            barcode = cleanBarcode,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        val savedId = dao.upsertFood(entity)
        return entity.copy(id = savedId)
    }

    suspend fun deleteFood(item: FoodItemEntity) {
        dao.deleteFood(item)
    }

    suspend fun logFood(
        dateIso: String,
        mealSlot: String,
        food: FoodItemEntity,
        grams: Double,
        origin: String,
        loggedAtEpochMs: Long = System.currentTimeMillis()
    ) {
        val newLog = FoodLogBuilder.fromFood(food, grams, dateIso, mealSlot, origin, loggedAtEpochMs)
        dao.insertLog(newLog)
        if (loadHcWriteEnabled()) {
            healthConnect?.writeNutritionLog(newLog)
        }
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    /** [key] in a whole recipe, from the foods its ingredients came from; null if any of them doesn't say. */
    suspend fun recipeAmount(recipe: RecipeWithIngredients, key: String): Double? = NutrientKnowledge.sumIfAllKnown(
        recipe.ingredients.map { ing ->
            val food = ing.foodItemId?.let { dao.findFoodById(it) } ?: dao.findFoodByName(ing.ingredientName)
            food?.let { NutrientKnowledge.amountPer100g(it, key) }?.times(ing.grams / 100.0)
        }
    )

    suspend fun setFoodTags(food: FoodItemEntity, tags: String) {
        // Only the tags: the food on screen may carry portion or estimate changes the user hasn't saved.
        dao.setFoodTags(food.id, tags, System.currentTimeMillis())
    }

    suspend fun insertDirectLog(log: FoodLogEntity) {
        dao.insertLog(log)
        if (loadHcWriteEnabled()) {
            healthConnect?.writeNutritionLog(log)
        }
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun updateLog(log: FoodLogEntity) {
        dao.updateLog(log)
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    /** Diary entries logged from [food] under its current name. */
    suspend fun countDiaryEntriesOfFood(food: FoodItemEntity): Int =
        if (food.id <= 0L) 0 else dao.countLogsOfFood(food.id, EntryRenamer.loggedFoodName(food.name, food.brand))

    /** Renames a Kitchen & Pantry food; with [alsoInDiary], its logged entries too. Returns entries renamed. */
    suspend fun renameFood(food: FoodItemEntity, newName: String, alsoInDiary: Boolean): Int {
        val clean = EntryRenamer.clean(newName)
        if (clean.isEmpty() || clean == food.name) return 0
        if (food.source == "CURATED") seeder.rememberRenamedFood(food.name)
        saveFoodToPantry(food.copy(name = clean))
        if (!alsoInDiary || food.id <= 0L) return 0
        val renamed = dao.renameLogsOfFood(
            food.id,
            EntryRenamer.loggedFoodName(food.name, food.brand),
            EntryRenamer.loggedFoodName(clean, food.brand)
        )
        if (renamed > 0) YakitateWidgetProvider.requestRefresh(appCtx)
        return renamed
    }

    /** Diary entries logged from [recipe] ("Recipe (1.0 srv)"). */
    suspend fun countDiaryEntriesOfRecipe(recipe: RecipeEntity): Int =
        dao.getRecipeLogs().count { EntryRenamer.renamedRecipeLog(it.name, recipe.name, recipe.name) != null }

    /** Renames a recipe; with [alsoInDiary], its logged entries too, keeping their servings. Returns entries renamed. */
    suspend fun renameRecipe(recipe: RecipeEntity, newName: String, alsoInDiary: Boolean): Int {
        val clean = EntryRenamer.clean(newName)
        if (clean.isEmpty() || clean == recipe.name) return 0
        seeder.rememberRenamedRecipe(recipe.name)
        dao.renameRecipeById(recipe.id, clean, System.currentTimeMillis())
        if (!alsoInDiary) return 0
        val updated = dao.getRecipeLogs().mapNotNull { log ->
            EntryRenamer.renamedRecipeLog(log.name, recipe.name, clean)?.let { log.copy(name = it) }
        }
        if (updated.isNotEmpty()) {
            dao.updateLogs(updated)
            YakitateWidgetProvider.requestRefresh(appCtx)
        }
        return updated.size
    }

    suspend fun countLogsNamed(name: String): Int = dao.countLogsNamed(name)

    /** Renames every diary entry called [oldName]. Returns how many. */
    suspend fun renameLogsNamed(oldName: String, newName: String): Int {
        val clean = EntryRenamer.clean(newName)
        if (clean.isEmpty() || clean == oldName) return 0
        val renamed = dao.renameLogsNamed(oldName, clean)
        if (renamed > 0) YakitateWidgetProvider.requestRefresh(appCtx)
        return renamed
    }

    /** "Copy to…": copies one entry, a meal group or a whole meal to any day, meal and time, scaled by [scale]. */
    suspend fun copyLogsTo(
        logs: List<FoodLogEntity>,
        dateIso: String,
        mealSlot: String,
        loggedAtEpochMs: Long,
        groupTitle: String?,
        wholeMeal: Boolean = false,
        scale: Double = 1.0
    ): Int {
        val copies = if (wholeMeal) {
            LogCopier.copiesOfMeal(logs, dateIso, mealSlot, loggedAtEpochMs, scale = scale)
        } else {
            LogCopier.copiesOf(logs, dateIso, mealSlot, loggedAtEpochMs, groupTitle, scale = scale)
        }
        if (copies.isEmpty()) return 0
        dao.insertLogs(copies)
        if (loadHcWriteEnabled()) {
            copies.forEach { healthConnect?.writeNutritionLog(it) }
        }
        YakitateWidgetProvider.requestRefresh(appCtx)
        return copies.size
    }

    /** Moves entries logged under the wrong meal (one item or a whole AI meal group) to [mealSlot]. */
    suspend fun moveLogsToMealSlot(logs: List<FoodLogEntity>, mealSlot: String) {
        val changed = logs.filter { it.mealSlot != mealSlot }
        if (changed.isEmpty()) return
        changed.forEach { dao.updateLog(it.copy(mealSlot = mealSlot)) }
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun deleteLog(log: FoodLogEntity) {
        dao.deleteLog(log)
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun deleteLogGroup(logs: List<FoodLogEntity>) {
        if (logs.isEmpty()) return
        dao.deleteLogs(logs)
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun saveRecipe(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>): Long {
        return dao.saveRecipeWithIngredients(
            recipe.copy(updatedAtEpochMs = System.currentTimeMillis()),
            ingredients
        )
    }

    suspend fun deleteRecipe(recipe: RecipeEntity) {
        dao.deleteRecipe(recipe)
    }

    suspend fun importOfflineBundle(uri: Uri): ImportResult = bundleImporter.importFromUri(uri)

    suspend fun importBitePalCsv(uri: Uri): BitePalImportResult = importBitePalCsvs(listOf(uri))

    suspend fun importBitePalCsvs(uris: List<Uri>): BitePalImportResult {
        val result = bitePalImporter.importFromUris(uris)
        result.importedProfile?.let { profile ->
            profile.mascotName?.takeIf { it.isNotBlank() }?.let { saveMascotName(it) }
            if (profile.excludedIngredients.isNotEmpty()) {
                val merged = (loadPlannerExcludedIngredients() + profile.excludedIngredients)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                savePlannerExcludedIngredients(merged)
            }
            if (result.importedWeights == 0 && profile.currentWeightKg != null) {
                saveWeightEntry(LocalDate.now().toString(), profile.currentWeightKg, "Profile import")
            }
            val currentGoal = getDailyGoalSnapshot()
            val age = profile.ageYears
            val height = profile.heightCm
            val currWt = profile.currentWeightKg
            val goalWt = profile.targetWeightKg ?: currentGoal.targetWeightKg
            val sex = when (profile.gender) {
                "FEMALE" -> BiologicalSex.FEMALE
                "MALE" -> BiologicalSex.MALE
                else -> BiologicalSex.UNSPECIFIED
            }
            val activity = when (profile.activityLevel) {
                "LIGHT", "LIGHTLY_ACTIVE" -> ActivityLevel.LIGHT
                "MODERATE", "MODERATELY_ACTIVE" -> ActivityLevel.MODERATE
                "VERY_ACTIVE", "ACTIVE" -> ActivityLevel.VERY_ACTIVE
                "ATHLETE", "EXTRA_ACTIVE" -> ActivityLevel.ATHLETE
                else -> ActivityLevel.SEDENTARY
            }
            val pace = when {
                (profile.weeklyPaceKg ?: 0.5) <= 0.35 -> GoalPace.GENTLE
                (profile.weeklyPaceKg ?: 0.5) >= 0.7 -> GoalPace.FOCUSED
                else -> GoalPace.STEADY
            }
            val calculated = if (age != null && height != null && currWt != null && goalWt != null) {
                NutritionTargetCalculator.calculateOrNull(
                    TargetCalculatorInput(
                        sex = sex,
                        ageYears = age,
                        heightCm = height,
                        currentWeightKg = currWt,
                        goalWeightKg = goalWt,
                        activityLevel = activity,
                        pace = pace
                    )
                )
            } else null
            if (calculated != null) {
                saveDailyGoal(
                    currentGoal.copy(
                        kcalTarget = calculated.targetKcal,
                        proteinTarget = calculated.proteinG,
                        carbsTarget = calculated.carbsG,
                        fatTarget = calculated.fatG,
                        fiberTarget = calculated.fiberG,
                        waterTargetMl = calculated.waterMl,
                        fastingTargetHours = profile.fastingHours ?: currentGoal.fastingTargetHours,
                        targetWeightKg = goalWt
                    )
                )
            } else if (profile.targetWeightKg != null || profile.fastingHours != null) {
                saveDailyGoal(
                    currentGoal.copy(
                        fastingTargetHours = profile.fastingHours ?: currentGoal.fastingTargetHours,
                        targetWeightKg = profile.targetWeightKg ?: currentGoal.targetWeightKg
                    )
                )
            }
        }
        return result
    }

    fun loadVisionProviders(): List<ProviderConfig> = keyStore.loadProviderConfigs()

    fun saveVisionProviders(configs: List<ProviderConfig>) {
        keyStore.saveProviderConfigs(configs)
    }

    suspend fun analyzePlateJpeg(
        jpegBytes: ByteArray,
        userNote: String = "",
        dualCrossCheck: Boolean = false
    ): Result<PlateVisionResult> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.analyzePlateJpeg(jpegBytes, configs, userNote, dualCrossCheck)
    }

    /** Half-way accuracy check: re-estimates [logs] from a photo of the half-eaten meal. */
    suspend fun readNutritionLabelJpeg(jpegBytes: ByteArray): Result<AiLabelReading> =
        plateVision.readNutritionLabelJpeg(jpegBytes, keyStore.loadProviderConfigs())

    /** Read every scanned label with AI automatically (when a provider is ready). */
    fun loadAutoAiLabelReading(): Boolean = companionPrefs?.getBoolean("auto_ai_label_reading_v1", false) ?: false

    fun saveAutoAiLabelReading(enabled: Boolean) {
        companionPrefs?.edit()?.putBoolean("auto_ai_label_reading_v1", enabled)?.apply()
    }

    suspend fun analyzeHalfwayJpeg(
        jpegBytes: ByteArray,
        logs: List<FoodLogEntity>,
        userNote: String
    ): Result<PlateVisionResult> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.analyzeHalfwayJpeg(
            jpegBytes = jpegBytes,
            firstEstimate = HalfwayCheck.firstEstimateItems(logs),
            singleDish = logs.size == 1,
            userNote = userNote,
            configs = configs
        )
    }

    /** Saves a half-way check: corrected entries, plus hidden items it found added to the meal. */
    suspend fun applyHalfwayCheck(updated: List<FoodLogEntity>, extras: List<FoodLogEntity>) {
        updated.forEach { dao.updateLog(it) }
        if (extras.isNotEmpty()) dao.insertLogs(extras)
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun inferDishFromIngredientsWithAi(ingredientsText: String): Result<List<DishGuess>> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.inferDishFromIngredients(ingredientsText, configs)
    }

    suspend fun analyzeMealDescription(description: String): Result<PlateVisionResult> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.analyzeMealDescription(description, configs)
    }

    suspend fun extrapolateMissingWithAi(
        foodName: String,
        current: MajorNutrientsPer100g,
        missingKeys: Set<MajorNutrientKey>
    ): Result<ExtrapolationProposal> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.extrapolateMissingWithAi(foodName, current, missingKeys, configs)
    }

    suspend fun guessMensaTrayFromJpeg(
        jpegBytes: ByteArray,
        mensaFoods: List<FoodItemEntity>
    ): Result<MensaTrayGuess> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.guessMensaTrayFromJpeg(jpegBytes, mensaFoods, configs)
    }

    suspend fun guessMensaTrayFromDescription(
        description: String,
        mensaFoods: List<FoodItemEntity>
    ): Result<MensaTrayGuess> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.guessMensaTrayFromDescription(description, mensaFoods, configs)
    }

    suspend fun runSkillAssistant(
        systemInstructions: String,
        userPrompt: String,
        jpegBytes: ByteArray?
    ): Result<SkillAssistantReply> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.runSkillAssistant(systemInstructions, userPrompt, jpegBytes, configs)
    }

    fun loadAiSkills(): List<AiSkillPlugin> {
        val raw = companionPrefs?.getString("ai_skills_json_v1", null) ?: return emptyList()
        return runCatching {
            skillJson.decodeFromString<List<AiSkillPlugin>>(raw)
        }.getOrDefault(emptyList())
    }

    fun saveAiSkills(skills: List<AiSkillPlugin>) {
        val encoded = skillJson.encodeToString(skills)
        companionPrefs?.edit()?.putString("ai_skills_json_v1", encoded)?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    /** Every plugin that is switched on. Versions before 1.11.0 saved a single one under the older key. */
    fun loadActiveSkillIds(skills: List<AiSkillPlugin>): Set<String> = SkillStack.activeIds(
        skills = skills,
        savedIds = companionPrefs?.getStringSet("active_ai_skill_ids_v2", null),
        legacyActiveId = companionPrefs?.getString("active_ai_skill_id_v1", null)
    )

    fun saveActiveSkillIds(ids: Set<String>) {
        companionPrefs?.edit()?.putStringSet("active_ai_skill_ids_v2", ids.toSet())?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    fun loadWellnessSettings(): WellnessSettings = WellnessSettings.load(companionPrefs)

    fun saveWellnessSettings(settings: WellnessSettings) {
        companionPrefs?.edit()?.putString(WellnessSettings.PREF_KEY, settings.encode())?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    /** Schedules exactly [reminders] (the user's own and the switched-on plugins'), replacing whatever was scheduled. */
    fun scheduleCustomReminders(reminders: List<CustomReminder>) {
        appCtx?.let { YakitateReminderScheduler.applyCustomReminders(it, reminders) }
    }

    /** The plugin list: the ones bundled with the app, plus newer ones downloaded earlier. */
    suspend fun loadPluginCatalog(): List<AiSkillPlugin> = withContext(Dispatchers.IO) {
        val assets = appCtx?.assets ?: return@withContext emptyList()
        val bundled = runCatching {
            assets.list(PluginCatalog.ASSET_DIR).orEmpty().filter { it.endsWith(".md") }.sorted().mapNotNull { file ->
                PluginCatalog.parse(assets.open("${PluginCatalog.ASSET_DIR}/$file").bufferedReader().use { it.readText() })
            }
        }.getOrDefault(emptyList())
        val downloaded = companionPrefs?.getString("published_plugins_v1", null)
            ?.let { raw -> runCatching { PluginCatalog.parsePublished(raw) }.getOrNull() }.orEmpty()
        PluginCatalog.merge(bundled, downloaded)
    }

    fun savePublishedPlugins(raw: String) {
        companionPrefs?.edit()?.putString("published_plugins_v1", raw)?.apply()
    }

    fun loadExternalAiUrl(): String =
        companionPrefs?.getString("external_ai_skill_url_v1", "").orEmpty()

    fun saveExternalAiUrl(url: String) {
        companionPrefs?.edit()?.putString("external_ai_skill_url_v1", url.trim())?.apply()
    }

    fun observeAllFoodsForReference(): Flow<List<FoodItemEntity>> = dao.observeFoods(false)

    // Calendar, Insights, Hydration, Fasting, Weight & Companion
    fun observeDailySummaries(startDateIso: String, endDateIso: String): Flow<List<DailySummaryRow>> =
        dao.observeDailySummaries(startDateIso, endDateIso)

    fun observeAllLoggedDates(): Flow<List<String>> = dao.observeAllLoggedDates()

    fun observeWaterForDate(dateIso: String): Flow<Int> =
        dao.observeWaterForDate(dateIso).map { it?.totalMl ?: 0 }

    suspend fun addWaterMl(dateIso: String, deltaMl: Int): Int {
        val current = dao.getWaterForDate(dateIso)?.totalMl ?: 0
        val updated = (current + deltaMl).coerceIn(0, 10_000)
        dao.upsertWaterLog(
            WaterLogEntity(
                dateIso = dateIso,
                totalMl = updated,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        if (deltaMl > 0 && loadHcWriteEnabled()) {
            healthConnect?.writeHydrationDeltaMl(dateIso, deltaMl)
        }
        YakitateWidgetProvider.requestRefresh(appCtx)
        return updated
    }

    fun observeWeightEntries(): Flow<List<WeightEntryEntity>> = dao.observeWeightEntries()

    suspend fun saveWeightEntry(dateIso: String, weightKg: Double, note: String) {
        dao.upsertWeightEntry(
            WeightEntryEntity(
                dateIso = dateIso,
                weightKg = weightKg,
                note = note.trim(),
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
        if (loadHcWriteEnabled()) {
            healthConnect?.writeWeightKg(dateIso, weightKg)
        }
    }

    // Workouts & Google Health Connect
    fun observeWorkoutsForDate(dateIso: String): Flow<List<WorkoutLogEntity>> =
        dao.observeWorkoutsForDate(dateIso)

    fun observeRecentWorkouts(): Flow<List<WorkoutLogEntity>> =
        dao.observeRecentWorkouts(limit = 100)

    suspend fun saveManualWorkout(
        dateIso: String,
        workoutType: String,
        durationMinutes: Double,
        caloriesBurned: Double,
        steps: Int = 0,
        distanceKm: Double = 0.0
    ) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val startMs = if (dateIso == LocalDate.now(zone).toString()) {
            (now - (durationMinutes.coerceAtLeast(1.0) * 60_000L).toLong())
        } else {
            runCatching { LocalDate.parse(dateIso).atTime(17, 0).atZone(zone).toInstant().toEpochMilli() }
                .getOrDefault(now)
        }
        val entity = WorkoutLogEntity(
            dateIso = dateIso,
            startEpochMs = startMs,
            workoutType = workoutType.trim().ifBlank { "Workout" },
            durationMinutes = durationMinutes.coerceAtLeast(1.0),
            caloriesBurned = caloriesBurned.coerceAtLeast(0.0),
            steps = steps.coerceAtLeast(0),
            distanceKm = distanceKm.coerceAtLeast(0.0),
            source = "MANUAL",
            externalKey = "manual_${dateIso}_$now"
        )
        dao.upsertWorkout(entity)
        if (loadHcWriteEnabled()) {
            healthConnect?.writeWorkout(entity)
        }
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    suspend fun deleteWorkout(entry: WorkoutLogEntity) {
        dao.deleteWorkout(entry)
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    fun loadHcWriteEnabled(): Boolean =
        companionPrefs?.getBoolean("hc_write_enabled", true) ?: true

    fun saveHcWriteEnabled(enabled: Boolean) {
        companionPrefs?.edit()?.putBoolean("hc_write_enabled", enabled)?.apply()
    }

    fun loadEatBackExerciseKcal(): Boolean =
        companionPrefs?.getBoolean("eat_back_exercise_kcal", false) ?: false

    fun saveEatBackExerciseKcal(enabled: Boolean) {
        companionPrefs?.edit()?.putBoolean("eat_back_exercise_kcal", enabled)?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    private fun cacheTodayHealthConnectActivityIfToday(snapshot: DailyActivitySnapshot) {
        val today = LocalDate.now().toString()
        if (snapshot.dateIso == today) {
            companionPrefs?.edit()
                ?.putString("hc_today_date", snapshot.dateIso)
                ?.putFloat("hc_today_active_kcal", snapshot.activeKcal.toFloat())
                ?.apply()
            YakitateWidgetProvider.requestRefresh(appCtx)
        }
    }

    fun checkHealthConnectAvailability(): HealthConnectAvailability =
        healthConnect?.checkAvailability() ?: HealthConnectAvailability.UNAVAILABLE

    fun buildHealthConnectManageIntent(): android.content.Intent? =
        healthConnect?.buildSettingsOrInstallIntent()

    fun healthConnectPermissions(): Set<String> =
        healthConnect?.requiredPermissions ?: emptySet()

    suspend fun isHealthConnectConnected(): Boolean =
        healthConnect?.hasAnyReadPermission() ?: false

    suspend fun readHealthConnectDailySnapshot(date: LocalDate): DailyActivitySnapshot {
        val snapshot = healthConnect?.readDailyStepsAndActiveKcal(date)
            ?: DailyActivitySnapshot(dateIso = date.toString())
        cacheTodayHealthConnectActivityIfToday(snapshot)
        return snapshot
    }

    suspend fun syncHealthConnect(
        selectedDate: LocalDate,
        isItalian: Boolean = false,
        daysBack: Long = 30L
    ): HealthConnectSyncSummary {
        val availability = checkHealthConnectAvailability()
        val mgr = healthConnect
        if (mgr == null || availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectSyncSummary(
                availability = availability,
                connected = false,
                activity = DailyActivitySnapshot(dateIso = selectedDate.toString()),
                syncedWorkouts = 0,
                syncedWeights = 0
            )
        }
        val connected = mgr.hasAnyReadPermission()
        if (!connected) {
            return HealthConnectSyncSummary(
                availability = availability,
                connected = false,
                activity = DailyActivitySnapshot(dateIso = selectedDate.toString()),
                syncedWorkouts = 0,
                syncedWeights = 0
            )
        }
        val activity = mgr.readDailyStepsAndActiveKcal(selectedDate)
        cacheTodayHealthConnectActivityIfToday(activity)
        val workouts = mgr.readRecentWorkouts(daysBack = daysBack, isItalian = isItalian)
        if (workouts.isNotEmpty()) {
            dao.upsertWorkouts(workouts)
        }
        val hcWeights = mgr.readRecentWeights(daysBack = 90L)
        val existingDates = dao.getAllWeightEntries().map { it.dateIso }.toHashSet()
        val newWeights = hcWeights.filter { it.dateIso !in existingDates }
        newWeights.forEach { dao.upsertWeightEntry(it) }

        return HealthConnectSyncSummary(
            availability = availability,
            connected = true,
            activity = activity,
            syncedWorkouts = workouts.size,
            syncedWeights = newWeights.size
        )
    }

    suspend fun deleteWeightEntry(entry: WeightEntryEntity) {
        dao.deleteWeightEntry(entry)
    }

    fun observeActiveFast(): Flow<FastingSessionEntity?> = dao.observeActiveFast()

    fun observeRecentFasts(): Flow<List<FastingSessionEntity>> = dao.observeRecentFasts()

    suspend fun startFast(targetHours: Int): Long {
        val clampedHours = targetHours.coerceIn(8, 36)
        val now = System.currentTimeMillis()
        dao.getActiveFastSnapshot()?.let { active ->
            dao.updateFast(active.copy(endEpochMs = now))
        }
        val id = dao.insertFast(
            FastingSessionEntity(
                startEpochMs = now,
                endEpochMs = null,
                targetHours = clampedHours
            )
        )
        appCtx?.let {
            YakitateReminderScheduler.scheduleFastingCompletion(
                it,
                clampedHours,
                loadReminderSettings().fastingAlertEnabled
            )
        }
        return id
    }

    suspend fun endActiveFast(): FastingSessionEntity? {
        val active = dao.getActiveFastSnapshot() ?: return null
        val finished = active.copy(endEpochMs = System.currentTimeMillis())
        dao.updateFast(finished)
        appCtx?.let { YakitateReminderScheduler.cancelFastingCompletion(it) }
        return finished
    }

    fun observeMensaFoods(): Flow<List<FoodItemEntity>> = dao.observeMensaFoods()

    fun observeRecentLogsForHistory(): Flow<List<FoodLogEntity>> = dao.observeRecentLogsForHistory()

    fun loadSelectedOutfit(): CompanionOutfit =
        CompanionOutfit.fromId(companionPrefs?.getString("selected_outfit", null))

    fun saveSelectedOutfit(outfit: CompanionOutfit) {
        companionPrefs?.edit()?.putString("selected_outfit", outfit.id)?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    fun loadAppLanguage(): AppLanguage =
        AppLanguage.fromCode(companionPrefs?.getString("app_language", null))

    fun saveAppLanguage(language: AppLanguage) {
        companionPrefs?.edit()?.putString("app_language", language.code)?.apply()
        YakitateWidgetProvider.requestRefresh(appCtx)
    }

    fun loadTimeFormat(): TimeFormatPref =
        TimeFormatPref.fromCode(companionPrefs?.getString("time_format", null))

    fun saveTimeFormat(format: TimeFormatPref) {
        companionPrefs?.edit()?.putString("time_format", format.code)?.apply()
    }

    fun loadReminderSettings(): ReminderSettings {
        val prefs = companionPrefs ?: return ReminderSettings()
        return ReminderSettings(
            lunchEnabled = prefs.getBoolean("rem_lunch_on", false),
            lunchHour = prefs.getInt("rem_lunch_hr", 12),
            lunchMinute = prefs.getInt("rem_lunch_min", 45),
            dinnerEnabled = prefs.getBoolean("rem_dinner_on", false),
            dinnerHour = prefs.getInt("rem_dinner_hr", 19),
            dinnerMinute = prefs.getInt("rem_dinner_min", 45),
            hydrationEnabled = prefs.getBoolean("rem_hydration_on", false),
            fastingAlertEnabled = prefs.getBoolean("rem_fasting_on", true),
            streakNudgeEnabled = prefs.getBoolean("rem_streak_nudge_on", false),
            streakNudgeHour = prefs.getInt("rem_streak_nudge_hr", 20),
            streakNudgeMinute = prefs.getInt("rem_streak_nudge_min", 30)
        )
    }

    fun saveReminderSettings(settings: ReminderSettings) {
        companionPrefs?.edit()
            ?.putBoolean("rem_lunch_on", settings.lunchEnabled)
            ?.putInt("rem_lunch_hr", settings.lunchHour)
            ?.putInt("rem_lunch_min", settings.lunchMinute)
            ?.putBoolean("rem_dinner_on", settings.dinnerEnabled)
            ?.putInt("rem_dinner_hr", settings.dinnerHour)
            ?.putInt("rem_dinner_min", settings.dinnerMinute)
            ?.putBoolean("rem_hydration_on", settings.hydrationEnabled)
            ?.putBoolean("rem_fasting_on", settings.fastingAlertEnabled)
            ?.putBoolean("rem_streak_nudge_on", settings.streakNudgeEnabled)
            ?.putInt("rem_streak_nudge_hr", settings.streakNudgeHour)
            ?.putInt("rem_streak_nudge_min", settings.streakNudgeMinute)
            ?.apply()
        appCtx?.let { YakitateReminderScheduler.applySchedule(it, settings) }
    }

    fun loadMascotVoiceEnabled(): Boolean =
        companionPrefs?.getBoolean("mascot_voice_enabled", false) ?: false

    fun saveMascotVoiceEnabled(enabled: Boolean) {
        companionPrefs?.edit()?.putBoolean("mascot_voice_enabled", enabled)?.apply()
    }

    fun hasAnsweredMascotVoicePrompt(): Boolean =
        companionPrefs?.getBoolean("mascot_voice_prompt_answered_v161", false) ?: false

    fun markMascotVoicePromptAnswered() {
        companionPrefs?.edit()?.putBoolean("mascot_voice_prompt_answered_v161", true)?.apply()
    }

    fun getLastCelebratedDate(kindKey: String): String? =
        companionPrefs?.getString("last_celebrated_$kindKey", null)

    fun setLastCelebratedDate(kindKey: String, dateIso: String) {
        companionPrefs?.edit()?.putString("last_celebrated_$kindKey", dateIso)?.apply()
    }

    fun loadPlannerIncludeIndian(): Boolean =
        companionPrefs?.getBoolean("planner_include_indian", true) ?: true

    fun savePlannerIncludeIndian(include: Boolean) {
        companionPrefs?.edit()?.putBoolean("planner_include_indian", include)?.apply()
    }

    fun loadMascotName(): String =
        companionPrefs?.getString("mascot_custom_name", "Yakitate")?.takeIf { it.isNotBlank() } ?: "Yakitate"

    fun saveMascotName(name: String) {
        val clean = name.trim().ifBlank { "Yakitate" }
        companionPrefs?.edit()?.putString("mascot_custom_name", clean)?.apply()
    }

    fun loadPlannerExcludedIngredients(): List<String> =
        companionPrefs?.getString("planner_excluded_ingredients", "")
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun savePlannerExcludedIngredients(items: List<String>) {
        val encoded = items.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString(", ")
        companionPrefs?.edit()?.putString("planner_excluded_ingredients", encoded)?.apply()
    }

    suspend fun getStreakStatsSnapshot(): StreakStats =
        BakeryCompanionEngine.computeStreaks(dao.getAllLoggedDatesSnapshot())

    suspend fun getLogsForDateSnapshot(dateIso: String): List<FoodLogEntity> =
        dao.getLogsForDateSnapshot(dateIso)

    suspend fun getDailyGoalSnapshot(): DailyGoalEntity =
        dao.getDailyGoalSnapshot() ?: DailyGoalEntity()

    suspend fun getWaterForDateSnapshot(dateIso: String): Int =
        dao.getWaterForDate(dateIso)?.totalMl ?: 0

    // Saved Meal Presets & Copy Yesterday
    fun observeMealPresets(): Flow<List<MealPresetWithItems>> = dao.observeMealPresetsWithItems()

    suspend fun saveMealPreset(name: String, defaultMealSlot: String, items: List<MealPresetItemEntity>): Long {
        return dao.saveMealPresetWithItems(
            MealPresetEntity(
                name = name.trim().ifBlank { "Saved Meal" },
                defaultMealSlot = defaultMealSlot,
                updatedAtEpochMs = System.currentTimeMillis()
            ),
            items
        )
    }

    suspend fun deleteMealPreset(preset: MealPresetEntity) {
        dao.deleteMealPreset(preset)
    }

    suspend fun logMealPreset(
        dateIso: String,
        mealSlot: String,
        preset: MealPresetWithItems,
        loggedAtEpochMs: Long = System.currentTimeMillis()
    ): Int {
        if (preset.items.isEmpty()) return 0
        val now = loggedAtEpochMs
        val logs = preset.items.map { item ->
            FoodLogEntity(
                dateIso = dateIso,
                mealSlot = mealSlot,
                foodItemId = item.foodItemId,
                name = item.name,
                grams = item.grams,
                kcal = item.kcal,
                protein = item.protein,
                carbs = item.carbs,
                fat = item.fat,
                fiber = item.fiber,
                sugars = item.sugars,
                saturatedFat = item.saturatedFat,
                salt = item.salt,
                sodiumMg = item.sodiumMg,
                extraNutrientsJson = item.extraNutrientsJson,
                loggedAtEpochMs = now,
                entryOrigin = "PRESET:${preset.preset.name}"
            )
        }
        dao.insertLogs(logs)
        YakitateWidgetProvider.requestRefresh(appCtx)
        return logs.size
    }

    fun observeLogsInRange(startDateIso: String, endDateIso: String): Flow<List<FoodLogEntity>> =
        dao.observeLogsInRange(startDateIso, endDateIso)

    suspend fun exportTrendsPdfReport(
        context: Context,
        uri: Uri,
        daysWindow: Int,
        isItalian: Boolean
    ): Boolean {
        val end = LocalDate.now()
        val start = end.minusDays((daysWindow - 1).toLong().coerceAtLeast(0L))
        val logs = dao.getLogsInRangeSnapshot(start.toString(), end.toString())
        val summaries = logs.groupBy { it.dateIso }.map { (date, dayLogs) ->
            DailySummaryRow(
                dateIso = date,
                totalKcal = dayLogs.sumOf { it.kcal },
                totalProtein = dayLogs.sumOf { it.protein },
                totalCarbs = dayLogs.sumOf { it.carbs },
                totalFat = dayLogs.sumOf { it.fat },
                totalFiber = dayLogs.sumOf { it.fiber },
                totalSodiumMg = dayLogs.sumOf { if (it.sodiumMg > 0.0) it.sodiumMg else it.salt * 400.0 },
                mealCount = dayLogs.size
            )
        }
        val goal = dao.getDailyGoalSnapshot() ?: DailyGoalEntity()
        val latestWeight = dao.getAllWeightEntries().firstOrNull()?.weightKg
        val report = NutritionTrendsAnalyzer.analyze(
            logsInWindow = logs,
            summariesInWindow = summaries,
            goal = goal,
            latestWeightKg = latestWeight,
            daysWindow = daysWindow
        )
        return NutritionPdfReportExporter.exportToUri(context, uri, report, goal, isItalian = isItalian)
    }

    // Export (CSV / JSON)
    suspend fun exportMealHistoryCsv(context: Context, uri: Uri): Int {
        val logs = dao.getAllLogs()
        val csv = YakitateExporter.buildMealHistoryCsv(logs)
        YakitateExporter.writeTextToUri(context, uri, csv)
        return logs.size
    }

    suspend fun exportFullBackupJson(context: Context, uri: Uri, includePlugins: Boolean): Int {
        val goal = dao.getDailyGoalSnapshot() ?: DailyGoalEntity()
        val logs = dao.getAllLogs()
        val water = dao.getAllWaterLogs()
        val weights = dao.getAllWeightEntries()
        val userFoods = dao.getAllUserFoods()
        val recipes = dao.getAllRecipesWithIngredientsSnapshot()
        val workouts = dao.getAllWorkouts()
        val jsonStr = YakitateExporter.buildFullBackupJson(
            goal = goal,
            logs = logs,
            waterLogs = water,
            weightEntries = weights,
            userFoods = userFoods,
            recipes = recipes,
            workouts = workouts,
            wellness = loadWellnessSettings(),
            plugins = if (includePlugins) loadAiSkills() else emptyList()
        )
        YakitateExporter.writeTextToUri(context, uri, jsonStr)
        return logs.size
    }

    suspend fun restoreFullBackupJson(context: Context, uri: Uri): BackupRestoreSummary {
        val raw = YakitateExporter.readTextFromUri(context, uri)
        val parsed = YakitateExporter.parseFullBackupJson(raw)
        saveDailyGoal(parsed.goal)

        val existingKeys = dao.getAllLogs().map { logDedupKey(it) }.toHashSet()
        val newLogs = ArrayList<FoodLogEntity>()
        var skippedDupLogs = 0
        for (log in parsed.logs) {
            if (existingKeys.add(logDedupKey(log))) {
                newLogs += log
            } else {
                skippedDupLogs++
            }
        }
        if (newLogs.isNotEmpty()) {
            newLogs.chunked(250).forEach { dao.insertLogs(it) }
        }

        val existingWater = dao.getAllWaterLogs().associateBy { it.dateIso }
        var restoredWater = 0
        parsed.waterLogs.forEach { wl ->
            val prev = existingWater[wl.dateIso]
            if (prev == null || wl.totalMl > prev.totalMl) {
                dao.upsertWaterLog(wl.copy(updatedAtEpochMs = System.currentTimeMillis()))
                restoredWater++
            }
        }

        val existingWeightDates = dao.getAllWeightEntries().map { it.dateIso }.toHashSet()
        var restoredWeights = 0
        parsed.weightEntries.forEach { we ->
            if (we.dateIso !in existingWeightDates) {
                dao.upsertWeightEntry(we)
                restoredWeights++
            }
        }

        val existingFoodNames = dao.getAllFoodNames().map { it.trim().lowercase() }.toHashSet()
        val newFoods = parsed.pantryFoods.filter { existingFoodNames.add(it.name.trim().lowercase()) }
        if (newFoods.isNotEmpty()) {
            dao.insertFoodsIgnore(newFoods)
        }
        // What the user said a food contains, for foods this phone already has (the built-in ones, mostly).
        parsed.pantryFoods.filter { it.tags.isNotBlank() }.forEach { dao.fillMissingFoodTags(it.name.trim(), it.tags) }

        val existingRecipeNames = dao.getAllRecipeNames().map { it.trim().lowercase() }.toHashSet()
        var restoredRecipes = 0
        parsed.recipes.forEach { (rec, ings) ->
            if (existingRecipeNames.add(rec.name.trim().lowercase())) {
                dao.saveRecipeWithIngredients(rec, ings)
                restoredRecipes++
            }
        }

        if (parsed.workouts.isNotEmpty()) {
            dao.upsertWorkouts(parsed.workouts)
        }

        // Restored limits and reminders add to what's here; nothing already set on this phone is replaced.
        parsed.wellness?.let { saveWellnessSettings(loadWellnessSettings().mergedWith(it)) }
        val haveSkills = loadAiSkills()
        val haveNames = haveSkills.map { it.name.trim().lowercase() }.toSet()
        val newSkills = parsed.plugins.filter { it.name.trim().lowercase() !in haveNames }
        if (newSkills.isNotEmpty()) {
            val activeBefore = loadActiveSkillIds(haveSkills)
            saveAiSkills(haveSkills + newSkills)
            // Restored plugins start switched off, so a backup can't change the limits on its own.
            saveActiveSkillIds(activeBefore)
        }

        YakitateWidgetProvider.requestRefresh(appCtx)
        return BackupRestoreSummary(
            restoredLogs = newLogs.size,
            skippedDuplicateLogs = skippedDupLogs,
            restoredWeights = restoredWeights,
            restoredWaterDays = restoredWater,
            restoredFoods = newFoods.size,
            restoredRecipes = restoredRecipes,
            restoredWorkouts = parsed.workouts.size,
            restoredPlugins = newSkills.size
        )
    }

    private fun logDedupKey(log: FoodLogEntity): String =
        "${log.dateIso}|${log.mealSlot}|${log.name.trim().lowercase()}|${log.loggedAtEpochMs}|${HalfwayCheck.unmarkedOrigin(log.entryOrigin)}"

    // Natural Sentence / Voice Log & Recipe URL Importer
    suspend fun parseNaturalMealSentence(sentence: String): List<ParsedMealClause> {
        val catalog = dao.getAllFoodsSnapshot()
        return NaturalMealParser.parseSentence(sentence, catalog)
    }

    suspend fun importRecipeFromUrl(url: String): Result<ImportedRecipeDraft> {
        val catalog = dao.getAllFoodsSnapshot()
        return recipeUrlImporter.fetchAndParseUrl(url, catalog)
    }

    suspend fun parseRecipeIngredientText(
        title: String,
        servings: Double,
        rawLines: String
    ): ImportedRecipeDraft {
        val catalog = dao.getAllFoodsSnapshot()
        val lines = rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return recipeUrlImporter.parseIngredientLines(
            title = title,
            servings = servings,
            lines = lines,
            catalog = catalog
        )
    }
}
