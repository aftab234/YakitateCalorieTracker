package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.domain.nutrition.EntryRenamer
import com.aftab234.yakitate.ui.i18n.LocalAppStrings

/**
 * Renames a Kitchen & Pantry food or a recipe. When it has been logged, a checkbox also renames
 * its entries in the diary.
 */
@Composable
fun RenameEntryDialog(
    currentName: String,
    countDiaryEntries: suspend () -> Int,
    onDismiss: () -> Unit,
    onRename: (newName: String, alsoInDiary: Boolean) -> Unit
) {
    val s = LocalAppStrings.current
    val isIt = s.isItalian
    var name by remember(currentName) { mutableStateOf(currentName) }
    var alsoInDiary by remember(currentName) { mutableStateOf(false) }
    var diaryCount by remember(currentName) { mutableIntStateOf(0) }
    LaunchedEffect(currentName) { diaryCount = runCatching { countDiaryEntries() }.getOrDefault(0) }
    val clean = EntryRenamer.clean(name)
    val canSave = clean.isNotEmpty() && clean != currentName

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIt) "Rinomina" else "Rename") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isIt) "Nome" else "Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
                if (diaryCount > 0) {
                    DiaryRenameCheckbox(
                        checked = alsoInDiary,
                        onCheckedChange = { alsoInDiary = it },
                        label = when {
                            isIt && diaryCount == 1 -> "Rinomina anche la voce già registrata nel diario"
                            isIt -> "Rinomina anche le $diaryCount voci già registrate nel diario"
                            diaryCount == 1 -> "Also rename the entry already logged in your diary"
                            else -> "Also rename the $diaryCount entries already logged in your diary"
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onRename(clean, alsoInDiary && diaryCount > 0) }, enabled = canSave) {
                Text(if (isIt) "Rinomina" else "Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

/** A checkbox whose whole row is tappable. */
@Composable
fun DiaryRenameCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
