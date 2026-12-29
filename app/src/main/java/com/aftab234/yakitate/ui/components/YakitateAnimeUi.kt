package com.aftab234.yakitate.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.ui.theme.BakeryGold
import com.aftab234.yakitate.ui.theme.CarbsColor
import com.aftab234.yakitate.ui.theme.CrustPrimary
import com.aftab234.yakitate.ui.theme.FatColor
import com.aftab234.yakitate.ui.theme.FiberColor
import com.aftab234.yakitate.ui.theme.ProteinColor
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun AnimeStickerIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    selected: Boolean = false
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1.0f,
        animationSpec = tween(durationMillis = 180),
        label = "animeStickerScale"
    )
    Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .scale(scale)
    )
}

@Composable
fun AnimeHeroHeader(
    @DrawableRes bannerRes: Int,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    height: Dp = 152.dp,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = bannerRes),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xDF1D120A),
                            0.55f to Color(0xB821150C),
                            0.78f to Color(0x4521150C),
                            1.0f to Color(0x1421150C)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(0.68f)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFFF5E8),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF3DEC7),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            overlayContent()
        }
    }
}

@Composable
fun CalorieArcGauge(
    consumedKcal: Double,
    targetKcal: Int,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    burnedBonusKcal: Int = 0,
    minKcal: Int? = null
) {
    val safeTarget = targetKcal.coerceAtLeast(1)
    val rawRatio = (consumedKcal / safeTarget).toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "calorieArcSweep"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val tickDefaultColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    val overTarget = consumedKcal > safeTarget
    val metMin = minKcal != null && consumedKcal >= minKcal
    val arcBrush = if (overTarget) {
        Brush.sweepGradient(listOf(FatColor, CrustPrimary, FatColor))
    } else {
        Brush.sweepGradient(listOf(BakeryGold, CrustPrimary, ProteinColor))
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = androidx.compose.ui.geometry.Size(
                this.size.width - strokePx,
                this.size.height - strokePx
            )
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 145f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    brush = arcBrush,
                    startAngle = 145f,
                    sweepAngle = 250f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            if (minKcal != null && minKcal in 1 until safeTarget) {
                val minRatio = (minKcal.toFloat() / safeTarget.toFloat()).coerceIn(0.02f, 0.98f)
                val minAngleRad = Math.toRadians(145.0 + 250.0 * minRatio)
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val radius = arcSize.width / 2f
                val innerR = radius - strokePx * 0.58f
                val outerR = radius + strokePx * 0.58f
                val cosA = cos(minAngleRad).toFloat()
                val sinA = sin(minAngleRad).toFloat()
                drawLine(
                    color = if (metMin) ProteinColor else tickDefaultColor,
                    start = androidx.compose.ui.geometry.Offset(cx + innerR * cosA, cy + innerR * sinA),
                    end = androidx.compose.ui.geometry.Offset(cx + outerR * cosA, cy + outerR * sinA),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${consumedKcal.roundToInt()}",
                style = MaterialTheme.typography.headlineMedium.merge(
                    TextStyle(fontFeatureSettings = "tnum")
                ),
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "/ $targetKcal kcal",
                style = MaterialTheme.typography.labelSmall.merge(
                    TextStyle(fontFeatureSettings = "tnum")
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val minPart = minKcal?.takeIf { it > 0 }?.let { "min $it${if (metMin) "✓" else ""}" }
            val burnPart = burnedBonusKcal.takeIf { it > 0 }?.let { "+$it 🔥" }
            val metaLine = listOfNotNull(minPart, burnPart).joinToString(" · ")
            if (metaLine.isNotEmpty()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        metMin && !overTarget -> ProteinColor
                        minKcal != null && consumedKcal > 0 && consumedKcal < minKcal -> AmberText
                        burnedBonusKcal > 0 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(if (metaLine.isNotEmpty()) 2.dp else 4.dp))
            val remaining = targetKcal - consumedKcal.roundToInt()
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (remaining >= 0) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                }
            ) {
                Text(
                    text = if (remaining >= 0) "$remaining left" else "${-remaining} over",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (remaining >= 0) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun MacroProgressTile(
    label: String,
    grams: Double,
    targetGrams: Double?,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${grams.roundToInt()}g",
                    style = MaterialTheme.typography.labelMedium.merge(
                        TextStyle(fontFeatureSettings = "tnum")
                    ),
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            if (targetGrams != null && targetGrams > 0.0) {
                LinearProgressIndicator(
                    progress = { (grams / targetGrams).toFloat().coerceIn(0f, 1f) },
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            } else {
                Text(
                    text = "daily total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroChipRow(
    protein: Double,
    carbs: Double,
    fat: Double,
    fiber: Double? = null,
    modifier: Modifier = Modifier
) {
    if (LocalWellness.current.hideNumbers) return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        MacroMiniChip("P ${protein.roundToInt()}g", ProteinColor)
        MacroMiniChip("C ${carbs.roundToInt()}g", CarbsColor)
        MacroMiniChip("F ${fat.roundToInt()}g", FatColor)
        if (fiber != null && fiber > 0.0) {
            MacroMiniChip("Fib ${fiber.roundToInt()}g", FiberColor)
        }
    }
}

@Composable
private fun MacroMiniChip(text: String, tint: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.13f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.merge(
                TextStyle(fontFeatureSettings = "tnum")
            ),
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
