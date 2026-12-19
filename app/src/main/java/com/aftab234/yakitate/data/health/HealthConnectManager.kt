package com.aftab234.yakitate.data.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Volume
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.WeightEntryEntity
import com.aftab234.yakitate.data.db.WorkoutLogEntity
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.wellness.DailyActivitySnapshot
import com.aftab234.yakitate.domain.wellness.HealthConnectAvailability
import com.aftab234.yakitate.domain.wellness.HealthConnectMapper
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToLong

class HealthConnectManager(context: Context) {

    private val appCtx = context.applicationContext

    val requiredPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(NutritionRecord::class),
        HealthPermission.getWritePermission(HydrationRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class)
    )

    val coreReadPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class)
    )

    fun checkAvailability(): HealthConnectAvailability {
        val status = runCatching {
            HealthConnectClient.getSdkStatus(appCtx, HEALTH_CONNECT_PROVIDER_PKG)
        }.getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

        return when (status) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return null
        return runCatching { HealthConnectClient.getOrCreate(appCtx) }.getOrNull()
    }

    fun buildSettingsOrInstallIntent(): Intent {
        return if (checkAvailability() == HealthConnectAvailability.UPDATE_REQUIRED) {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$HEALTH_CONNECT_PROVIDER_PKG&url=healthconnect%3A%2F%2Fonboarding")
            ).apply {
                setPackage("com.android.vending")
                putExtra("overlay", true)
                putExtra("callerId", appCtx.packageName)
            }
        } else {
            HealthConnectClient.getHealthConnectManageDataIntent(appCtx)
        }
    }

    suspend fun getGrantedPermissions(): Set<String> {
        val client = getClientOrNull() ?: return emptySet()
        return runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
    }

    suspend fun hasAnyReadPermission(): Boolean {
        val granted = getGrantedPermissions()
        return coreReadPermissions.any { it in granted }
    }

    suspend fun readDailyStepsAndActiveKcal(date: LocalDate): DailyActivitySnapshot {
        val client = getClientOrNull() ?: return DailyActivitySnapshot(dateIso = date.toString())
        val granted = getGrantedPermissions()
        val canSteps = HealthPermission.getReadPermission(StepsRecord::class) in granted
        val canBurn = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted
        if (!canSteps && !canBurn) return DailyActivitySnapshot(dateIso = date.toString())

        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val metrics = buildSet {
            if (canSteps) add(StepsRecord.COUNT_TOTAL)
            if (canBurn) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
        }

        return runCatching {
            val res = client.aggregate(
                AggregateRequest(
                    metrics = metrics,
                    timeRangeFilter = TimeRangeFilter.between(start, end)
                )
            )
            val steps = if (canSteps) (res[StepsRecord.COUNT_TOTAL] ?: 0L) else 0L
            val activeKcal = if (canBurn) (res[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0) else 0.0
            DailyActivitySnapshot(
                dateIso = date.toString(),
                steps = steps.coerceAtLeast(0L),
                activeKcal = activeKcal.coerceAtLeast(0.0)
            )
        }.getOrDefault(DailyActivitySnapshot(dateIso = date.toString()))
    }

    suspend fun readRecentWorkouts(daysBack: Long = 30, isItalian: Boolean = false): List<WorkoutLogEntity> {
        val client = getClientOrNull() ?: return emptyList()
        val granted = getGrantedPermissions()
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) !in granted) return emptyList()
        val canBurn = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) in granted

        val now = Instant.now()
        val start = now.minus(Duration.ofDays(daysBack.coerceIn(1L, 365L)))
        val zone = ZoneId.systemDefault()

        return runCatching {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now)
                )
            )
            // Skip echoing back sessions that Yakitate itself wrote locally
            response.records
                .filter { it.metadata.dataOrigin.packageName != appCtx.packageName }
                .map { session ->
                    val recId = session.metadata.id
                val dateIso = session.startTime.atZone(zone).toLocalDate().toString()
                val durationMin = Duration.between(session.startTime, session.endTime).toMinutes()
                    .coerceAtLeast(1L).toDouble()
                val kcalBurned = if (canBurn) {
                    runCatching {
                        client.aggregate(
                            AggregateRequest(
                                metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                                timeRangeFilter = TimeRangeFilter.between(session.startTime, session.endTime)
                            )
                        )[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories ?: 0.0
                    }.getOrDefault(0.0)
                } else 0.0
                val title = session.title?.takeIf { it.isNotBlank() }
                    ?: HealthConnectMapper.mapExerciseTypeLabel(session.exerciseType, isItalian)
                WorkoutLogEntity(
                    dateIso = dateIso,
                    startEpochMs = session.startTime.toEpochMilli(),
                    workoutType = title,
                    durationMinutes = durationMin,
                    caloriesBurned = kcalBurned.coerceAtLeast(0.0),
                    source = "HEALTH_CONNECT",
                    externalKey = "hc_$recId"
                )
            }.filterNot { it.source == "MANUAL" }
        }.getOrDefault(emptyList())
    }

    suspend fun readRecentWeights(daysBack: Long = 90): List<WeightEntryEntity> {
        val client = getClientOrNull() ?: return emptyList()
        val granted = getGrantedPermissions()
        if (HealthPermission.getReadPermission(WeightRecord::class) !in granted) return emptyList()

        val now = Instant.now()
        val start = now.minus(Duration.ofDays(daysBack.coerceIn(1L, 365L)))
        val zone = ZoneId.systemDefault()

        return runCatching {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = WeightRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now)
                )
            )
            val byDate = linkedMapOf<String, Pair<Instant, WeightEntryEntity>>()
            for (rec in response.records) {
                if (rec.metadata.dataOrigin.packageName == appCtx.packageName) continue
                val dateIso = rec.time.atZone(zone).toLocalDate().toString()
                val kg = ((rec.weight.inKilograms * 10.0).roundToLong() / 10.0)
                if (kg <= 0.0) continue
                val prev = byDate[dateIso]
                if (prev == null || rec.time.isAfter(prev.first)) {
                    byDate[dateIso] = rec.time to WeightEntryEntity(
                        dateIso = dateIso,
                        weightKg = kg,
                        note = "Health Connect",
                        updatedAtEpochMs = rec.time.toEpochMilli()
                    )
                }
            }
            byDate.values.map { it.second }
        }.getOrDefault(emptyList())
    }

    suspend fun writeNutritionLog(log: FoodLogEntity) {
        val client = getClientOrNull() ?: return
        val granted = getGrantedPermissions()
        if (HealthPermission.getWritePermission(NutritionRecord::class) !in granted) return
        if (log.kcal <= 0.0 && log.protein <= 0.0 && log.carbs <= 0.0 && log.fat <= 0.0) return

        runCatching {
            val zone = ZoneId.systemDefault()
            val end = Instant.ofEpochMilli(
                resolveTargetEpochMs(log.dateIso, log.loggedAtEpochMs, zone)
            )
            val start = end.minusSeconds(60)
            val offset = zone.rules.getOffset(end)
            val extras = NutrientCatalog.decodeNutrientMap(log.extraNutrientsJson)
            val caffeineMg = extras["caffeine_mg"] ?: 0.0
            val mealType = when (runCatching { MealSlot.valueOf(log.mealSlot) }.getOrNull()) {
                MealSlot.BREAKFAST -> MealType.MEAL_TYPE_BREAKFAST
                MealSlot.LUNCH -> MealType.MEAL_TYPE_LUNCH
                MealSlot.DINNER -> MealType.MEAL_TYPE_DINNER
                MealSlot.SNACK,
                MealSlot.BEVERAGES,
                null -> MealType.MEAL_TYPE_SNACK
            }
            val record = NutritionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                mealType = mealType,
                name = log.name.take(120),
                energy = Energy.kilocalories(log.kcal.coerceAtLeast(0.0)),
                protein = log.protein.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                totalCarbohydrate = log.carbs.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                totalFat = log.fat.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                dietaryFiber = log.fiber.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                sugar = log.sugars.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                saturatedFat = log.saturatedFat.takeIf { it > 0.0 }?.let { Mass.grams(it) },
                sodium = log.sodiumMg.takeIf { it > 0.0 }?.let { Mass.milligrams(it) },
                caffeine = caffeineMg.takeIf { it > 0.0 }?.let { Mass.milligrams(it) },
                metadata = Metadata.manualEntry(
                    clientRecordId = "yakitate_log_${log.dateIso}_${log.loggedAtEpochMs}_${log.name.hashCode()}"
                )
            )
            client.insertRecords(listOf(record))
        }
    }

    suspend fun writeHydrationDeltaMl(dateIso: String, deltaMl: Int) {
        if (deltaMl <= 0) return
        val client = getClientOrNull() ?: return
        val granted = getGrantedPermissions()
        if (HealthPermission.getWritePermission(HydrationRecord::class) !in granted) return

        runCatching {
            val zone = ZoneId.systemDefault()
            val nowMs = System.currentTimeMillis()
            val end = Instant.ofEpochMilli(resolveTargetEpochMs(dateIso, nowMs, zone))
            val start = end.minusSeconds(30)
            val offset = zone.rules.getOffset(end)
            val rec = HydrationRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                volume = Volume.liters(deltaMl / 1000.0),
                metadata = Metadata.manualEntry(clientRecordId = "yakitate_water_${dateIso}_$nowMs")
            )
            client.insertRecords(listOf(rec))
        }
    }

    suspend fun writeWeightKg(dateIso: String, weightKg: Double) {
        if (weightKg <= 0.0) return
        val client = getClientOrNull() ?: return
        val granted = getGrantedPermissions()
        if (HealthPermission.getWritePermission(WeightRecord::class) !in granted) return

        runCatching {
            val zone = ZoneId.systemDefault()
            val time = Instant.ofEpochMilli(resolveTargetEpochMs(dateIso, System.currentTimeMillis(), zone))
            val rec = WeightRecord(
                time = time,
                zoneOffset = zone.rules.getOffset(time),
                weight = Mass.kilograms(weightKg),
                metadata = Metadata.manualEntry(clientRecordId = "yakitate_weight_$dateIso")
            )
            client.insertRecords(listOf(rec))
        }
    }

    suspend fun writeWorkout(workout: WorkoutLogEntity) {
        val client = getClientOrNull() ?: return
        val granted = getGrantedPermissions()
        if (HealthPermission.getWritePermission(ExerciseSessionRecord::class) !in granted) return

        runCatching {
            val zone = ZoneId.systemDefault()
            val start = Instant.ofEpochMilli(workout.startEpochMs)
            val end = start.plusSeconds((workout.durationMinutes.coerceAtLeast(1.0) * 60.0).toLong())
            val offset = zone.rules.getOffset(start)
            val exType = mapTitleToExerciseType(workout.workoutType)
            val rec = ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                exerciseType = exType,
                title = workout.workoutType,
                metadata = Metadata.manualEntry(clientRecordId = "yakitate_workout_${workout.externalKey}")
            )
            val toInsert = buildList {
                add(rec)
                if (workout.caloriesBurned > 0.0 &&
                    HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class) in granted
                ) {
                    add(
                        ActiveCaloriesBurnedRecord(
                            startTime = start,
                            startZoneOffset = offset,
                            endTime = end,
                            endZoneOffset = offset,
                            energy = Energy.kilocalories(workout.caloriesBurned),
                            metadata = Metadata.manualEntry(clientRecordId = "yakitate_burn_${workout.externalKey}")
                        )
                    )
                }
            }
            client.insertRecords(toInsert)
        }
    }

    private fun mapTitleToExerciseType(title: String): Int {
        val l = title.lowercase()
        return when {
            "walk" in l || "cammin" in l -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING
            "run" in l || "corsa" in l -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
            "cycl" in l || "bik" in l || "cicl" in l -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING
            "strength" in l || "gym" in l || "pesi" in l || "forza" in l -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
            "yoga" in l -> ExerciseSessionRecord.EXERCISE_TYPE_YOGA
            "swim" in l || "nuot" in l -> ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL
            "hik" in l || "trek" in l -> ExerciseSessionRecord.EXERCISE_TYPE_HIKING
            "hiit" in l -> ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
            "foot" in l || "soccer" in l || "calcio" in l -> ExerciseSessionRecord.EXERCISE_TYPE_SOCCER
            else -> ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT
        }
    }

    private fun resolveTargetEpochMs(dateIso: String, candidateEpochMs: Long, zone: ZoneId): Long {
        val todayIso = LocalDate.now(zone).toString()
        if (dateIso == todayIso) return candidateEpochMs
        // Entries logged for another day now carry their real meal time; keep it when it falls on that day.
        val candidateDateIso = runCatching {
            java.time.Instant.ofEpochMilli(candidateEpochMs).atZone(zone).toLocalDate().toString()
        }.getOrNull()
        if (candidateDateIso == dateIso) return candidateEpochMs
        return runCatching {
            LocalDate.parse(dateIso).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }.getOrDefault(candidateEpochMs)
    }

    companion object {
        const val HEALTH_CONNECT_PROVIDER_PKG = "com.google.android.apps.healthdata"
    }
}
