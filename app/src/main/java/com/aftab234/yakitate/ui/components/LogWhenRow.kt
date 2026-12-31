package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.ui.i18n.LocalUse24HourClock
import com.aftab234.yakitate.ui.i18n.formatClockTime
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.domain.nutrition.LogTimeDefaults
import com.aftab234.yakitate.domain.nutrition.MealSchedule
import com.aftab234.yakitate.ui.i18n.LocalAppLocale
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberWarning
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Dark text that stays readable on the light amber background in both light and dark themes. */
private val AmberText = Color(0xFF5C3A00)

/** The day the Diary is showing; log dialogs default to it. Provided by the nav host. */
val LocalLogDate = compositionLocalOf { LocalDate.now() }

@Stable
class LogWhenState internal constructor(
    initialDate: LocalDate,
    initialSlot: MealSlot,
    initialSchedule: MealSchedule = MealSchedule.ITALY_DEFAULT
) {
    private var schedule = initialSchedule
    var date by mutableStateOf(initialDate)
        private set
    var time by mutableStateOf(LogTimeDefaults.defaultTime(initialDate, initialSlot, schedule = initialSchedule))
        private set
    private var slot = initialSlot
    private var timeEdited = false

    val moment: LogMoment get() = LogMoment(date, time)

    /** Until the user picks a time themselves, the time follows the dialog's meal slot. */
    fun onSlotChanged(newSlot: MealSlot) {
        slot = newSlot
        if (!timeEdited) time = LogTimeDefaults.defaultTime(date, newSlot, schedule = schedule)
    }

    fun onScheduleChanged(newSchedule: MealSchedule) {
        schedule = newSchedule
        if (!timeEdited) time = LogTimeDefaults.defaultTime(date, slot, schedule = newSchedule)
    }

    fun pickDate(newDate: LocalDate) {
        date = newDate
        if (!timeEdited) time = LogTimeDefaults.defaultTime(newDate, slot, schedule = schedule)
    }

    fun pickTime(newTime: LocalTime) {
        time = newTime.withSecond(0).withNano(0)
        timeEdited = true
    }
}

/**
 * Remembers the When state for one dialog; pass the dialog's current meal slot, and a [key] that
 * changes when the dialog is reused for a different item so the row starts fresh. It starts on the
 * Diary's day unless [initialDate] is given.
 */
@Composable
fun rememberLogWhenState(slot: MealSlot, key: Any? = null, initialDate: LocalDate? = null): LogWhenState {
    val baseDate = initialDate ?: LocalLogDate.current
    val schedule = LocalWellness.current.settings.mealSchedule
    val state = remember(key) { LogWhenState(baseDate, slot, schedule) }
    LaunchedEffect(slot) { state.onSlotChanged(slot) }
    LaunchedEffect(schedule) { state.onScheduleChanged(schedule) }
    return state
}

/**
 * When state for editing an existing entry: starts at its stored day and time, and never moves on
 * its own when the slot changes.
 */
@Composable
fun rememberLogWhenState(existing: LogMoment, key: Any? = null): LogWhenState =
    remember(key) {
        LogWhenState(existing.date, MealSlot.SNACK).apply { pickTime(existing.time) }
    }

fun formatLogDateLabel(date: LocalDate, isItalian: Boolean, locale: Locale, today: LocalDate = LocalDate.now()): String =
    when (date) {
        today -> if (isItalian) "Oggi" else "Today"
        today.minusDays(1) -> if (isItalian) "Ieri" else "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
    }

/**
 * Pre-filled "When" row for log dialogs: a date chip and a time chip, both one tap from a picker.
 * Turns amber and spells out the day when logging to anything other than today.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogWhenRow(state: LogWhenState, modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    val locale = LocalAppLocale.current
    val today = LocalDate.now()
    val isToday = state.date == today
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val dateLabel = formatLogDateLabel(state.date, s.isItalian, locale, today)
    val use24Hour = LocalUse24HourClock.current
    val timeLabel = formatClockTime(state.time, use24Hour, locale)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isToday) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else AmberWarning,
        border = if (isToday) null else BorderStroke(1.dp, AmberBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!isToday) {
                val longDate = state.date.format(DateTimeFormatter.ofPattern("EEE d MMM", locale))
                Text(
                    if (s.isItalian) "Registro per $longDate" else "Logging to $longDate",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberText
                )
            }
            val chipColors = if (isToday) {
                AssistChipDefaults.assistChipColors()
            } else {
                AssistChipDefaults.assistChipColors(labelColor = AmberText, leadingIconContentColor = AmberText)
            }
            val chipBorder = if (isToday) AssistChipDefaults.assistChipBorder(enabled = true) else BorderStroke(1.dp, AmberBorder)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { showDatePicker = true },
                    label = { Text(dateLabel) },
                    leadingIcon = { Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    colors = chipColors,
                    border = chipBorder
                )
                AssistChip(
                    onClick = { showTimePicker = true },
                    label = { Text(timeLabel) },
                    leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) },
                    colors = chipColors,
                    border = chipBorder
                )
                if (!isToday) {
                    TextButton(
                        onClick = { state.pickDate(today) },
                        colors = ButtonDefaults.textButtonColors(contentColor = AmberText)
                    ) {
                        Text(if (s.isItalian) "Oggi" else "Today")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        state.pickDate(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(if (s.isItalian) "Annulla" else "Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = state.time.hour,
            initialMinute = state.time.minute,
            is24Hour = use24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(if (s.isItalian) "Ora del pasto" else "Meal time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    state.pickTime(LocalTime.of(pickerState.hour, pickerState.minute))
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(if (s.isItalian) "Annulla" else "Cancel") }
            }
        )
    }
}
