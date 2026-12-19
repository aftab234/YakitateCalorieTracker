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
        assertEquals(LocalTime.of(16, 30), LogTimeDefaults.defaultTime(yesterday, MealSlot.SNACK, now))
        assertEquals(LocalTime.of(20, 0), LogTimeDefaults.defaultTime(yesterday, MealSlot.DINNER, now))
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
        // Logging lunch at 19:00.
        assertEquals(LocalTime.of(13, 0), LogTimeDefaults.defaultTime(today, MealSlot.LUNCH, at(19, 0)))
        // Lunch at 14:10 is still lunch time.
        assertEquals(LocalTime.of(14, 10), LogTimeDefaults.defaultTime(today, MealSlot.LUNCH, at(14, 10)))
    }

    @Test
    fun futureDayUsesTypicalTime() {
        assertEquals(LocalTime.of(20, 0), LogTimeDefaults.defaultTime(today.plusDays(1), MealSlot.DINNER, at(10, 0)))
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
