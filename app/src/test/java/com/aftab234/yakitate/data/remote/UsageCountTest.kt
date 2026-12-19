package com.aftab234.yakitate.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class UsageCountTest {

    private val today = LocalDate.of(2026, 12, 19)
    private val base = "https://anunfatediteration.me/yakitate_version.json"

    @Test
    fun firstCheckEverCountsTheDayAndTheMonth() {
        val flags = UsageCount.flagsFor(today, lastDailyIso = null, lastMonth = null)
        assertEquals("$base?daily=1&monthly=1", UsageCount.urlWith(base, flags))
    }

    @Test
    fun laterChecksTheSameDayCountNothing() {
        val flags = UsageCount.flagsFor(today, lastDailyIso = "2026-12-19", lastMonth = "2026-12")
        assertFalse(flags.any)
        assertEquals(base, UsageCount.urlWith(base, flags))
    }

    @Test
    fun aNewDayInTheSameMonthCountsOnlyTheDay() {
        val flags = UsageCount.flagsFor(today, lastDailyIso = "2026-12-18", lastMonth = "2026-12")
        assertEquals("$base?daily=1", UsageCount.urlWith(base, flags))
    }

    @Test
    fun aNewMonthCountsBoth() {
        val flags = UsageCount.flagsFor(LocalDate.of(2027, 1, 1), lastDailyIso = "2026-12-31", lastMonth = "2026-12")
        assertEquals("$base?daily=1&monthly=1", UsageCount.urlWith(base, flags))
        assertEquals("$base?x=1&daily=1", UsageCount.urlWith("$base?x=1", UsageCount.Flags(daily = true, monthly = false)))
    }
}
