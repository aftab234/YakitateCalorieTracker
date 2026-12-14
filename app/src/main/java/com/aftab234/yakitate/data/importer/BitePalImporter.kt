package com.aftab234.yakitate.data.importer

import android.content.Context
import android.net.Uri
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.data.db.YakitateDao
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

data class BitePalImportResult(
    val importedLogs: Int,
    val skippedDuplicates: Int,
    val skippedMalformed: Int,
    val addedPantryFoods: Int,
    val importedWeights: Int = 0,
    val importedProfile: ExternalProfileImport? = null,
    val importedWorkouts: Int = 0,
    val detectedSchemas: Set<ExternalCsvKind> = emptySet()
)

class BitePalImporter(
    private val context: Context,
    private val dao: YakitateDao
) {
    suspend fun importFromUri(uri: Uri): BitePalImportResult =
        importFromUris(listOf(uri))

    suspend fun importFromUris(uris: List<Uri>): BitePalImportResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) {
            return@withContext BitePalImportResult(0, 0, 0, 0)
        }

        val existingOrigins = dao.getBitePalEntryOrigins().toHashSet()
        val existingFoodKeys = dao.getAllFoodNames()
            .map { normalizeName(it) }
            .toHashSet()

        val newLogs = ArrayList<FoodLogEntity>()
        val newPantryFoods = ArrayList<FoodItemEntity>()
        val importedWeightEntries = ArrayList<WeightEntryEntity>()
        val importedWorkoutEntries = ArrayList<ExternalWorkoutEntry>()
        var importedProfile: ExternalProfileImport? = null
        var duplicates = 0
        var malformed = 0
        val schemas = LinkedHashSet<ExternalCsvKind>()
        val now = System.currentTimeMillis()

        for (uri in uris) {
            val rows = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitePalCsvParser.parseRawRows(stream)
            } ?: error("Unable to open selected CSV file")

            val kind = BitePalCsvParser.detectCsvKind(rows)
            schemas += kind

            when (kind) {
                ExternalCsvKind.DISHES,
                ExternalCsvKind.UNKNOWN -> {
                    val summary = BitePalCsvParser.parseDishes(rows)
                    malformed += summary.skippedMalformedRows
                    for (entry in summary.entries) {
                        val originKey = BitePalCsvParser.originKey(entry.dishId)
                        if (!existingOrigins.add(originKey)) {
                            duplicates++
                            continue
                        }

                        newLogs += FoodLogEntity(
                            dateIso = entry.dateIso,
                            mealSlot = entry.mealSlot.name,
                            foodItemId = null,
                            name = entry.title,
                            grams = entry.totalGrams,
                            kcal = entry.calories,
                            protein = entry.proteinsG,
                            carbs = entry.carbsG,
                            fat = entry.fatsG,
                            fiber = entry.fiberG,
                            sugars = entry.sugarsG,
                            saturatedFat = entry.saturatedFatG,
                            salt = entry.saltG,
                            sodiumMg = entry.sodiumMg,
                            extraNutrientsJson = NutrientCatalog.encodeNutrientMap(entry.extraNutrients),
                            loggedAtEpochMs = entry.loggedAtEpochMs,
                            entryOrigin = originKey
                        )

                        // Save uniquely named packaged LABEL items into Pantry, excluding generic placeholder names.
                        val key = normalizeName(entry.title)
                        if (entry.logType == "LABEL" &&
                            entry.calories > 0.0 &&
                            entry.totalGrams > 0.0 &&
                            key.isNotEmpty() &&
                            key !in BitePalCsvParser.genericTitleSet &&
                            existingFoodKeys.add(key)
                        ) {
                            val factor = 100.0 / entry.totalGrams
                            newPantryFoods += FoodItemEntity(
                                name = entry.title,
                                brand = entry.brand.ifBlank { "External Import" },
                                kcalPer100g = round1(entry.calories * factor),
                                proteinPer100g = round1(entry.proteinsG * factor),
                                carbsPer100g = round1(entry.carbsG * factor),
                                fatPer100g = round1(entry.fatsG * factor),
                                fiberPer100g = round1(entry.fiberG * factor),
                                sugarsPer100g = round1(entry.sugarsG * factor),
                                saturatedFatPer100g = round1(entry.saturatedFatG * factor),
                                saltPer100g = round1(entry.saltG * factor),
                                sodiumMgPer100g = round1(entry.sodiumMg * factor),
                                extraNutrientsJson = NutrientCatalog.encodeNutrientMap(
                                    NutrientCatalog.scaleNutrientMap(entry.extraNutrients, factor)
                                ),
                                servingSizeGrams = round1(entry.totalGrams),
                                servingLabel = "${entry.totalGrams.roundToInt()} g",
                                source = "EXTERNAL_IMPORT",
                                isVerifiedPantry = false
                            )
                        }
                    }
                }

                ExternalCsvKind.WEIGHTS -> {
                    val weights = BitePalCsvParser.parseWeights(rows)
                    weights.forEach { w ->
                        importedWeightEntries += WeightEntryEntity(
                            dateIso = w.dateIso,
                            weightKg = w.weightKg,
                            note = "External Import",
                            updatedAtEpochMs = now
                        )
                    }
                }

                ExternalCsvKind.PROFILE -> {
                    BitePalCsvParser.parseProfile(rows)?.let { importedProfile = it }
                }

                ExternalCsvKind.WORKOUTS -> {
                    importedWorkoutEntries += BitePalCsvParser.parseWorkouts(rows)
                }
            }
        }

        if (newLogs.isNotEmpty()) {
            newLogs.chunked(250).forEach { batch ->
                dao.insertLogs(batch)
            }
        }
        if (newPantryFoods.isNotEmpty()) {
            dao.insertFoodsIgnore(newPantryFoods)
        }
        importedWeightEntries.forEach { entry ->
            dao.upsertWeightEntry(entry)
        }
        if (importedWorkoutEntries.isNotEmpty()) {
            val zone = ZoneId.systemDefault()
            val workoutEntities = importedWorkoutEntries.map { w ->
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
            dao.upsertWorkouts(workoutEntities)
        }

        BitePalImportResult(
            importedLogs = newLogs.size,
            skippedDuplicates = duplicates,
            skippedMalformed = malformed,
            addedPantryFoods = newPantryFoods.size,
            importedWeights = importedWeightEntries.size,
            importedProfile = importedProfile,
            importedWorkouts = importedWorkoutEntries.size,
            detectedSchemas = schemas
        )
    }

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase(Locale.US)

    private fun round1(value: Double): Double =
        (value * 10.0).roundToInt() / 10.0
}
