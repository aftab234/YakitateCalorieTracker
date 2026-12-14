package com.aftab234.yakitate.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.remote.AppUpdateInfo
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.ui.components.MascotVoiceClip
import com.aftab234.yakitate.ui.components.MascotVoicePlayer
import com.aftab234.yakitate.ui.components.TargetCalculatorDialog
import com.aftab234.yakitate.ui.components.avatarRes
import com.aftab234.yakitate.ui.i18n.AppLanguage
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.work.ReminderSettings
import com.aftab234.yakitate.work.YakitateReminderWorker
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    dailyGoal: DailyGoalEntity,
    latestWeightKg: Double? = null,
    selectedOutfit: CompanionOutfit = CompanionOutfit.CLASSIC,
    reminderSettings: ReminderSettings = ReminderSettings(),
    mascotVoiceEnabled: Boolean = false,
    mascotName: String = "Yakitate",
    providers: List<ProviderConfig>,
    verifiedCount: Int,
    sourceCounts: List<SourceCount>,
    bitePalImportBusy: Boolean,
    exportBusy: Boolean,
    updateCheckBusy: Boolean,
    updateStatusText: String,
    availableUpdate: AppUpdateInfo?,
    appLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateReminderSettings: (ReminderSettings) -> Unit = {},
    onToggleMascotVoice: (Boolean) -> Unit = {},
    onSaveMascotName: (String) -> Unit = {},
    onSaveDailyGoal: (DailyGoalEntity) -> Unit,
    onUpdateProviders: (List<ProviderConfig>) -> Unit,
    onImportBundleUri: (android.net.Uri) -> Unit,
    onImportBitePalCsvUris: (List<android.net.Uri>) -> Unit,
    onExportCsvUri: (android.net.Uri) -> Unit,
    onExportJsonBackupUri: (android.net.Uri) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (AppUpdateInfo) -> Unit
) {
    val s = LocalAppStrings.current
    var kcalStr by remember(dailyGoal) { mutableStateOf(dailyGoal.kcalTarget.toString()) }
    var proteinStr by remember(dailyGoal) { mutableStateOf(dailyGoal.proteinTarget.toString()) }
    var carbsStr by remember(dailyGoal) { mutableStateOf(dailyGoal.carbsTarget.toString()) }
    var fatStr by remember(dailyGoal) { mutableStateOf(dailyGoal.fatTarget.toString()) }
    var fiberStr by remember(dailyGoal) { mutableStateOf(dailyGoal.fiberTarget.toString()) }
    var waterStr by remember(dailyGoal) { mutableStateOf(dailyGoal.waterTargetMl.toString()) }
    var fastingStr by remember(dailyGoal) { mutableStateOf(dailyGoal.fastingTargetHours.toString()) }
    var targetWeightStr by remember(dailyGoal) { mutableStateOf(dailyGoal.targetWeightKg?.toString() ?: "") }
    var mascotNameDraft by remember(mascotName) { mutableStateOf(mascotName) }
    var showTargetCalculator by remember { mutableStateOf(false) }

    val dbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBundleUri(uri)
    }

    val bitePalCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportBitePalCsvUris(uris)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvUri(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportJsonBackupUri(uri)
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingReminderAfterPerm by remember { mutableStateOf<ReminderSettings?>(null) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingReminderAfterPerm
        pendingReminderAfterPerm = null
        if (granted && pending != null) {
            onUpdateReminderSettings(pending)
        }
    }

    fun applyReminderUpdate(next: ReminderSettings) {
        val turningOnAny = next.lunchEnabled || next.dinnerEnabled || next.hydrationEnabled || next.streakNudgeEnabled
        if (turningOnAny &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !YakitateReminderWorker.hasNotificationPermission(context)
        ) {
            pendingReminderAfterPerm = next
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdateReminderSettings(next)
        }
    }

    val totalFoods = sourceCounts.sumOf { it.total }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = selectedOutfit.avatarRes()),
                        contentDescription = "Yakitate Bakery Chef Mascot",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Yakitate",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            s.diarySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    "$totalFoods foods",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    "$verifiedCount verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.appLanguageTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        s.appLanguageHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val chipLabel = if (s.isItalian) lang.labelIt else lang.labelEn
                            FilterChip(
                                selected = appLanguage == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(chipLabel) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.mascotVoiceSettingsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        s.mascotVoiceSettingsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReminderToggleRow(
                        label = s.mascotVoiceToggleLabel,
                        checked = mascotVoiceEnabled,
                        onCheckedChange = onToggleMascotVoice
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = mascotNameDraft,
                            onValueChange = { mascotNameDraft = it },
                            label = { Text(s.mascotNameLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSaveMascotName(mascotNameDraft) }) {
                            Text(s.save)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            MascotVoicePlayer.play(
                                context = context,
                                clip = MascotVoiceClip.HELLO,
                                isItalian = s.isItalian,
                                ignoreSilentMode = true
                            )
                        }
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.previewVoiceBtn)
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.dailyTargetsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = kcalStr,
                            onValueChange = { kcalStr = it },
                            label = { Text("kcal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = proteinStr,
                            onValueChange = { proteinStr = it },
                            label = { Text("Protein (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = carbsStr,
                            onValueChange = { carbsStr = it },
                            label = { Text("Carbs (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fatStr,
                            onValueChange = { fatStr = it },
                            label = { Text("Fat (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fiberStr,
                            onValueChange = { fiberStr = it },
                            label = { Text("Fiber (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = waterStr,
                            onValueChange = { waterStr = it },
                            label = { Text("Water (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fastingStr,
                            onValueChange = { fastingStr = it },
                            label = { Text("Fast Goal (hrs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = targetWeightStr,
                            onValueChange = { targetWeightStr = it },
                            label = { Text("Goal Wt (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveDailyGoal(
                                    DailyGoalEntity(
                                        id = 1,
                                        kcalTarget = kcalStr.toIntOrNull() ?: dailyGoal.kcalTarget,
                                        proteinTarget = proteinStr.toIntOrNull() ?: dailyGoal.proteinTarget,
                                        carbsTarget = carbsStr.toIntOrNull() ?: dailyGoal.carbsTarget,
                                        fatTarget = fatStr.toIntOrNull() ?: dailyGoal.fatTarget,
                                        fiberTarget = fiberStr.toIntOrNull() ?: dailyGoal.fiberTarget,
                                        waterTargetMl = waterStr.toIntOrNull() ?: dailyGoal.waterTargetMl,
                                        fastingTargetHours = fastingStr.toIntOrNull()?.coerceIn(8, 36) ?: dailyGoal.fastingTargetHours,
                                        targetWeightKg = targetWeightStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                                    )
                                )
                            }
                        ) {
                            Text(s.saveTargetsBtn)
                        }
                        OutlinedButton(onClick = { showTargetCalculator = true }) {
                            Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.calculateTargetsBtn)
                        }
                    }
                    if (showTargetCalculator) {
                        TargetCalculatorDialog(
                            initialCurrentWeightKg = latestWeightKg,
                            initialGoalWeightKg = dailyGoal.targetWeightKg,
                            currentGoal = dailyGoal,
                            onDismiss = { showTargetCalculator = false },
                            onApplyGoal = { updatedGoal ->
                                onSaveDailyGoal(updatedGoal)
                                showTargetCalculator = false
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.remindersTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        s.remindersSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ReminderToggleRow(
                        label = s.lunchReminderLabel,
                        checked = reminderSettings.lunchEnabled,
                        onCheckedChange = { applyReminderUpdate(reminderSettings.copy(lunchEnabled = it)) }
                    )
                    ReminderToggleRow(
                        label = s.dinnerReminderLabel,
                        checked = reminderSettings.dinnerEnabled,
                        onCheckedChange = { applyReminderUpdate(reminderSettings.copy(dinnerEnabled = it)) }
                    )
                    ReminderToggleRow(
                        label = s.hydrationReminderLabel,
                        checked = reminderSettings.hydrationEnabled,
                        onCheckedChange = { applyReminderUpdate(reminderSettings.copy(hydrationEnabled = it)) }
                    )
                    ReminderToggleRow(
                        label = s.fastingReminderLabel,
                        checked = reminderSettings.fastingAlertEnabled,
                        onCheckedChange = { applyReminderUpdate(reminderSettings.copy(fastingAlertEnabled = it)) }
                    )
                    ReminderToggleRow(
                        label = s.streakNudgeLabel,
                        checked = reminderSettings.streakNudgeEnabled,
                        onCheckedChange = { applyReminderUpdate(reminderSettings.copy(streakNudgeEnabled = it)) }
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Vision API (BYOK) — Plate AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Keys are encrypted locally with Android Keystore (AES-256-GCM) and never stored in GitHub. Enabled providers are tried in top-to-bottom priority order with automatic fallback on HTTP 429.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    providers.forEachIndexed { index, config ->
                        ProviderConfigRow(
                            config = config,
                            canMoveUp = index > 0,
                            canMoveDown = index < providers.lastIndex,
                            onMoveUp = {
                                val mutable = providers.toMutableList()
                                val prev = mutable[index - 1]
                                mutable[index - 1] = config
                                mutable[index] = prev
                                onUpdateProviders(mutable)
                            },
                            onMoveDown = {
                                val mutable = providers.toMutableList()
                                val next = mutable[index + 1]
                                mutable[index + 1] = config
                                mutable[index] = next
                                onUpdateProviders(mutable)
                            },
                            onChange = { updated ->
                                val mutable = providers.toMutableList()
                                mutable[index] = updated
                                onUpdateProviders(mutable)
                            }
                        )
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Food Database", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val totalFoods = sourceCounts.sumOf { it.total }
                    Text(
                        "Total foods: $totalFoods  •  Verified Pantry: $verifiedCount",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (sourceCounts.isNotEmpty()) {
                        Text(
                            sourceCounts.joinToString(" • ") { "${it.source}: ${it.total}" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Generate a slim Italy Open Food Facts + USDA SQLite file using scripts/build_offline_food_db.py and import it here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { dbPickerLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import Offline SQLite (.db)")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.exportBackupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (s.isItalian) {
                            "Esporta lo storico pasti, macro, sodio e vitamine in CSV oppure salva un backup JSON completo (pasti, acqua, peso, ricette e dispensa)."
                        } else {
                            "Export your complete meal history, macros, sodium & vitamins as CSV, or save a full portable JSON backup (meals, water, weight, recipes & custom pantry)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        enabled = !exportBusy,
                        onClick = { exportCsvLauncher.launch("yakitate-meals-${LocalDate.now()}.csv") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (exportBusy) "Exporting…" else s.exportCsvBtn)
                    }
                    OutlinedButton(
                        enabled = !exportBusy,
                        onClick = { exportJsonLauncher.launch("yakitate-backup-${LocalDate.now()}.json") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.exportJsonBtn)
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("External Import", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Import exported meal history, weight logs, profile targets, or workout logs from external CSV files. Select one or multiple CSV files — columns are auto-detected and duplicate meals are skipped.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = !bitePalImportBusy,
                        onClick = {
                            bitePalCsvLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "*/*"
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (bitePalImportBusy) "Importing External CSV…" else "Import External CSV(s)")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.appVersionUpdatesTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Yakitate v${BuildConfig.VERSION_NAME} • $updateStatusText",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Update endpoint: anunfatediteration.me/yakitate_version.json (cached from GitHub Releases). Built for Redmi Note 15 Pro 5G.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !updateCheckBusy,
                            onClick = onCheckForUpdates
                        ) {
                            Text(if (updateCheckBusy) s.checkingUpdates else s.checkForUpdatesBtn)
                        }
                        if (availableUpdate != null) {
                            Button(onClick = { onDownloadUpdate(availableUpdate) }) {
                                Text("Download v${availableUpdate.version}")
                            }
                        }
                    }
                    Text(
                        "GitHub: github.com/aftab234/YakitateCalorieTracker",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderConfigRow(
    config: ProviderConfig,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onChange: (ProviderConfig) -> Unit
) {
    var expanded by remember { mutableStateOf(config.enabled || config.apiKey.isNotBlank()) }
    var showSecret by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(config.type.displayName, fontWeight = FontWeight.SemiBold)
                    Text(
                        config.type.helperHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { checked ->
                        expanded = true
                        onChange(config.copy(enabled = checked))
                    }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide Config" else "Configure Key & Model")
                }
                Spacer(Modifier.weight(1f))
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move priority up")
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move priority down")
                    }
                }
            }

            if (expanded) {
                OutlinedTextField(
                    value = config.apiKey,
                    onValueChange = { onChange(config.copy(apiKey = it)) },
                    label = { Text("API Key / Token") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle key visibility"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                val selectedPreset = config.type.presetModels.firstOrNull { it.id == config.model.trim() }
                ExposedDropdownMenuBox(
                    expanded = modelMenuExpanded,
                    onExpandedChange = { modelMenuExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedPreset?.label ?: "Custom model ID",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Recommended Vision Models") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = modelMenuExpanded,
                        onDismissRequest = { modelMenuExpanded = false }
                    ) {
                        config.type.presetModels.forEach { preset ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(preset.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            preset.id,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    onChange(config.copy(model = preset.id))
                                    modelMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = config.model,
                    onValueChange = { onChange(config.copy(model = it)) },
                    label = { Text("Model ID (or custom tag)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (config.type.requiresAccountId) {
                    OutlinedTextField(
                        value = config.accountId,
                        onValueChange = { onChange(config.copy(accountId = it)) },
                        label = { Text("Cloudflare Account ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (config.apiKey.isNotBlank()) {
                    TextButton(onClick = { onChange(config.copy(apiKey = "", enabled = false)) }) {
                        Text("Clear Saved Key")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
