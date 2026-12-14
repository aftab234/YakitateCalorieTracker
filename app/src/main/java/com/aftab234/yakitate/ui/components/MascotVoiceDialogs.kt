package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.R
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.DayFlameCell
import com.aftab234.yakitate.domain.wellness.DayFlameState
import com.aftab234.yakitate.domain.wellness.StreakStats
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import java.time.LocalDate
import java.time.format.TextStyle

enum class MascotMomentKind {
    STREAK_KEPT,
    MILESTONE_UNLOCKED,
    GOLDEN_CRUST_GOAL,
    HYDRATION_GOAL,
    FASTING_COMPLETE
}

data class MascotCelebrationEvent(
    val kind: MascotMomentKind,
    val streakStats: StreakStats,
    val unlockedOutfit: CompanionOutfit? = null,
    val detailMetric: String = ""
)

@Composable
fun SevenDayFlameStrip(
    last7Days: List<DayFlameCell>,
    availableFreezes: Int,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    if (last7Days.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (s.isItalian) "Ultimi 7 Giorni" else "Last 7 Days",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF29B6F6).copy(alpha = 0.16f)
            ) {
                Text(
                    "❄️ ${availableFreezes}/2 ${s.streakFreezesLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0277BD),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            last7Days.forEach { cell ->
                val dayLetter = runCatching {
                    LocalDate.parse(cell.dateIso)
                        .dayOfWeek
                        .getDisplayName(
                            TextStyle.NARROW,
                            if (s.isItalian) java.util.Locale.ITALIAN else java.util.Locale.ENGLISH
                        )
                        .uppercase()
                }.getOrDefault("•")
                val (emoji, bgColor) = when (cell.state) {
                    DayFlameState.LOGGED -> "🔥" to Color(0xFFFF8F00).copy(alpha = 0.22f)
                    DayFlameState.FROZEN -> "❄️" to Color(0xFF29B6F6).copy(alpha = 0.22f)
                    DayFlameState.TODAY_PENDING -> "⏳" to MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    DayFlameState.MISSED -> "○" to MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(bgColor)
                    ) {
                        Text(emoji, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        dayLetter,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MascotVoiceOnboardingDialog(
    selectedOutfit: CompanionOutfit,
    onEnableVoice: () -> Unit,
    onKeepSilent: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onKeepSilent,
        title = { Text(s.voiceOnboardingTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_celebrate_streak),
                        contentDescription = "Yakitate Baker Cheer",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Image(
                        painter = painterResource(id = selectedOutfit.avatarRes()),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
                Text(
                    s.voiceOnboardingBody,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                OutlinedButton(
                    onClick = {
                        MascotVoicePlayer.play(
                            context = context,
                            clip = MascotVoiceClip.HELLO,
                            isItalian = s.isItalian,
                            ignoreSilentMode = true
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.previewVoiceBtn)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                MascotVoicePlayer.play(
                    context = context,
                    clip = MascotVoiceClip.STREAK,
                    isItalian = s.isItalian,
                    ignoreSilentMode = true
                )
                onEnableVoice()
            }) {
                Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.enableVoiceBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                MascotVoicePlayer.stop()
                onKeepSilent()
            }) {
                Icon(Icons.Default.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.keepSilentBtn)
            }
        }
    )
}

@Composable
fun MascotCelebrationDialog(
    event: MascotCelebrationEvent,
    selectedOutfit: CompanionOutfit,
    mascotName: String = "Yakitate",
    voiceEnabled: Boolean,
    onToggleVoice: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    val clip = when (event.kind) {
        MascotMomentKind.MILESTONE_UNLOCKED -> MascotVoiceClip.MILESTONE
        MascotMomentKind.GOLDEN_CRUST_GOAL -> MascotVoiceClip.GOAL
        MascotMomentKind.STREAK_KEPT,
        MascotMomentKind.HYDRATION_GOAL,
        MascotMomentKind.FASTING_COMPLETE -> MascotVoiceClip.STREAK
    }

    LaunchedEffect(event, voiceEnabled) {
        if (voiceEnabled) {
            MascotVoicePlayer.play(
                context = context,
                clip = clip,
                isItalian = s.isItalian,
                ignoreSilentMode = false
            )
        }
    }

    val sceneRes = when (event.kind) {
        MascotMomentKind.HYDRATION_GOAL -> R.drawable.mascot_cheer_hydration
        else -> R.drawable.mascot_celebrate_streak
    }

    val headline = when (event.kind) {
        MascotMomentKind.STREAK_KEPT -> "🔥 ${event.streakStats.currentStreak}d — ${s.streakCelebrationTitle}"
        MascotMomentKind.MILESTONE_UNLOCKED -> "🎉 ${event.streakStats.currentStreak}d — ${s.streakCelebrationTitle}"
        MascotMomentKind.GOLDEN_CRUST_GOAL -> "🥐 ${s.goldenCrustCelebrationTitle}"
        MascotMomentKind.HYDRATION_GOAL -> "💧 ${s.hydrationCelebrationTitle}"
        MascotMomentKind.FASTING_COMPLETE -> "⏱️ ${s.fastingCelebrationTitle}"
    }.let { base -> if (mascotName != "Yakitate") "$mascotName: $base" else base }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(headline, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = sceneRes),
                        contentDescription = headline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Image(
                        painter = painterResource(id = selectedOutfit.avatarRes()),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }

                if (event.detailMetric.isNotBlank()) {
                    Text(
                        event.detailMetric,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                event.unlockedOutfit?.let { outfit ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = outfit.avatarRes()),
                                contentDescription = outfit.label,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                            )
                            Column {
                                Text(
                                    s.streakMilestoneUnlocked,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${outfit.emoji} ${outfit.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                SevenDayFlameStrip(
                    last7Days = event.streakStats.last7Days,
                    availableFreezes = event.streakStats.availableFreezes
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            MascotVoicePlayer.play(
                                context = context,
                                clip = clip,
                                isItalian = s.isItalian,
                                ignoreSilentMode = true
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.replayCheerBtn)
                    }
                    TextButton(onClick = {
                        val next = !voiceEnabled
                        onToggleVoice(next)
                        if (!next) MascotVoicePlayer.stop()
                    }) {
                        Icon(
                            if (voiceEnabled) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (voiceEnabled) (if (s.isItalian) "Muto" else "Mute") else (if (s.isItalian) "Attiva" else "Unmute"))
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(s.ok)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MascotCheerStudioDialog(
    streakStats: StreakStats,
    selectedOutfit: CompanionOutfit,
    mascotName: String = "Yakitate",
    voiceEnabled: Boolean,
    onToggleVoice: (Boolean) -> Unit,
    onOpenWardrobe: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (mascotName != "Yakitate") "$mascotName — ${s.mascotStudioTitle}" else s.mascotStudioTitle,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.mascot_celebrate_streak),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Image(
                        painter = painterResource(id = selectedOutfit.avatarRes()),
                        contentDescription = selectedOutfit.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }

                SevenDayFlameStrip(
                    last7Days = streakStats.last7Days,
                    availableFreezes = streakStats.availableFreezes
                )

                Text(
                    if (s.isItalian) {
                        "Ogni 7 giorni registrati guadagni 1 ❄️ Congelamento Serie (max 2) che protegge automaticamente i tuoi progressi!"
                    } else {
                        "Every 7 logged days earns 1 ❄️ Streak Freeze (max 2 stored) to protect your streak automatically!"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val buttons = listOf(
                        (if (s.isItalian) "Ciao!" else "Say Hi!") to MascotVoiceClip.HELLO,
                        (if (s.isItalian) "Serie 🔥" else "Streak 🔥") to MascotVoiceClip.STREAK,
                        (if (s.isItalian) "Crosta Dorata 🥐" else "Golden Crust 🥐") to MascotVoiceClip.GOAL,
                        (if (s.isItalian) "Traguardo 🎉" else "Milestone 🎉") to MascotVoiceClip.MILESTONE
                    )
                    buttons.forEach { (label, clip) ->
                        OutlinedButton(
                            onClick = {
                                MascotVoicePlayer.play(
                                    context = context,
                                    clip = clip,
                                    isItalian = s.isItalian,
                                    ignoreSilentMode = true
                                )
                            }
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenWardrobe()
                    }) {
                        Text(if (s.isItalian) "Cambia Stile →" else "Change Outfit →")
                    }
                    TextButton(onClick = { onToggleVoice(!voiceEnabled) }) {
                        Icon(
                            if (voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (voiceEnabled) (if (s.isItalian) "Voce Attiva" else "Voice On") else (if (s.isItalian) "Voce Spenta" else "Voice Off"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}
