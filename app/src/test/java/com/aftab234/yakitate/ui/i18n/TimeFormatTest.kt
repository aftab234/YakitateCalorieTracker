package com.aftab234.yakitate.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class TimeFormatTest {

    @Test
    fun formats24HourWithLeadingZeros() {
        assertEquals("13:05", formatClockTime(LocalTime.of(13, 5), use24Hour = true))
        assertEquals("08:00", formatClockTime(LocalTime.of(8, 0), use24Hour = true))
        assertEquals("00:30", formatClockTime(LocalTime.of(0, 30), use24Hour = true))
    }

    @Test
    fun formats12HourWithAmPm() {
        assertEquals("1:05 PM", formatClockTime(LocalTime.of(13, 5), use24Hour = false, locale = Locale.ENGLISH))
        assertEquals("8:00 AM", formatClockTime(LocalTime.of(8, 0), use24Hour = false, locale = Locale.ENGLISH))
        assertEquals("12:30 AM", formatClockTime(LocalTime.of(0, 30), use24Hour = false, locale = Locale.ENGLISH))
        assertEquals("12:00 PM", formatClockTime(LocalTime.of(12, 0), use24Hour = false, locale = Locale.ENGLISH))
    }

    @Test
    fun italian12HourStillShowsHourAndMinute() {
        val text = formatClockTime(LocalTime.of(20, 15), use24Hour = false, locale = Locale.ITALIAN)
        assertTrue(text, text.startsWith("8:15"))
    }

    @Test
    fun preferenceResolvesAgainstThePhoneSetting() {
        assertTrue(TimeFormatPref.SYSTEM.use24Hour(systemIs24Hour = true))
        assertFalse(TimeFormatPref.SYSTEM.use24Hour(systemIs24Hour = false))
        assertTrue(TimeFormatPref.H24.use24Hour(systemIs24Hour = false))
        assertFalse(TimeFormatPref.H12.use24Hour(systemIs24Hour = true))
    }

    @Test
    fun unknownOrMissingCodeFallsBackToSystem() {
        assertEquals(TimeFormatPref.SYSTEM, TimeFormatPref.fromCode(null))
        assertEquals(TimeFormatPref.SYSTEM, TimeFormatPref.fromCode("bogus"))
        assertEquals(TimeFormatPref.H12, TimeFormatPref.fromCode("12h"))
        assertEquals(TimeFormatPref.H24, TimeFormatPref.fromCode("24h"))
    }
}
