package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.exporter.YakitateExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WellnessSettingsTest {

    private val settings = WellnessSettings(
        limits = listOf(NutrientLimit("sodium_mg", max = 1800.0)),
        avoid = setOf("nuts"),
        reminders = listOf(CustomReminder("own-1", "Protein snack", 16, 0, setOf(1, 3))),
        fastingEnabled = false,
        hideNumbers = true
    )

    @Test
    fun readsReminderLines() {
        val r = CustomReminder.parse("09:05 (mon, Thursday) Fish today | Oggi pesce", "p")!!
        assertEquals(listOf(9, 5), listOf(r.hour, r.minute))
        assertEquals(setOf(1, 4), r.days)
        assertEquals("Fish today" to "Oggi pesce", r.label(false) to r.label(true))
        assertEquals("Snack", CustomReminder.parse("16:00 Snack", "p")!!.label(isItalian = true))
        assertNull(CustomReminder.parse("25:00 Too late", "p"))
        assertNull(CustomReminder.parse("12:00 (someday) Text", "p"))
        assertNull(CustomReminder.parse("Lunch at noon", "p"))
    }

    @Test
    fun theNextReminderIsStrictlyLaterAndOnAChosenDay() {
        val thursdayNoon = LocalDateTime.of(2026, 12, 24, 12, 0)
        val daily = CustomReminder("a", "x", 12, 0)
        assertEquals(LocalDateTime.of(2026, 12, 25, 12, 0), daily.nextAfter(thursdayNoon))
        assertEquals(LocalDateTime.of(2026, 12, 24, 12, 30), daily.copy(minute = 30).nextAfter(thursdayNoon))
        assertEquals(LocalDateTime.of(2026, 12, 28, 12, 0), daily.copy(days = setOf(1)).nextAfter(thursdayNoon))
        assertEquals(LocalDateTime.of(2026, 12, 31, 12, 0), daily.copy(days = setOf(4)).nextAfter(thursdayNoon))
    }

    @Test
    fun settingsSurviveSavingAndBadData() {
        assertEquals(settings, WellnessSettings.decode(settings.encode()))
        assertEquals(WellnessSettings(), WellnessSettings.decode(null))
        assertEquals(WellnessSettings(), WellnessSettings.decode("not json"))
        assertTrue(WellnessSettings().fastingEnabled)
        assertFalse(WellnessSettings().shareDayWithSkills)
    }

    @Test
    fun aRestoredBackupAddsButNeverReplaces() {
        val here = WellnessSettings(limits = listOf(NutrientLimit("sodium_mg", max = 2300.0)))
        val merged = here.mergedWith(settings.copy(limits = settings.limits + NutrientLimit("fiber_g", min = 30.0)))
        assertEquals(2300.0, merged.limits.first { it.key == "sodium_mg" }.max!!, 0.0)
        assertEquals(30.0, merged.limits.first { it.key == "fiber_g" }.min!!, 0.0)
        assertEquals(1, merged.mergedWith(settings).reminders.size)
        assertTrue("hidden numbers stay hidden on the next phone", merged.hideNumbers)
        assertFalse(merged.fastingEnabled)
        assertFalse(here.mergedWith(WellnessSettings(shareDayWithSkills = true)).shareDayWithSkills)
    }

    @Test
    fun backupsCarryPluginsOnlyWhenAskedAndOldBackupsStillOpen() {
        val plugin = AiSkillPlugin(id = "p", name = "Mine", instructions = "Private rule", updatedAtEpochMs = 1L, limits = settings.limits)
        val food = FoodItemEntity(
            name = "Focaccia", kcalPer100g = 270.0, proteinPer100g = 8.0, carbsPer100g = 45.0, fatPer100g = 6.0, tags = "gluten,not:milk"
        )
        fun backup(plugins: List<AiSkillPlugin>) = YakitateExporter.buildFullBackupJson(
            goal = DailyGoalEntity(), logs = emptyList(), waterLogs = emptyList(), weightEntries = emptyList(),
            userFoods = listOf(food), recipes = emptyList(), wellness = settings, plugins = plugins
        )
        val without = backup(emptyList())
        assertFalse(without.contains("Private rule"))
        assertEquals(settings, YakitateExporter.parseFullBackupJson(without).wellness)

        val restored = YakitateExporter.parseFullBackupJson(backup(listOf(plugin)))
        assertEquals(plugin, restored.plugins.single())
        assertEquals("gluten,not:milk", restored.pantryFoods.single().tags)

        val old = without.replace(Regex(""""wellness": \{.*\n {4}\}""", RegexOption.DOT_MATCHES_ALL), "\"ignored\": 1")
        val opened = YakitateExporter.parseFullBackupJson(old)
        assertNull(opened.wellness)
        assertTrue(opened.plugins.isEmpty())
    }

    @Test
    fun waterTrackingAndAppThemeSurviveRoundTripAndMerge() {
        val custom = WellnessSettings(waterTrackingEnabled = false, appTheme = "classic")
        val decoded = WellnessSettings.decode(custom.encode())
        assertFalse(decoded.waterTrackingEnabled)
        assertEquals("classic", decoded.appTheme)

        val merged = WellnessSettings(waterTrackingEnabled = true, appTheme = "").mergedWith(custom)
        assertFalse(merged.waterTrackingEnabled)
        assertEquals("classic", merged.appTheme)

        assertTrue(WellnessSettings().waterTrackingEnabled)
        assertEquals("new_year", WellnessSettings().appTheme)
    }

    @Test
    fun mealScheduleSurvivesRoundTripAndMerge() {
        val customSchedule = com.aftab234.yakitate.domain.nutrition.MealSchedule(
            breakfastMin = 7 * 60 + 30,
            lunchMin = 12 * 60 + 30,
            snackMin = 16 * 60,
            dinnerMin = 19 * 60 + 30,
            beveragesMin = 9 * 60 + 30
        )
        val saved = WellnessSettings(mealSchedule = customSchedule)
        val decoded = WellnessSettings.decode(saved.encode())
        assertEquals(customSchedule, decoded.mealSchedule)

        val defaultMerged = WellnessSettings().mergedWith(saved)
        assertEquals(customSchedule, defaultMerged.mealSchedule)

        val localCustom = com.aftab234.yakitate.domain.nutrition.MealSchedule(dinnerMin = 21 * 60)
        val localWins = WellnessSettings(mealSchedule = localCustom).mergedWith(saved)
        assertEquals(localCustom, localWins.mealSchedule)
    }

    @Test
    fun dayContextShowsOverTargetAndRespectsWaterToggle() {
        val state = WellnessState.build(
            settings = WellnessSettings(waterTrackingEnabled = false),
            skills = emptyList(),
            activeIds = emptySet(),
            kcalTarget = 2000,
            weightKg = 70.0
        )
        val logs = listOf(
            com.aftab234.yakitate.data.db.FoodLogEntity(
                dateIso = "2026-12-31",
                mealSlot = "DINNER",
                name = "Big Thali",
                grams = 600.0,
                kcal = 2580.0,
                protein = 90.0,
                carbs = 280.0,
                fat = 100.0
            )
        )
        val desc = DayContext.describe(state, logs, waterMl = 0, kcalTarget = 2000, now = LocalDateTime.of(2026, 12, 31, 21, 10))
        assertTrue(desc.contains("2580 of 2000 kcal (ALREADY OVER TARGET by 580 kcal)"))
        assertFalse(desc.contains("- Water:"))
    }
}
