package com.aftab234.yakitate.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.db.MealSlot
import com.aftab234.yakitate.domain.nutrition.FoodFlag
import com.aftab234.yakitate.domain.nutrition.MealSchedule
import com.aftab234.yakitate.domain.nutrition.NutrientKnowledge
import com.aftab234.yakitate.domain.wellness.AiSkillPlugin
import com.aftab234.yakitate.domain.wellness.CustomReminder
import com.aftab234.yakitate.domain.wellness.LimitBasis
import com.aftab234.yakitate.domain.wellness.LimitCatalog
import com.aftab234.yakitate.domain.wellness.LimitTracker
import com.aftab234.yakitate.domain.wellness.NutrientLimit
import com.aftab234.yakitate.domain.wellness.WellnessState
import com.aftab234.yakitate.ui.components.LocalWellness
import com.aftab234.yakitate.ui.components.LocalWellnessActions
import com.aftab234.yakitate.ui.components.NeedsWeightNote
import com.aftab234.yakitate.ui.components.NotAnAllergyCheck
import com.aftab234.yakitate.ui.components.conflictText
import com.aftab234.yakitate.ui.components.limitSourceLabel
import com.aftab234.yakitate.ui.i18n.LocalAppLocale
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.LocalUse24HourClock
import com.aftab234.yakitate.ui.i18n.formatClockTime
import com.aftab234.yakitate.ui.i18n.localizedLabel
import com.aftab234.yakitate.ui.theme.AmberText
import com.aftab234.yakitate.work.YakitateReminderWorker
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle

/** Everything the Plugins card shows and does. */
class PluginsUi(
    val installed: List<AiSkillPlugin> = emptyList(),
    val activeIds: Set<String> = emptySet(),
    val catalog: List<AiSkillPlugin> = emptyList(),
    val checkingForNew: Boolean = false,
    val pendingImport: AiSkillPlugin? = null,
    val onImportMarkdown: (rawText: String, fileName: String) -> Unit = { _, _ -> },
    val onConfirmImport: () -> Unit = {},
    val onCancelImport: () -> Unit = {},
    val onInstall: (AiSkillPlugin) -> Unit = {},
    val onSetActive: (id: String, active: Boolean) -> Unit = { _, _ -> },
    val onDelete: (id: String) -> Unit = {},
    val onCheckForNew: () -> Unit = {}
)

/** Shows what a picked file changes before it's imported. Two cards can start an import, so it belongs to the whole screen. */
@Composable
fun PluginImportDialog(ui: PluginsUi) {
    val isIt = LocalAppStrings.current.isItalian
    val askNotifications = rememberNotificationAsk()
    ui.pendingImport?.let { plugin ->
        PluginDetailsDialog(
            plugin = plugin,
            confirmLabel = if (isIt) "Importa e attiva" else "Import and switch on",
            onConfirm = {
                ui.onConfirmImport()
                if (plugin.reminders.isNotEmpty()) askNotifications()
            },
            onDismiss = ui.onCancelImport
        )
    }
}

/** Asks for Android's notification permission if it's missing; reminders need it. */
@Composable
private fun rememberNotificationAsk(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !YakitateReminderWorker.hasNotificationPermission(context)) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

