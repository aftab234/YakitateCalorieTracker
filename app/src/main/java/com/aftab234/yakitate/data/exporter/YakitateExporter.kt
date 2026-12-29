package com.aftab234.yakitate.data.exporter

import android.content.Context
import android.net.Uri
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.RecipeEntity
import com.aftab234.yakitate.data.db.RecipeIngredientEntity
import com.aftab234.yakitate.data.db.RecipeWithIngredients
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.WellnessSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
private data class BackupGoalsDto(
    val kcalTarget: Int,
    val proteinTarget: Int,
    val carbsTarget: Int,
    val fatTarget: Int,
    val fiberTarget: Int,
    val waterTargetMl: Int,
    val fastingTargetHours: Int,
    val targetWeightKg: Double? = null,
    val activeBurnTargetKcal: Int = 400,
    val dailyStepsTarget: Int = 8000
)

@Serializable
private data class BackupFoodLogDto(
    val dateIso: String,
    val mealSlot: String,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sugars: Double,
    val saturatedFat: Double,
    val salt: Double,
    val sodiumMg: Double,
    val extraNutrientsJson: String,
    val loggedAtEpochMs: Long,
    val entryOrigin: String,
    val mealGroupId: String? = null,
    val mealGroupTitle: String? = null,
    val unit: String = "g",
    val servingSizeGrams: Double = 0.0
)

@Serializable
private data class BackupWaterDto(
    val dateIso: String,
    val totalMl: Int
)

@Serializable
private data class BackupWeightDto(
    val dateIso: String,
    val weightKg: Double,
    val note: String
)

@Serializable
private data class BackupPantryFoodDto(
    val barcode: String? = null,
    val name: String,
    val brand: String,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double,
    val sugarsPer100g: Double,
    val saturatedFatPer100g: Double,
    val saltPer100g: Double,
    val sodiumMgPer100g: Double,
    val extraNutrientsJson: String,
    val servingSizeGrams: Double,
    val servingLabel: String,
    val unit: String = "g",
    val source: String,
    val isVerifiedPantry: Boolean,
    val tags: String = ""
)

@Serializable
private data class BackupRecipeIngredientDto(
    val name: String,
    val grams: Double,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double
)

@Serializable
private data class BackupRecipeDto(
    val name: String,
    val servings: Double,
    val totalCookedGrams: Double,
    val notes: String,
    val ingredients: List<BackupRecipeIngredientDto>
)

@Serializable
private data class BackupWorkoutDto(
    val dateIso: String,
    val startEpochMs: Long,
    val workoutType: String,
    val durationMinutes: Double,
    val caloriesBurned: Double,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val source: String = "MANUAL",
    val externalKey: String
)

@Serializable
private data class YakitateFullBackupDto(
    val app: String = "Yakitate Calorie Tracker",
    val versionName: String,
    val exportedAtEpochMs: Long,
    val goals: BackupGoalsDto,
    val mealLogs: List<BackupFoodLogDto>,
    val waterLogs: List<BackupWaterDto>,
    val weightEntries: List<BackupWeightDto>,
    val pantryFoods: List<BackupPantryFoodDto>,
    val recipes: List<BackupRecipeDto>,
    val workouts: List<BackupWorkoutDto> = emptyList(),
    /** Limits, foods to avoid and reminders; missing in backups made before v1.11.0. */
    val wellness: WellnessSettings? = null,
    /** Only when the user chose to include them. */
    val plugins: List<AiSkillPlugin> = emptyList()
)

data class ParsedBackupData(
    val goal: DailyGoalEntity,
    val logs: List<FoodLogEntity>,
    val waterLogs: List<WaterLogEntity>,
    val weightEntries: List<WeightEntryEntity>,
    val pantryFoods: List<FoodItemEntity>,
    val recipes: List<Pair<RecipeEntity, List<RecipeIngredientEntity>>>,
    val workouts: List<WorkoutLogEntity>,
    val wellness: WellnessSettings? = null,
    val plugins: List<AiSkillPlugin> = emptyList()
)

