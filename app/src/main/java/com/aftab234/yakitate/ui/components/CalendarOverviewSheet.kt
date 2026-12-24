package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.ui.i18n.LocalAppLocale
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarOverviewDialog(
    selectedDate: LocalDate,
    calendarMonth: YearMonth,
    monthSummaries: Map<String, DailySummaryRow>,
    goal: DailyGoalEntity,
    streakStats: StreakStats,
    onShiftMonth: (Long) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onExportCsvClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val appLocale = LocalAppLocale.current
    var previewDate by remember(selectedDate) { mutableStateOf(selectedDate) }
    val monthFormatter = remember(appLocale) { DateTimeFormatter.ofPattern("MMMM yyyy", appLocale) }
    val today = remember { LocalDate.now() }

    val firstOfMonth = calendarMonth.atDay(1)
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - 1) // Monday = 0 .. Sunday = 6
    val daysInMonth = calendarMonth.lengthOfMonth()
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

    val activeMonthDays = monthSummaries.values.filter { it.mealCount > 0 || it.totalKcal > 0.0 }
    val hideNumbers = LocalWellness.current.hideNumbers
    val monthAvgKcal = if (activeMonthDays.isNotEmpty()) {
        (activeMonthDays.sumOf { it.totalKcal } / activeMonthDays.size).roundToInt()
    } else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.monthlyCalendarTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        if (streakStats.availableFreezes > 0) "🔥 ${streakStats.currentStreak}d · ❄️${streakStats.availableFreezes}"
                        else "🔥 ${streakStats.currentStreak}d",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Streak & Monthly Stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatMiniPill(s.streakCurrent, "${streakStats.currentStreak}d", Modifier.weight(1f))
                    StatMiniPill(s.streakBest, "${streakStats.bestStreak}d", Modifier.weight(1f))
                    if (!hideNumbers) StatMiniPill(s.monthAvg, "$monthAvgKcal kcal", Modifier.weight(1f))
                }

                // Month Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onShiftMonth(-1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = calendarMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onShiftMonth(1) }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
                    }
                }

                // Weekday headers
                val weekdays = if (s.isItalian) {
                    listOf("L", "M", "M", "G", "V", "S", "D")
                } else {
                    listOf("M", "T", "W", "T", "F", "S", "S")
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { wd ->
                        Text(
                            text = wd,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar Grid
                val targetKcal = goal.kcalTarget.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (rowIdx in 0 until (totalCells / 7)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (colIdx in 0 until 7) {
                                val cellIndex = rowIdx * 7 + colIdx
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellDate = calendarMonth.atDay(dayNum)
                                    val cellIso = cellDate.toString()
                                    val summary = monthSummaries[cellIso]
                                    val hasLogs = summary != null && (summary.mealCount > 0 || summary.totalKcal > 0.0)
                                    val isFreezeProtected = !hasLogs && cellIso in streakStats.frozenDatesIso
                                    val onTarget = !hideNumbers && hasLogs && summary != null &&
                                        abs(summary.totalKcal - targetKcal) <= targetKcal * 0.15
                                    val isOver = !hideNumbers && hasLogs && summary != null && summary.totalKcal > targetKcal * 1.15

                                    val cellBg = when {
                                        onTarget -> Color(0xFF2E7D4F).copy(alpha = 0.22f)
                                        isOver -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                        hasLogs -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        isFreezeProtected -> Color(0xFF29B6F6).copy(alpha = 0.20f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                    val isSelectedCell = cellDate == previewDate
                                    val isToday = cellDate == today

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cellBg)
                                            .then(
                                                if (isSelectedCell) {
                                                    Modifier.border(
                                                        2.dp,
                                                        MaterialTheme.colorScheme.primary,
                                                        RoundedCornerShape(10.dp)
                                                    )
                                                } else if (isToday) {
                                                    Modifier.border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outline,
                                                        RoundedCornerShape(10.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { previewDate = cellDate }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelectedCell || isToday) FontWeight.ExtraBold else FontWeight.Medium
                                            )
                                            if (hasLogs && summary != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                onTarget -> Color(0xFF2E7D4F)
                                                                isOver -> MaterialTheme.colorScheme.tertiary
                                                                else -> MaterialTheme.colorScheme.primary
                                                            }
                                                        )
                                                )
                                            } else if (isFreezeProtected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF0288D1))
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Legend
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!hideNumbers) LegendDot(Color(0xFF2E7D4F), s.legendOnTarget)
                    LegendDot(MaterialTheme.colorScheme.primary, s.legendLogged)
                    if (!hideNumbers) LegendDot(MaterialTheme.colorScheme.tertiary, s.legendOverGoal)
                }

                // Preview of tapped day
                val daySummary = monthSummaries[previewDate.toString()]
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            previewDate.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", appLocale)),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (daySummary != null && daySummary.mealCount > 0) {
                            val mealWord = if (s.isItalian) "pasti" else "meal(s)"
                            Text(
                                if (hideNumbers) "${daySummary.mealCount} $mealWord"
                                else "${daySummary.totalKcal.roundToInt()} kcal • ${daySummary.mealCount} $mealWord • " +
                                    "P ${daySummary.totalProtein.roundToInt()}g  " +
                                    "C ${daySummary.totalCarbs.roundToInt()}g  " +
                                    "F ${daySummary.totalFat.roundToInt()}g  " +
                                    "Fib ${daySummary.totalFiber.roundToInt()}g",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Text(
                                s.noMealsLoggedDay,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onExportCsvClick,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.exportMealHistoryCsv)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onJumpToDate(previewDate)
                    onDismiss()
                }
            ) {
                Text("${s.openDatePrefix} ${previewDate.format(DateTimeFormatter.ofPattern("d MMM", appLocale))}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}

@Composable
private fun StatMiniPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
