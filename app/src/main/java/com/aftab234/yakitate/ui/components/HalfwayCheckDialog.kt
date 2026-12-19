package com.aftab234.yakitate.ui.components

import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aftab234.yakitate.data.db.FoodLogEntity
import com.aftab234.yakitate.data.vision.MultiProviderPlateVisionClient
import com.aftab234.yakitate.data.vision.PlateVisionResult
import com.aftab234.yakitate.domain.nutrition.HalfwayAlignment
import com.aftab234.yakitate.domain.nutrition.HalfwayCheck
import com.aftab234.yakitate.domain.nutrition.HalfwayMode
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.theme.AmberBorder
import com.aftab234.yakitate.ui.theme.AmberWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val AmberText = Color(0xFF5C3A00)

/**
 * Half-way accuracy check for one entry or a whole AI meal group: photograph the dish about half
 * eaten so the AI can see inside, then average its new estimate with the first one (or use it alone).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HalfwayCheckDialog(
    logs: List<FoodLogEntity>,
    title: String,
    hasReadyAiProvider: Boolean,
    onAnalyze: suspend (jpegBytes: ByteArray, note: String) -> Result<PlateVisionResult>,
    onApply: (updated: List<FoodLogEntity>, extras: List<FoodLogEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    if (logs.isEmpty()) return
    val s = LocalAppStrings.current
    val isIt = s.isItalian
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isGroup = logs.size > 1

    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var alignment by remember { mutableStateOf<HalfwayAlignment?>(null) }
    var providerLabel by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(HalfwayMode.AVERAGE) }
    var addExtras by remember { mutableStateOf(true) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun analyze(uri: Uri) {
        scope.launch {
            busy = true
            error = null
            runCatching {
                val jpeg = withContext(Dispatchers.Default) {
                    val bmp = loadScaledBitmap(context, uri)
                        ?: error(if (isIt) "Immagine non leggibile" else "Could not read the photo")
                    MultiProviderPlateVisionClient.compressBitmapForVision(bmp).also { bmp.recycle() }
                }
                onAnalyze(jpeg, note).getOrThrow()
            }.onSuccess { result ->
                alignment = HalfwayCheck.align(logs, result.items, allowExtras = isGroup)
                providerLabel = result.modelUsed
            }.onFailure { err ->
                error = err.message ?: if (isIt) "Errore AI" else "AI error"
            }
            busy = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) analyze(uri)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) analyze(uri)
    }

    val result = alignment
    val merged = result?.rows?.map { row -> HalfwayCheck.merge(row.original, row.halfway, mode) }.orEmpty()
    val extras = if (result != null && addExtras) {
        result.hiddenExtras.map { HalfwayCheck.extraAsLog(it, logs.first()) }
    } else {
        emptyList()
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (isIt) "Controllo a metà pasto" else "Half-way check") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (result == null) {
                    Text(
                        if (isIt) {
                            "A metà pasto si vede l'interno: ripieno, strati, sugo, olio. Fotografa il piatto mezzo mangiato e l'AI ristima la porzione intera, poi la media con la prima stima."
                        } else {
                            "Halfway through, you can see inside: filling, layers, sauce, oil. Photograph the half-eaten dish and the AI re-estimates the whole portion, then averages it with the first estimate."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberWarning,
                        border = BorderStroke(1.dp, AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isIt) {
                                "⚠️ Usa 1 richiesta AI in più con la tua chiave API (BYOK)."
                            } else {
                                "⚠️ Uses 1 more AI request on your own API key (BYOK)."
                            },
                            color = AmberText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (!hasReadyAiProvider) {
                        Text(
                            if (isIt) "Configura un provider AI in Impostazioni per usarlo." else "Set up an AI provider in Settings to use this.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (isIt) "Cosa vedi dentro (facoltativo)" else "What you see inside (optional)") },
                        placeholder = { Text(if (isIt) "es. tanta ricotta, molto oleoso" else "e.g. thick ricotta layer, quite oily") },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isIt) "Controllo in corso…" else "Checking…", style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = hasReadyAiProvider,
                                onClick = {
                                    val dir = File(context.cacheDir, "tray_photos").apply { mkdirs() }
                                    val file = File(dir, "halfway_${System.currentTimeMillis()}.jpg")
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isIt) "Scatta" else "Take photo")
                            }
                            OutlinedButton(
                                enabled = hasReadyAiProvider,
                                onClick = {
                                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isIt) "Galleria" else "Gallery")
                            }
                        }
                    }
                    error?.let { msg ->
                        Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    val firstKcal = logs.sumOf { it.kcal }
                    val halfwayKcal = result.rows.sumOf { row -> row.halfway?.totalKcal ?: row.original.kcal } +
                        result.hiddenExtras.sumOf { it.totalKcal }
                    val newKcal = merged.sumOf { it.kcal } + extras.sumOf { it.kcal }
                    val deltaPct = if (firstKcal > 0.0) ((halfwayKcal - firstKcal) / firstKcal * 100.0).roundToInt() else 0
                    val sign = if (deltaPct > 0) "+" else ""
                    Text(
                        if (isIt) {
                            "Prima stima ${firstKcal.roundToInt()} kcal • A metà ${halfwayKcal.roundToInt()} kcal ($sign$deltaPct%)"
                        } else {
                            "First estimate ${firstKcal.roundToInt()} kcal • Half-way ${halfwayKcal.roundToInt()} kcal ($sign$deltaPct%)"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = mode == HalfwayMode.AVERAGE,
                            onClick = { mode = HalfwayMode.AVERAGE },
                            label = { Text(if (isIt) "Media delle due" else "Average of both") }
                        )
                        FilterChip(
                            selected = mode == HalfwayMode.HALFWAY_ONLY,
                            onClick = { mode = HalfwayMode.HALFWAY_ONLY },
                            label = { Text(if (isIt) "Solo stima a metà" else "Half-way only") }
                        )
                    }
                    HorizontalDivider()
                    result.rows.forEachIndexed { index, row ->
                        val now = merged[index]
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(row.original.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                (if (isIt) "Prima: " else "First: ") + amountLabel(row.original.grams, row.original.kcal),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val half = row.halfway
                            Text(
                                if (half != null) {
                                    (if (isIt) "A metà: " else "Half-way: ") + amountLabel(half.estimatedGrams, half.totalKcal)
                                } else {
                                    if (isIt) "A metà: non ritrovato, resta com'è" else "Half-way: not found again, kept as is"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "→ " + amountLabel(now.grams, now.kcal),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (result.hiddenExtras.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            if (isIt) "Trovato anche dentro:" else "Also found inside:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        result.hiddenExtras.forEach { extra ->
                            Text(
                                "• ${extra.name}: " + amountLabel(extra.estimatedGrams, extra.totalKcal),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = addExtras, onCheckedChange = { addExtras = it })
                            Text(if (isIt) "Aggiungili al pasto" else "Add them to the meal", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    HorizontalDivider()
                    Text(
                        (if (isIt) "Nuovo totale: " else "New total: ") + "${newKcal.roundToInt()} kcal",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (providerLabel.isNotBlank()) {
                        Text(
                            "AI: $providerLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (result != null) {
                Button(onClick = { onApply(merged.map(HalfwayCheck::markChecked), extras) }) {
                    Text(if (isIt) "Applica" else "Apply")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(
                    if (result != null) {
                        if (isIt) "Tieni la prima stima" else "Keep first estimate"
                    } else {
                        if (isIt) "Annulla" else "Cancel"
                    }
                )
            }
        }
    )
}

/** The invitation on a Diary card: an AI-estimated meal logged today that hasn't been checked yet. */
@Composable
fun HalfwayCheckChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isIt = LocalAppStrings.current.isItalian
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                if (isIt) "🔍 A metà pasto? Guarda dentro" else "🔍 Halfway through? Look inside",
                fontWeight = FontWeight.SemiBold
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            labelColor = MaterialTheme.colorScheme.onTertiaryContainer
        ),
        border = null,
        modifier = modifier
    )
}

/** Shown on a Diary card once a half-way check was applied. */
@Composable
fun HalfwayCheckedLabel() {
    val isIt = LocalAppStrings.current.isItalian
    Text(
        if (isIt) "✓ Controllato a metà pasto" else "✓ Half-way checked",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

private fun amountLabel(grams: Double, kcal: Double): String = "${grams.roundToInt()} g • ${kcal.roundToInt()} kcal"
