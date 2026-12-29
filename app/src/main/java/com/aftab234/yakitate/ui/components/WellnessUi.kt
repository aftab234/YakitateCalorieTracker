package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.domain.nutrition.FlagCertainty
import com.aftab234.yakitate.domain.nutrition.FoodFlag
import com.aftab234.yakitate.domain.nutrition.FoodFlags
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.wellness.LimitCatalog
import com.aftab234.yakitate.domain.wellness.LimitProgress
import com.aftab234.yakitate.domain.wellness.LimitState
import com.aftab234.yakitate.domain.wellness.LimitTracker
import com.aftab234.yakitate.domain.wellness.StackedLimit
import com.aftab234.yakitate.domain.wellness.WellnessSettings
import com.aftab234.yakitate.domain.wellness.WellnessState
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.AmberWarning

/** Limits, foods to avoid and display choices in force, for any screen that needs them. */
val LocalWellness = compositionLocalOf { WellnessState() }

class WellnessActions(
    val update: ((WellnessSettings) -> WellnessSettings) -> Unit = {},
    val setFoodTags: (FoodItemEntity, String) -> Unit = { _, _ -> }
)

val LocalWellnessActions = compositionLocalOf { WellnessActions() }

/** [text], or nothing when the user chose to hide calories and macros. */
@Composable
fun hideable(text: String, instead: String = ""): String = if (LocalWellness.current.hideNumbers) instead else text

