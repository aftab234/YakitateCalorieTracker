package com.aftab234.yakitate.ui.components

import com.aftab234.yakitate.domain.nutrition.LogMoment
import android.content.Context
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aftab234.yakitate.data.db.FoodItemEntity
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.data.vision.MultiProviderPlateVisionClient
import com.aftab234.yakitate.domain.wellness.MensaTrayGuess
import com.aftab234.yakitate.domain.wellness.MensaTrayMatcher
import com.aftab234.yakitate.domain.wellness.MensaTrayMode
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.localizedLabel
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private enum class CoursePickerTarget {
    PRIMO,
    SECONDO,
    CONTORNO,
    CONTORNO_2
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MensaTrayBuilderDialog(
    mensaFoods: List<FoodItemEntity>,
    defaultMealSlot: MealSlot,
    hasReadyAiProvider: Boolean = false,
    onGuessTrayWithAi: (suspend (ByteArray) -> Result<MensaTrayGuess>)? = null,
    onDescribeTrayWithAi: (suspend (String) -> Result<MensaTrayGuess>)? = null,
    onOpenAiMealImport: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSavePreset: ((String, MealSlot, List<FoodItemEntity>) -> Unit)? = null,
    onConfirmLogTray: (List<FoodItemEntity>, MealSlot, LogMoment) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val primi = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Primi", ignoreCase = true) }
    }
    val secondi = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Secondi", ignoreCase = true) }
    }
    val contorni = remember(mensaFoods) {
        mensaFoods.filter { it.brand.contains("Contorni", ignoreCase = true) }
    }
    val extras = remember(mensaFoods) {
        mensaFoods
            .filter { it.brand.contains("Extra", ignoreCase = true) }
            .sortedBy {
                val lower = it.name.lowercase()
                when {
                    "pane bianco" in lower -> 0
                    "pane integrale" in lower -> 1
                    "yogurt" in lower && "bianco" in lower -> 2
                    "yogurt" in lower && "frutta" in lower -> 3
                    else -> 4
                }
            }
    }

    var trayMode by remember { mutableStateOf(MensaTrayMode.COMPLETO) }
    var selectedPrimo by remember { mutableStateOf<FoodItemEntity?>(null) }
    var selectedSecondo by remember { mutableStateOf<FoodItemEntity?>(null) }
    var halfHalfContorno by remember { mutableStateOf(false) }
    var selectedContorno by remember { mutableStateOf<FoodItemEntity?>(null) }
    var selectedContorno2 by remember { mutableStateOf<FoodItemEntity?>(null) }
    val selectedExtraIds = remember { mutableStateMapOf<Long, Boolean>() }
    var mealSlot by remember { mutableStateOf(defaultMealSlot) }
    val logWhen = rememberLogWhenState(mealSlot)
    var activePicker by remember { mutableStateOf<CoursePickerTarget?>(null) }
    var showSaveTrayDialog by remember { mutableStateOf(false) }

    var offlineGuessText by remember { mutableStateOf("") }
    var guessBusy by remember { mutableStateOf(false) }
    var guessStatus by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun applyGuess(guess: MensaTrayGuess) {
        trayMode = guess.trayMode
        guess.primo?.let { selectedPrimo = it }
        guess.secondo?.let { selectedSecondo = it }
        if (guess.contorno != null) {
            selectedContorno = guess.contorno
        }
        if (guess.secondContorno != null) {
            selectedContorno2 = guess.secondContorno
            halfHalfContorno = true
        } else if (guess.isHalfHalfContorno) {
            halfHalfContorno = true
        }
        guess.extras.forEach { selectedExtraIds[it.id] = true }

        val unmatchedNote = if (guess.unmatchedHints.isNotEmpty()) {
            " • ${if (s.isItalian) "Non abbinati" else "Unmatched"}: ${guess.unmatchedHints.joinToString(", ")}"
        } else ""
        guessStatus = if (guess.matchedCount > 0) {
            val base = if (s.isItalian) {
                "Abbinati ${guess.matchedCount} piatti (${guess.sourceLabel})"
            } else {
                "Matched ${guess.matchedCount} item(s) (${guess.sourceLabel})"
            }
            base + unmatchedNote
        } else {
            if (s.isItalian) "Nessun piatto Mensa riconosciuto — scegli dai menu qui sotto.$unmatchedNote"
            else "No Mensa dish matched — pick manually below.$unmatchedNote"
        }
    }

    fun analyzeDescriptionWithAi() {
        val aiDescribe = onDescribeTrayWithAi ?: return
        val text = offlineGuessText.trim()
        if (text.length < 2) return
        scope.launch {
            guessBusy = true
            guessStatus = null
            aiDescribe(text).onSuccess { guess ->
                applyGuess(guess)
            }.onFailure { err ->
                guessStatus = err.message ?: if (s.isItalian) "Errore AI" else "AI error"
            }
            guessBusy = false
        }
    }

    fun analyzeUriWithAi(uri: Uri) {
        val aiCall = onGuessTrayWithAi ?: return
        scope.launch {
            guessBusy = true
            guessStatus = null
            runCatching {
                val bmp = loadScaledBitmap(context, uri)
                    ?: error(if (s.isItalian) "Immagine non leggibile" else "Could not decode image")
                val jpeg = MultiProviderPlateVisionClient.compressBitmapForVision(bmp)
                bmp.recycle()
                aiCall(jpeg).getOrThrow()
            }.onSuccess { guess ->
                applyGuess(guess)
            }.onFailure { err ->
                guessStatus = err.message ?: if (s.isItalian) "Errore AI" else "AI error"
            }
            guessBusy = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            analyzeUriWithAi(uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            analyzeUriWithAi(uri)
        }
    }

    val chosenItems = remember(
        trayMode,
        selectedPrimo,
        selectedSecondo,
        halfHalfContorno,
        selectedContorno,
        selectedContorno2,
        selectedExtraIds.toMap(),
        extras
    ) {
        buildList {
            if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_PRIMO) {
                selectedPrimo?.let(::add)
            }
            if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_SECONDO) {
                selectedSecondo?.let(::add)
            }
            if (halfHalfContorno) {
                selectedContorno?.let { c1 ->
                    val baseG = c1.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                    add(c1.copy(name = "${c1.name.removeSuffix(" (Mensa UniBo)")} (½) (Mensa UniBo)", servingSizeGrams = baseG * 0.5))
                }
                selectedContorno2?.let { c2 ->
                    val baseG = c2.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                    add(c2.copy(name = "${c2.name.removeSuffix(" (Mensa UniBo)")} (½) (Mensa UniBo)", servingSizeGrams = baseG * 0.5))
                }
            } else {
                selectedContorno?.let(::add)
            }
            extras.forEach { ex ->
                if (selectedExtraIds[ex.id] == true) add(ex)
            }
        }
    }

    val totalKcal = chosenItems.sumOf {
        val g = it.servingSizeGrams.takeIf { s -> s > 0.0 } ?: 100.0
        it.kcalPer100g * g / 100.0
    }.roundToInt()
    val totalP = chosenItems.sumOf {
        val g = it.servingSizeGrams.takeIf { s -> s > 0.0 } ?: 100.0
        it.proteinPer100g * g / 100.0
    }.roundToInt()
    val totalC = chosenItems.sumOf {
        val g = it.servingSizeGrams.takeIf { s -> s > 0.0 } ?: 100.0
        it.carbsPer100g * g / 100.0
    }.roundToInt()
    val totalF = chosenItems.sumOf {
        val g = it.servingSizeGrams.takeIf { s -> s > 0.0 } ?: 100.0
        it.fatPer100g * g / 100.0
    }.roundToInt()
    val totalFib = chosenItems.sumOf {
        val g = it.servingSizeGrams.takeIf { s -> s > 0.0 } ?: 100.0
        it.fiberPer100g * g / 100.0
    }.roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(s.mensaBuilderTitle, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    s.mensaBuilderSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(s.trayTypeLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = trayMode == MensaTrayMode.COMPLETO,
                        onClick = { trayMode = MensaTrayMode.COMPLETO },
                        label = { Text(s.menuCompleto) }
                    )
                    FilterChip(
                        selected = trayMode == MensaTrayMode.RIDOTTO_PRIMO,
                        onClick = { trayMode = MensaTrayMode.RIDOTTO_PRIMO },
                        label = { Text(s.ridottoPrimo) }
                    )
                    FilterChip(
                        selected = trayMode == MensaTrayMode.RIDOTTO_SECONDO,
                        onClick = { trayMode = MensaTrayMode.RIDOTTO_SECONDO },
                        label = { Text(s.ridottoSecondo) }
                    )
                }

                // Hybrid Guess Your Tray card (AI Photo + Built-in Offline Matcher)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                s.guessTraySectionTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            s.guessTraySectionSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (onGuessTrayWithAi != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    enabled = hasReadyAiProvider && !guessBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    onClick = {
                                        val dir = File(context.cacheDir, "tray_photos").apply { mkdirs() }
                                        val file = File(dir, "tray_${System.currentTimeMillis()}.jpg")
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.guessTrayPhotoCameraBtn, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    enabled = hasReadyAiProvider && !guessBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    onClick = {
                                        galleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.guessTrayPhotoGalleryBtn, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (!hasReadyAiProvider) {
                                Text(
                                    s.noAiProviderForTrayHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = offlineGuessText,
                            onValueChange = { offlineGuessText = it },
                            placeholder = {
                                Text(
                                    s.guessTrayOfflineHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                enabled = !guessBusy && offlineGuessText.trim().length >= 2,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    val g = MensaTrayMatcher.matchFromFreeText(offlineGuessText, mensaFoods)
                                    applyGuess(g)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(s.guessTrayOfflineMatchBtn, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            if (onDescribeTrayWithAi != null) {
                                OutlinedButton(
                                    enabled = hasReadyAiProvider && !guessBusy && offlineGuessText.trim().length >= 2,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    onClick = { analyzeDescriptionWithAi() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (s.isItalian) "AI Descrivi" else "AI Describe",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (onOpenAiMealImport != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenAiMealImport()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (s.isItalian) "Incolla blocco pasto da AI" else "Paste Structured AI Meal Block",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (guessBusy) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(s.guessingTrayBusy, style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        guessStatus?.let { msg ->
                            Text(
                                msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_PRIMO) {
                    MensaCourseSelectorCard(
                        courseLabel = s.primoPiatto,
                        selected = selectedPrimo,
                        placeholder = s.tapToChoose,
                        fullPortionHint = s.fullPortionHint,
                        onClick = { activePicker = CoursePickerTarget.PRIMO }
                    )
                }

                if (trayMode == MensaTrayMode.COMPLETO || trayMode == MensaTrayMode.RIDOTTO_SECONDO) {
                    MensaCourseSelectorCard(
                        courseLabel = s.secondoPiatto,
                        selected = selectedSecondo,
                        placeholder = s.tapToChoose,
                        fullPortionHint = s.fullPortionHint,
                        onClick = { activePicker = CoursePickerTarget.SECONDO }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (s.isItalian) "Contorno Metà e Metà (½ + ½)" else "Half & Half Contorno (½ + ½)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = halfHalfContorno,
                        onCheckedChange = {
                            halfHalfContorno = it
                            if (!it) selectedContorno2 = null
                        }
                    )
                }

                if (halfHalfContorno) {
                    MensaCourseSelectorCard(
                        courseLabel = "${s.contorno} 1 (½)",
                        selected = selectedContorno,
                        placeholder = s.tapToChoose,
                        fullPortionHint = if (s.isItalian) "Mezza porzione" else "Half portion",
                        portionFactor = 0.5,
                        onClick = { activePicker = CoursePickerTarget.CONTORNO }
                    )
                    MensaCourseSelectorCard(
                        courseLabel = "${s.contorno} 2 (½)",
                        selected = selectedContorno2,
                        placeholder = s.tapToChoose,
                        fullPortionHint = if (s.isItalian) "Mezza porzione" else "Half portion",
                        portionFactor = 0.5,
                        onClick = { activePicker = CoursePickerTarget.CONTORNO_2 }
                    )
                } else {
                    MensaCourseSelectorCard(
                        courseLabel = s.contorno,
                        selected = selectedContorno,
                        placeholder = s.tapToChoose,
                        fullPortionHint = s.fullPortionHint,
                        onClick = { activePicker = CoursePickerTarget.CONTORNO }
                    )
                }

                if (extras.isNotEmpty()) {
                    Text(s.paneAndExtra, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        extras.forEach { extra ->
                            val checked = selectedExtraIds[extra.id] == true
                            val grams = (extra.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0)
                            val kcal = (extra.kcalPer100g * grams / 100.0).roundToInt()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedExtraIds[extra.id] = !checked }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedExtraIds[extra.id] = it }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            formatMensaExtraDisplayName(extra.name),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 3
                                        )
                                        Text(
                                            "${grams.roundToInt()} g • $kcal kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${s.traySummaryLabel} (${chosenItems.size}): $totalKcal kcal",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "P ${totalP}g • C ${totalC}g • F ${totalF}g • ${s.fiber} ${totalFib}g",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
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
            }
        },
        confirmButton = {
            Button(
                enabled = chosenItems.isNotEmpty(),
                onClick = { onConfirmLogTray(chosenItems, mealSlot, logWhen.moment) }
            ) {
                Text("${s.logMensaTrayBtn} ($totalKcal kcal)")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onSavePreset != null && chosenItems.isNotEmpty()) {
                    TextButton(onClick = { showSaveTrayDialog = true }) {
                        Text(if (s.isItalian) "Salva Preferito" else "Save Favorite")
                    }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
            }
        }
    )

    if (showSaveTrayDialog && onSavePreset != null) {
        SavePresetNameDialog(
            initialName = "Mensa ${trayMode.name.lowercase().replace('_', ' ')}",
            itemCount = chosenItems.size,
            onDismiss = { showSaveTrayDialog = false },
            onSave = { name ->
                onSavePreset(name, mealSlot, chosenItems)
                showSaveTrayDialog = false
            }
        )
    }

    activePicker?.let { target ->
        val (title, list) = when (target) {
            CoursePickerTarget.PRIMO -> s.primoPiatto to primi
            CoursePickerTarget.SECONDO -> s.secondoPiatto to secondi
            CoursePickerTarget.CONTORNO -> s.contorno to contorni
            CoursePickerTarget.CONTORNO_2 -> "${s.contorno} 2 (½)" to contorni
        }
        MensaCoursePickerDialog(
            title = title,
            items = list,
            searchHint = s.searchMensaDish,
            noneLabel = s.optionalNone,
            cancelLabel = s.cancel,
            onSelect = { picked ->
                when (target) {
                    CoursePickerTarget.PRIMO -> selectedPrimo = picked
                    CoursePickerTarget.SECONDO -> selectedSecondo = picked
                    CoursePickerTarget.CONTORNO -> selectedContorno = picked
                    CoursePickerTarget.CONTORNO_2 -> selectedContorno2 = picked
                }
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}

private fun formatMensaExtraDisplayName(raw: String): String {
    val clean = raw.removeSuffix(" (Mensa UniBo)")
    val lower = clean.lowercase()
    return when {
        "yogurt" in lower && "vipiteno" in lower && "bianco" in lower ->
            "Yogurt Vipiteno Bianco (Intero Biologico)"
        "yogurt" in lower && "vipiteno" in lower && "frutta" in lower ->
            "Yogurt Vipiteno alla Frutta (Intero Biologico)"
        else -> clean
    }
}

private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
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

@Composable
private fun MensaCourseSelectorCard(
    courseLabel: String,
    selected: FoodItemEntity?,
    placeholder: String,
    fullPortionHint: String,
    portionFactor: Double = 1.0,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected != null) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    courseLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (selected != null) {
                    val g = (selected.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0) * portionFactor
                    val kcal = (selected.kcalPer100g * g / 100.0).roundToInt()
                    val p = (selected.proteinPer100g * g / 100.0).roundToInt()
                    Text(
                        selected.name.removeSuffix(" (Mensa UniBo)"),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "$fullPortionHint (${g.roundToInt()} g) • $kcal kcal • P ${p}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (selected != null) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            } else {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MensaCoursePickerDialog(
    title: String,
    items: List<FoodItemEntity>,
    searchHint: String,
    noneLabel: String,
    cancelLabel: String,
    onSelect: (FoodItemEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) items else items.filter { it.name.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(searchHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(noneLabel)
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { food ->
                        val g = food.servingSizeGrams.takeIf { it > 0.0 } ?: 100.0
                        val kcal = (food.kcalPer100g * g / 100.0).roundToInt()
                        val p = (food.proteinPer100g * g / 100.0).roundToInt()
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(food) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    food.name.removeSuffix(" (Mensa UniBo)"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${g.roundToInt()} g • $kcal kcal • P ${p}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}
