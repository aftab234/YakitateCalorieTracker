package com.aftab234.yakitate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.data.vision.AiErrorSummary
import com.aftab234.yakitate.ui.i18n.LocalAppStrings

/** An AI failure in plain words, one line per provider, with the technical text behind "Show details". */
@Composable
fun AiErrorText(
    message: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.error
) {
    val isIt = LocalAppStrings.current.isItalian
    val full = message.trim()
    val summary = remember(full, isIt) { AiErrorSummary.summarize(full, isIt) }
    var showDetails by remember(full) { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(summary, color = color, style = MaterialTheme.typography.bodySmall)
        if (summary != full) {
            TextButton(onClick = { showDetails = !showDetails }, contentPadding = PaddingValues(0.dp)) {
                Text(
                    when {
                        showDetails && isIt -> "Nascondi dettagli"
                        showDetails -> "Hide details"
                        isIt -> "Mostra dettagli"
                        else -> "Show details"
                    },
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (showDetails) {
                SelectionContainer {
                    Text(full, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
