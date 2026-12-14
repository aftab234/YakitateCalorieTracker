package com.aftab234.yakitate.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.db.YakitateDatabase
import com.aftab234.yakitate.domain.wellness.BakeryCompanionEngine
import com.aftab234.yakitate.ui.MainActivity
import com.aftab234.yakitate.ui.i18n.AppLanguage
import com.aftab234.yakitate.ui.i18n.isItalianResolved
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class YakitateReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val kind = inputData.getString(KEY_KIND) ?: return Result.success()
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val prefs = applicationContext.getSharedPreferences("yakitate_companion_prefs", Context.MODE_PRIVATE)
        val isIt = AppLanguage.fromCode(prefs.getString("app_language", null)).isItalianResolved()
        val dao = YakitateDatabase.getInstance(applicationContext).dao()
        val today = LocalDate.now().toString()
        val goal = dao.getDailyGoalSnapshot() ?: DailyGoalEntity()

        when (kind) {
            KIND_LUNCH -> {
                val logs = dao.getLogsForDateSnapshot(today)
                if (logs.any { it.mealSlot == MealSlot.LUNCH.name }) return Result.success()
                postNotification(
                    id = 2001,
                    title = if (isIt) "Yakitate — Ora di Pranzo" else "Yakitate — Lunch Check-in",
                    body = if (isIt) {
                        "Non hai ancora registrato il pranzo oggi. Apri il Diario o componi il tuo vassoio Mensa!"
                    } else {
                        "Haven't logged lunch yet today. Open Diary, scan a label, or build your Mensa tray!"
                    }
                )
            }

            KIND_DINNER -> {
                val logs = dao.getLogsForDateSnapshot(today)
                if (logs.any { it.mealSlot == MealSlot.DINNER.name }) return Result.success()
                val kcalSoFar = logs.sumOf { it.kcal }.toInt()
                val left = (goal.kcalTarget - kcalSoFar).coerceAtLeast(0)
                postNotification(
                    id = 2002,
                    title = if (isIt) "Yakitate — Ora di Cena" else "Yakitate — Dinner Reminder",
                    body = if (isIt) {
                        "Hai ancora ~$left kcal nel tuo budget di oggi. Registra la cena per completare la giornata!"
                    } else {
                        "~$left kcal left in today's target. Log dinner to keep your daily streak going!"
                    }
                )
            }

            KIND_HYDRATION -> {
                val hour = LocalTime.now().hour
                if (hour !in 9..21) return Result.success()
                val water = dao.getWaterForDate(today)?.totalMl ?: 0
                if (water >= goal.waterTargetMl) return Result.success()
                postNotification(
                    id = 2003,
                    title = if (isIt) "Yakitate — Pausa Acqua" else "Yakitate — Hydration Nudge",
                    body = if (isIt) {
                        "Acqua oggi: $water / ${goal.waterTargetMl} ml. Bevi un bicchiere (+250 ml)!"
                    } else {
                        "Water today: $water / ${goal.waterTargetMl} ml. Grab a glass (+250 ml)!"
                    }
                )
            }

            KIND_FASTING -> {
                val activeFast = dao.getActiveFastSnapshot() ?: return Result.success()
                postNotification(
                    id = 2004,
                    title = if (isIt) "Yakitate — Digiuno Completato!" else "Yakitate — Fasting Goal Reached!",
                    body = if (isIt) {
                        "Hai completato il digiuno da ${activeFast.targetHours} ore. Buon primo pasto!"
                    } else {
                        "You hit your ${activeFast.targetHours}h fasting window. Ready for a fresh meal!"
                    }
                )
            }

            KIND_STREAK_NUDGE -> {
                val todayLogs = dao.getLogsForDateSnapshot(today)
                if (todayLogs.isNotEmpty()) return Result.success()
                val dates = dao.getAllLoggedDatesSnapshot()
                val streak = BakeryCompanionEngine.computeStreaks(dates, LocalDate.now())
                if (streak.currentStreak < 2) return Result.success()
                val freezeNote = if (streak.availableFreezes > 0) {
                    if (isIt) " (${streak.availableFreezes} congelamento serie disponibile)" else " (${streak.availableFreezes} freeze ready)"
                } else ""
                postNotification(
                    id = 2005,
                    title = if (isIt) "🔥 Salva la tua serie da ${streak.currentStreak} giorni!" else "🔥 Keep your ${streak.currentStreak}-day Yakitate streak alive!",
                    body = if (isIt) {
                        "Registra un pasto veloce stasera per tenere caldo il forno!$freezeNote"
                    } else {
                        "Log a quick meal tonight to keep the oven warm!$freezeNote"
                    }
                )
            }
        }
        return Result.success()
    }

    private fun postNotification(id: Int, title: String, body: String) {
        YakitateReminderScheduler.ensureNotificationChannel(applicationContext)
        val openPending = PendingIntent.getActivity(
            applicationContext,
            id,
            Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, YakitateReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.mascot_avatar)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(id, notif)
        }
    }

    companion object {
        const val KEY_KIND = "reminder_kind"
        const val KIND_LUNCH = "lunch"
        const val KIND_DINNER = "dinner"
        const val KIND_HYDRATION = "hydration"
        const val KIND_FASTING = "fasting"
        const val KIND_STREAK_NUDGE = "streak_nudge"

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }
    }
}