@Composable
private fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun SwitchRow(label: String, checked: Boolean, hint: String? = null, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (hint != null) Hint(hint)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ---- Plugins ----

@Composable
fun PluginsCard(ui: PluginsUi, onPickFile: () -> Unit) {
    val isIt = LocalAppStrings.current.isItalian
    val askNotifications = rememberNotificationAsk()
    var browsing by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<AiSkillPlugin?>(null) }
    var removing by remember { mutableStateOf<AiSkillPlugin?>(null) }

    SettingsCard {
        Title(if (isIt) "Plugin" else "Plugins")
        Hint(
            if (isIt) {
                "Aggiungono limiti, avvisi, promemoria e consigli per un obiettivo. Puoi attivarne più di uno: vale il limite più severo. Sono solo testo e non sostituiscono un medico."
            } else {
                "Add limits, warnings, reminders and tips for a food goal. You can switch on several: the stricter limit applies. They are text only and don't replace a doctor."
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { browsing = true }, modifier = Modifier.weight(1f)) {
                Text(if (isIt) "Sfoglia" else "Browse")
            }
            OutlinedButton(onClick = onPickFile, modifier = Modifier.weight(1f)) {
                Text(if (isIt) "Importa file" else "Import file")
            }
        }
        ui.installed.forEach { plugin ->
            InstalledPluginRow(
                plugin = plugin,
                active = plugin.id in ui.activeIds,
                onOpen = { details = plugin },
                onSetActive = { on ->
                    ui.onSetActive(plugin.id, on)
                    if (on && plugin.reminders.isNotEmpty()) askNotifications()
                },
                onDelete = { removing = plugin }
            )
        }
    }

    if (browsing) {
        PluginListDialog(ui, onOpen = { details = it }, onDismiss = { browsing = false })
    }
    details?.let { plugin ->
        val installed = ui.installed.firstOrNull { it.id == plugin.id }
        val listed = ui.catalog.firstOrNull { it.catalogId == plugin.catalogId && plugin.isFromList }
        PluginDetailsDialog(
            plugin = plugin,
            confirmLabel = when {
                installed == null -> if (isIt) "Installa" else "Install"
                listed != null && listed.version > installed.version -> if (isIt) "Aggiorna" else "Update"
                else -> null
            },
            onConfirm = {
                val target = listed ?: plugin
                ui.onInstall(target)
                if (target.reminders.isNotEmpty()) askNotifications()
                details = null
            },
            onDismiss = { details = null }
        )
    }
    removing?.let { plugin ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(if (isIt) "Rimuovere ${plugin.title(true)}?" else "Remove ${plugin.title(false)}?") },
            text = {
                Text(
                    when {
                        plugin.isFromList && isIt -> "Spariscono anche i suoi limiti, avvisi e promemoria. Puoi reinstallarlo dall'elenco."
                        plugin.isFromList -> "Its limits, warnings and reminders go too. You can install it again from the list."
                        isIt -> "Spariscono anche i suoi limiti, avvisi e promemoria. Per riaverlo ti servirà il file."
                        else -> "Its limits, warnings and reminders go too. You'll need the file to get it back."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { ui.onDelete(plugin.id); removing = null }) { Text(if (isIt) "Rimuovi" else "Remove") }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(if (isIt) "Annulla" else "Cancel") }
            }
        )
    }
}

@Composable
private fun InstalledPluginRow(
    plugin: AiSkillPlugin,
    active: Boolean,
    onOpen: () -> Unit,
    onSetActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isIt = LocalAppStrings.current.isItalian
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(plugin.title(isIt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    if (plugin.isFromList) {
                        if (isIt) "Dall'elenco" else "From the list"
                    } else {
                        if (isIt) "Il tuo file" else "Your file"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = active, onCheckedChange = onSetActive)
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = if (isIt) "Rimuovi" else "Remove")
            }
        }
    }
}

