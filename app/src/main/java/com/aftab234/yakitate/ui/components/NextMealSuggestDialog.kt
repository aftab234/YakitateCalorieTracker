package com.aftab234.yakitate.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.vision.SkillAssistantReply
import com.aftab234.yakitate.domain.nutrition.LogMoment
import com.aftab234.yakitate.domain.wellness.NextMealCuisine
import com.aftab234.yakitate.domain.wellness.NextMealPromptBuilder
import com.aftab234.yakitate.domain.wellness.NextMealPromptInput
import com.aftab234.yakitate.domain.wellness.ParsedDishLine
import com.aftab234.yakitate.domain.wellness.StructuredMealBlockParser
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Suggests the next meal based on today's logged foods, remaining budget, and active limits.
 * Works both with a short copy-pastable Gemini prompt (Italian / Indian / Either) AND with a
 * configured BYOK API key (with 1-tap logging when the reply contains Yakitate dish lines).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NextMealSuggestDialog(
    logs: List<FoodLogEntity>,
    goal: DailyGoalEntity,
    waterMl: Int,
    externalAiUrl: String,
    hasReadyAiProvider: Boolean,
    onRunWithApiKey: (suspend (systemInstructions: String, userPrompt: String) -> Result<SkillAssistantReply>)?,
    onOpenPasteMeal: (String) -> Unit,
    onLogSuggestedDishes: (List<ParsedDishLine>, MealSlot, Boolean, LogMoment?, String?) -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val isIt = s.isItalian
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val wellness = LocalWellness.current
    val scope = rememberCoroutineScope()

    val nowTime = remember { LocalTime.now() }
    val loggedSlots = remember(logs) {
        logs.mapNotNull { runCatching { MealSlot.valueOf(it.mealSlot) }.getOrNull() }.toSet()
    }
    var targetSlot by remember {
        mutableStateOf(wellness.settings.mealSchedule.nextMealSlot(nowTime, loggedSlots))
    }
    var cuisine by remember { mutableStateOf(NextMealCuisine.ANY) }
    var note by remember { mutableStateOf("") }
    var includePluginRules by remember { mutableStateOf(false) }
    var showPromptPreview by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }

    var apiBusy by remember { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var apiReply by remember { mutableStateOf<SkillAssistantReply?>(null) }

    val prompt = remember(targetSlot, nowTime, logs, goal, wellness, waterMl, cuisine, note, includePluginRules, isIt) {
        NextMealPromptBuilder.buildPrompt(
            NextMealPromptInput(
                targetSlot = targetSlot,
                nowTime = nowTime,
                logs = logs,
                goal = goal,
                wellness = wellness,
                waterMl = waterMl,
                cuisine = cuisine,
                note = note,
                includePluginRules = includePluginRules,
                isItalian = isIt
            )
        )
    }

    LaunchedEffect(prompt) {
        copiedFeedback = false
    }

    val parsedReply = remember(apiReply, isIt) {
        apiReply?.let { StructuredMealBlockParser.parse(it.content, isItalian = isIt) }
    }
    val validExternalUrl = remember(externalAiUrl) {
        val trimmed = externalAiUrl.trim()
        trimmed.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(if (isIt) "Prossimo pasto AI" else "Next Meal AI", fontWeight = FontWeight.Bold)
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
                Text(
                    if (isIt) {
                        "Usa i pasti e i nutrienti di oggi per chiedere un suggerimento con chiave API o copiando un breve prompt per Gemini."
                    } else {
                        "Uses today's meals and remaining nutrients to suggest your next meal via API key or a short copy-paste Gemini prompt."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(if (isIt) "Pasto" else "Meal", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.SNACK, MealSlot.DINNER).forEach { slot ->
                        FilterChip(
                            selected = targetSlot == slot,
                            onClick = { targetSlot = slot },
                            label = { Text(slot.localizedLabel(s)) }
                        )
                    }
                }

                Text(if (isIt) "Cucina" else "Cuisine", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NextMealCuisine.entries.forEach { option ->
                        FilterChip(
                            selected = cuisine == option,
                            onClick = { cuisine = option },
                            label = {
                                Text(
                                    when (option) {
                                        NextMealCuisine.ANY -> if (isIt) "Qualsiasi" else "Either"
                                        NextMealCuisine.ITALIAN -> if (isIt) "Italiana" else "Italian"
                                        NextMealCuisine.INDIAN -> if (isIt) "Indiana" else "Indian"
                                    }
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(160) },
                    label = { Text(if (isIt) "Nota opzionale" else "Optional note") },
                    placeholder = {
                        Text(if (isIt) "es. ho uova e spinaci, veloce" else "e.g. have eggs & spinach, quick")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (wellness.activePlugins.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (isIt) "Includi regole dei plugin attivi" else "Include active plugin rules",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = includePluginRules, onCheckedChange = { includePluginRules = it })
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (isIt) "Prompt breve (${prompt.length} caratteri)" else "Short prompt (${prompt.length} chars)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = { showPromptPreview = !showPromptPreview }) {
                                Text(
                                    if (showPromptPreview) {
                                        if (isIt) "Nascondi" else "Hide"
                                    } else {
                                        if (isIt) "Anteprima" else "Preview"
                                    }
                                )
                            }
                        }
                        if (showPromptPreview) {
                            Text(
                                prompt,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Gemini / external copy-paste actions
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = {
                        @Suppress("DEPRECATION")
                        clipboard.setText(AnnotatedString(prompt))
                        copiedFeedback = true
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (copiedFeedback) {
                                if (isIt) "Copiato!" else "Copied!"
                            } else {
                                if (isIt) "Copia Prompt" else "Copy Prompt"
                            }
                        )
                    }
                    if (validExternalUrl != null) {
                        OutlinedButton(onClick = {
                            @Suppress("DEPRECATION")
                            clipboard.setText(AnnotatedString(prompt))
                            copiedFeedback = true
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validExternalUrl)))
                            }
                        }) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isIt) "Apri AI" else "Open AI")
                        }
                    }
                    OutlinedButton(onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, prompt)
                        }
                        context.startActivity(
                            Intent.createChooser(sendIntent, if (isIt) "Invia a Gemini / AI" else "Share to Gemini / AI")
                        )
                    }) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isIt) "Condividi" else "Share")
                    }
                    OutlinedButton(onClick = {
                        @Suppress("DEPRECATION")
                        val pasted = clipboard.getText()?.text.orEmpty()
                        onOpenPasteMeal(pasted)
                    }) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isIt) "Incolla risposta" else "Paste Reply to Log")
                    }
                }

                // Direct BYOK API Key action
                if (hasReadyAiProvider && onRunWithApiKey != null) {
                    Button(
                        enabled = !apiBusy,
                        onClick = {
                            apiBusy = true
                            apiError = null
                            apiReply = null
                            val system = NextMealPromptBuilder.systemInstructionsForApi(wellness)
                            scope.launch {
                                val res = onRunWithApiKey(system, prompt)
                                res.onSuccess { apiReply = it }
                                    .onFailure { apiError = it.message ?: "Request failed" }
                                apiBusy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (apiBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (isIt) "Suggerisci con API Key" else "Suggest with API Key")
                    }
                } else {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenAiSettings()
                    }) {
                        Text(
                            if (isIt) "Configura chiave API per suggerimenti diretti"
                            else "Set up an API key for in-app suggestions"
                        )
                    }
                }

                apiError?.let { err ->
                    AiErrorText(err)
                }

                apiReply?.let { reply ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                reply.content,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${reply.providerUsed.displayName} · ${reply.modelUsed}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (parsedReply != null && parsedReply.items.isNotEmpty()) {
                                StructuredParseSummaryCard(parsed = parsedReply, isItalian = isIt)
                                Button(
                                    onClick = {
                                        val title = if (parsedReply.items.size > 1) {
                                            parsedReply.items.first().name.take(36)
                                        } else {
                                            null
                                        }
                                        onLogSuggestedDishes(parsedReply.items, targetSlot, false, null, title)
                                        onDismiss()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (isIt) "Registra pasto suggerito" else "Log Suggested Meal")
                                }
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
