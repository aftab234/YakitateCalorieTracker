package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.NutrientCatalog
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.nutrition.NutrientTotal
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** What a limit's number means: an amount, a share of the day's calorie target, or an amount per kg of body weight. */
@Serializable
enum class LimitBasis { ABSOLUTE, PERCENT_KCAL, PER_KG }

/** "At least [min]" and/or "at most [max]" of one nutrient a day. */
@Serializable
data class NutrientLimit(
    val key: String,
    val min: Double? = null,
    val max: Double? = null,
    val basis: LimitBasis = LimitBasis.ABSOLUTE
)

data class LimitNutrient(val key: String, val labelEn: String, val labelIt: String, val unit: String) {
    fun label(isItalian: Boolean): String = if (isItalian) labelIt else labelEn
}

object LimitCatalog {
    private val italianLabels = mapOf(
        "sugars_g" to "Zuccheri", "added_sugars_g" to "Zuccheri aggiunti", "saturated_fat_g" to "Grassi saturi",
        "trans_fat_g" to "Grassi trans", "omega3_g" to "Omega-3", "cholesterol_mg" to "Colesterolo",
        "sodium_mg" to "Sodio", "salt_g" to "Sale", "potassium_mg" to "Potassio", "calcium_mg" to "Calcio",
        "iron_mg" to "Ferro", "magnesium_mg" to "Magnesio", "zinc_mg" to "Zinco", "caffeine_mg" to "Caffeina"
    )

    val nutrients: List<LimitNutrient> = listOf(
        LimitNutrient(NutrientKnowledge.KCAL, "Calories", "Calorie", "kcal"),
        LimitNutrient(NutrientKnowledge.PROTEIN, "Protein", "Proteine", "g"),
        LimitNutrient(NutrientKnowledge.CARBS, "Carbs", "Carboidrati", "g"),
        LimitNutrient(NutrientKnowledge.FAT, "Fat", "Grassi", "g"),
        LimitNutrient(NutrientKnowledge.FIBER, "Fiber", "Fibre", "g"),
        LimitNutrient(NutrientKnowledge.WATER, "Water", "Acqua", "ml")
    ) + NutrientCatalog.allSpecs.map { LimitNutrient(it.key, it.label, italianLabels[it.key] ?: it.label, it.unit.symbol) }

    private val byKey = nutrients.associateBy { it.key }

    fun find(key: String): LimitNutrient? = byKey[key]

    /** Calories in 1 g, for limits written as a share of the day's calories. */
    fun kcalPerGram(key: String): Double? = when (key) {
        NutrientKnowledge.PROTEIN, NutrientKnowledge.CARBS, NutrientKnowledge.SUGARS, "added_sugars_g" -> 4.0
        NutrientKnowledge.FAT, NutrientKnowledge.SATURATED_FAT, "trans_fat_g" -> 9.0
        else -> null
    }
}

/**
 * The one-line way plugins write limits:
 * `sodium_mg <= 2000`, `protein_g 90-100`, `saturated_fat_g <= 10%` (of calories), `protein_g >= 1.0/kg`.
 */
