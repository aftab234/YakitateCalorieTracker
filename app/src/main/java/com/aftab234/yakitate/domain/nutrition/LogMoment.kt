package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.MealSlot
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Editable typical clock time for each meal slot (minutes since midnight).
 * Defaults follow Italian meal hours: Breakfast 08:00, Lunch 13:00, Snack 17:00, Dinner 20:30,
 * Beverages 10:30, with day-slot boundaries at 11:30, 15:30, and 19:30.
 */
@Serializable
data class MealSchedule(
    val breakfastMin: Int = 8 * 60,
    val lunchMin: Int = 13 * 60,
    val snackMin: Int = 17 * 60,
    val dinnerMin: Int = 20 * 60 + 30,
    val beveragesMin: Int = 10 * 60 + 30
) {
    fun typicalTime(slot: MealSlot): LocalTime = minutesToTime(
        when (slot) {
            MealSlot.BREAKFAST -> breakfastMin
            MealSlot.LUNCH -> lunchMin
            MealSlot.SNACK -> snackMin
            MealSlot.DINNER -> dinnerMin
            MealSlot.BEVERAGES -> beveragesMin
        }
    )

    fun withTime(slot: MealSlot, time: LocalTime): MealSchedule {
        val minutes = (time.hour * 60 + time.minute).coerceIn(0, MAX_MINUTE)
        return when (slot) {
            MealSlot.BREAKFAST -> copy(breakfastMin = minutes)
            MealSlot.LUNCH -> copy(lunchMin = minutes)
            MealSlot.SNACK -> copy(snackMin = minutes)
            MealSlot.DINNER -> copy(dinnerMin = minutes)
            MealSlot.BEVERAGES -> copy(beveragesMin = minutes)
        }
    }

    /** Minutes since midnight when Breakfast hands off to Lunch (default 11:30). */
    val lunchStartMin: Int
        get() = if (lunchMin > breakfastMin) (lunchMin - 90).coerceIn(breakfastMin + 1, lunchMin) else 11 * 60 + 30

    /** Minutes since midnight when Lunch hands off to Snack (default 15:30). */
    val snackStartMin: Int
        get() = if (snackMin > lunchMin) (snackMin - 90).coerceIn(lunchMin + 1, snackMin) else 15 * 60 + 30

    /** Minutes since midnight when Snack hands off to Dinner (default 19:30). */
    val dinnerStartMin: Int
        get() = if (dinnerMin > snackMin) (dinnerMin - 60).coerceIn(snackMin + 1, dinnerMin) else 19 * 60 + 30

    /**
     * After this time a slot is "over" for the day: logging breakfast at 21:00 today is a
     * missed meal, so it gets the slot's typical time instead of now. Null means never over.
     */
    fun slotEnd(slot: MealSlot): LocalTime? = when (slot) {
        MealSlot.BREAKFAST -> minutesToTime(lunchStartMin)
        MealSlot.LUNCH -> minutesToTime(snackStartMin)
        MealSlot.DINNER, MealSlot.SNACK, MealSlot.BEVERAGES -> null
    }

    /** Active meal slot for clock time [now]. */
    fun slotForTime(now: LocalTime): MealSlot {
        val min = now.hour * 60 + now.minute
        return when {
            min < lunchStartMin -> MealSlot.BREAKFAST
            min < snackStartMin -> MealSlot.LUNCH
            min < dinnerStartMin -> MealSlot.SNACK
            else -> MealSlot.DINNER
        }
    }

    /** Next unlogged main/snack slot at or after [now]; falls back to the current slot. */
    fun nextMealSlot(now: LocalTime, loggedSlots: Set<MealSlot>): MealSlot {
        val current = slotForTime(now)
        val order = listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)
        val startIdx = order.indexOf(current).coerceAtLeast(0)
        return order.drop(startIdx).firstOrNull { it !in loggedSlots } ?: current
    }

    companion object {
        private const val MAX_MINUTE = 24 * 60 - 1
        val ITALY_DEFAULT = MealSchedule()

        private fun minutesToTime(raw: Int): LocalTime {
            val clamped = raw.coerceIn(0, MAX_MINUTE)
            return LocalTime.of(clamped / 60, clamped % 60)
        }
    }
}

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
    fun typicalTime(
        slot: MealSlot,
        schedule: MealSchedule = MealSchedule.ITALY_DEFAULT
    ): LocalTime = schedule.typicalTime(slot)

    fun defaultTime(
        date: LocalDate,
        slot: MealSlot,
        now: LocalDateTime = LocalDateTime.now(),
        schedule: MealSchedule = MealSchedule.ITALY_DEFAULT
    ): LocalTime {
        if (date != now.toLocalDate()) return schedule.typicalTime(slot)
        val nowTime = now.toLocalTime().withSecond(0).withNano(0)
        val end = schedule.slotEnd(slot)
        return if (end != null && nowTime.isAfter(end)) schedule.typicalTime(slot) else nowTime
    }

    fun defaultMoment(
        date: LocalDate,
        slot: MealSlot,
        now: LocalDateTime = LocalDateTime.now(),
        schedule: MealSchedule = MealSchedule.ITALY_DEFAULT
    ): LogMoment = LogMoment(date, defaultTime(date, slot, now, schedule))
}
