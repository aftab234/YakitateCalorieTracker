package com.aftab234.yakitate.data.exporter

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.domain.wellness.TrendsReport
import java.time.LocalDate
import kotlin.math.roundToInt

object NutritionPdfReportExporter {

    /**
     * Writes an A4 PDF nutrition summary report via Android SAF [outputUri].
     */
    fun exportToUri(
        context: Context,
        outputUri: Uri,
        report: TrendsReport,
        goal: DailyGoalEntity,
        isItalian: Boolean = false
    ): Boolean {
        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#6B2F1B")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headingPaint = Paint().apply {
                color = Color.parseColor("#8C3E22")
                textSize = 13.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#2B2420")
                textSize = 10.5f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#6E625B")
                textSize = 9.5f
            }
            val rulePaint = Paint().apply {
                color = Color.parseColor("#E3D4C5")
                strokeWidth = 1f
            }

            var y = 48f
            val x = 42f

            val title = if (isItalian) {
                "Yakitate — Report Nutrizionale (${report.daysWindow} giorni)"
            } else {
                "Yakitate — Nutrition Summary Report (${report.daysWindow} Days)"
            }
            c.drawText(title, x, y, titlePaint)
            y += 18f
            c.drawText(
                "Generated ${LocalDate.now()} • Yakitate v${BuildConfig.VERSION_NAME} • Local-First Diary",
                x,
                y,
                mutedPaint
            )
            y += 12f
            c.drawLine(x, y, 553f, y, rulePaint)
            y += 22f

            // Overview averages
            c.drawText(
                if (isItalian) "Medie del Periodo vs Obiettivo" else "Period Averages vs Target",
                x,
                y,
                headingPaint
            )
            y += 16f
            val avgLines = buildList {
                add(
                    if (isItalian) {
                        "Giorni registrati: ${report.daysLogged} / ${report.daysWindow}   |   Giorni in obiettivo (±15%): ${report.goalHitDays}"
                    } else {
                        "Days logged: ${report.daysLogged} / ${report.daysWindow}   |   Goal-hit days (±15%): ${report.goalHitDays}"
                    }
                )
                add(
                    "Calories: ${report.avgKcal.roundToInt()} kcal / day   (Target: ${goal.kcalTarget} kcal)"
                )
                add(
                    "Protein: ${report.avgProtein.roundToInt()} g (${goal.proteinTarget} g)   •   Carbs: ${report.avgCarbs.roundToInt()} g (${goal.carbsTarget} g)   •   Fat: ${report.avgFat.roundToInt()} g (${goal.fatTarget} g)"
                )
                add(
                    "Fiber: ${report.avgFiber.roundToInt()} g (${goal.fiberTarget} g)   •   Sodium: ${report.avgSodiumMg.roundToInt()} mg (< 2300 mg)"
                )
                report.proteinPerKg?.let { ppk ->
                    add(
                        if (isItalian) "Proteine per kg corporeo: $ppk g/kg" else "Protein per kg body weight: $ppk g/kg"
                    )
                }
            }
            avgLines.forEach { line ->
                c.drawText(line, x, y, bodyPaint)
                y += 15f
            }

            y += 8f
            c.drawLine(x, y, 553f, y, rulePaint)
            y += 20f

            // Top Contributors sections
            fun drawContributorSection(header: String, items: List<com.aftab234.yakitate.domain.wellness.TopContributor>, unit: String) {
                if (y > 760f) return
                c.drawText(header, x, y, headingPaint)
                y += 15f
                if (items.isEmpty()) {
                    c.drawText("—", x + 8f, y, mutedPaint)
                    y += 14f
                } else {
                    items.forEachIndexed { idx, item ->
                        val shortName = if (item.name.length > 48) item.name.take(45) + "..." else item.name
                        c.drawText(
                            "${idx + 1}. $shortName — ${item.totalValue.roundToInt()} $unit (${item.sharePercent}%, ${item.occurrences}×)",
                            x + 6f,
                            y,
                            bodyPaint
                        )
                        y += 14f
                    }
                }
                y += 8f
            }

            drawContributorSection(
                if (isItalian) "Principali Fonti di Calorie" else "Top Calorie Contributors",
                report.topCalories,
                "kcal"
            )
            drawContributorSection(
                if (isItalian) "Principali Fonti di Sodio" else "Top Sodium Contributors",
                report.topSodium,
                "mg"
            )
            drawContributorSection(
                if (isItalian) "Principali Fonti Proteiche" else "Top Protein Contributors",
                report.topProtein,
                "g"
            )

            // Recent Daily Breakdown table (up to remaining page space)
            if (y < 730f && report.dailyBars.isNotEmpty()) {
                c.drawLine(x, y, 553f, y, rulePaint)
                y += 18f
                c.drawText(
                    if (isItalian) "Dettaglio Giornaliero Recente" else "Recent Daily Breakdown",
                    x,
                    y,
                    headingPaint
                )
                y += 15f
                report.dailyBars.takeLast(12).reversed().forEach { row ->
                    if (y > 805f) return@forEach
                    c.drawText(
                        "${row.dateIso}   |   ${row.totalKcal.roundToInt()} kcal   |   P ${row.totalProtein.roundToInt()}g   C ${row.totalCarbs.roundToInt()}g   F ${row.totalFat.roundToInt()}g   Fib ${row.totalFiber.roundToInt()}g   Na ${row.totalSodiumMg.roundToInt()}mg",
                        x,
                        y,
                        bodyPaint
                    )
                    y += 13.5f
                }
            }

            doc.finishPage(page)
            context.contentResolver.openOutputStream(outputUri)?.use { out ->
                doc.writeTo(out)
                return true
            }
            return false
        } finally {
            doc.close()
        }
    }
}
