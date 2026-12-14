package com.aftab234.yakitate.data.importer

import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
data class BitePalIngredientDto(
    val name: String = "",
    val brand: String? = null,
    @SerialName("weight_g") val weightG: Double? = null,
    val servings: Double? = null,
    @SerialName("is_liquid") val isLiquid: Boolean = false,
    val calories: Double = 0.0,
    @SerialName("carbs_g") val carbsG: Double = 0.0,
    @SerialName("proteins_g") val proteinsG: Double = 0.0,
    @SerialName("fats_g") val fatsG: Double = 0.0,
    @SerialName("fiber_g") val fiberG: Double? = null,
    @SerialName("sugars_g") val sugarsG: Double? = null,
    @SerialName("added_sugars_g") val addedSugarsG: Double? = null,
    @SerialName("saturated_fats_g") val saturatedFatsG: Double? = null,
    @SerialName("trans_fats_g") val transFatsG: Double? = null,
    @SerialName("salt_g") val saltG: Double? = null,
    @SerialName("sodium_mg") val sodiumMg: Double? = null,
    @SerialName("caffeine_mg") val caffeineMg: Double? = null
)

data class BitePalDishEntry(
    val dishId: String,
    val dateIso: String,
    val loggedAtEpochMs: Long,
    val mealSlot: MealSlot,
    val logType: String,
    val foodType: String,
    val title: String,
    val brand: String,
    val calories: Double,
    val carbsG: Double,
    val proteinsG: Double,
    val fatsG: Double,
    val fiberG: Double,
    val sugarsG: Double,
    val saturatedFatG: Double,
    val saltG: Double,
    val sodiumMg: Double,
    val extraNutrients: Map<String, Double>,
    val totalGrams: Double,
    val ingredients: List<BitePalIngredientDto>
)

data class BitePalParseSummary(
    val entries: List<BitePalDishEntry>,
    val skippedMalformedRows: Int
)

enum class ExternalCsvKind {
    DISHES,
    WEIGHTS,
    PROFILE,
    WORKOUTS,
    UNKNOWN
}

data class ExternalWeightEntry(
    val dateIso: String,
    val weightKg: Double
)

data class ExternalProfileImport(
    val gender: String?,
    val ageYears: Int?,
    val heightCm: Double?,
    val currentWeightKg: Double?,
    val targetWeightKg: Double?,
    val activityLevel: String?,
    val weeklyPaceKg: Double?,
    val fastingHours: Int?,
    val excludedIngredients: List<String>,
    val mascotName: String?
)

@Serializable
data class ExternalWorkoutEntry(
    val startAt: String,
    val dateIso: String,
    val workoutType: String,
    val durationMinutes: Double,
    val calories: Double,
    val steps: Int,
    val distanceKm: Double
)

object BitePalCsvParser {
    const val ORIGIN_PREFIX = "EXTERNAL_CSV:"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("yyyy-MM-dd['T'][ ]HH:mm")
        .optionalStart()
        .appendPattern(":ss")
        .optionalStart()
        .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
        .optionalEnd()
        .optionalEnd()
        .toFormatter(Locale.US)

    internal val genericTitleSet = setOf(
        "label",
        "nutrition label",
        "nutrition information label",
        "lidl nutrition information",
        "nutrition information",
        "nutrition facts",
        "nutrition facts sauce",
        "food label",
        "package label",
        "imported meal",
        "unknown"
    )

    fun originKey(dishId: String): String = "$ORIGIN_PREFIX${dishId.trim()}"

