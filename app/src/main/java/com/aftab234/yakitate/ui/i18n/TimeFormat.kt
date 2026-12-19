package com.aftab234.yakitate.ui.i18n

import androidx.compose.runtime.compositionLocalOf
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How clock times are shown: follow the phone's setting, or force 24-hour / 12-hour (AM/PM). */
enum class TimeFormatPref(val code: String, val labelEn: String, val labelIt: String) {
    SYSTEM("system", "Automatic (phone)", "Automatico (telefono)"),
    H24("24h", "24-hour · 13:05", "24 ore · 13:05"),
    H12("12h", "12-hour · 1:05 PM", "12 ore · 1:05 PM");

    fun use24Hour(systemIs24Hour: Boolean): Boolean = when (this) {
        SYSTEM -> systemIs24Hour
        H24 -> true
        H12 -> false
    }

    companion object {
        fun fromCode(code: String?): TimeFormatPref = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/** Whether clock times use the 24-hour format; resolved from [TimeFormatPref] by the nav host. */
val LocalUse24HourClock = compositionLocalOf { true }

/** "13:05" in 24-hour mode, "1:05 PM" in 12-hour mode. */
fun formatClockTime(time: LocalTime, use24Hour: Boolean, locale: Locale = Locale.ENGLISH): String =
    if (use24Hour) {
        "%02d:%02d".format(Locale.ROOT, time.hour, time.minute)
    } else {
        time.format(DateTimeFormatter.ofPattern("h:mm a", locale))
    }
