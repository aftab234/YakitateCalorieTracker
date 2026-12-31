package com.aftab234.yakitate.ui.settings

import com.aftab234.yakitate.ui.i18n.TimeFormatPref
import android.Manifest
import android.os.Build
import android.provider.OpenableColumns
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.R
import com.aftab234.yakitate.data.db.DailyGoalEntity
import com.aftab234.yakitate.data.db.SourceCount
import com.aftab234.yakitate.data.remote.AppUpdateInfo
import com.aftab234.yakitate.data.vision.ProviderConfig
import com.aftab234.yakitate.domain.wellness.AiSkillParser
import com.aftab234.yakitate.domain.wellness.CompanionOutfit
import com.aftab234.yakitate.domain.wellness.HealthConnectAvailability
import com.aftab234.yakitate.ui.components.MascotVoiceClip
import com.aftab234.yakitate.ui.components.MascotVoicePlayer
import com.aftab234.yakitate.ui.components.LocalWellness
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
    restoreBusy: Boolean = false,
    updateCheckBusy: Boolean,
    usageCountEnabled: Boolean = true,
    onUsageCountChange: (Boolean) -> Unit = {},
    updateStatusText: String,
    availableUpdate: AppUpdateInfo?,
    appLanguage: AppLanguage,
    timeFormat: TimeFormatPref = TimeFormatPref.SYSTEM,
    hcAvailability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    hcConnected: Boolean = false,
    hcSyncBusy: Boolean = false,
    hcWriteEnabled: Boolean = true,
    eatBackExerciseKcal: Boolean = false,
    hcPermissions: Set<String> = emptySet(),
    onBuildHcManageIntent: () -> android.content.Intent? = { null },
    onRefreshHealthConnect: (Boolean) -> Unit = {},
    onSyncHealthConnect: () -> Unit = {},
    onToggleHcWriteEnabled: (Boolean) -> Unit = {},
    onToggleEatBackExerciseKcal: (Boolean) -> Unit = {},
    plugins: PluginsUi = PluginsUi(),
    externalAiUrl: String = "",
    onSaveExternalAiUrl: (String) -> Unit = {},
    usdaApiKey: String = "",
    onSaveUsdaApiKey: (String) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTimeFormat: (TimeFormatPref) -> Unit = {},
    onUpdateReminderSettings: (ReminderSettings) -> Unit = {},
    onToggleMascotVoice: (Boolean) -> Unit = {},
    onSaveMascotName: (String) -> Unit = {},
    onSaveDailyGoal: (DailyGoalEntity) -> Unit,
    onUpdateProviders: (List<ProviderConfig>) -> Unit,
    onImportBundleUri: (android.net.Uri) -> Unit,
    onImportBitePalCsvUris: (List<android.net.Uri>) -> Unit,
    onExportCsvUri: (android.net.Uri) -> Unit,
    onExportJsonBackupUri: (uri: android.net.Uri, includePlugins: Boolean) -> Unit,
    onRestoreJsonBackupUri: (android.net.Uri) -> Unit = {},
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
    var activeBurnStr by remember(dailyGoal) { mutableStateOf(dailyGoal.activeBurnTargetKcal.toString()) }
    var dailyStepsStr by remember(dailyGoal) { mutableStateOf(dailyGoal.dailyStepsTarget.toString()) }
    var targetWeightStr by remember(dailyGoal) { mutableStateOf(dailyGoal.targetWeightKg?.toString() ?: "") }
    var mascotNameDraft by remember(mascotName) { mutableStateOf(mascotName) }
    var showTargetCalculator by remember { mutableStateOf(false) }
    var externalUrlDraft by remember(externalAiUrl) { mutableStateOf(externalAiUrl) }
    var usdaKeyDraft by remember(usdaApiKey) { mutableStateOf(usdaApiKey) }
    var copiedSkillSnippet by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val dbPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBundleUri(uri)
    }

    val skillMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val fileName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: uri.lastPathSegment ?: "SKILL.md"
                if (raw.isNotBlank()) {
                    plugins.onImportMarkdown(raw, fileName)
                }
            }
        }
    }
    val pickSkillFile = { skillMdLauncher.launch(arrayOf("text/markdown", "text/plain", "*/*")) }
    PluginImportDialog(plugins)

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

    var askAboutPluginsInBackup by remember { mutableStateOf(false) }
    // Survives the app being closed while Android's file picker is open.
    var backupWithPlugins by rememberSaveable { mutableStateOf(false) }
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportJsonBackupUri(uri, backupWithPlugins)
    }
    fun startJsonBackup(includePlugins: Boolean) {
        backupWithPlugins = includePlugins
        exportJsonLauncher.launch("yakitate-backup-${LocalDate.now()}.json")
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreJsonBackupUri(uri)
    }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        onRefreshHealthConnect(true)
    }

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

    if (askAboutPluginsInBackup) {
        AlertDialog(
            onDismissRequest = { askAboutPluginsInBackup = false },
            title = { Text(if (s.isItalian) "Includere i plugin?" else "Include your plugins?") },
            text = {
                Text(
                    if (s.isItalian) {
                        "I tuoi file possono contenere informazioni sulla salute. Il backup non è cifrato: chi apre il file può leggerle. Limiti, cibi da evitare e promemoria sono sempre inclusi."
                    } else {
                        "Your own files may say things about your health. The backup isn't encrypted, so anyone who opens it can read them. Your limits, foods to avoid and reminders are always included."
                    }
                )
            },
            confirmButton = {
                Button(onClick = { askAboutPluginsInBackup = false; startJsonBackup(true) }) {
                    Text(if (s.isItalian) "Includi" else "Include")
                }
            },
            dismissButton = {
                TextButton(onClick = { askAboutPluginsInBackup = false; startJsonBackup(false) }) {
                    Text(if (s.isItalian) "Lascia fuori" else "Leave out")
                }
            }
        )
    }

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
                                    if (s.isItalian) "$totalFoods cibi" else "$totalFoods foods",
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
                                    if (s.isItalian) "$verifiedCount verificati" else "$verifiedCount verified",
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
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        if (s.isItalian) "Formato orario" else "Time format",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (s.isItalian) {
                            "Come vengono mostrati gli orari dei pasti nel Diario e nei dialoghi di registrazione."
                        } else {
                            "How meal times are shown in the Diary and logging dialogs."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeFormatPref.entries.forEach { fmt ->
                            FilterChip(
                                selected = timeFormat == fmt,
                                onClick = { onSelectTimeFormat(fmt) },
                                label = { Text(if (s.isItalian) fmt.labelIt else fmt.labelEn) }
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
                    val wellness = LocalWellness.current
                    val effectiveGoal = remember(dailyGoal, wellness) { wellness.applyLimitsToGoal(dailyGoal) }
                    Text(s.dailyTargetsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (effectiveGoal.kcalTarget != dailyGoal.kcalTarget) {
                        val rangeLabel = "${wellness.calorieMinKcal?.let { "$it–" }.orEmpty()}${effectiveGoal.kcalTarget}"
                        Text(
                            if (s.isItalian) "La Home usa $rangeLabel kcal (da I tuoi limiti)."
                            else "Home page uses $rangeLabel kcal (from Your limits).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (wellness.calorieMinKcal != null) {
                        Text(
                            if (s.isItalian) "Minimo calorie attivo in Home: ${wellness.calorieMinKcal} kcal (da I tuoi limiti)."
                            else "Active calorie minimum on Home: ${wellness.calorieMinKcal} kcal (from Your limits).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                            label = { Text("${s.protein} (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = carbsStr,
                            onValueChange = { carbsStr = it },
                            label = { Text("${s.carbs} (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fatStr,
                            onValueChange = { fatStr = it },
                            label = { Text("${s.fat} (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fiberStr,
                            onValueChange = { fiberStr = it },
                            label = { Text("${s.fiber} (g)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = waterStr,
                            onValueChange = { waterStr = it },
                            label = { Text(if (s.isItalian) "Acqua (ml)" else "Water (ml)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = activeBurnStr,
                            onValueChange = { activeBurnStr = it },
                            label = { Text(if (s.isItalian) "Obiettivo Attivo (kcal)" else "Burn Goal (kcal)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dailyStepsStr,
                            onValueChange = { dailyStepsStr = it },
                            label = { Text(if (s.isItalian) "Obiettivo Passi" else "Steps Goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fastingStr,
                            onValueChange = { fastingStr = it },
                            label = { Text(if (s.isItalian) "Digiuno (ore)" else "Fast Goal (hrs)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = targetWeightStr,
                            onValueChange = { targetWeightStr = it },
                            label = { Text(s.goalWeightKgLabel) },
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
                                        activeBurnTargetKcal = activeBurnStr.toIntOrNull()?.coerceIn(50, 3000) ?: dailyGoal.activeBurnTargetKcal,
                                        dailyStepsTarget = dailyStepsStr.toIntOrNull()?.coerceIn(1000, 50000) ?: dailyGoal.dailyStepsTarget,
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
            PluginsCard(plugins, onPickFile = pickSkillFile)
        }

        item { LimitsCard() }

        item { DisplayChoicesCard() }

        item { MealTimesCard() }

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
                    CustomRemindersSection()
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (s.isItalian) "API Vision (BYOK) — Scansiona Piatto" else "Vision API (BYOK) — Plate AI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (s.isItalian) {
                            "Le chiavi sono cifrate in locale con Android Keystore (AES-256-GCM) e non lasciano mai il dispositivo. I provider attivi vengono provati in ordine dall'alto verso il basso con fallback automatico su HTTP 429."
                        } else {
                            "Keys are encrypted locally with Android Keystore (AES-256-GCM) and never stored in GitHub. Enabled providers are tried in top-to-bottom priority order with automatic fallback on HTTP 429."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    providers.forEachIndexed { index, config ->
                        ProviderConfigRow(
                            config = config,
                            isItalian = s.isItalian,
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
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (s.isItalian) "Incolla pasti da un'altra AI (SKILL.md)" else "Paste meals from another AI (SKILL.md)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        if (s.isItalian) {
                            "Senza chiave API:\n" +
                                "1. Copia il formato e aggiungilo al tuo SKILL.md in Gemini, ChatGPT o Claude.\n" +
                                "2. Descrivi o fotografa il pasto a quella AI.\n" +
                                "3. Condividi la risposta con Yakitate, oppure copiala e tocca Incolla Pasto AI nel Diario.\n\n" +
                                "Importa SKILL.md serve invece a usare la tua skill dentro Yakitate, con la tua chiave API."
                        } else {
                            "No API key needed:\n" +
                                "1. Copy the format and add it to your SKILL.md in Gemini, ChatGPT or Claude.\n" +
                                "2. Describe your meal to that AI, or send it a photo.\n" +
                                "3. Share its reply to Yakitate, or copy it and tap Paste AI Meal on the Diary.\n\n" +
                                "Import SKILL.md is for using your skill inside Yakitate, with your own API key."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = pickSkillFile, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (s.isItalian) "Importa SKILL.md" else "Import SKILL.md")
                        }
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(AiSkillParser.YAKITATE_SKILL_FORMAT_SNIPPET))
                                copiedSkillSnippet = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (copiedSkillSnippet) {
                                    if (s.isItalian) "✓ Copiato" else "✓ Copied"
                                } else {
                                    if (s.isItalian) "Copia Formato" else "Copy Format"
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = externalUrlDraft,
                            onValueChange = { externalUrlDraft = it },
                            label = {
                                Text(if (s.isItalian) "URL AI / Skill esterno (opzionale)" else "External AI / Skill URL (optional)")
                            },
                            placeholder = { Text("https://gemini.google.com/...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSaveExternalAiUrl(externalUrlDraft) }) {
                            Text(s.save)
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (s.isItalian) "Database Alimenti Offline" else "Offline Food Database",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val totalFoodsCount = sourceCounts.sumOf { it.total }
                    Text(
                        if (s.isItalian) {
                            "Alimenti totali: $totalFoodsCount  •  Dispensa Verificata: $verifiedCount"
                        } else {
                            "Total foods: $totalFoodsCount  •  Verified Pantry: $verifiedCount"
                        },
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
                        if (s.isItalian) {
                            "Genera un file SQLite offline (Open Food Facts Italia/India, IFCT 2017, INDB, Swiss FSVO, CREA, CIQUAL, USDA) con scripts/build_offline_food_db.py e importalo qui."
                        } else {
                            "Generate a slim offline SQLite bundle (Open Food Facts Italy/India, IFCT 2017, INDB, Swiss FSVO, CREA, CIQUAL, USDA) using scripts/build_offline_food_db.py and import it here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { dbPickerLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (s.isItalian) "Importa SQLite Offline (.db)" else "Import Offline SQLite (.db)")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    OutlinedTextField(
                        value = usdaKeyDraft,
                        onValueChange = { usdaKeyDraft = it },
                        label = { Text(if (s.isItalian) "Chiave API USDA (opzionale)" else "USDA API Key (optional)") },
                        placeholder = { Text("DEMO_KEY") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        if (s.isItalian) {
                            "Vuoto = usa DEMO_KEY gratuita per la ricerca online USDA FoodData Central. Una chiave data.gov gratuita aumenta i limiti."
                        } else {
                            "Blank uses the free DEMO_KEY for live USDA FoodData Central search. A free data.gov key raises hourly limits."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { onSaveUsdaApiKey(usdaKeyDraft) }) {
                        Text(if (s.isItalian) "Salva chiave USDA" else "Save USDA Key")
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            if (s.isItalian) "Google Health Connect (Locale)" else "Google Health Connect (On-Device)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val statusLabel = when {
                        hcAvailability == HealthConnectAvailability.UNAVAILABLE ->
                            if (s.isItalian) "Non disponibile su questo dispositivo" else "Unavailable on this device"
                        hcAvailability == HealthConnectAvailability.UPDATE_REQUIRED ->
                            if (s.isItalian) "Aggiornamento Health Connect richiesto" else "Health Connect update/install required"
                        hcConnected ->
                            if (s.isItalian) "✓ Connesso (passi, calorie attive, allenamenti, peso)" else "✓ Connected (steps, active kcal, workouts, weight)"
                        else ->
                            if (s.isItalian) "Pronto da collegare — sincronizzazione solo in locale" else "Ready to connect — strictly 100% local on-device sync"
                    }
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (hcConnected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (hcConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
                            Button(
                                enabled = !hcSyncBusy,
                                onClick = {
                                    if (hcConnected) onSyncHealthConnect()
                                    else if (hcPermissions.isNotEmpty()) hcPermissionLauncher.launch(hcPermissions)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        hcSyncBusy -> if (s.isItalian) "Sinc…" else "Syncing…"
                                        hcConnected -> if (s.isItalian) "Sincronizza Ora" else "Sync Now"
                                        else -> if (s.isItalian) "Collega Health Connect" else "Connect Health Connect"
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        onBuildHcManageIntent()?.let { context.startActivity(it) }
                                    }
                                }
                            ) {
                                Text(if (s.isItalian) "Permessi" else "Manage")
                            }
                        } else if (hcAvailability == HealthConnectAvailability.UPDATE_REQUIRED) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        onBuildHcManageIntent()?.let { context.startActivity(it) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (s.isItalian) "Installa / Aggiorna Health Connect" else "Install / Update Health Connect")
                            }
                        }
                    }
                    ReminderToggleRow(
                        label = if (s.isItalian) {
                            "Scrivi pasti, caffeina, acqua, peso e allenamenti su Health Connect"
                        } else {
                            "Write meals, caffeine, water, weight & workouts to Health Connect"
                        },
                        checked = hcWriteEnabled,
                        onCheckedChange = onToggleHcWriteEnabled
                    )
                    ReminderToggleRow(
                        label = if (s.isItalian) {
                            "Somma calorie bruciate al budget giornaliero (opzionale)"
                        } else {
                            "Add burned exercise calories to daily target (optional)"
                        },
                        checked = eatBackExerciseKcal,
                        onCheckedChange = onToggleEatBackExerciseKcal
                    )
                    Text(
                        if (s.isItalian) {
                            "Consiglio: disattivalo se i tuoi obiettivi includono già il livello di attività (evita stime doppie da smartwatch)."
                        } else {
                            "Tip: keep off if your TDEE targets already include your weekly exercise level (prevents wearable overestimation)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            "Esporta lo storico pasti, macro, sodio e vitamine in CSV, salva un backup JSON completo oppure ripristinalo su un nuovo telefono."
                        } else {
                            "Export your complete meal history, macros, sodium & vitamins as CSV, save a full portable JSON backup (incl. workouts), or restore one on a new phone."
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
                        Text(
                            if (exportBusy) {
                                if (s.isItalian) "Esportazione…" else "Exporting…"
                            } else s.exportCsvBtn
                        )
                    }
                    OutlinedButton(
                        enabled = !exportBusy,
                        onClick = { if (plugins.installed.isEmpty()) startJsonBackup(false) else askAboutPluginsInBackup = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.exportJsonBtn)
                    }
                    OutlinedButton(
                        enabled = !restoreBusy,
                        onClick = { restoreJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (restoreBusy) {
                                if (s.isItalian) "Ripristino backup…" else "Restoring backup…"
                            } else {
                                if (s.isItalian) "Ripristina Backup (.json)" else "Restore Full Backup (.json)"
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
                    Text(
                        if (s.isItalian) "Importazione Esterna (CSV)" else "External Import",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (s.isItalian) {
                            "Importa storico pasti, peso, obiettivi profilo o allenamenti da file CSV esterni. Seleziona uno o più CSV — le colonne vengono riconosciute in automatico e i pasti duplicati vengono saltati."
                        } else {
                            "Import exported meal history, weight logs, profile targets, or workout logs from external CSV files. Select one or multiple CSV files — columns are auto-detected and duplicate meals are skipped."
                        },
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
                        Text(
                            if (bitePalImportBusy) {
                                if (s.isItalian) "Importazione CSV…" else "Importing External CSV…"
                            } else {
                                if (s.isItalian) "Importa CSV Esterni" else "Import External CSV(s)"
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
                    Text(s.appVersionUpdatesTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Yakitate v${BuildConfig.VERSION_NAME} • $updateStatusText",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (s.isItalian) {
                            "Endpoint aggiornamenti: anunfatediteration.me/yakitate_version.json (da GitHub Releases). Progettata per studenti in Italia."
                        } else {
                            "Update endpoint: anunfatediteration.me/yakitate_version.json (cached from GitHub Releases)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (s.isItalian) "Conteggio anonimo degli utenti attivi" else "Anonymous active-user count",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (s.isItalian) {
                                    "Una volta al giorno il controllo aggiornamenti aggiunge daily=1 (una volta al mese monthly=1), così so quante persone usano l'app. Nessun ID e nient'altro: nessun dato del telefono o del diario."
                                } else {
                                    "Once a day the update check adds daily=1 (once a month monthly=1), so the developer can count how many people use the app. No ID and nothing else: nothing about your phone or your diary."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = usageCountEnabled, onCheckedChange = onUsageCountChange)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !updateCheckBusy,
                            onClick = onCheckForUpdates
                        ) {
                            Text(if (updateCheckBusy) s.checkingUpdates else s.checkForUpdatesBtn)
                        }
                        if (availableUpdate != null) {
                            Button(onClick = { onDownloadUpdate(availableUpdate) }) {
                                Text(
                                    if (s.isItalian) "Scarica v${availableUpdate.version}"
                                    else "Download v${availableUpdate.version}"
                                )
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
    isItalian: Boolean,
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
                        config.type.localizedHint(isItalian),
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
                    Text(
                        if (expanded) {
                            if (isItalian) "Nascondi Configurazione" else "Hide Config"
                        } else {
                            if (isItalian) "Configura Chiave e Modello" else "Configure Key & Model"
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                if (canMoveUp) {
                    IconButton(onClick = onMoveUp) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = if (isItalian) "Sposta su" else "Move priority up")
                    }
                }
                if (canMoveDown) {
                    IconButton(onClick = onMoveDown) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = if (isItalian) "Sposta giù" else "Move priority down")
                    }
                }
            }

            if (expanded) {
                OutlinedTextField(
                    value = config.apiKey,
                    onValueChange = { onChange(config.copy(apiKey = it)) },
                    label = { Text(if (isItalian) "Chiave API / Token" else "API Key / Token") },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showSecret = !showSecret }) {
                            Icon(
                                if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isItalian) "Mostra/nascondi chiave" else "Toggle key visibility"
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
                        value = selectedPreset?.label ?: if (isItalian) "ID modello personalizzato" else "Custom model ID",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (isItalian) "Modelli Vision Consigliati" else "Recommended Vision Models") },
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
                    label = { Text(if (isItalian) "ID Modello (o tag personalizzato)" else "Model ID (or custom tag)") },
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
                        Text(if (isItalian) "Cancella Chiave Salvata" else "Clear Saved Key")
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
