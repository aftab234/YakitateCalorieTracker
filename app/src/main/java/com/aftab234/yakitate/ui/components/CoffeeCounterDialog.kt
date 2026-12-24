package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.LogMoment
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.domain.wellness.CoffeeCaffeineCatalog
import com.aftab234.yakitate.domain.wellness.CoffeeCategory
import com.aftab234.yakitate.domain.wellness.CoffeeDailySummary
import com.aftab234.yakitate.domain.wellness.CoffeeDrinkSpec
import com.aftab234.yakitate.domain.wellness.SugarLevel
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoffeeCounterDialog(
    summary: CoffeeDailySummary,
    onDismiss: () -> Unit,
    onLogCoffee: (CoffeeDrinkSpec, SugarLevel, Boolean, LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    var selectedCategory by remember { mutableStateOf(CoffeeCategory.CAFFE_GRANI) }
    var sugarLevel by remember { mutableStateOf(SugarLevel.NONE) }
    var caffeineOnly by remember { mutableStateOf(false) }
    val logWhen = rememberLogWhenState(MealSlot.BEVERAGES)

    val drinks = remember(selectedCategory) {
        CoffeeCaffeineCatalog.drinksForCategory(selectedCategory)
    }
    val limitMg = LocalWellness.current.caffeineLimitMg
    val cafRatio = (summary.totalCaffeineMg / limitMg.coerceAtLeast(1.0))
        .toFloat()
        .coerceIn(0f, 1f)
    val gaugeColor = when {
        summary.totalCaffeineMg > limitMg -> MaterialTheme.colorScheme.error
        summary.totalCaffeineMg >= limitMg * 0.75 -> Color(0xFFD97706)
        else -> MaterialTheme.colorScheme.primary
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocalCafe, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (s.isItalian) "Contatore Caffè & Caffeina" else "Coffee & Caffeine Counter",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LogWhenRow(logWhen)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (s.isItalian) {
                                    "Oggi: ${summary.totalCaffeineMg.roundToInt()} / ${limitMg.roundToInt()} mg"
                                } else {
                                    "Today: ${summary.totalCaffeineMg.roundToInt()} / ${limitMg.roundToInt()} mg"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = gaugeColor
                            )
                            Text(
                                if (s.isItalian) "${summary.totalCups} tazze" else "${summary.totalCups} cup(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        LinearProgressIndicator(
                            progress = { cafRatio },
                            color = gaugeColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        if (summary.countsByCategory.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                summary.countsByCategory.forEach { (cat, count) ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(cat.badgeColorHex).copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            "${cat.localizedShort(s.isItalian)}: $count",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(cat.badgeColorHex),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Category tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CoffeeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    cat.localizedTitle(s.isItalian),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                // Sugar level selector
                Text(
                    if (s.isItalian) "Livello Zucchero" else "Sugar Level",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SugarLevel.entries.forEach { level ->
                        FilterChip(
                            selected = sugarLevel == level,
                            onClick = { sugarLevel = level },
                            enabled = !caffeineOnly,
                            label = { Text(level.localizedLabel(s.isItalian)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (s.isItalian) "Conta solo caffeina (0 kcal)" else "Count caffeine only (0 kcal)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (s.isItalian) {
                                "Disattiva per registrare anche le calorie in Bevande"
                            } else {
                                "Turn off to also log drink + sugar calories under Beverages"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = caffeineOnly,
                        onCheckedChange = { caffeineOnly = it }
                    )
                }

                drinks.forEach { drink ->
                    val displayKcal = if (caffeineOnly) 0 else drink.kcalWithSugar(sugarLevel).roundToInt()
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLogCoffee(drink, sugarLevel, caffeineOnly, logWhen.moment) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(drink.category.badgeColorHex).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    drink.code,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(drink.category.badgeColorHex),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    drink.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${drink.composition} • ${drink.servingMl.roundToInt()} ml • $displayKcal kcal • ${drink.caffeineMg.roundToInt()} mg caf",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { onLogCoffee(drink, sugarLevel, caffeineOnly, logWhen.moment) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = s.add, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.close) }
        }
    )
}
