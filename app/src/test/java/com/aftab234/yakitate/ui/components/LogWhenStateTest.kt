package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.LogTimeDefaults
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class LogWhenStateTest {

    private val yesterday = LocalDate.now().minusDays(1)

    @Test
    fun timeFollowsSlotUntilUserPicksATime() {
        val state = LogWhenState(yesterday, MealSlot.BREAKFAST)
        assertEquals(LocalTime.of(8, 0), state.time)

        state.onSlotChanged(MealSlot.DINNER)
        assertEquals(LocalTime.of(20, 30), state.time)

        state.pickTime(LocalTime.of(21, 30, 15))
        state.onSlotChanged(MealSlot.LUNCH)
        assertEquals(LocalTime.of(21, 30), state.time)
        assertEquals(yesterday, state.moment.date)
    }

    @Test
    fun pickingADateResetsAnUntouchedTimeForThatDay() {
        val state = LogWhenState(LocalDate.now(), MealSlot.LUNCH)
        state.pickDate(yesterday)
        assertEquals(yesterday, state.date)
        assertEquals(LogTimeDefaults.typicalTime(MealSlot.LUNCH), state.time)
    }

    @Test
    fun pickedTimeSurvivesDateChange() {
        val state = LogWhenState(LocalDate.now(), MealSlot.SNACK)
        state.pickTime(LocalTime.of(11, 45))
        state.pickDate(yesterday)
        assertEquals(LocalTime.of(11, 45), state.time)
        assertEquals(yesterday, state.moment.date)
    }
}
