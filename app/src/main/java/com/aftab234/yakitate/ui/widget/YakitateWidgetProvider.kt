package com.aftab234.yakitate.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.WaterLogEntity
import com.aftab234.yakitate.data.db.YakitateDatabase
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.HealthConnectMapper
import com.aftab234.yakitate.domain.wellness.SkillStack
import com.aftab234.yakitate.domain.wellness.WellnessSettings
import com.aftab234.yakitate.domain.wellness.WellnessState
import com.aftab234.yakitate.ui.MainActivity
import com.aftab234.yakitate.ui.components.avatarRes
import com.aftab234.yakitate.ui.i18n.AppLanguage
import com.aftab234.yakitate.ui.i18n.isItalianResolved
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.LocalDate
import kotlin.math.roundToInt

class YakitateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ADD_WATER_250) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = YakitateDatabase.getInstance(context).dao()
                    val today = LocalDate.now().toString()
                    val current = dao.getWaterForDate(today)?.totalMl ?: 0
                    val updated = (current + 250).coerceIn(0, 10_000)
                    dao.upsertWaterLog(
                        WaterLogEntity(
                            dateIso = today,
                            totalMl = updated,
                            updatedAtEpochMs = System.currentTimeMillis()
                        )
                    )
                    val mgr = AppWidgetManager.getInstance(context)
                    val ids = mgr.getAppWidgetIds(ComponentName(context, YakitateWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        updateWidgetsNow(context, mgr, ids)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_ADD_WATER_250 = "com.aftab234.yakitate.ACTION_WIDGET_ADD_WATER_250"
        const val EXTRA_LAUNCH_ACTION = "com.aftab234.yakitate.EXTRA_LAUNCH_ACTION"
        const val LAUNCH_SCAN = "scan"
        const val LAUNCH_MENSA = "mensa"
        private val widgetJson = Json { ignoreUnknownKeys = true }

        fun requestRefresh(context: Context?) {
            val appCtx = context?.applicationContext ?: return
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val mgr = AppWidgetManager.getInstance(appCtx)
                    val ids = mgr.getAppWidgetIds(ComponentName(appCtx, YakitateWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        updateWidgetsNow(appCtx, mgr, ids)
                    }
                }
            }
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val dao = YakitateDatabase.getInstance(context).dao()
            val today = LocalDate.now().toString()
            val logs = dao.getLogsForDateSnapshot(today)
            val goal = dao.getDailyGoalSnapshot() ?: DailyGoalEntity()
            val waterMl = dao.getWaterForDate(today)?.totalMl ?: 0

            val prefs = context.getSharedPreferences("yakitate_companion_prefs", Context.MODE_PRIVATE)
            val outfit = CompanionOutfit.fromId(prefs.getString("selected_outfit", null))
            val isIt = AppLanguage.fromCode(prefs.getString("app_language", null)).isItalianResolved()

            val wellnessSettings = WellnessSettings.load(prefs)
            val skills = prefs.getString("ai_skills_json_v1", null)?.let { raw ->
                runCatching { widgetJson.decodeFromString<List<AiSkillPlugin>>(raw) }.getOrNull()
            }.orEmpty()
            val activeIds = SkillStack.activeIds(
                skills = skills,
                savedIds = prefs.getStringSet("active_ai_skill_ids_v2", null),
                legacyActiveId = prefs.getString("active_ai_skill_id_v1", null)
            )
            val latestWeightKg = dao.getAllWeightEntries().firstOrNull()?.weightKg
            val wellnessState = WellnessState.build(
                settings = wellnessSettings,
                skills = skills,
                activeIds = activeIds,
                kcalTarget = goal.kcalTarget,
                weightKg = latestWeightKg
            )
            val effectiveBaseGoal = wellnessState.applyLimitsToGoal(goal)

            val eatBack = prefs.getBoolean("eat_back_exercise_kcal", false)
            val hcActiveKcal = if (prefs.getString("hc_today_date", null) == today) {
                prefs.getFloat("hc_today_active_kcal", 0f).toDouble()
            } else {
                0.0
            }
            val todayWorkouts = dao.getWorkoutsForDateSnapshot(today)
            val burnedKcal = HealthConnectMapper.resolveDisplayedBurnedKcal(hcActiveKcal, todayWorkouts)
            val effectiveTarget = HealthConnectMapper.effectiveCalorieTarget(effectiveBaseGoal.kcalTarget, burnedKcal, eatBack)

            val totalKcal = logs.sumOf { it.kcal }.roundToInt()
            val totalProtein = logs.sumOf { it.protein }.roundToInt()
            val remaining = (effectiveTarget - totalKcal).coerceAtLeast(0)
            val progressPct = if (effectiveTarget > 0) {
                ((totalKcal.toDouble() / effectiveTarget.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                0
            }

            val hideNumbers = wellnessSettings.hideNumbers
            val waterEnabled = wellnessSettings.waterTrackingEnabled
            val headlineText = if (hideNumbers) {
                "Yakitate"
            } else if (isIt) {
                if (totalKcal <= effectiveTarget) "$remaining kcal rimaste" else "+${totalKcal - effectiveTarget} kcal oltre"
            } else {
                if (totalKcal <= effectiveTarget) "$remaining kcal left" else "+${totalKcal - effectiveTarget} kcal over"
            }
            val subText = when {
                hideNumbers && waterEnabled -> if (isIt) "Acqua ${waterMl}/${effectiveBaseGoal.waterTargetMl}ml" else "Water ${waterMl}/${effectiveBaseGoal.waterTargetMl}ml"
                hideNumbers && !waterEnabled -> if (isIt) "Pronto per il prossimo pasto" else "Ready for your next meal"
                !hideNumbers && waterEnabled -> if (isIt) {
                    "Prot ${totalProtein}/${effectiveBaseGoal.proteinTarget}g • Acqua ${waterMl}/${effectiveBaseGoal.waterTargetMl}ml"
                } else {
                    "Protein ${totalProtein}/${effectiveBaseGoal.proteinTarget}g • Water ${waterMl}/${effectiveBaseGoal.waterTargetMl}ml"
                }
                else -> if (isIt) "Prot ${totalProtein}/${effectiveBaseGoal.proteinTarget}g" else "Protein ${totalProtein}/${effectiveBaseGoal.proteinTarget}g"
            }

            val openAppPending = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val scanPending = PendingIntent.getActivity(
                context,
                101,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_LAUNCH_ACTION, LAUNCH_SCAN)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val mensaPending = PendingIntent.getActivity(
                context,
                102,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_LAUNCH_ACTION, LAUNCH_MENSA)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val waterPending = PendingIntent.getBroadcast(
                context,
                103,
                Intent(context, YakitateWidgetProvider::class.java).apply {
                    action = ACTION_ADD_WATER_250
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            appWidgetIds.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_yakitate_summary)
                views.setImageViewResource(R.id.widget_mascot, outfit.avatarRes())
                views.setTextViewText(R.id.widget_kcal_headline, headlineText)
                views.setTextViewText(R.id.widget_macro_subtitle, subText)
                views.setProgressBar(R.id.widget_kcal_progress, 100, progressPct, false)
                views.setViewVisibility(R.id.widget_kcal_progress, if (hideNumbers) View.GONE else View.VISIBLE)
                views.setViewVisibility(R.id.widget_btn_water, if (waterEnabled) View.VISIBLE else View.GONE)
                views.setTextViewText(R.id.widget_btn_scan, if (isIt) "Scansiona" else "Scan")
                views.setOnClickPendingIntent(R.id.widget_root, openAppPending)
                views.setOnClickPendingIntent(R.id.widget_btn_water, waterPending)
                views.setOnClickPendingIntent(R.id.widget_btn_scan, scanPending)
                views.setOnClickPendingIntent(R.id.widget_btn_mensa, mensaPending)
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