object YakitateExporter {
    private val prettyJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun buildMealHistoryCsv(logs: List<FoodLogEntity>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "date,meal_slot,name,grams,kcal,protein_g,carbs_g,fat_g,fiber_g,sugars_g,saturated_fat_g,salt_g,sodium_mg,origin"
        )
        logs.forEach { log ->
            val fields = listOf(
                log.dateIso,
                log.mealSlot,
                log.name,
                fmt(log.grams),
                fmt(log.kcal),
                fmt(log.protein),
                fmt(log.carbs),
                fmt(log.fat),
                fmt(log.fiber),
                known(log, NutrientKnowledge.SUGARS),
                known(log, NutrientKnowledge.SATURATED_FAT),
                known(log, NutrientKnowledge.SALT),
                known(log, NutrientKnowledge.SODIUM),
                log.entryOrigin
            )
            sb.appendLine(fields.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun buildFullBackupJson(
        goal: DailyGoalEntity,
        logs: List<FoodLogEntity>,
        waterLogs: List<WaterLogEntity>,
        weightEntries: List<WeightEntryEntity>,
        userFoods: List<FoodItemEntity>,
        recipes: List<RecipeWithIngredients>,
        workouts: List<WorkoutLogEntity> = emptyList(),
        wellness: WellnessSettings? = null,
        plugins: List<AiSkillPlugin> = emptyList(),
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val dto = YakitateFullBackupDto(
            versionName = BuildConfig.VERSION_NAME,
            exportedAtEpochMs = exportedAtEpochMs,
            goals = BackupGoalsDto(
                kcalTarget = goal.kcalTarget,
                proteinTarget = goal.proteinTarget,
                carbsTarget = goal.carbsTarget,
                fatTarget = goal.fatTarget,
                fiberTarget = goal.fiberTarget,
                waterTargetMl = goal.waterTargetMl,
                fastingTargetHours = goal.fastingTargetHours,
                targetWeightKg = goal.targetWeightKg,
                activeBurnTargetKcal = goal.activeBurnTargetKcal,
                dailyStepsTarget = goal.dailyStepsTarget
            ),
            mealLogs = logs.map {
                BackupFoodLogDto(
                    dateIso = it.dateIso,
                    mealSlot = it.mealSlot,
                    name = it.name,
                    grams = it.grams,
                    kcal = it.kcal,
                    protein = it.protein,
                    carbs = it.carbs,
                    fat = it.fat,
                    fiber = it.fiber,
                    sugars = it.sugars,
                    saturatedFat = it.saturatedFat,
                    salt = it.salt,
                    sodiumMg = it.sodiumMg,
                    extraNutrientsJson = it.extraNutrientsJson,
                    loggedAtEpochMs = it.loggedAtEpochMs,
                    entryOrigin = it.entryOrigin,
                    mealGroupId = it.mealGroupId,
                    mealGroupTitle = it.mealGroupTitle,
                    unit = it.unit,
                    servingSizeGrams = it.servingSizeGrams
                )
            },
            waterLogs = waterLogs.map { BackupWaterDto(dateIso = it.dateIso, totalMl = it.totalMl) },
            weightEntries = weightEntries.map {
                BackupWeightDto(dateIso = it.dateIso, weightKg = it.weightKg, note = it.note)
            },
            pantryFoods = userFoods.map {
                BackupPantryFoodDto(
                    barcode = it.barcode,
                    name = it.name,
                    brand = it.brand,
                    kcalPer100g = it.kcalPer100g,
                    proteinPer100g = it.proteinPer100g,
                    carbsPer100g = it.carbsPer100g,
                    fatPer100g = it.fatPer100g,
                    fiberPer100g = it.fiberPer100g,
                    sugarsPer100g = it.sugarsPer100g,
                    saturatedFatPer100g = it.saturatedFatPer100g,
                    saltPer100g = it.saltPer100g,
                    sodiumMgPer100g = it.sodiumMgPer100g,
                    extraNutrientsJson = it.extraNutrientsJson,
                    servingSizeGrams = it.servingSizeGrams,
                    servingLabel = it.servingLabel,
                    unit = it.unit,
                    source = it.source,
                    isVerifiedPantry = it.isVerifiedPantry,
                    tags = it.tags
                )
            },
            recipes = recipes.map { rw ->
                BackupRecipeDto(
                    name = rw.recipe.name,
                    servings = rw.recipe.servings,
                    totalCookedGrams = rw.recipe.totalCookedGrams,
                    notes = rw.recipe.notes,
                    ingredients = rw.ingredients.map { ing ->
                        BackupRecipeIngredientDto(
                            name = ing.ingredientName,
                            grams = ing.grams,
                            kcalPer100g = ing.kcalPer100g,
                            proteinPer100g = ing.proteinPer100g,
                            carbsPer100g = ing.carbsPer100g,
                            fatPer100g = ing.fatPer100g,
                            fiberPer100g = ing.fiberPer100g
                        )
                    }
                )
            },
            workouts = workouts.map {
                BackupWorkoutDto(
                    dateIso = it.dateIso,
                    startEpochMs = it.startEpochMs,
                    workoutType = it.workoutType,
                    durationMinutes = it.durationMinutes,
                    caloriesBurned = it.caloriesBurned,
                    steps = it.steps,
                    distanceKm = it.distanceKm,
                    source = it.source,
                    externalKey = it.externalKey
                )
            },
            wellness = wellness,
            plugins = plugins
        )
        return prettyJson.encodeToString(dto)
    }

    fun parseFullBackupJson(rawJson: String): ParsedBackupData {
        val dto = prettyJson.decodeFromString<YakitateFullBackupDto>(rawJson)
        val goal = DailyGoalEntity(
            id = 1,
            kcalTarget = dto.goals.kcalTarget,
            proteinTarget = dto.goals.proteinTarget,
            carbsTarget = dto.goals.carbsTarget,
            fatTarget = dto.goals.fatTarget,
            fiberTarget = dto.goals.fiberTarget,
            waterTargetMl = dto.goals.waterTargetMl,
            fastingTargetHours = dto.goals.fastingTargetHours,
            targetWeightKg = dto.goals.targetWeightKg,
            activeBurnTargetKcal = dto.goals.activeBurnTargetKcal,
            dailyStepsTarget = dto.goals.dailyStepsTarget
        )
        val logs = dto.mealLogs.map {
            FoodLogEntity(
                dateIso = it.dateIso,
                mealSlot = it.mealSlot,
                foodItemId = null,
                name = it.name,
                grams = it.grams,
                kcal = it.kcal,
                protein = it.protein,
                carbs = it.carbs,
                fat = it.fat,
                fiber = it.fiber,
                sugars = it.sugars,
                saturatedFat = it.saturatedFat,
                salt = it.salt,
                sodiumMg = it.sodiumMg,
                extraNutrientsJson = it.extraNutrientsJson,
                loggedAtEpochMs = it.loggedAtEpochMs,
                entryOrigin = it.entryOrigin,
                mealGroupId = it.mealGroupId,
                mealGroupTitle = it.mealGroupTitle,
                unit = it.unit,
                servingSizeGrams = it.servingSizeGrams
            )
        }
        val water = dto.waterLogs.map { WaterLogEntity(dateIso = it.dateIso, totalMl = it.totalMl) }
        val weights = dto.weightEntries.map {
            WeightEntryEntity(dateIso = it.dateIso, weightKg = it.weightKg, note = it.note)
        }
        val foods = dto.pantryFoods.map {
            FoodItemEntity(
                barcode = it.barcode,
                name = it.name,
                brand = it.brand,
                kcalPer100g = it.kcalPer100g,
                proteinPer100g = it.proteinPer100g,
                carbsPer100g = it.carbsPer100g,
                fatPer100g = it.fatPer100g,
                fiberPer100g = it.fiberPer100g,
                sugarsPer100g = it.sugarsPer100g,
                saturatedFatPer100g = it.saturatedFatPer100g,
                saltPer100g = it.saltPer100g,
                sodiumMgPer100g = it.sodiumMgPer100g,
                extraNutrientsJson = it.extraNutrientsJson,
                servingSizeGrams = it.servingSizeGrams,
                servingLabel = it.servingLabel,
                unit = it.unit,
                source = it.source,
                isVerifiedPantry = it.isVerifiedPantry,
                tags = it.tags
            )
        }
        val recipes = dto.recipes.map { r ->
            val entity = RecipeEntity(
                name = r.name,
                servings = r.servings,
                totalCookedGrams = r.totalCookedGrams,
                notes = r.notes
            )
            val ings = r.ingredients.map { ing ->
                RecipeIngredientEntity(
                    recipeId = 0L,
                    foodItemId = null,
                    ingredientName = ing.name,
                    grams = ing.grams,
                    kcalPer100g = ing.kcalPer100g,
                    proteinPer100g = ing.proteinPer100g,
                    carbsPer100g = ing.carbsPer100g,
                    fatPer100g = ing.fatPer100g,
                    fiberPer100g = ing.fiberPer100g
                )
            }
            entity to ings
        }
        val workouts = dto.workouts.map { w ->
            WorkoutLogEntity(
                dateIso = w.dateIso,
                startEpochMs = w.startEpochMs,
                workoutType = w.workoutType,
                durationMinutes = w.durationMinutes,
                caloriesBurned = w.caloriesBurned,
                steps = w.steps,
                distanceKm = w.distanceKm,
                source = w.source,
                externalKey = w.externalKey
            )
        }
        return ParsedBackupData(
            goal = goal,
            logs = logs,
            waterLogs = water,
            weightEntries = weights,
            pantryFoods = foods,
            recipes = recipes,
            workouts = workouts,
            wellness = dto.wellness,
            plugins = dto.plugins
        )
    }

    suspend fun writeTextToUri(context: Context, uri: Uri, content: String) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: error("Unable to open destination file")
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Unable to read selected backup file")
    }

    /** Blank rather than 0 when the amount isn't known. */
    private fun known(log: FoodLogEntity, key: String): String = NutrientKnowledge.amountOf(log, key)?.let { fmt(it) }.orEmpty()

    private fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)

    private fun escapeCsv(raw: String): String {
        val needsQuote = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuote) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
