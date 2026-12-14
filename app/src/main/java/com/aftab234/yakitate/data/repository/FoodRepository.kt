package com.aftab234.yakitate.data.repository

import android.content.Context
import android.net.Uri
import com.aftab234.yakitate.data.db.CuratedFoodSeeder
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.data.db.FastingSessionEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.ImportResult
import com.aftab234.yakitate.data.db.OfflineBundleImporter
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.YakitateDao
import com.aftab234.yakitate.data.exporter.YakitateExporter
import com.aftab234.yakitate.data.importer.BitePalImportResult
import com.aftab234.yakitate.data.importer.BitePalImporter
import com.aftab234.yakitate.data.remote.ImportedRecipeDraft
import com.aftab234.yakitate.data.remote.OpenFoodFactsClient
import com.aftab234.yakitate.data.remote.RecipeUrlImporter
import com.aftab234.yakitate.data.security.SecureKeyStore
import com.aftab234.yakitate.data.vision.PlateVisionAnalyzer
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.domain.nutrition.ExtrapolationProposal
import com.aftab234.yakitate.domain.nutrition.MajorNutrientKey
import com.aftab234.yakitate.domain.nutrition.MajorNutrientsPer100g
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.NaturalMealParser
import com.aftab234.yakitate.domain.wellness.ParsedMealClause
import com.aftab234.yakitate.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface BarcodeLookupResult {
    data class Hit(val food: FoodItemEntity, val fromLocalCache: Boolean) : BarcodeLookupResult
    data class NotFound(val barcode: String, val errorMessage: String? = null) : BarcodeLookupResult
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
    appContext: Context? = null
) {
    private val companionPrefs = appContext?.getSharedPreferences("yakitate_companion_prefs", Context.MODE_PRIVATE)
    suspend fun initializeDatabase() {
        seeder.seedIfEmpty()
        bundleImporter.importFromAssetIfPresent()
    }

    fun observeLogsForDate(dateIso: String): Flow<List<FoodLogEntity>> =
        dao.observeLogsForDate(dateIso)

    fun observeDailyGoal(): Flow<DailyGoalEntity> =
        dao.observeDailyGoal().map { it ?: DailyGoalEntity() }

    suspend fun saveDailyGoal(goal: DailyGoalEntity) {
        dao.upsertDailyGoal(goal.copy(id = 1))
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
        origin: String
    ) {
        val ratio = grams.coerceAtLeast(0.0) / 100.0
        val resolvedSodiumMgPer100g = when {
            food.sodiumMgPer100g > 0.0 -> food.sodiumMgPer100g
            food.saltPer100g > 0.0 -> NutrientCatalog.saltGramsToSodiumMg(food.saltPer100g)
            else -> 0.0
        }
        val resolvedSaltPer100g = when {
            food.saltPer100g > 0.0 -> food.saltPer100g
            food.sodiumMgPer100g > 0.0 -> NutrientCatalog.sodiumMgToSaltGrams(food.sodiumMgPer100g)
            else -> 0.0
        }
        val extraPer100g = NutrientCatalog.decodeNutrientMap(food.extraNutrientsJson)
        val scaledExtraJson = NutrientCatalog.encodeNutrientMap(
            NutrientCatalog.scaleNutrientMap(extraPer100g, ratio)
        )
        dao.insertLog(
            FoodLogEntity(
                dateIso = dateIso,
                mealSlot = mealSlot,
                foodItemId = food.id.takeIf { it > 0L },
                name = if (food.brand.isNotBlank()) "${food.name} (${food.brand})" else food.name,
                grams = grams,
                kcal = food.kcalPer100g * ratio,
                protein = food.proteinPer100g * ratio,
                carbs = food.carbsPer100g * ratio,
                fat = food.fatPer100g * ratio,
                fiber = food.fiberPer100g * ratio,
                sugars = food.sugarsPer100g * ratio,
                saturatedFat = food.saturatedFatPer100g * ratio,
                salt = resolvedSaltPer100g * ratio,
                sodiumMg = resolvedSodiumMgPer100g * ratio,
                extraNutrientsJson = scaledExtraJson,
                loggedAtEpochMs = System.currentTimeMillis(),
                entryOrigin = origin
            )
        )
    }

    suspend fun insertDirectLog(log: FoodLogEntity) {
        dao.insertLog(log)
    }

    suspend fun updateLog(log: FoodLogEntity) {
        dao.updateLog(log)
    }

    suspend fun deleteLog(log: FoodLogEntity) {
        dao.deleteLog(log)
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

    suspend fun importBitePalCsv(uri: Uri): BitePalImportResult = bitePalImporter.importFromUri(uri)

    fun loadVisionProviders(): List<ProviderConfig> = keyStore.loadProviderConfigs()

    fun saveVisionProviders(configs: List<ProviderConfig>) {
        keyStore.saveProviderConfigs(configs)
    }

    suspend fun analyzePlateJpeg(jpegBytes: ByteArray): Result<PlateVisionResult> {
        val configs = keyStore.loadProviderConfigs()
        return plateVision.analyzePlateJpeg(jpegBytes, configs)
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
    }

    suspend fun deleteWeightEntry(entry: WeightEntryEntity) {
        dao.deleteWeightEntry(entry)
    }

    fun observeActiveFast(): Flow<FastingSessionEntity?> = dao.observeActiveFast()

    fun observeRecentFasts(): Flow<List<FastingSessionEntity>> = dao.observeRecentFasts()

    suspend fun startFast(targetHours: Int): Long {
        val now = System.currentTimeMillis()
        dao.getActiveFastSnapshot()?.let { active ->
            dao.updateFast(active.copy(endEpochMs = now))
        }
        return dao.insertFast(
            FastingSessionEntity(
                startEpochMs = now,
                endEpochMs = null,
                targetHours = targetHours.coerceIn(8, 36)
            )
        )
    }

    suspend fun endActiveFast(): Boolean {
        val active = dao.getActiveFastSnapshot() ?: return false
        dao.updateFast(active.copy(endEpochMs = System.currentTimeMillis()))
        return true
    }

    fun observeMensaFoods(): Flow<List<FoodItemEntity>> = dao.observeMensaFoods()

    fun observeRecentLogsForHistory(): Flow<List<FoodLogEntity>> = dao.observeRecentLogsForHistory()

    fun loadSelectedOutfit(): CompanionOutfit =
        CompanionOutfit.fromId(companionPrefs?.getString("selected_outfit", null))

    fun saveSelectedOutfit(outfit: CompanionOutfit) {
        companionPrefs?.edit()?.putString("selected_outfit", outfit.id)?.apply()
    }

    fun loadAppLanguage(): AppLanguage =
        AppLanguage.fromCode(companionPrefs?.getString("app_language", null))

    fun saveAppLanguage(language: AppLanguage) {
        companionPrefs?.edit()?.putString("app_language", language.code)?.apply()
    }

    // Export (CSV / JSON)
    suspend fun exportMealHistoryCsv(context: Context, uri: Uri): Int {
        val logs = dao.getAllLogs()
        val csv = YakitateExporter.buildMealHistoryCsv(logs)
        YakitateExporter.writeTextToUri(context, uri, csv)
        return logs.size
    }

    suspend fun exportFullBackupJson(context: Context, uri: Uri): Int {
        val goal = dao.getDailyGoalSnapshot() ?: DailyGoalEntity()
        val logs = dao.getAllLogs()
        val water = dao.getAllWaterLogs()
        val weights = dao.getAllWeightEntries()
        val userFoods = dao.getAllUserFoods()
        val recipes = dao.getAllRecipesWithIngredientsSnapshot()
        val jsonStr = YakitateExporter.buildFullBackupJson(
            goal = goal,
            logs = logs,
            waterLogs = water,
            weightEntries = weights,
            userFoods = userFoods,
            recipes = recipes
        )
        YakitateExporter.writeTextToUri(context, uri, jsonStr)
        return logs.size
    }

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
