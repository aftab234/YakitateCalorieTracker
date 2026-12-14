package com.aftab234.yakitate.work

data class ReminderSettings(
    val lunchEnabled: Boolean = false,
    val lunchHour: Int = 12,
    val lunchMinute: Int = 45,
    val dinnerEnabled: Boolean = false,
    val dinnerHour: Int = 19,
    val dinnerMinute: Int = 45,
    val hydrationEnabled: Boolean = false,
    val fastingAlertEnabled: Boolean = true,
    val streakNudgeEnabled: Boolean = false,
    val streakNudgeHour: Int = 20,
    val streakNudgeMinute: Int = 30
)

object ReminderScheduleCalc {
    /**
     * Returns minutes from [nowHour]:[nowMinute] until the next occurrence of
     * [targetHour]:[targetMinute] (0..1439, at least 1 minute in the future if equal?
     * Wait: if exact match -> 0; callers can run next day or immediately as desired).
     */
    fun computeInitialDelayMinutes(
        nowHour: Int,
        nowMinute: Int,
        targetHour: Int,
        targetMinute: Int
    ): Long {
        val nowTotal = nowHour.coerceIn(0, 23) * 60 + nowMinute.coerceIn(0, 59)
        val targetTotal = targetHour.coerceIn(0, 23) * 60 + targetMinute.coerceIn(0, 59)
        val diff = targetTotal - nowTotal
        return (if (diff > 0) diff else diff + 24 * 60).toLong()
    }
}
