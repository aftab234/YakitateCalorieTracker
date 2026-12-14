package com.aftab234.yakitate.work

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderScheduleCalcTest {

    @Test
    fun computesDelaySameDayAndNextDayWrap() {
        // 10:00 -> 12:45 = 165 min
        assertEquals(165L, ReminderScheduleCalc.computeInitialDelayMinutes(10, 0, 12, 45))
        // 13:00 -> 12:45 next day = 23h 45m = 1425 min
        assertEquals(1425L, ReminderScheduleCalc.computeInitialDelayMinutes(13, 0, 12, 45))
        // Exact same minute wraps 24h = 1440 min
        assertEquals(1440L, ReminderScheduleCalc.computeInitialDelayMinutes(19, 45, 19, 45))
    }
}