    fun parseRawRows(input: InputStream): List<List<String>> {
        val reader = BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8))
        return parseRfc4180Rows(reader)
    }

    fun detectCsvKind(rows: List<List<String>>): ExternalCsvKind {
        if (rows.isEmpty()) return ExternalCsvKind.UNKNOWN
        val headers = rows.first()
            .map { it.removePrefix("\uFEFF").trim().lowercase(Locale.US) }
            .toSet()
        return when {
            "dish_id" in headers -> ExternalCsvKind.DISHES
            "workout_type" in headers || ("start_at" in headers && "duration_minutes" in headers) -> ExternalCsvKind.WORKOUTS
            "weight" in headers && "created_date" in headers -> ExternalCsvKind.WEIGHTS
            "target_weight" in headers || "age_years" in headers || "pet_name" in headers -> ExternalCsvKind.PROFILE
            else -> ExternalCsvKind.UNKNOWN
        }
    }

    fun parse(input: InputStream, zoneId: ZoneId = ZoneId.systemDefault()): BitePalParseSummary {
        return parseDishes(parseRawRows(input), zoneId)
    }

    fun parse(reader: BufferedReader, zoneId: ZoneId = ZoneId.systemDefault()): BitePalParseSummary {
        return parseDishes(parseRfc4180Rows(reader), zoneId)
    }

    fun parseDishes(rows: List<List<String>>, zoneId: ZoneId = ZoneId.systemDefault()): BitePalParseSummary {
        if (rows.isEmpty()) {
            return BitePalParseSummary(entries = emptyList(), skippedMalformedRows = 0)
        }

        val headerIndex = mutableMapOf<String, Int>()
        rows.first().forEachIndexed { idx, col ->
            val normalized = col.removePrefix("\uFEFF").trim().lowercase(Locale.US)
            if (normalized.isNotEmpty()) {
                headerIndex[normalized] = idx
            }
        }

        val dishIdIdx = headerIndex["dish_id"] ?: 0
        val createdIdx = headerIndex["created_date"] ?: 1
        val logTypeIdx = headerIndex["log_type"] ?: 2
        val foodTypeIdx = headerIndex["food_type"] ?: 3
        val titleIdx = headerIndex["title"] ?: 4
        val caloriesIdx = headerIndex["calories"] ?: 6
        val carbsIdx = headerIndex["carbs_g"] ?: 10
        val proteinsIdx = headerIndex["proteins_g"] ?: 11
        val fatsIdx = headerIndex["fats_g"] ?: 12
        val fiberIdx = headerIndex["fiber_g"] ?: 13
        val ingredientsIdx = headerIndex["ingredients"] ?: (rows.first().lastIndex)

        val entries = ArrayList<BitePalDishEntry>(rows.size)
        var skipped = 0

        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            val dishId = row.getOrNull(dishIdIdx)?.trim().orEmpty()
            val createdRaw = row.getOrNull(createdIdx)?.trim().orEmpty()
            if (dishId.isEmpty() || createdRaw.isEmpty()) {
                skipped++
                continue
            }

            val parsedDateTime = parseTimestamp(createdRaw)
            val dateIso = parsedDateTime?.toLocalDate()?.toString()
                ?: Regex("""^(\d{4}-\d{2}-\d{2})""").find(createdRaw)?.groupValues?.get(1)
            if (dateIso == null) {
                skipped++
                continue
            }

            val epochMs = parsedDateTime
                ?.atZone(zoneId)
                ?.toInstant()
                ?.toEpochMilli()
                ?: LocalDate.parse(dateIso).atStartOfDay(zoneId).toInstant().toEpochMilli()

            val logType = row.getOrNull(logTypeIdx)?.trim()?.uppercase(Locale.US).orEmpty()
            val foodType = row.getOrNull(foodTypeIdx)?.trim()?.lowercase(Locale.US).orEmpty()
            val rawTitle = row.getOrNull(titleIdx)?.trim().orEmpty()

            val calories = row.getOrNull(caloriesIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val carbsG = row.getOrNull(carbsIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val proteinsG = row.getOrNull(proteinsIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val fatsG = row.getOrNull(fatsIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val fiberG = row.getOrNull(fiberIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

            val ingredients = parseIngredients(row.getOrNull(ingredientsIdx))
            val title = resolveTitle(rawTitle, ingredients)
            val brand = ingredients.firstNotNullOfOrNull { it.brand?.trim()?.takeIf(String::isNotEmpty) }.orEmpty()
            val ingredientWeight = ingredients.sumOf { it.weightG?.takeIf { w -> w > 0.0 } ?: 0.0 }
            val totalGrams = if (ingredientWeight > 0.0) ingredientWeight else 100.0

            val sugarsG = ingredients.sumOf { it.sugarsG?.coerceAtLeast(0.0) ?: 0.0 }
            val satFatG = ingredients.sumOf { it.saturatedFatsG?.coerceAtLeast(0.0) ?: 0.0 }
            val saltRaw = ingredients.sumOf { it.saltG?.coerceAtLeast(0.0) ?: 0.0 }
            val sodiumRaw = ingredients.sumOf { it.sodiumMg?.coerceAtLeast(0.0) ?: 0.0 }
            val sodiumMg = if (sodiumRaw > 0.0) sodiumRaw else NutrientCatalog.saltGramsToSodiumMg(saltRaw)
            val saltG = if (saltRaw > 0.0) saltRaw else NutrientCatalog.sodiumMgToSaltGrams(sodiumMg)

            val extraMap = linkedMapOf<String, Double>()
            val addedSugars = ingredients.sumOf { it.addedSugarsG?.coerceAtLeast(0.0) ?: 0.0 }
            val transFats = ingredients.sumOf { it.transFatsG?.coerceAtLeast(0.0) ?: 0.0 }
            val caffeine = ingredients.sumOf { it.caffeineMg?.coerceAtLeast(0.0) ?: 0.0 }
            if (addedSugars > 0.0) extraMap["added_sugars_g"] = addedSugars
            if (transFats > 0.0) extraMap["trans_fat_g"] = transFats
            if (caffeine > 0.0) extraMap["caffeine_mg"] = caffeine

            val mealSlot = inferMealSlot(
                foodType = foodType,
                hour = parsedDateTime?.hour ?: 12
            )

            entries += BitePalDishEntry(
                dishId = dishId,
                dateIso = dateIso,
                loggedAtEpochMs = epochMs,
                mealSlot = mealSlot,
                logType = logType,
                foodType = foodType,
                title = title,
                brand = brand,
                calories = calories,
                carbsG = carbsG,
                proteinsG = proteinsG,
                fatsG = fatsG,
                fiberG = fiberG,
                sugarsG = sugarsG,
                saturatedFatG = satFatG,
                saltG = saltG,
                sodiumMg = sodiumMg,
                extraNutrients = extraMap,
                totalGrams = totalGrams,
                ingredients = ingredients
            )
        }

        return BitePalParseSummary(entries = entries, skippedMalformedRows = skipped)
    }

    fun parseWeights(rows: List<List<String>>): List<ExternalWeightEntry> {
        if (rows.size < 2) return emptyList()
        val header = buildHeaderMap(rows.first())
        val dateIdx = header["created_date"] ?: 0
        val weightIdx = header["weight"] ?: 1
        val unitIdx = header["unit"] ?: 2

        val out = ArrayList<ExternalWeightEntry>(rows.size)
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val rawDate = row.getOrNull(dateIdx)?.trim().orEmpty()
            val dateIso = Regex("""^(\d{4}-\d{2}-\d{2})""").find(rawDate)?.groupValues?.get(1) ?: continue
            val rawWeight = row.getOrNull(weightIdx)?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: continue
            if (!rawWeight.isFinite() || rawWeight <= 0.0) continue
            val unit = row.getOrNull(unitIdx)?.trim()?.lowercase(Locale.US).orEmpty()
            val kg = if ("lb" in unit) rawWeight * 0.45359237 else rawWeight
            out += ExternalWeightEntry(dateIso = dateIso, weightKg = ((kg * 10.0).roundToInt() / 10.0))
        }
        return out
    }

    fun parseProfile(rows: List<List<String>>): ExternalProfileImport? {
        if (rows.size < 2) return null
        val header = buildHeaderMap(rows.first())
        val row = rows.drop(1).firstOrNull { r -> r.any { it.isNotBlank() } } ?: return null

        fun cell(name: String): String? = header[name]?.let { row.getOrNull(it)?.trim()?.takeIf(String::isNotEmpty) }

        val unit = cell("weight_unit")?.lowercase(Locale.US).orEmpty()
        fun toKg(raw: Double?): Double? = raw?.takeIf { it.isFinite() && it > 0.0 }?.let {
            if ("lb" in unit) (it * 0.45359237 * 10.0).roundToInt() / 10.0 else it
        }

        val excluded = cell("excluded_ingredients")?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }
                .getOrElse {
                    raw.removePrefix("[").removeSuffix("]")
                        .split(',')
                        .map { it.trim().trim('"', '\'') }
                        .filter { it.isNotEmpty() }
                }
        }.orEmpty()

        val startTime = cell("daily_meals_start_time")?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
        val endTime = cell("daily_meals_end_time")?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
        val fastingHours = if (startTime != null && endTime != null) {
            val startMin = startTime.hour * 60 + startTime.minute
            val endMin = endTime.hour * 60 + endTime.minute
            val eatingMin = (endMin - startMin + 1440) % 1440
            if (eatingMin in 60..1380) {
                (((1440 - eatingMin) / 60.0).roundToInt()).coerceIn(8, 20)
            } else null
        } else null

        return ExternalProfileImport(
            gender = cell("gender")?.uppercase(Locale.US),
            ageYears = cell("age_years")?.toIntOrNull(),
            heightCm = cell("height_cm")?.replace(',', '.')?.toDoubleOrNull(),
            currentWeightKg = toKg(cell("current_weight")?.replace(',', '.')?.toDoubleOrNull()),
            targetWeightKg = toKg(cell("target_weight")?.replace(',', '.')?.toDoubleOrNull()),
            activityLevel = cell("activity_level")?.uppercase(Locale.US),
            weeklyPaceKg = cell("weight_change_speed")?.replace(',', '.')?.toDoubleOrNull(),
            fastingHours = fastingHours,
            excludedIngredients = excluded,
            mascotName = cell("pet_name")
        )
    }

    fun parseWorkouts(rows: List<List<String>>): List<ExternalWorkoutEntry> {
        if (rows.size < 2) return emptyList()
        val header = buildHeaderMap(rows.first())
        val startIdx = header["start_at"] ?: 0
        val typeIdx = header["workout_type"] ?: 1
        val durIdx = header["duration_minutes"] ?: 2
        val kcalIdx = header["calories"] ?: 3
        val distIdx = header["distance_km"] ?: 5
        val stepsIdx = header["steps"] ?: 6

        val out = ArrayList<ExternalWorkoutEntry>(rows.size)
        for (i in 1 until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val startAt = row.getOrNull(startIdx)?.trim().orEmpty()
            val dateIso = Regex("""^(\d{4}-\d{2}-\d{2})""").find(startAt)?.groupValues?.get(1) ?: continue
            val workoutType = row.getOrNull(typeIdx)?.trim().orEmpty().ifBlank { "Workout" }
            val dur = row.getOrNull(durIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val kcal = row.getOrNull(kcalIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val dist = row.getOrNull(distIdx)?.trim()?.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val steps = row.getOrNull(stepsIdx)?.trim()?.toDoubleOrNull()?.roundToInt()?.coerceAtLeast(0) ?: 0
            out += ExternalWorkoutEntry(
                startAt = startAt,
                dateIso = dateIso,
                workoutType = workoutType,
                durationMinutes = dur,
                calories = kcal,
                steps = steps,
                distanceKm = dist
            )
        }
        return out
    }

    private fun buildHeaderMap(headerRow: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        headerRow.forEachIndexed { idx, col ->
            val normalized = col.removePrefix("\uFEFF").trim().lowercase(Locale.US)
            if (normalized.isNotEmpty()) map[normalized] = idx
        }
        return map
    }

    private fun resolveTitle(rawTitle: String, ingredients: List<BitePalIngredientDto>): String {
        val cleaned = rawTitle.trim()
        val isGeneric = cleaned.isEmpty() || cleaned.lowercase(Locale.US) in genericTitleSet
        if (!isGeneric) return cleaned

        val candidate = ingredients
            .map { it.name.trim() }
            .firstOrNull { it.isNotEmpty() && it.lowercase(Locale.US) !in genericTitleSet }
            ?: return cleaned.ifEmpty { "Imported Meal" }

        return candidate.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }

    private fun inferMealSlot(foodType: String, hour: Int): MealSlot = when (foodType) {
        "beverage", "drink", "coffee", "tea" -> MealSlot.BEVERAGES
        "snack" -> MealSlot.SNACK
        else -> when (hour) {
            in 5..10 -> MealSlot.BREAKFAST
            in 11..15 -> MealSlot.LUNCH
            in 16..22 -> MealSlot.DINNER
            else -> MealSlot.SNACK
        }
    }

    private fun parseTimestamp(raw: String): LocalDateTime? {
        return runCatching { LocalDateTime.parse(raw.trim(), dateTimeFormatter) }.getOrNull()
    }

    private fun parseIngredients(rawJson: String?): List<BitePalIngredientDto> {
        val text = rawJson?.trim().orEmpty()
        if (text.isEmpty() || text == "[]" || text == "null") return emptyList()
        return runCatching {
            json.decodeFromString<List<BitePalIngredientDto>>(text)
        }.getOrDefault(emptyList())
    }

    internal fun parseRfc4180Rows(reader: BufferedReader): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var started = false

        var intCh = reader.read()
        if (intCh == 0xFEFF) {
            intCh = reader.read()
        }

        while (intCh != -1) {
            val ch = intCh.toChar()
            started = true
            if (inQuotes) {
                if (ch == '"') {
                    reader.mark(1)
                    val next = reader.read()
                    if (next == '"'.code) {
                        field.append('"')
                    } else {
                        inQuotes = false
                        if (next != -1) reader.reset()
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        reader.mark(1)
                        val next = reader.read()
                        if (next != '\n'.code && next != -1) {
                            reader.reset()
                        }
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    else -> field.append(ch)
                }
            }
            intCh = reader.read()
        }

        if (started && (field.isNotEmpty() || currentRow.isNotEmpty())) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
