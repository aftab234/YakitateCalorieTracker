package com.aftab234.yakitate.domain.nutrition

import com.aftab234.yakitate.data.db.MealSlot
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class LogMomentTest {

    private val today = LocalDate.of(2026, 12, 19)
    private fun at(h: Int, m: Int) = LocalDateTime.of(today, LocalTime.of(h, m, 42))

    @Test
    fun pastDayUsesTheSlotsTypicalTime() {
        val yesterday = today.minusDays(1)
        val now = at(9, 0)
        assertEquals(LocalTime.of(8, 0), LogTimeDefaults.defaultTime(yesterday, MealSlot.BREAKFAST, now))
        assertEquals(LocalTime.of(13, 0), LogTimeDefaults.defaultTime(yesterday, MealSlot.LUNCH, now))
        assertEquals(LocalTime.of(17, 0), LogTimeDefaults.defaultTime(yesterday, MealSlot.SNACK, now))
        assertEquals(LocalTime.of(20, 30), LogTimeDefaults.defaultTime(yesterday, MealSlot.DINNER, now))
        assertEquals(LocalTime.of(10, 30), LogTimeDefaults.defaultTime(yesterday, MealSlot.BEVERAGES, now))
    }

    @Test
    fun todayUsesNowWithoutSeconds() {
        assertEquals(LocalTime.of(9, 15), LogTimeDefaults.defaultTime(today, MealSlot.BREAKFAST, at(9, 15)))
        assertEquals(LocalTime.of(21, 5), LogTimeDefaults.defaultTime(today, MealSlot.DINNER, at(21, 5)))
        assertEquals(LocalTime.of(22, 40), LogTimeDefaults.defaultTime(today, MealSlot.SNACK, at(22, 40)))
    }

    @Test
    fun todayButSlotAlreadyOverUsesTypicalTime() {
        // Logging this morning's forgotten breakfast in the evening.
        assertEquals(LocalTime.of(8, 0), LogTimeDefaults.defaultTime(today, MealSlot.BREAKFAST, at(21, 0)))
        // Breakfast at 11:30 is still inside the Italy-default window; 11:31 rolls back to 08:00.
        assertEquals(LocalTime.of(11, 30), LogTimeDefaults.defaultTime(today, MealSlot.BREAKFAST, at(11, 30)))
        assertEquals(LocalTime.of(8, 0), LogTimeDefaults.defaultTime(today, MealSlot.BREAKFAST, at(11, 31)))
        // Logging lunch at 19:00.
        assertEquals(LocalTime.of(13, 0), LogTimeDefaults.defaultTime(today, MealSlot.LUNCH, at(19, 0)))
        // Lunch at 14:10 is still lunch time.
        assertEquals(LocalTime.of(14, 10), LogTimeDefaults.defaultTime(today, MealSlot.LUNCH, at(14, 10)))
    }

    @Test
    fun futureDayUsesTypicalTime() {
        assertEquals(LocalTime.of(20, 30), LogTimeDefaults.defaultTime(today.plusDays(1), MealSlot.DINNER, at(10, 0)))
    }

    @Test
    fun italyDefaultScheduleBoundariesAndNextMealSlot() {
        val italy = MealSchedule.ITALY_DEFAULT
        assertEquals(MealSlot.BREAKFAST, italy.slotForTime(LocalTime.of(11, 29)))
        assertEquals(MealSlot.LUNCH, italy.slotForTime(LocalTime.of(11, 30)))
        assertEquals(MealSlot.LUNCH, italy.slotForTime(LocalTime.of(15, 29)))
        assertEquals(MealSlot.SNACK, italy.slotForTime(LocalTime.of(15, 30)))
        assertEquals(MealSlot.SNACK, italy.slotForTime(LocalTime.of(19, 29)))
        assertEquals(MealSlot.DINNER, italy.slotForTime(LocalTime.of(19, 30)))

        assertEquals(MealSlot.LUNCH, italy.nextMealSlot(LocalTime.of(10, 0), setOf(MealSlot.BREAKFAST)))
        assertEquals(MealSlot.SNACK, italy.nextMealSlot(LocalTime.of(14, 0), setOf(MealSlot.BREAKFAST, MealSlot.LUNCH)))
        assertEquals(MealSlot.DINNER, italy.nextMealSlot(LocalTime.of(20, 0), setOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER)))
    }

    @Test
    fun customScheduleOverridesTypicalAndWindowTimes() {
        val custom = MealSchedule.ITALY_DEFAULT
            .withTime(MealSlot.BREAKFAST, LocalTime.of(7, 0))
            .withTime(MealSlot.LUNCH, LocalTime.of(12, 0))
            .withTime(MealSlot.SNACK, LocalTime.of(16, 0))
            .withTime(MealSlot.DINNER, LocalTime.of(19, 0))
        assertEquals(LocalTime.of(7, 0), LogTimeDefaults.typicalTime(MealSlot.BREAKFAST, custom))
        assertEquals(LocalTime.of(19, 0), LogTimeDefaults.defaultTime(today.minusDays(1), MealSlot.DINNER, at(10, 0), custom))
        assertEquals(MealSlot.LUNCH, custom.slotForTime(LocalTime.of(10, 30)))
        assertEquals(MealSlot.DINNER, custom.slotForTime(LocalTime.of(18, 0)))
        assertEquals(LocalTime.of(7, 0), LogTimeDefaults.defaultTime(today, MealSlot.BREAKFAST, at(10, 31), custom))
    }

    @Test
    fun epochRoundTripKeepsDayAndMinute() {
        val zone = ZoneId.of("Europe/Rome")
        val moment = LogMoment(LocalDate.of(2026, 12, 17), LocalTime.of(20, 15))
        val back = LogMoment.fromEpochMs(moment.epochMs(zone), zone)
        assertEquals(moment, back)
        assertEquals("2026-12-17", back.dateIso)
    }
}