object LimitExpression {
    private const val NUM = """(\d+(?:[.,]\d+)?)"""
    private val oneSided = Regex("""^([a-z0-9_]+)\s*(<=|>=|≤|≥)\s*$NUM\s*(%|/\s*kg)?$""", RegexOption.IGNORE_CASE)
    private val range = Regex("""^([a-z0-9_]+)\s*[:=]?\s+$NUM\s*(?:-|–|\.\.)\s*$NUM\s*(%|/\s*kg)?$""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): NutrientLimit? {
        val text = raw.trim()
        oneSided.find(text)?.let { m ->
            val (keyRaw, op, numRaw, suffix) = m.destructured
            val value = num(numRaw) ?: return null
            return build(keyRaw, suffix, min = value.takeIf { op == ">=" || op == "≥" }, max = value.takeIf { op == "<=" || op == "≤" })
        }
        range.find(text)?.let { m ->
            val (keyRaw, lowRaw, highRaw, suffix) = m.destructured
            val low = num(lowRaw) ?: return null
            val high = num(highRaw) ?: return null
            return if (low <= high) build(keyRaw, suffix, min = low, max = high) else null
        }
        return null
    }

    fun parseList(raw: String): List<NutrientLimit> =
        raw.split(';', '\n').flatMap { it.split(Regex(""",\s+""")) }.filter { it.isNotBlank() }.mapNotNull { parse(it) }

    private fun num(raw: String): Double? = raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

    private fun build(keyRaw: String, suffix: String, min: Double?, max: Double?): NutrientLimit? {
        val key = keyRaw.lowercase()
        if (LimitCatalog.find(key) == null) return null
        val basis = when {
            suffix.isBlank() -> LimitBasis.ABSOLUTE
            suffix == "%" -> LimitBasis.PERCENT_KCAL
            else -> LimitBasis.PER_KG
        }
        if (basis == LimitBasis.PERCENT_KCAL && LimitCatalog.kcalPerGram(key) == null) return null
        return NutrientLimit(key, min, max, basis)
    }
}

/** Priority order: Your limits > Daily weight-goal target > Imported plugin files > Built-in catalog plugins. */
enum class LimitTier { OWN_LIMITS, DAILY_TARGET, IMPORTED_FILE, CATALOG_PLUGIN }

/** Limits from one place: the user's own list, the daily weight-goal target, an imported file, or a plugin from the app's list. */
data class LimitSource(
    val name: String,
    val isPersonal: Boolean,
    val limits: List<NutrientLimit>,
    val tier: LimitTier = if (isPersonal) LimitTier.OWN_LIMITS else LimitTier.CATALOG_PLUGIN
)

/** One nutrient's limit after stacking everything that is switched on. */
data class StackedLimit(
    val key: String,
    val min: Double? = null,
    val max: Double? = null,
    val minFrom: String? = null,
    val maxFrom: String? = null,
    /** At least X from one source, at most Y (lower than X) from another: nobody can meet both. */
    val isConflict: Boolean = false,
    /** A plugin that asks for a stricter number than the user's own, which wins. */
    val stricterThanOwn: String? = null
)

/** Set when a per-kg limit is on but the app has no weight to calculate it from. */
data class LimitStack(val limits: List<StackedLimit>, val needsWeight: List<String> = emptyList()) {
    operator fun get(key: String): StackedLimit? = limits.firstOrNull { it.key == key }
}

object LimitStacker {

    /**
     * Personal limits (typed in the app or from an imported file) win over plugins from the list.
     * Within each group the stricter number wins: the highest "at least" and the lowest "at most".
     */
    fun stack(sources: List<LimitSource>, kcalTarget: Int, weightKg: Double?): LimitStack {
        val needsWeight = linkedSetOf<String>()
        data class Entry(val source: LimitSource, val key: String, val min: Double?, val max: Double?)

        val entries = sources.flatMap { source ->
            source.limits.mapNotNull { limit ->
                val factor = when (limit.basis) {
                    LimitBasis.ABSOLUTE -> 1.0
                    LimitBasis.PERCENT_KCAL ->
                        kcalTarget.coerceAtLeast(0) / 100.0 / (LimitCatalog.kcalPerGram(limit.key) ?: return@mapNotNull null)
                    LimitBasis.PER_KG -> weightKg?.takeIf { it > 0.0 } ?: run {
                        needsWeight += source.name
                        return@mapNotNull null
                    }
                }
                Entry(source, limit.key, limit.min?.times(factor), limit.max?.times(factor))
            }
        }

        val stacked = entries.groupBy { it.key }.map { (key, all) ->
            val own = all.filter { it.source.tier == LimitTier.OWN_LIMITS }
            val dailyTarget = all.filter { it.source.tier == LimitTier.DAILY_TARGET }
            val imported = all.filter { it.source.tier == LimitTier.IMPORTED_FILE }
            val catalog = all.filter { it.source.tier == LimitTier.CATALOG_PLUGIN }

            val targetMin = dailyTarget.filter { it.min != null }.maxByOrNull { it.min!! }
            val catMin = catalog.filter { it.min != null }.maxByOrNull { it.min!! }
            val catMax = catalog.filter { it.max != null }.minByOrNull { it.max!! }

            val min: Entry?
            val max: Entry?
            val stricter: String?

            when {
                own.isNotEmpty() -> {
                    val ownMin = own.filter { it.min != null }.maxByOrNull { it.min!! }
                    val ownMax = own.filter { it.max != null }.minByOrNull { it.max!! }
                    min = ownMin ?: targetMin
                    max = ownMax
                    val lower = imported + catalog
                    val lowerMax = lower.filter { it.max != null }.minByOrNull { it.max!! }
                    val lowerMin = lower.filter { it.min != null }.maxByOrNull { it.min!! }
                    stricter = when {
                        max != null && lowerMax != null && lowerMax.max!! < max.max!! - EPS -> lowerMax.source.name
                        min != null && lowerMin != null && lowerMin.min!! > min.min!! + EPS -> lowerMin.source.name
                        else -> null
                    }
                }
                imported.isNotEmpty() -> {
                    val impMin = imported.filter { it.min != null }.maxByOrNull { it.min!! }
                    val impMax = imported.filter { it.max != null }.minByOrNull { it.max!! }
                    min = impMin ?: targetMin ?: catMin
                    max = impMax ?: catMax
                    stricter = when {
                        impMax != null && catMax != null && catMax.max!! < impMax.max!! - EPS -> catMax.source.name
                        impMin != null && catMin != null && catMin.min!! > impMin.min!! + EPS -> catMin.source.name
                        else -> null
                    }
                }
                else -> {
                    min = catMin ?: targetMin
                    max = catMax
                    stricter = null
                }
            }

            StackedLimit(
                key = key,
                min = min?.min,
                max = max?.max,
                minFrom = min?.source?.name,
                maxFrom = max?.source?.name,
                isConflict = min != null && max != null && min.min!! > max.max!! + EPS,
                stricterThanOwn = stricter
            )
        }
        val order = LimitCatalog.nutrients.withIndex().associate { it.value.key to it.index }
        return LimitStack(stacked.sortedBy { order[it.key] ?: Int.MAX_VALUE }, needsWeight.toList())
    }

    private const val EPS = 0.05
}

enum class LimitState { BELOW_MIN, WITHIN, ABOVE_MAX, CONFLICT, UNKNOWN }

data class LimitProgress(
    val limit: StackedLimit,
    val total: NutrientTotal,
    val state: LimitState,
    /** The most it can be when the exact amount isn't known, e.g. added sugars can't exceed all sugars. */
    val atMost: Double? = null
) {
    /** Under the maximum so far, but some entries don't say how much they have. */
    val mayBeHigher: Boolean get() = state != LimitState.ABOVE_MAX && atMost == null && total.unknownEntries > 0 && limit.max != null
}

object LimitTracker {

    fun progress(stack: LimitStack, logs: List<FoodLogEntity>, waterMl: Int): List<LimitProgress> =
        stack.limits.map { limit ->
            val total = if (limit.key == NutrientKnowledge.WATER) {
                NutrientTotal(limit.key, waterMl.toDouble(), unknownEntries = 0, totalEntries = 1)
            } else {
                NutrientKnowledge.total(logs, limit.key)
            }
            val ceiling = if (limit.key == "added_sugars_g" && !total.isComplete && limit.max != null) {
                NutrientKnowledge.total(logs, NutrientKnowledge.SUGARS)
                    .takeIf { it.isComplete && it.amount <= limit.max }?.amount
            } else {
                null
            }
            LimitProgress(limit, total, if (ceiling != null && !limit.isConflict) LimitState.WITHIN else stateOf(limit, total), ceiling)
        }

    private fun stateOf(limit: StackedLimit, total: NutrientTotal): LimitState = when {
        limit.isConflict -> LimitState.CONFLICT
        limit.max != null && total.amount > limit.max -> LimitState.ABOVE_MAX
        total.isFullyUnknown -> LimitState.UNKNOWN
        limit.min != null && total.amount < limit.min -> LimitState.BELOW_MIN
        else -> LimitState.WITHIN
    }

    /** "12 / max 20 g", "at least 64 / 90–100 g", "unknown / max 2000 mg". */
    fun describe(progress: LimitProgress, isItalian: Boolean): String {
        val limit = progress.limit
        val unit = LimitCatalog.find(limit.key)?.unit.orEmpty()
        val amount = when {
            progress.atMost != null -> (if (isItalian) "al massimo " else "at most ") + number(progress.atMost)
            progress.total.isFullyUnknown -> if (isItalian) "non noto" else "unknown"
            !progress.total.isComplete -> (if (isItalian) "almeno " else "at least ") + number(progress.total.amount)
            else -> number(progress.total.amount)
        }
        return "$amount / ${range(limit.min, limit.max, isItalian)} $unit"
    }

    fun range(min: Double?, max: Double?, isItalian: Boolean): String = when {
        min != null && max != null -> "${number(min)}–${number(max)}"
        max != null -> "max ${number(max)}"
        else -> "min ${number(min ?: 0.0)}"
    }

    fun number(value: Double): String =
        if (value >= 10.0 || value == value.roundToInt().toDouble()) value.roundToInt().toString()
        else ((value * 10.0).roundToInt() / 10.0).toString()
}
