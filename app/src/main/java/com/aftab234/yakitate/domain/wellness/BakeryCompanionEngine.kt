package com.aftab234.yakitate.domain.wellness

import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.DailySummaryRow
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CompanionOutfit(
    val id: String,
    val label: String,
    val emoji: String,
    val requiredLoggedDays: Int,
    val accentHex: Long,
    val description: String
) {
    CLASSIC(
        id = "classic",
        label = "Classic Baker",
        emoji = "🥐",
        requiredLoggedDays = 0,
        accentHex = 0xFFC46D3B,
        description = "Warm oven-fresh cream apron"
    ),
    NEW_YEAR(
        id = "new_year",
        label = "New Year Gala",
        emoji = "🎆",
        requiredLoggedDays = 0,
        accentHex = 0xFF1E3A7A,
        description = "Midnight-indigo & champagne-gold New Year scarf"
    ),
    CHRISTMAS(
        id = "christmas",
        label = "Christmas Toque",
        emoji = "🎄",
        requiredLoggedDays = 0,
        accentHex = 0xFFC41E3A,
        description = "Festive Santa-trimmed baker hat & holly"
    ),
    BOLOGNA_AUTUMN(
        id = "bologna_autumn",
        label = "Bologna Portico",
        emoji = "🍂",
        requiredLoggedDays = 3,
        accentHex = 0xFFB85428,
        description = "Unlocks after 3 logged days"
    ),
    MATCHA_SPRING(
        id = "matcha_spring",
        label = "Matcha Apron",
        emoji = "🍵",
        requiredLoggedDays = 7,
        accentHex = 0xFF2E7D4F,
        description = "Unlocks after 7 logged days"
    ),
    STARLIGHT(
        id = "starlight",
        label = "Midnight Baker",
        emoji = "✨",
        requiredLoggedDays = 14,
        accentHex = 0xFF4A5899,
        description = "Unlocks after 14 logged days"
    );

    fun isUnlocked(totalLoggedDays: Int): Boolean = totalLoggedDays >= requiredLoggedDays

    companion object {
        fun fromId(id: String?): CompanionOutfit =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class DayFlameState {
    LOGGED,
    FROZEN,
    MISSED,
    TODAY_PENDING
}

data class DayFlameCell(
    val dateIso: String,
    val state: DayFlameState
)

data class StreakStats(
    val currentStreak: Int,
    val bestStreak: Int,
    val totalLoggedDays: Int,
    val availableFreezes: Int = 0,
    val frozenDatesIso: Set<String> = emptySet(),
    val usedFreezeYesterday: Boolean = false,
    val last7Days: List<DayFlameCell> = emptyList()
)

data class CompanionStatus(
    val balanceScore: Int,
    val moodTitle: String,
    val message: String,
    val badgeLabel: String
)

data class PeriodInsights(
    val daysLogged: Int,
    val avgKcal: Double,
    val avgProtein: Double,
    val avgCarbs: Double,
    val avgFat: Double,
    val avgFiber: Double,
    val avgSodiumMg: Double,
    val goalHitDays: Int,
    val bestDayIso: String?,
    val tips: List<String>
)

object BakeryCompanionEngine {

    const val DEFAULT_SODIUM_LIMIT_MG = 2300.0

    fun computeStreaks(
        loggedDatesIso: List<String>,
        today: LocalDate = LocalDate.now()
    ): StreakStats {
        val uniqueDates = loggedDatesIso
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .distinct()
            .sorted()

        if (uniqueDates.isEmpty()) {
            val last7 = (-6L..0L).map { offset ->
                val d = today.plusDays(offset)
                DayFlameCell(
                    dateIso = d.toString(),
                    state = if (d == today) DayFlameState.TODAY_PENDING else DayFlameState.MISSED
                )
            }
            return StreakStats(
                currentStreak = 0,
                bestStreak = 0,
                totalLoggedDays = 0,
                availableFreezes = 0,
                frozenDatesIso = emptySet(),
                usedFreezeYesterday = false,
                last7Days = last7
            )
        }

        val dateSet = uniqueDates.toHashSet()
        val frozenDates = LinkedHashSet<LocalDate>()

        // Chronological freeze simulation:
        // Earn 1 Streak Freeze per 7 logged days (max 2 stored).
        // Automatically spend stored freezes to bridge short missed gaps.
        var freezes = 0
        var runLogged = 1
        var bestStreak = 1
        var loggedCounterSinceFreeze = 1

        for (i in 1 until uniqueDates.size) {
            if (loggedCounterSinceFreeze >= 7) {
                if (freezes < 2) freezes++
                loggedCounterSinceFreeze = 0
            }

            val prev = uniqueDates[i - 1]
            val curr = uniqueDates[i]
            val gapDays = (curr.toEpochDay() - prev.toEpochDay() - 1).toInt()

            if (gapDays == 0) {
                runLogged++
                if (runLogged > bestStreak) bestStreak = runLogged
            } else if (gapDays in 1..freezes) {
                for (step in 1..gapDays) {
                    frozenDates.add(prev.plusDays(step.toLong()))
                }
                freezes -= gapDays
                runLogged++
                if (runLogged > bestStreak) bestStreak = runLogged
            } else {
                runLogged = 1
            }
            loggedCounterSinceFreeze++
        }
        if (loggedCounterSinceFreeze >= 7 && freezes < 2) {
            freezes++
        }

        // Check if yesterday was missed while today is not yet logged and we have a freeze available
        val yesterday = today.minusDays(1)
        var usedFreezeYesterday = false
        val lastLogged = uniqueDates.last()
        var anchor: LocalDate? = when {
            today in dateSet -> today
            yesterday in dateSet -> yesterday
            today !in dateSet && lastLogged == today.minusDays(2) && freezes > 0 -> {
                frozenDates.add(yesterday)
                freezes--
                usedFreezeYesterday = true
                yesterday
            }
            else -> null
        }

        var currentStreak = 0
        while (anchor != null) {
            when {
                anchor in dateSet -> {
                    currentStreak++
                    anchor = anchor.minusDays(1)
                }
                anchor in frozenDates -> {
                    anchor = anchor.minusDays(1)
                }
                else -> break
            }
        }

        val frozenIsoSet = frozenDates.map { it.toString() }.toSet()
        val last7 = (-6L..0L).map { offset ->
            val d = today.plusDays(offset)
            val state = when {
                d in dateSet -> DayFlameState.LOGGED
                d in frozenDates -> DayFlameState.FROZEN
                d == today -> DayFlameState.TODAY_PENDING
                else -> DayFlameState.MISSED
            }
            DayFlameCell(dateIso = d.toString(), state = state)
        }

        return StreakStats(
            currentStreak = currentStreak,
            bestStreak = maxOf(bestStreak, currentStreak),
            totalLoggedDays = uniqueDates.size,
            availableFreezes = freezes.coerceIn(0, 2),
            frozenDatesIso = frozenIsoSet,
            usedFreezeYesterday = usedFreezeYesterday,
            last7Days = last7
        )
    }

    fun evaluateDailyCompanion(
        totalKcal: Double,
        totalProtein: Double,
        totalFiber: Double,
        totalSodiumMg: Double,
        waterMl: Int,
        goal: DailyGoalEntity,
        streak: StreakStats,
        isItalian: Boolean = false,
        sodiumLimitMg: Double = DEFAULT_SODIUM_LIMIT_MG,
        hideNumbers: Boolean = false,
        waterTrackingEnabled: Boolean = true,
        calorieMinKcal: Int? = null
    ): CompanionStatus {
        if (totalKcal <= 0.0) {
            val streakPart = if (streak.currentStreak > 0) " • 🔥 ${streak.currentStreak}d" else ""
            return if (waterTrackingEnabled && waterMl > 0) {
                CompanionStatus(
                    balanceScore = 0,
                    moodTitle = if (isItalian) "Idratazione avviata!" else "Hydration Started!",
                    message = if (isItalian) {
                        "$waterMl ml registrati — scansiona, cerca o descrivi il primo pasto."
                    } else {
                        "$waterMl ml logged so far — scan, search, or describe your first meal to start today's bake."
                    },
                    badgeLabel = if (isItalian) "Idratazione$streakPart" else "Hydrating$streakPart"
                )
            } else {
                CompanionStatus(
                    balanceScore = 0,
                    moodTitle = if (isItalian) "Forno in riscaldamento" else "Oven warming up",
                    message = if (isItalian) {
                        "Scansiona un codice, cerca un cibo o descrivi il pasto per iniziare."
                    } else {
                        "Scan a barcode, search foods, or describe a meal to start today's bake."
                    },
                    badgeLabel = if (isItalian) "Pronto$streakPart" else "Ready$streakPart"
                )
            }
        }

        // No score or target here: a score is a number about how much was eaten, too.
        if (hideNumbers) {
            val thirsty = waterTrackingEnabled && waterMl < goal.waterTargetMl * 0.4
            return CompanionStatus(
                balanceScore = 0,
                moodTitle = when {
                    thirsty -> if (isItalian) "Resta Idratato" else "Stay Hydrated"
                    else -> if (isItalian) "Tutto registrato" else "All logged"
                },
                message = when {
                    thirsty -> if (isItalian) "Pasti registrati! Un bicchiere d'acqua ci sta." else "Your meals are logged! A glass of water would go well."
                    else -> if (isItalian) "Continua così: registra i pasti quando ti è comodo." else "Keep going: log your meals whenever it suits you."
                },
                badgeLabel = if (streak.currentStreak > 0) "🔥 ${streak.currentStreak}d" else if (isItalian) "Registrato" else "Logged"
            )
        }

        val kcalRatio = if (goal.kcalTarget > 0) totalKcal / goal.kcalTarget else 1.0
        val proteinPct = (totalProtein / goal.proteinTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        val fiberPct = (totalFiber / goal.fiberTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        val waterPct = (waterMl.toDouble() / goal.waterTargetMl.coerceAtLeast(1)).coerceIn(0.0, 1.0)
        val calorieAccuracy = if (calorieMinKcal != null && calorieMinKcal > 0 && calorieMinKcal < goal.kcalTarget) {
            when {
                totalKcal in calorieMinKcal.toDouble()..goal.kcalTarget.toDouble() -> 1.0
                totalKcal < calorieMinKcal -> (totalKcal / calorieMinKcal).coerceIn(0.0, 1.0)
                else -> (1.0 - ((totalKcal - goal.kcalTarget) / goal.kcalTarget.coerceAtLeast(1))).coerceIn(0.0, 1.0)
            }
        } else {
            (1.0 - abs(1.0 - kcalRatio).coerceIn(0.0, 1.0))
        }

        val sodiumPenalty = when {
            totalSodiumMg > sodiumLimitMg + 300.0 -> 15.0
            totalSodiumMg > sodiumLimitMg -> 8.0
            else -> 0.0
        }

        val rawScore = (
            if (waterTrackingEnabled) {
                calorieAccuracy * 35.0 +
                    proteinPct * 35.0 +
                    fiberPct * 15.0 +
                    waterPct * 15.0
            } else {
                calorieAccuracy * 40.0 +
                    proteinPct * 40.0 +
                    fiberPct * 20.0
            } - sodiumPenalty
            ).roundToInt().coerceIn(5, 100)

        val (moodTitle, message) = if (isItalian) {
            when {
                rawScore >= 85 -> "Crosta Dorata!" to buildString {
                    append("Ottime proteine (${totalProtein.roundToInt()}g)")
                    if (totalFiber >= 20.0) append(" e fibre (${totalFiber.roundToInt()}g)")
                    append(" oggi!")
                }
                kcalRatio > 1.15 -> "Porzione Abbondante" to "Calorie un po' sopra il target: uno spuntino leggero o una passeggiata aiutano."
                proteinPct < 0.55 -> "Servono più Proteine" to "Aggiungi yogurt greco, uova, pollo, paneer o trota/legumi in Mensa (${goal.proteinTarget}g target)."
                totalSodiumMg > sodiumLimitMg -> "Attenzione al Sodio" to if (waterTrackingEnabled) {
                    "Sodio oltre ${totalSodiumMg.roundToInt()} mg oggi: bevi più acqua (${waterMl} ml finora)."
                } else {
                    "Sodio oltre ${totalSodiumMg.roundToInt()} mg oggi: scegli un pasto più leggero."
                }
                waterTrackingEnabled && waterPct < 0.4 -> "Resta Idratato" to "Macro stabili! Tocca +250 ml per tenere il passo con l'acqua."
                else -> "Lievitazione Perfetta" to if (waterTrackingEnabled) {
                    "Bilancio equilibrato finora — continua a registrare pasti e acqua."
                } else {
                    "Bilancio equilibrato finora — continua così!"
                }
            }
        } else {
            when {
                rawScore >= 85 -> "Golden Crust!" to buildString {
                    append("Great protein (${totalProtein.roundToInt()}g)")
                    if (totalFiber >= 20.0) append(" & fiber (${totalFiber.roundToInt()}g)")
                    append(" today!")
                }
                kcalRatio > 1.15 -> "Hearty Portion" to "Calories ran a bit above target—a lighter snack or evening walk helps balance."
                proteinPct < 0.55 -> "Protein Boost Helpful" to "Add Greek yogurt, eggs, chicken, paneer, or Mensa trota/legumi to hit ${goal.proteinTarget}g."
                totalSodiumMg > sodiumLimitMg -> "Watch Sodium" to if (waterTrackingEnabled) {
                    "Sodium passed ${totalSodiumMg.roundToInt()} mg today—pair meals with extra water (${waterMl} ml so far)."
                } else {
                    "Sodium passed ${totalSodiumMg.roundToInt()} mg today—aim for a lighter next meal."
                }
                waterTrackingEnabled && waterPct < 0.4 -> "Stay Hydrated" to "Macros look steady! Tap +250 ml water to keep hydration on pace."
                else -> "Rising Smoothly" to if (waterTrackingEnabled) {
                    "Balanced intake so far—keep logging meals & water to finish strong."
                } else {
                    "Balanced intake so far—keep up the steady logging!"
                }
            }
        }

        val scoreWord = if (isItalian) "Punteggio" else "Score"
        val badgeLabel = if (streak.currentStreak > 0) {
            "$scoreWord $rawScore • 🔥 ${streak.currentStreak}d"
        } else {
            "$scoreWord $rawScore"
        }

        return CompanionStatus(
            balanceScore = rawScore,
            moodTitle = moodTitle,
            message = message,
            badgeLabel = badgeLabel
        )
    }

    fun computeInsights(
        summaries: List<DailySummaryRow>,
        goal: DailyGoalEntity,
        isItalian: Boolean = false
    ): PeriodInsights {
        val activeDays = summaries.filter { it.mealCount > 0 || it.totalKcal > 0.0 }
        if (activeDays.isEmpty()) {
            return PeriodInsights(
                daysLogged = 0,
                avgKcal = 0.0,
                avgProtein = 0.0,
                avgCarbs = 0.0,
                avgFat = 0.0,
                avgFiber = 0.0,
                avgSodiumMg = 0.0,
                goalHitDays = 0,
                bestDayIso = null,
                tips = listOf(
                    if (isItalian) {
                        "Registra qualche giorno di pasti per sbloccare statistiche su macro, fibre e sodio."
                    } else {
                        "Log a few days of meals to unlock weekly macro, fiber, and sodium insights."
                    }
                )
            )
        }

        val n = activeDays.size.toDouble()
        val avgKcal = activeDays.sumOf { it.totalKcal } / n
        val avgProtein = activeDays.sumOf { it.totalProtein } / n
        val avgCarbs = activeDays.sumOf { it.totalCarbs } / n
        val avgFat = activeDays.sumOf { it.totalFat } / n
        val avgFiber = activeDays.sumOf { it.totalFiber } / n
        val avgSodium = activeDays.sumOf { it.totalSodiumMg } / n

        val targetKcal = goal.kcalTarget.coerceAtLeast(1)
        val goalHitDays = activeDays.count { day ->
            abs(day.totalKcal - targetKcal) <= targetKcal * 0.15
        }

        val bestDay = activeDays.maxByOrNull { day ->
            val calAcc = 1.0 - abs(1.0 - day.totalKcal / targetKcal).coerceIn(0.0, 1.0)
            val protPct = (day.totalProtein / goal.proteinTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0)
            val fibPct = (day.totalFiber / goal.fiberTarget.coerceAtLeast(1)).coerceIn(0.0, 1.0)
            calAcc * 0.4 + protPct * 0.4 + fibPct * 0.2
        }?.dateIso

        val tips = buildList {
            if (avgProtein >= goal.proteinTarget * 0.9) {
                add(
                    if (isItalian) {
                        "Ottima costanza proteica (${avgProtein.roundToInt()} g/giorno vs ${goal.proteinTarget} g target)."
                    } else {
                        "Protein consistency is strong (${avgProtein.roundToInt()} g/day vs ${goal.proteinTarget} g target)."
                    }
                )
            } else {
                add(
                    if (isItalian) {
                        "Media proteine ${avgProtein.roundToInt()} g/giorno — prova ad aggiungere Skyr, fiocchi di latte, dal o secondi Mensa."
                    } else {
                        "Average protein is ${avgProtein.roundToInt()} g/day — consider adding Skyr, fiocchi di latte, dal, or Mensa secondi."
                    }
                )
            }
            if (avgFiber < goal.fiberTarget * 0.75) {
                add(
                    if (isItalian) {
                        "Media fibre ${avgFiber.roundToInt()} g/giorno — i contorni Mensa (verza, misto legumi, broccoli) o roti integrale aiutano."
                    } else {
                        "Fiber averages ${avgFiber.roundToInt()} g/day — Mensa contorni (verza, misto legumi, broccoli) or whole-wheat roti can lift this."
                    }
                )
            } else {
                add(
                    if (isItalian) {
                        "Ottima abitudine per le fibre (${avgFiber.roundToInt()} g/giorno)."
                    } else {
                        "Great fiber habit (${avgFiber.roundToInt()} g/day)."
                    }
                )
            }
            if (avgSodium > 2300.0) {
                add(
                    if (isItalian) {
                        "Sodio medio tracciato: ${avgSodium.roundToInt()} mg/giorno (oltre la soglia di 2.300 mg)."
                    } else {
                        "Tracked sodium averages ${avgSodium.roundToInt()} mg/day (above 2,300 mg reference)."
                    }
                )
            } else if (avgSodium > 0.0) {
                add(
                    if (isItalian) {
                        "Sodio medio equilibrato a ${avgSodium.roundToInt()} mg/giorno."
                    } else {
                        "Tracked sodium stays balanced at ${avgSodium.roundToInt()} mg/day."
                    }
                )
            }
        }

        return PeriodInsights(
            daysLogged = activeDays.size,
            avgKcal = avgKcal,
            avgProtein = avgProtein,
            avgCarbs = avgCarbs,
            avgFat = avgFat,
            avgFiber = avgFiber,
            avgSodiumMg = avgSodium,
            goalHitDays = goalHitDays,
            bestDayIso = bestDay,
            tips = tips
        )
    }
}
