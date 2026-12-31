package com.aftab234.yakitate.domain.wellness

import android.content.SharedPreferences
import com.aftab234.yakitate.domain.nutrition.MealSchedule
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/** A reminder with the user's own text. [days] are ISO weekdays (1 = Monday); empty means every day. */
@Serializable
data class CustomReminder(
    val id: String,
    val text: String,
    val hour: Int,
    val minute: Int,
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    /** The Italian wording, for reminders that come with a plugin from the list. */
    val textIt: String = ""
) {
    fun label(isItalian: Boolean): String = textIt.takeIf { isItalian && it.isNotBlank() } ?: text

    val timeLabel: String get() = "%02d:%02d".format(java.util.Locale.ROOT, hour, minute)

    /** The next moment strictly after [now] when this reminder is due. */
    fun nextAfter(now: LocalDateTime): LocalDateTime {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        return (0L..7L).asSequence()
            .map { now.toLocalDate().plusDays(it).atTime(time) }
            .first { it.isAfter(now) && (days.isEmpty() || it.dayOfWeek.value in days) }
    }

    companion object {
        private val LINE = Regex("""^(\d{1,2})[:.](\d{2})\s*(?:\(([^)]*)\))?\s+(.+)$""")

        /** A plugin's `16:00 Protein snack` or `09:00 (mon, thu) Fish today` line, optionally ` | ` and the Italian text. */
        fun parse(raw: String, idPrefix: String): CustomReminder? {
            val m = LINE.find(raw.trim()) ?: return null
            val (h, min, daysRaw, text) = m.destructured
            val hour = h.toInt().takeIf { it in 0..23 } ?: return null
            val minute = min.toInt().takeIf { it in 0..59 } ?: return null
            val days = daysRaw.split(',', ' ').filter { it.isNotBlank() }.map { d ->
                DayOfWeek.entries.firstOrNull { it.name.startsWith(d.trim().uppercase().take(3)) }?.value ?: return null
            }.toSet()
            val (english, italian) = text.split(" | ", limit = 2).let { it[0].trim() to it.getOrElse(1) { "" }.trim() }
            return CustomReminder("$idPrefix-$hour-$minute-${english.hashCode().toUInt()}", english, hour, minute, days, textIt = italian)
        }
    }
}

/** The user's own limits, foods to avoid, reminders and display choices, kept on the phone as one JSON. */
@Serializable
data class WellnessSettings(
    val limits: List<NutrientLimit> = emptyList(),
    /** [com.aftab234.yakitate.domain.nutrition.FoodFlag] ids to warn about. */
    val avoid: Set<String> = emptySet(),
    val reminders: List<CustomReminder> = emptyList(),
    /** Ids of plugin reminders the user switched off. */
    val mutedPluginReminders: Set<String> = emptySet(),
    val fastingEnabled: Boolean = true,
    val waterTrackingEnabled: Boolean = true,
    val hideNumbers: Boolean = false,
    /** Send today's totals and the time along with an AI Skills request. */
    val shareDayWithSkills: Boolean = false,
    val appTheme: String = "new_year",
    val mealSchedule: MealSchedule = MealSchedule.ITALY_DEFAULT
) {
    /** This phone's settings plus what [other] (a restored backup) adds. */
    fun mergedWith(other: WellnessSettings): WellnessSettings = copy(
        limits = limits + other.limits.filter { o -> limits.none { it.key == o.key } },
        avoid = avoid + other.avoid,
        reminders = reminders + other.reminders.filter { o ->
            reminders.none { it.text == o.text && it.hour == o.hour && it.minute == o.minute }
        },
        // What someone chose not to see stays out of sight on their next phone too.
        fastingEnabled = fastingEnabled && other.fastingEnabled,
        waterTrackingEnabled = waterTrackingEnabled && other.waterTrackingEnabled,
        hideNumbers = hideNumbers || other.hideNumbers,
        appTheme = appTheme.ifBlank { other.appTheme },
        mealSchedule = if (mealSchedule == MealSchedule.ITALY_DEFAULT) other.mealSchedule else mealSchedule
    )

    fun encode(): String = json.encodeToString(this)

    companion object {
        const val PREF_KEY = "wellness_settings_v1"
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        fun decode(raw: String?): WellnessSettings =
            raw?.let { runCatching { json.decodeFromString<WellnessSettings>(it) }.getOrNull() } ?: WellnessSettings()

        fun load(prefs: SharedPreferences?): WellnessSettings = decode(prefs?.getString(PREF_KEY, null))
    }
}
