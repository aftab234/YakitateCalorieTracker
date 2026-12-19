package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.MealSlot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The day and clock time a food entry is logged for (which may differ from when it was entered). */
data class LogMoment(val date: LocalDate, val time: LocalTime) {
    val dateIso: String get() = date.toString()

    fun epochMs(zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    companion object {
        fun fromEpochMs(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): LogMoment {
            val dt = Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDateTime()
            return LogMoment(dt.toLocalDate(), dt.toLocalTime().withSecond(0).withNano(0))
        }
    }
}

/**
 * Picks a sensible default log time so backdated or forgotten meals don't get stamped with the
 * moment they were typed in.
 */
object LogTimeDefaults {

    /** Typical clock time for each meal slot, used for meals logged on another day. */
    fun typicalTime(slot: MealSlot): LocalTime = when (slot) {
        MealSlot.BREAKFAST -> LocalTime.of(8, 0)
        MealSlot.LUNCH -> LocalTime.of(13, 0)
        MealSlot.SNACK -> LocalTime.of(16, 30)
        MealSlot.DINNER -> LocalTime.of(20, 0)
        MealSlot.BEVERAGES -> LocalTime.of(10, 30)
    }

    /**
     * After this time a slot is "over" for the day: logging breakfast at 21:00 today is a
     * missed meal, so it gets the slot's typical time instead of now. Null means never over.
     */
    private fun slotEnd(slot: MealSlot): LocalTime? = when (slot) {
        MealSlot.BREAKFAST -> LocalTime.of(11, 0)
        MealSlot.LUNCH -> LocalTime.of(15, 30)
        MealSlot.DINNER, MealSlot.SNACK, MealSlot.BEVERAGES -> null
    }

    fun defaultTime(
        date: LocalDate,
        slot: MealSlot,
        now: LocalDateTime = LocalDateTime.now()
    ): LocalTime {
        if (date != now.toLocalDate()) return typicalTime(slot)
        val nowTime = now.toLocalTime().withSecond(0).withNano(0)
        val end = slotEnd(slot)
        return if (end != null && nowTime.isAfter(end)) typicalTime(slot) else nowTime
    }

    fun defaultMoment(
        date: LocalDate,
        slot: MealSlot,
        now: LocalDateTime = LocalDateTime.now()
    ): LogMoment = LogMoment(date, defaultTime(date, slot, now))
}
