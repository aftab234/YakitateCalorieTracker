package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.domain.nutrition.LogMoment
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.vision.MultiProviderPlateVisionClient
import com.aftab234.yakitate.data.vision.SkillAssistantReply
import com.aftab234.yakitate.domain.wellness.AiSkillParser
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.CaffeineEstimator
import com.aftab234.yakitate.domain.wellness.SkillStack
import com.aftab234.yakitate.domain.wellness.ParsedDishLine
import com.aftab234.yakitate.domain.wellness.StructuredMealBlockParser
import com.aftab234.yakitate.domain.wellness.StructuredMealParseResult
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportAiMealBlockDialog(
    initialText: String = "",
    defaultMealSlot: MealSlot,
    defaultAsMensaTray: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmLog: (List<ParsedDishLine>, MealSlot, Boolean, LogMoment, String?) -> Unit
) {
    val s = LocalAppStrings.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)
    var asMensaTray by remember { mutableStateOf(defaultAsMensaTray) }
    var groupAsOneMeal by remember { mutableStateOf(true) }
    var groupTitle by remember(initialText) { mutableStateOf("") }
    var includeAutoCaffeine by remember(initialText) { mutableStateOf(true) }

    val parsed = remember(rawText, s.isItalian) {
        StructuredMealBlockParser.parse(rawText, isItalian = s.isItalian)
    }
    val enrichedDishes = remember(parsed.items, includeAutoCaffeine) {
        if (!includeAutoCaffeine) {
            parsed.items
        } else {
            parsed.items.map { d ->
                if (d.caffeineMg != null && d.caffeineMg > 0.0) d
                else {
                    val est = CaffeineEstimator.estimate(d.name, d.grams, d.unit)?.caffeineMg
                    if (est != null && est > 0.0) d.copy(caffeineMg = est) else d
                }
            }
        }
    }
    val totalAutoCaffeine = remember(parsed.items) {
        parsed.items.sumOf { d -> d.caffeineMg ?: CaffeineEstimator.estimate(d.name, d.grams, d.unit)?.caffeineMg ?: 0.0 }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ContentPaste, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (s.isItalian) "Importa Risposta AI" else "Import AI Meal Block",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (s.isItalian) {
                        "Incolla o condividi la risposta strutturata del tuo assistente AI. Il totale viene ricalcolato e verificato automaticamente."
                    } else {
                        "Paste or share a structured meal block from your AI assistant. Totals are automatically checksum-verified against each dish."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrBlank()) rawText = clip
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (s.isItalian) "Incolla" else "Paste")
                    }
                    OutlinedButton(
                        onClick = { rawText = "" },
                        enabled = rawText.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (s.isItalian) "Pulisci" else "Clear")
                    }
                }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text(if (s.isItalian) "Testo pasto AI" else "AI meal summary block") },
                    placeholder = {
                        Text(
                            "Frittata di cipolle 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber\nTotal: 190 kcal, 11 g protein, 6 g carbs, 13 g fat, 1 g fiber",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )

                if (parsed.items.isNotEmpty()) {
                    StructuredParseSummaryCard(parsed = parsed, isItalian = s.isItalian)
                    if (totalAutoCaffeine > 0.0) {
                        FilterChip(
                            selected = includeAutoCaffeine,
                            onClick = { includeAutoCaffeine = !includeAutoCaffeine },
                            label = {
                                Text(
                                    if (s.isItalian) "☕ ~${totalAutoCaffeine.roundToInt()} mg caffeina rilevata"
                                    else "☕ ~${totalAutoCaffeine.roundToInt()} mg caffeine detected"
                                )
                            }
                        )
                    }
                    if (parsed.items.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = groupAsOneMeal,
                                onCheckedChange = { groupAsOneMeal = it }
                            )
                            Text(
                                if (s.isItalian) "Raggruppa come un unico pasto" else "Group as one meal",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (groupAsOneMeal) {
                            val defaultTitle = if (asMensaTray) {
                                if (s.isItalian) "Vassoio Mensa" else "Mensa Tray"
                            } else {
                                parsed.items.first().name.take(36)
                            }
                            OutlinedTextField(
                                value = groupTitle,
                                onValueChange = { groupTitle = it },
                                label = { Text(if (s.isItalian) "Nome gruppo pasto" else "Meal group name") },
                                placeholder = { Text(defaultTitle) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else if (rawText.trim().length > 10) {
                    Text(
                        if (s.isItalian) {
                            "Nessuna riga riconosciuta ancora. Usa formato: Piatto 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat"
                        } else {
                            "No dish lines detected yet. Use format: Dish 110 g: 190 kcal, 11 g protein, 6 g carbs, 13 g fat"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text(s.mealLabel, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MealSlot.entries.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot.localizedLabel(s)) }
                        )
                    }
                }
                LogWhenRow(logWhen)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = asMensaTray,
                        onCheckedChange = { asMensaTray = it }
                    )
                    Text(
                        if (s.isItalian) "Registra come Vassoio Mensa" else "Log as Mensa Tray",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsed.items.isNotEmpty(),
                onClick = {
                    val effectiveGroupTitle = if (parsed.items.size > 1 && groupAsOneMeal) {
                        groupTitle.trim().takeIf { it.isNotBlank() }
                            ?: if (asMensaTray) {
                                if (s.isItalian) "Vassoio Mensa" else "Mensa Tray"
                            } else {
                                parsed.items.first().name.take(36)
                            }
                    } else {
                        null
                    }
                    onConfirmLog(enrichedDishes, mealSlot, asMensaTray, logWhen.moment, effectiveGroupTitle)
                }
            ) {
                Text(
                    if (s.isItalian) {
                        "Registra (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                    } else {
                        "Log ${parsed.items.size} item(s) (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun StructuredParseSummaryCard(
    parsed: StructuredMealParseResult,
    isItalian: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (parsed.leftOut.isNotEmpty()) {
            Text(
                (if (isItalian) "Non contati come piatti: " else "Not counted as dishes: ") + parsed.leftOut.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (parsed.reportedTotal != null) {
            val bg = if (parsed.hasMismatch) {
                Color(0xFFD97706).copy(alpha = 0.14f)
            } else {
                Color(0xFF2E7D32).copy(alpha = 0.14f)
            }
            val fg = if (parsed.hasMismatch) Color(0xFFB45309) else Color(0xFF2E7D32)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(1.dp, fg.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (parsed.hasMismatch) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (parsed.hasMismatch) {
                                if (isItalian) {
                                    "Attenzione: somma AI incoerente — verrà usata la somma reale (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                                } else {
                                    "AI total mismatch detected — using true dish sum (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                                }
                            } else {
                                if (isItalian) {
                                    "✓ Totale AI verificato (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                                } else {
                                    "✓ AI total verified (${parsed.calculatedTotal.kcal.roundToInt()} kcal)"
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                    parsed.discrepancies.forEach { d ->
                        Text(
                            "• $d",
                            style = MaterialTheme.typography.labelSmall,
                            color = fg
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                val calc = parsed.calculatedTotal
                Text(
                    "${if (isItalian) "Totale calcolato" else "Calculated Total"}: " +
                        "${calc.kcal.roundToInt()} kcal • P ${(calc.protein ?: 0.0).roundToInt()}g • " +
                        "C ${(calc.carbs ?: 0.0).roundToInt()}g • F ${(calc.fat ?: 0.0).roundToInt()}g",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        parsed.items.forEach { dish ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    val cafPart = dish.caffeineMg?.takeIf { it > 0.0 }?.let { " • ☕ ${it.roundToInt()}mg" }.orEmpty()
                    Text(
                        "${dish.name} (${dish.grams.roundToInt()} ${dish.unit})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${dish.kcal.roundToInt()} kcal • P ${dish.protein.roundToInt()}g • C ${dish.carbs.roundToInt()}g • F ${dish.fat.roundToInt()}g • Fib ${dish.fiber.roundToInt()}g$cafPart",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSkillsHubDialog(
    skills: List<AiSkillPlugin>,
    activeSkillIds: Set<String>,
    externalAiUrl: String,
    hasReadyAiProvider: Boolean,
    defaultMealSlot: MealSlot,
    onSaveExternalAiUrl: (String) -> Unit,
    onSetSkillActive: (id: String, active: Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onRunSkillAssistant: suspend (String, String, ByteArray?) -> Result<SkillAssistantReply>,
    onOpenPasteImport: (String) -> Unit,
    onLogStructuredDishes: (List<ParsedDishLine>, MealSlot, Boolean, LogMoment, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var copiedSnippet by remember { mutableStateOf(false) }
    var urlDraft by remember(externalAiUrl) { mutableStateOf(externalAiUrl) }

    val activeSkills = remember(skills, activeSkillIds) { skills.filter { it.id in activeSkillIds } }
    val instructions = remember(activeSkills) { SkillStack.combineInstructions(activeSkills) }
    val shareDay = LocalWellness.current.settings.shareDayWithSkills
    val wellnessActions = LocalWellnessActions.current
    var userPrompt by remember { mutableStateOf("") }
    var attachedJpeg by remember { mutableStateOf<ByteArray?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var aiReply by remember { mutableStateOf<SkillAssistantReply?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)
    var asMensaTray by remember { mutableStateOf(false) }
    var groupAsOneMeal by remember { mutableStateOf(true) }
    var groupTitle by remember(aiReply) { mutableStateOf("") }
    var includeAutoCaffeine by remember(aiReply) { mutableStateOf(true) }

    val parsedFromReply = remember(aiReply, s.isItalian) {
        aiReply?.let { StructuredMealBlockParser.parse(it.content, isItalian = s.isItalian) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            loadSkillBitmap(context, uri)?.let { bmp ->
                attachedJpeg = MultiProviderPlateVisionClient.compressBitmapForVision(bmp)
                bmp.recycle()
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            loadSkillBitmap(context, uri)?.let { bmp ->
                attachedJpeg = MultiProviderPlateVisionClient.compressBitmapForVision(bmp)
                bmp.recycle()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (s.isItalian) "Skill AI e Ponte Esterno" else "AI Skills & External AI Bridge",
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
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                if (s.isItalian) "AI Esterna / Plus" else "External AI",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                if (s.isItalian) "Plugin" else "Plugins",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }

                if (selectedTab == 0) {
                    Text(
                        if (s.isItalian) {
                            "Usi già Gemini (Skills), ChatGPT o Claude senza chiave API? Copia il formato Yakitate nella tua Skill, chiedi alla tua AI e poi condividi o incolla la risposta qui!"
                        } else {
                            "Already use Gemini (Skills), ChatGPT, or Claude with zero API keys? Add Yakitate's output block to your SKILL.md, ask your AI, then Share → Yakitate or paste below!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET))
                            copiedSnippet = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (copiedSnippet) {
                                if (s.isItalian) "✓ Formato SKILL.md copiato!" else "✓ Copied SKILL.md Output Format!"
                            } else {
                                if (s.isItalian) "Copia Formato SKILL.md" else "Copy SKILL.md Output Format"
                            }
                        )
                    }

                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        label = {
                            Text(if (s.isItalian) "Link diretto AI / Skill (opzionale)" else "Shortcut URL to Your AI / Skill (optional)")
                        },
                        placeholder = { Text("https://gemini.google.com/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveExternalAiUrl(urlDraft) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(s.save)
                        }
                        if (urlDraft.trim().startsWith("http://") || urlDraft.trim().startsWith("https://")) {
                            Button(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlDraft.trim())))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (s.isItalian) "Apri AI" else "Open AI")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        if (s.isItalian) {
                                            "Stima questo pasto usando la mia Skill e concludi con il blocco riepilogo Yakitate (una riga per piatto + Total:)."
                                        } else {
                                            "Estimate this meal using my Skill instructions and end with the Yakitate single-line summary block + Total:."
                                        }
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, if (s.isItalian) "Invia a App AI" else "Share Prompt to AI App"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isItalian) "Condividi" else "Share Prompt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                val clipText = clipboard.getText()?.text.orEmpty()
                                onDismiss()
                                onOpenPasteImport(clipText)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isItalian) "Incolla Pasto" else "Paste Meal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    if (skills.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    if (s.isItalian) {
                                        "Nessun plugin installato. Scegline uno dall'elenco nelle Impostazioni, oppure importa il tuo file."
                                    } else {
                                        "No plugins yet. Pick one from the list in Settings, or import your own file."
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenSettings()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (s.isItalian) "Apri Impostazioni" else "Open Settings")
                                }
                            }
                        }
                    } else {
                        Text(
                            if (s.isItalian) "Plugin da usare insieme:" else "Plugins to use together:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            skills.forEach { sk ->
                                FilterChip(
                                    selected = sk.id in activeSkillIds,
                                    onClick = { onSetSkillActive(sk.id, sk.id !in activeSkillIds) },
                                    label = { Text(sk.title(s.isItalian), maxLines = 1) }
                                )
                            }
                        }
                        Text(
                            when {
                                activeSkills.isEmpty() ->
                                    if (s.isItalian) "Nessuno attivo: l'AI risponde senza le tue regole." else "None switched on: the AI answers without your rules."
                                activeSkills.size == 1 -> activeSkills.single().summary(s.isItalian)
                                else ->
                                    if (s.isItalian) "Se due regole non vanno d'accordo, vale la più severa." else "Where two rules disagree, the stricter one applies."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (instructions.length > SkillStack.LONG_TEXT_CHARS) {
                            Text(
                                if (s.isItalian) "Il testo è molto lungo: l'AI può trascurare qualche regola e ogni richiesta costa di più. Prova a spegnere un plugin."
                                else "That's a lot of text: the AI may miss some rules, and each request costs more. Try switching one off.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val dir = File(context.cacheDir, "skill_photos").apply { mkdirs() }
                                val file = File(dir, "skill_${System.currentTimeMillis()}.jpg")
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (s.isItalian) "Foto" else "Photo", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.galleryBtn, maxLines = 1)
                        }
                    }
                    if (attachedJpeg != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (s.isItalian) "✓ Foto allegata (${attachedJpeg!!.size / 1024} KB)" else "✓ Photo attached (${attachedJpeg!!.size / 1024} KB)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { attachedJpeg = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = s.delete, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    OutlinedTextField(
                        value = userPrompt,
                        onValueChange = { userPrompt = it },
                        label = { Text(if (s.isItalian) "Cosa vuoi chiedere?" else "What do you want to ask?") },
                        placeholder = {
                            Text(
                                if (s.isItalian) "es. Analizza menu di oggi / vassoio Mensa" else "e.g. Analyze today's canteen menu or tray",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = shareDay,
                            onCheckedChange = { on -> wellnessActions.update { it.copy(shareDayWithSkills = on) } }
                        )
                        Text(
                            if (s.isItalian) "Includi la mia giornata (totali, limiti e cibi da evitare vanno al tuo provider AI)"
                            else "Include my day (totals, limits and foods I avoid go to your AI provider)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        enabled = hasReadyAiProvider && !busy && (userPrompt.isNotBlank() || attachedJpeg != null),
                        onClick = {
                            scope.launch {
                                busy = true
                                aiError = null
                                onRunSkillAssistant(instructions, userPrompt, attachedJpeg)
                                    .onSuccess { aiReply = it }
                                    .onFailure { aiError = it.message ?: "AI error" }
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (busy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (s.isItalian) "Chiedi all'AI" else "Ask the AI")
                    }

                    if (!hasReadyAiProvider) {
                        Text(
                            s.noAiProviderBanner,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    aiError?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }

                    aiReply?.let { reply ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "${reply.providerUsed.displayName} • ${reply.modelUsed}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(reply.content, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (parsedFromReply != null && parsedFromReply.items.isNotEmpty()) {
                        val replyCaffeine = parsedFromReply.items.sumOf { d ->
                            d.caffeineMg ?: CaffeineEstimator.estimate(d.name, d.grams, d.unit)?.caffeineMg ?: 0.0
                        }
                        StructuredParseSummaryCard(parsed = parsedFromReply, isItalian = s.isItalian)
                        if (replyCaffeine > 0.0) {
                            FilterChip(
                                selected = includeAutoCaffeine,
                                onClick = { includeAutoCaffeine = !includeAutoCaffeine },
                                label = {
                                    Text(
                                        if (s.isItalian) "☕ ~${replyCaffeine.roundToInt()} mg caffeina rilevata"
                                        else "☕ ~${replyCaffeine.roundToInt()} mg caffeine detected"
                                    )
                                }
                            )
                        }
                        if (parsedFromReply.items.size > 1) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = groupAsOneMeal, onCheckedChange = { groupAsOneMeal = it })
                                Text(
                                    if (s.isItalian) "Raggruppa come un unico pasto" else "Group as one meal",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (groupAsOneMeal) {
                                OutlinedTextField(
                                    value = groupTitle,
                                    onValueChange = { groupTitle = it },
                                    label = { Text(if (s.isItalian) "Nome gruppo pasto" else "Meal group name") },
                                    placeholder = { Text(parsedFromReply.items.first().name.take(36)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MealSlot.entries.forEach { slot ->
                                FilterChip(
                                    selected = mealSlot == slot,
                                    onClick = { mealSlot = slot },
                                    label = { Text(slot.localizedLabel(s)) }
                                )
                            }
                        }
                        LogWhenRow(logWhen)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = asMensaTray, onCheckedChange = { asMensaTray = it })
                            Text(
                                if (s.isItalian) "Registra come Vassoio Mensa" else "Log as Mensa Tray",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = {
                                val enriched = if (!includeAutoCaffeine) parsedFromReply.items else parsedFromReply.items.map { d ->
                                    if (d.caffeineMg != null && d.caffeineMg > 0.0) d
                                    else CaffeineEstimator.estimate(d.name, d.grams, d.unit)?.caffeineMg?.let { d.copy(caffeineMg = it) } ?: d
                                }
                                val title = if (parsedFromReply.items.size > 1 && groupAsOneMeal) {
                                    groupTitle.trim().takeIf { it.isNotBlank() }
                                        ?: if (asMensaTray) {
                                            if (s.isItalian) "Vassoio Mensa" else "Mensa Tray"
                                        } else {
                                            parsedFromReply.items.first().name.take(36)
                                        }
                                } else {
                                    null
                                }
                                onLogStructuredDishes(enriched, mealSlot, asMensaTray, logWhen.moment, title)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (s.isItalian) {
                                    "Registra ${parsedFromReply.items.size} piatti (${parsedFromReply.calculatedTotal.kcal.roundToInt()} kcal)"
                                } else {
                                    "Log ${parsedFromReply.items.size} dish(es) (${parsedFromReply.calculatedTotal.kcal.roundToInt()} kcal)"
                                }
                            )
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

private fun loadSkillBitmap(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val maxEdge = maxOf(info.size.width, info.size.height)
                if (maxEdge > 1280) {
                    val ratio = 1280f / maxEdge.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * ratio).toInt().coerceAtLeast(1),
                        (info.size.height * ratio).toInt().coerceAtLeast(1)
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                ?: context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        }
    }.getOrNull()
}