object YakitateReminderScheduler {
    const val CHANNEL_ID = "yakitate_reminders"
    private const val WORK_LUNCH = "yakitate_lunch_reminder"
    private const val WORK_DINNER = "yakitate_dinner_reminder"
    private const val WORK_HYDRATION = "yakitate_hydration_reminder"
    private const val WORK_FASTING = "yakitate_fasting_complete"
    private const val WORK_STREAK_NUDGE = "yakitate_streak_nudge_reminder"

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Yakitate Meal & Hydration Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Local privacy-first reminders for meals, water, and fasting goals."
        }
        manager.createNotificationChannel(channel)
    }

    fun applySchedule(context: Context, settings: ReminderSettings) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val now = LocalTime.now()

        if (settings.lunchEnabled) {
            val delayMin = ReminderScheduleCalc.computeInitialDelayMinutes(
                now.hour,
                now.minute,
                settings.lunchHour,
                settings.lunchMinute
            )
            val req = PeriodicWorkRequestBuilder<YakitateReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .setInputData(workDataOf(YakitateReminderWorker.KEY_KIND to YakitateReminderWorker.KIND_LUNCH))
                .build()
            wm.enqueueUniquePeriodicWork(WORK_LUNCH, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_LUNCH)
        }

        if (settings.dinnerEnabled) {
            val delayMin = ReminderScheduleCalc.computeInitialDelayMinutes(
                now.hour,
                now.minute,
                settings.dinnerHour,
                settings.dinnerMinute
            )
            val req = PeriodicWorkRequestBuilder<YakitateReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .setInputData(workDataOf(YakitateReminderWorker.KEY_KIND to YakitateReminderWorker.KIND_DINNER))
                .build()
            wm.enqueueUniquePeriodicWork(WORK_DINNER, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_DINNER)
        }

        if (settings.hydrationEnabled) {
            val req = PeriodicWorkRequestBuilder<YakitateReminderWorker>(3, TimeUnit.HOURS)
                .setInitialDelay(3, TimeUnit.HOURS)
                .setInputData(workDataOf(YakitateReminderWorker.KEY_KIND to YakitateReminderWorker.KIND_HYDRATION))
                .build()
            wm.enqueueUniquePeriodicWork(WORK_HYDRATION, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_HYDRATION)
        }

        if (settings.streakNudgeEnabled) {
            val delayMin = ReminderScheduleCalc.computeInitialDelayMinutes(
                now.hour,
                now.minute,
                settings.streakNudgeHour,
                settings.streakNudgeMinute
            )
            val req = PeriodicWorkRequestBuilder<YakitateReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMin, TimeUnit.MINUTES)
                .setInputData(workDataOf(YakitateReminderWorker.KEY_KIND to YakitateReminderWorker.KIND_STREAK_NUDGE))
                .build()
            wm.enqueueUniquePeriodicWork(WORK_STREAK_NUDGE, ExistingPeriodicWorkPolicy.UPDATE, req)
        } else {
            wm.cancelUniqueWork(WORK_STREAK_NUDGE)
        }
    }

    fun scheduleFastingCompletion(context: Context, targetHours: Int, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_FASTING)
            return
        }
        val req = OneTimeWorkRequestBuilder<YakitateReminderWorker>()
            .setInitialDelay(targetHours.coerceIn(8, 36).toLong(), TimeUnit.HOURS)
            .setInputData(workDataOf(YakitateReminderWorker.KEY_KIND to YakitateReminderWorker.KIND_FASTING))
            .build()
        wm.enqueueUniqueWork(WORK_FASTING, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelFastingCompletion(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_FASTING)
    }
}
