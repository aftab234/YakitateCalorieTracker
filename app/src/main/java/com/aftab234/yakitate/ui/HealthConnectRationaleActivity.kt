package com.aftab234.yakitate.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aftab234.yakitate.ui.theme.YakitateTheme
import java.util.Locale

class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val isItalian = Locale.getDefault().language.equals("it", ignoreCase = true)
        setContent {
            YakitateTheme {
                Scaffold { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isItalian) {
                                "Privacy e Google Health Connect — Yakitate"
                            } else {
                                "Google Health Connect Privacy — Yakitate"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isItalian) {
                                "Yakitate funziona al 100% in locale sul tuo dispositivo e non invia alcun dato sanitario o alimentare a server esterni."
                            } else {
                                "Yakitate runs 100% locally on your device and never uploads health, nutrition, or weight data to external servers."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isItalian) {
                                "• Lettura (Passi, Calorie Attive, Allenamenti, Peso): mostra la tua attività giornaliera in Diario/Analisi e importa le pesate dallo smartwatch.\n" +
                                    "• Scrittura opzionale (Nutrizione, Idratazione, Peso, Allenamenti): sincronizza in locale i pasti, la caffeina, l'acqua e gli allenamenti registrati in Yakitate."
                            } else {
                                "• Read (Steps, Active Calories, Workouts, Weight): displays your daily movement in Diary & Insights and imports weigh-ins from your wearable.\n" +
                                    "• Optional Write (Nutrition, Hydration, Weight, Workouts): syncs logged meals, caffeine, water intake, and workouts locally on your device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isItalian) "Chiudi" else "Close")
                        }
                    }
                }
            }
        }
    }
}