@Composable
private fun PluginListDialog(ui: PluginsUi, onOpen: (AiSkillPlugin) -> Unit, onDismiss: () -> Unit) {
    val isIt = LocalAppStrings.current.isItalian
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIt) "Elenco plugin" else "Plugin list") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ui.catalog, key = { it.catalogId }) { plugin ->
                    val installed = ui.installed.firstOrNull { it.id == plugin.id }
                    Surface(
                        onClick = { onOpen(plugin) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(plugin.title(isIt), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Hint(plugin.summary(isIt))
                            if (installed != null) {
                                Text(
                                    if (installed.version < plugin.version) {
                                        if (isIt) "Aggiornamento disponibile" else "Update available"
                                    } else {
                                        if (isIt) "Installato" else "Installed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                item {
                    Column {
                        TextButton(onClick = ui.onCheckForNew, enabled = !ui.checkingForNew) {
                            Text(
                                if (ui.checkingForNew) (if (isIt) "Controllo…" else "Checking…")
                                else (if (isIt) "Cerca nuovi plugin" else "Check for new plugins")
                            )
                        }
                        Hint(
                            if (isIt) "Scarica sempre l'elenco intero: nessuno vede quali plugin guardi o installi."
                            else "Always downloads the whole list, so nobody can see which plugins you look at or install."
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (isIt) "Chiudi" else "Close") } }
    )
}

/** What a plugin changes, before installing or importing it. */
@Composable
private fun PluginDetailsDialog(plugin: AiSkillPlugin, confirmLabel: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val isIt = LocalAppStrings.current.isItalian
    val context = LocalContext.current
    val use24 = LocalUse24HourClock.current
    val locale = LocalAppLocale.current
    var showText by remember(plugin.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(plugin.title(isIt)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (plugin.summary(isIt).isNotBlank()) Text(plugin.summary(isIt), style = MaterialTheme.typography.bodyMedium)
                if (plugin.noteText(isIt).isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(plugin.noteText(isIt), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
                if (plugin.limits.isNotEmpty()) {
                    DetailGroup(if (isIt) "Limiti al giorno" else "Daily limits", plugin.limits.map { limitLine(it) })
                }
                val avoid = plugin.avoid.mapNotNull { FoodFlag.fromId(it) }.sorted()
                if (avoid.isNotEmpty()) {
                    DetailGroup(if (isIt) "Avvisa se un cibo contiene" else "Warns about foods with", listOf(avoid.joinToString { it.label(isIt) }))
                    if (avoid.any { it.isAllergen }) NotAnAllergyCheck()
                }
                if (plugin.reminders.isNotEmpty()) {
                    DetailGroup(
                        if (isIt) "Promemoria" else "Reminders",
                        plugin.reminders.map { "${formatClockTime(LocalTime.of(it.hour, it.minute), use24, locale)}  ${it.label(isIt)}" }
                    )
                }
                if (!plugin.hasAppRules) {
                    Hint(
                        if (isIt) "Solo consigli per l'assistente AI: serve una chiave AI nelle Impostazioni."
                        else "Tips for the AI assistant only: needs an AI key in Settings."
                    )
                }
                TextButton(onClick = { showText = !showText }) {
                    Text(
                        if (showText) (if (isIt) "Nascondi il testo per l'AI" else "Hide the AI text")
                        else (if (isIt) "Mostra il testo inviato all'AI" else "Show the text sent to the AI")
                    )
                }
                if (showText) Text(plugin.instructions, style = MaterialTheme.typography.bodySmall)
                if (plugin.sources.isNotEmpty()) {
                    Text(if (isIt) "Fonti" else "Sources", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    plugin.sources.forEach { url ->
                        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                            Text(Uri.parse(url).host?.removePrefix("www.") ?: url, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { if (confirmLabel != null) Button(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (confirmLabel == null) (if (isIt) "Chiudi" else "Close") else (if (isIt) "Annulla" else "Cancel"))
            }
        }
    )
}

@Composable
private fun DetailGroup(title: String, lines: List<String>) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        lines.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun limitLine(limit: NutrientLimit): String {
    val isIt = LocalAppStrings.current.isItalian
    val spec = LimitCatalog.find(limit.key)
    val unit = when (limit.basis) {
        LimitBasis.ABSOLUTE -> spec?.unit.orEmpty()
        LimitBasis.PERCENT_KCAL -> if (isIt) "% delle calorie" else "% of calories"
        LimitBasis.PER_KG -> if (isIt) "${spec?.unit} per kg di peso" else "${spec?.unit} per kg of body weight"
    }
    return "${spec?.label(isIt) ?: limit.key}: ${LimitTracker.range(limit.min, limit.max, isIt)} $unit"
}

// ---- Limits and foods to avoid ----

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitsCard() {
    val isIt = LocalAppStrings.current.isItalian
    val wellness = LocalWellness.current
    val actions = LocalWellnessActions.current
    val own = wellness.settings.limits
    var editing by remember { mutableStateOf<NutrientLimit?>(null) }
    var adding by remember { mutableStateOf(false) }
    var showAvoid by remember { mutableStateOf(false) }

    SettingsCard {
        Title(if (isIt) "I tuoi limiti" else "Your limits")
        Hint(
            if (isIt) "Un minimo o un massimo al giorno per qualsiasi nutriente. I tuoi hanno la precedenza sui plugin."
            else "A daily minimum or maximum for any nutrient. Yours win over a plugin's."
        )
        own.forEach { limit ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { editing = limit }, modifier = Modifier.weight(1f)) {
                    Text(limitLine(limit), modifier = Modifier.fillMaxWidth())
                }
                IconButton(onClick = { actions.update { it.copy(limits = it.limits - limit) } }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = if (isIt) "Rimuovi limite" else "Remove limit")
                }
            }
        }
        OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (isIt) "Aggiungi un limite" else "Add a limit")
        }
        wellness.limits.limits.forEach { limit ->
            val name = LimitCatalog.find(limit.key)?.label(isIt) ?: limit.key
            if (limit.isConflict) {
                Text("$name: ${conflictText(limit, isIt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else {
                val from = listOfNotNull(limit.minFrom, limit.maxFrom).distinct().filter { it != WellnessState.OWN_SOURCE }
                if (from.isNotEmpty()) {
                    Hint("$name: ${LimitTracker.range(limit.min, limit.max, isIt)} ${LimitCatalog.find(limit.key)?.unit.orEmpty()} (${from.map { limitSourceLabel(it) }.joinToString()})")
                }
                if (limit.stricterThanOwn != null) {
                    Text(
                        if (isIt) "$name: “${limitSourceLabel(limit.stricterThanOwn)}” chiede un limite più severo. Vale il tuo."
                        else "$name: “${limitSourceLabel(limit.stricterThanOwn)}” asks for a stricter limit. Yours applies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberText
                    )
                }
            }
        }
        NeedsWeightNote(wellness.limits.needsWeight)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isIt) "Avvisami se un cibo contiene" else "Warn me about foods with", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Hint(wellness.avoid.sorted().joinToString { it.label(isIt) }.ifEmpty { if (isIt) "Niente per ora" else "Nothing yet" })
            }
            TextButton(onClick = { showAvoid = !showAvoid }) {
                Text(if (showAvoid) (if (isIt) "Fatto" else "Done") else (if (isIt) "Modifica" else "Edit"))
            }
        }
        if (showAvoid) {
            val fromPlugins = wellness.activePlugins.flatMap { it.avoid }.toSet()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FoodFlag.entries.forEach { flag ->
                    val chosen = flag.id in wellness.settings.avoid
                    FilterChip(
                        selected = chosen || flag.id in fromPlugins,
                        enabled = chosen || flag.id !in fromPlugins,
                        onClick = { actions.update { it.copy(avoid = if (chosen) it.avoid - flag.id else it.avoid + flag.id) } },
                        label = { Text("${flag.emoji} ${flag.label(isIt)}") }
                    )
                }
            }
            if (fromPlugins.isNotEmpty()) {
                Hint(if (isIt) "Quelli in grigio arrivano da un plugin attivo." else "Greyed-out ones come from a plugin that is switched on.")
            }
        }
        if (showAvoid || wellness.avoid.any { it.isAllergen }) NotAnAllergyCheck()
    }

    if (adding || editing != null) {
        LimitEditorDialog(
            initial = editing,
            onDismiss = { adding = false; editing = null },
            onSave = { limit ->
                val old = editing
                actions.update { settings -> settings.copy(limits = settings.limits.filter { it != old && it.key != limit.key } + limit) }
                adding = false
                editing = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitEditorDialog(initial: NutrientLimit?, onDismiss: () -> Unit, onSave: (NutrientLimit) -> Unit) {
    val isIt = LocalAppStrings.current.isItalian
    var key by remember { mutableStateOf(initial?.key ?: "sodium_mg") }
    var basis by remember { mutableStateOf(initial?.basis ?: LimitBasis.ABSOLUTE) }
    var minText by remember { mutableStateOf(initial?.min?.let { LimitTracker.number(it) }.orEmpty()) }
    var maxText by remember { mutableStateOf(initial?.max?.let { LimitTracker.number(it) }.orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val spec = LimitCatalog.find(key)
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    val min = parse(minText)
    val max = parse(maxText)
    val badNumber = (minText.isNotBlank() && min == null) || (maxText.isNotBlank() && max == null)
    val upsideDown = min != null && max != null && min > max
    val allowed = buildList {
        add(LimitBasis.ABSOLUTE)
        if (LimitCatalog.kcalPerGram(key) != null) add(LimitBasis.PERCENT_KCAL)
        if (spec?.unit != "kcal") add(LimitBasis.PER_KG)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIt) "Limite al giorno" else "Daily limit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("${spec?.label(isIt)} (${spec?.unit})")
                    }
                    DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                        LimitCatalog.nutrients.filter { it.key != "salt_g" }.forEach { option ->
                            DropdownMenuItem(
                                text = { Text("${option.label(isIt)} (${option.unit})") },
                                onClick = {
                                    key = option.key
                                    basis = LimitBasis.ABSOLUTE
                                    picking = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it },
                        label = { Text(if (isIt) "Almeno" else "At least") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it },
                        label = { Text(if (isIt) "Al massimo" else "At most") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (allowed.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowed.forEach { option ->
                            FilterChip(
                                selected = basis == option,
                                onClick = { basis = option },
                                label = {
                                    Text(
                                        when (option) {
                                            LimitBasis.ABSOLUTE -> spec?.unit.orEmpty()
                                            LimitBasis.PERCENT_KCAL -> if (isIt) "% delle calorie" else "% of calories"
                                            LimitBasis.PER_KG -> if (isIt) "per kg di peso" else "per kg of weight"
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
                if (key == NutrientKnowledge.KCAL) {
                    Hint(
                        if (isIt) "Se imposti solo un massimo sopra l'obiettivo giornaliero, l'obiettivo viene usato automaticamente come minimo."
                        else "Setting only a max above your daily target automatically uses your daily target as the minimum."
                    )
                }
                if (upsideDown || badNumber) {
                    Text(
                        when {
                            badNumber -> if (isIt) "Scrivi solo numeri." else "Use numbers only."
                            else -> if (isIt) "Il minimo è più alto del massimo." else "The minimum is higher than the maximum."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Hint(if (isIt) "Lascia vuoto quello che non ti serve." else "Leave blank whichever you don't need.")
            }
        },
        confirmButton = {
            Button(
                enabled = (min != null || max != null) && !upsideDown && !badNumber,
                onClick = { onSave(NutrientLimit(key, min, max, basis)) }
            ) { Text(if (isIt) "Salva" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isIt) "Annulla" else "Cancel") } }
    )
}

// ---- What the app shows ----

@Composable
fun DisplayChoicesCard() {
    val isIt = LocalAppStrings.current.isItalian
    val settings = LocalWellness.current.settings
    val actions = LocalWellnessActions.current
    SettingsCard {
        Title(if (isIt) "Cosa mostrare" else "What to show")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (isIt) "Tema app" else "App theme",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.appTheme != "classic",
                    onClick = { actions.update { it.copy(appTheme = "new_year") } },
                    label = { Text(if (isIt) "🎆 Capodanno" else "🎆 New Year") }
                )
                FilterChip(
                    selected = settings.appTheme == "classic",
                    onClick = { actions.update { it.copy(appTheme = "classic") } },
                    label = { Text(if (isIt) "🥐 Forno Classico" else "🥐 Classic Bakery") }
                )
            }
        }
        SwitchRow(
            label = if (isIt) "Timer del digiuno" else "Fasting timer",
            checked = settings.fastingEnabled,
            onChange = { on -> actions.update { it.copy(fastingEnabled = on) } }
        )
        SwitchRow(
            label = if (isIt) "Tracciamento acqua" else "Water tracking",
            hint = if (isIt) {
                "Se spento, nasconde i ml nel Diario, nel widget e nel compagno. I promemoria acqua restano attivi."
            } else {
                "When off, hides ml in the Diary, widget and companion. Water reminders stay active."
            },
            checked = settings.waterTrackingEnabled,
            onChange = { on -> actions.update { it.copy(waterTrackingEnabled = on) } }
        )
        SwitchRow(
            label = if (isIt) "Nascondi calorie e macro" else "Hide calories and macros",
            hint = if (isIt) {
                "Nel Diario, in dispensa, calendario, widget e promemoria. Restano nei Progressi, qui e dove controlli una stima o un'etichetta."
            } else {
                "In the Diary, pantry, calendar, widget and reminders. They stay in Insights, here, and where you check an estimate or a label."
            },
            checked = settings.hideNumbers,
            onChange = { on -> actions.update { it.copy(hideNumbers = on) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MealTimesCard() {
    val s = LocalAppStrings.current
    val isIt = s.isItalian
    val locale = LocalAppLocale.current
    val use24 = LocalUse24HourClock.current
    val schedule = LocalWellness.current.settings.mealSchedule
    val actions = LocalWellnessActions.current
    var editingSlot by remember { mutableStateOf<MealSlot?>(null) }

    val fmt: (Int) -> String = { min ->
        val clamped = min.coerceIn(0, 24 * 60 - 1)
        formatClockTime(LocalTime.of(clamped / 60, clamped % 60), use24, locale)
    }

    SettingsCard {
        Title(if (isIt) "Orari dei pasti" else "Meal times")
        Hint(
            if (isIt) {
                "Usati per scegliere il pasto attivo e l'ora predefinita quando registri. Predefiniti in stile italiano."
            } else {
                "Used for the active meal slot and default log times. Defaults follow Italian meal hours."
            }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MealSlot.entries.forEach { slot ->
                val timeLabel = formatClockTime(schedule.typicalTime(slot), use24, locale)
                AssistChip(
                    onClick = { editingSlot = slot },
                    label = { Text("${slot.localizedLabel(s)} · $timeLabel") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    }
                )
            }
        }
        val bLabel = MealSlot.BREAKFAST.localizedLabel(s)
        val lLabel = MealSlot.LUNCH.localizedLabel(s)
        val snLabel = MealSlot.SNACK.localizedLabel(s)
        val dLabel = MealSlot.DINNER.localizedLabel(s)
        Hint(
            if (isIt) {
                "Fasce attive: $bLabel < ${fmt(schedule.lunchStartMin)} · $lLabel ${fmt(schedule.lunchStartMin)}–${fmt(schedule.snackStartMin)} · $snLabel ${fmt(schedule.snackStartMin)}–${fmt(schedule.dinnerStartMin)} · $dLabel ${fmt(schedule.dinnerStartMin)}+"
            } else {
                "Active windows: $bLabel < ${fmt(schedule.lunchStartMin)} · $lLabel ${fmt(schedule.lunchStartMin)}–${fmt(schedule.snackStartMin)} · $snLabel ${fmt(schedule.snackStartMin)}–${fmt(schedule.dinnerStartMin)} · $dLabel ${fmt(schedule.dinnerStartMin)}+"
            }
        )
        if (schedule != MealSchedule.ITALY_DEFAULT) {
            TextButton(onClick = { actions.update { it.copy(mealSchedule = MealSchedule.ITALY_DEFAULT) } }) {
                Text(if (isIt) "Ripristina orari italiani" else "Reset to Italy defaults")
            }
        }
    }

    editingSlot?.let { slot ->
        val current = schedule.typicalTime(slot)
        val pickerState = rememberTimePickerState(
            initialHour = current.hour,
            initialMinute = current.minute,
            is24Hour = use24
        )
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text(slot.localizedLabel(s)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val picked = LocalTime.of(pickerState.hour, pickerState.minute)
                    actions.update { it.copy(mealSchedule = it.mealSchedule.withTime(slot, picked)) }
                    editingSlot = null
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text(if (isIt) "Annulla" else "Cancel") }
            }
        )
    }
}

// ---- Custom reminders ----

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomRemindersSection() {
    val isIt = LocalAppStrings.current.isItalian
    val use24 = LocalUse24HourClock.current
    val locale = LocalAppLocale.current
    val wellness = LocalWellness.current
    val actions = LocalWellnessActions.current
    val askNotifications = rememberNotificationAsk()
    var editing by remember { mutableStateOf<CustomReminder?>(null) }
    val ownIds = wellness.settings.reminders.map { it.id }.toSet()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (isIt) "I tuoi promemoria" else "Your own reminders", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        wellness.reminders.forEach { reminder ->
            val isOwn = reminder.id in ownIds
            val days = if (reminder.days.isEmpty()) "" else reminder.days.sorted().joinToString(" ", prefix = " • ") {
                DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (isOwn) editing = reminder }, enabled = isOwn, modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(reminder.label(isIt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Hint(
                            formatClockTime(LocalTime.of(reminder.hour, reminder.minute), use24, locale) + days +
                                if (isOwn) "" else if (isIt) " • da un plugin" else " • from a plugin"
                        )
                    }
                }
                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = { on ->
                        actions.update { settings ->
                            if (isOwn) {
                                settings.copy(reminders = settings.reminders.map { if (it.id == reminder.id) it.copy(enabled = on) else it })
                            } else {
                                settings.copy(
                                    mutedPluginReminders = if (on) settings.mutedPluginReminders - reminder.id else settings.mutedPluginReminders + reminder.id
                                )
                            }
                        }
                        if (on) askNotifications()
                    }
                )
            }
        }
        OutlinedButton(
            onClick = { editing = CustomReminder(id = "own-${System.currentTimeMillis()}", text = "", hour = 16, minute = 0) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (isIt) "Aggiungi promemoria" else "Add a reminder") }
        Hint(
            if (isIt) "Android può ritardarli di qualche minuto o più. Non usarli per i medicinali."
            else "Android can delay these by several minutes or more. Don't rely on them for medicines."
        )
    }

    editing?.let { reminder ->
        val isNew = reminder.id !in ownIds
        var text by remember(reminder.id) { mutableStateOf(reminder.text) }
        var days by remember(reminder.id) { mutableStateOf(reminder.days) }
        val time = rememberTimePickerState(initialHour = reminder.hour, initialMinute = reminder.minute, is24Hour = use24)
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isIt) "Promemoria" else "Reminder") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(200) },
                        label = { Text(if (isIt) "Testo" else "Text") },
                        placeholder = { Text(if (isIt) "es. Spuntino proteico" else "e.g. Protein snack") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TimePicker(state = time)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = day.value in days,
                                onClick = { days = if (day.value in days) days - day.value else days + day.value },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, locale)) }
                            )
                        }
                    }
                    Hint(if (isIt) "Nessun giorno scelto = ogni giorno." else "No day picked means every day.")
                }
            },
            confirmButton = {
                Button(
                    enabled = text.isNotBlank(),
                    onClick = {
                        val saved = reminder.copy(text = text.trim(), hour = time.hour, minute = time.minute, days = if (days.size == 7) emptySet() else days, enabled = true)
                        actions.update { settings -> settings.copy(reminders = settings.reminders.filter { it.id != saved.id } + saved) }
                        askNotifications()
                        editing = null
                    }
                ) { Text(if (isIt) "Salva" else "Save") }
            },
            dismissButton = {
                Row {
                    if (!isNew) {
                        TextButton(onClick = {
                            actions.update { settings -> settings.copy(reminders = settings.reminders.filter { it.id != reminder.id }) }
                            editing = null
                        }) { Text(if (isIt) "Elimina" else "Delete") }
                    }
                    TextButton(onClick = { editing = null }) { Text(if (isIt) "Annulla" else "Cancel") }
                }
            }
        )
    }
}