/** "⚠ Pork (likely)" chips for a food that contains something on the user's avoid list. Draws nothing otherwise. */
@Composable
fun FoodWarningChips(name: String, tags: String = "", modifier: Modifier = Modifier) {
    val wellness = LocalWellness.current
    val warnings = remember(name, tags, wellness.avoid) { wellness.warningsFor(name, tags) }
    if (warnings.isNotEmpty()) WarningChips(warnings, modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WarningChips(warnings: Map<FoodFlag, FlagCertainty>, modifier: Modifier = Modifier) {
    val isIt = LocalAppStrings.current.isItalian
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        warnings.forEach { (flag, certainty) ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AmberWarning,
                border = BorderStroke(1.dp, AmberBorder)
            ) {
                Text(
                    "⚠ ${flag.label(isIt)}${certaintySuffix(certainty, isIt)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun certaintySuffix(certainty: FlagCertainty, isItalian: Boolean): String = when (certainty) {
    FlagCertainty.LISTED -> ""
    FlagCertainty.TRACES -> if (isItalian) " (tracce)" else " (traces)"
    FlagCertainty.LIKELY -> if (isItalian) " (probabile)" else " (likely)"
}

/** What a food contains: warnings, the pack's claims, and a list to correct it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodContainsSection(food: FoodItemEntity, onTagsChange: (String) -> Unit) {
    val isIt = LocalAppStrings.current.isItalian
    val wellness = LocalWellness.current
    var editing by remember(food.id) { mutableStateOf(false) }
    val flagged = remember(food.name, food.brand, food.tags) { FoodFlags.of(food) }
    val warnings = wellness.warningsFor(flagged)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (warnings.isNotEmpty()) WarningChips(warnings)
        val contains = flagged.flags.entries.joinToString { (flag, certainty) -> flag.label(isIt) + certaintySuffix(certainty, isIt) }
        val claims = flagged.claims.joinToString { it.label(isIt) }
        val summary = listOfNotNull(
            contains.takeIf { it.isNotEmpty() }?.let { if (isIt) "Contiene: $it" else "Contains: $it" },
            claims.takeIf { it.isNotEmpty() }
        ).joinToString(" • ")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                summary.ifEmpty { if (isIt) "Contenuto non noto" else "What it contains isn't known" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { editing = !editing }) {
                Text(
                    when {
                        editing -> if (isIt) "Fatto" else "Done"
                        else -> if (isIt) "Correggi" else "Correct"
                    }
                )
            }
        }
        if (editing) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FoodFlag.entries.forEach { flag ->
                    val has = flag in flagged.flags
                    FilterChip(
                        selected = has,
                        onClick = { onTagsChange(FoodFlags.withUserChoice(food.tags, flag, contains = !has)) },
                        label = { Text("${flag.emoji} ${flag.label(isIt)}") }
                    )
                }
            }
        }
        if (editing || (wellness.avoid.any { it.isAllergen })) {
            NotAnAllergyCheck()
        }
    }
}

@Composable
fun NotAnAllergyCheck() {
    val isIt = LocalAppStrings.current.isItalian
    Text(
        if (isIt) {
            "L'assenza di un avviso non significa che un cibo sia sicuro. Per le allergie controlla sempre l'etichetta."
        } else {
            "No warning doesn't mean a food is safe. For allergies, always check the label."
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Sugars, saturated fat and sodium of an amount of food: "Sugars 4 g • Sat. fat unknown • Sodium 120 mg". */
@Composable
fun SideNutrientsLine(amountOf: (String) -> Double?) {
    val s = LocalAppStrings.current
    val unknown = if (s.isItalian) "non noto" else "unknown"
    fun show(key: String, label: String, unit: String): String =
        "$label ${amountOf(key)?.let { "${LimitTracker.number(it)} $unit" } ?: unknown}"
    Text(
        listOf(
            show(NutrientKnowledge.SUGARS, s.sugarsLabel, "g"),
            show(NutrientKnowledge.SATURATED_FAT, if (s.isItalian) "Saturi" else "Sat. fat", "g"),
            show(NutrientKnowledge.SODIUM, s.sodiumLabel, "mg")
        ).joinToString(" • "),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Where a limit comes from, for the user: their own list or a plugin's name. */
@Composable
fun limitSourceLabel(source: String): String {
    val isIt = LocalAppStrings.current.isItalian
    if (source == WellnessState.OWN_SOURCE) return if (isIt) "i tuoi limiti" else "your limits"
    if (source == WellnessState.GOAL_TARGET_SOURCE) return if (isIt) "obiettivo giornaliero" else "daily target"
    return LocalWellness.current.activePlugins.firstOrNull { it.name == source }?.title(isIt) ?: source
}

/** The day's progress against every limit in force. Draws nothing when there are none. */
@Composable
fun DailyLimitsCard(logs: List<FoodLogEntity>, waterMl: Int) {
    val s = LocalAppStrings.current
    val wellness = LocalWellness.current
    if (wellness.limits.limits.isEmpty() && wellness.limits.needsWeight.isEmpty()) return
    val progress = remember(wellness.limits, logs, waterMl) { LimitTracker.progress(wellness.limits, logs, waterMl) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (s.isItalian) "Limiti del giorno" else "Daily limits",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            progress.forEach { LimitRow(it, wellness.hideNumbers) }
            NeedsWeightNote(wellness.limits.needsWeight)
        }
    }
}

@Composable
fun NeedsWeightNote(sources: List<String>) {
    if (sources.isEmpty()) return
    val names = sources.map { limitSourceLabel(it) }.joinToString()
    Text(
        if (LocalAppStrings.current.isItalian) {
            "Aggiungi il tuo peso in Progressi per calcolare il limite al kg ($names)."
        } else {
            "Add your weight in Insights to work out the per-kg limit ($names)."
        },
        style = MaterialTheme.typography.labelSmall,
        color = AmberText
    )
}

@Composable
private fun LimitRow(p: LimitProgress, hideNumbers: Boolean) {
    val isIt = LocalAppStrings.current.isItalian
    val alert = p.state == LimitState.ABOVE_MAX || p.state == LimitState.CONFLICT
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                LimitCatalog.find(p.limit.key)?.label(isIt) ?: p.limit.key,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (hideNumbers) limitStateWord(p.state, isIt) else LimitTracker.describe(p, isIt),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        val goal = p.limit.max ?: p.limit.min
        if (!hideNumbers && goal != null && goal > 0.0) {
            LinearProgressIndicator(
                progress = { ((p.atMost ?: p.total.amount) / goal).toFloat().coerceIn(0f, 1f) },
                color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
            )
        }
        val details = buildList {
            if (p.state == LimitState.CONFLICT) add(conflictText(p.limit, isIt))
            if (p.mayBeHigher || (p.total.unknownEntries > 0 && p.atMost == null && p.limit.max == null)) {
                add(
                    if (isIt) "${p.total.unknownEntries} voci senza questo dato: il totale può essere più alto"
                    else "${p.total.unknownEntries} item(s) don't say, so the real total may be higher"
                )
            }
        }
        details.forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun conflictText(limit: StackedLimit, isItalian: Boolean): String {
    val low = limitSourceLabel(limit.minFrom.orEmpty())
    val high = limitSourceLabel(limit.maxFrom.orEmpty())
    val min = LimitTracker.number(limit.min ?: 0.0)
    val max = LimitTracker.number(limit.max ?: 0.0)
    return if (isItalian) "Limiti in conflitto: almeno $min ($low), al massimo $max ($high)"
    else "These limits clash: at least $min ($low), at most $max ($high)"
}

private fun limitStateWord(state: LimitState, isItalian: Boolean): String = when (state) {
    LimitState.BELOW_MIN -> if (isItalian) "non ancora" else "not yet"
    LimitState.WITHIN -> if (isItalian) "nei limiti" else "within"
    LimitState.ABOVE_MAX -> if (isItalian) "superato" else "over"
    LimitState.CONFLICT -> if (isItalian) "in conflitto" else "clash"
    LimitState.UNKNOWN -> if (isItalian) "non noto" else "unknown"
}
