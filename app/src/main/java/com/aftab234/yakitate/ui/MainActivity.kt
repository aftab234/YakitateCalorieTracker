package com.aftab234.yakitate.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aftab234.yakitate.YakitateApp
import com.aftab234.yakitate.ui.theme.AppThemeStyle
import com.aftab234.yakitate.ui.theme.YakitateTheme
import com.aftab234.yakitate.ui.widget.YakitateWidgetProvider

class MainActivity : ComponentActivity() {
    private var widgetLaunchAction by mutableStateOf<String?>(null)
    private var sharedAiText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntent(intent)
        val container = (application as YakitateApp).container
        setContent {
            val vm: YakitateViewModel = viewModel(
                factory = YakitateViewModel.Factory(
                    repository = container.repository,
                    updateChecker = container.updateChecker
                )
            )
            val wellness by vm.wellness.collectAsState()
            YakitateTheme(themeStyle = AppThemeStyle.fromId(wellness.settings.appTheme)) {
                YakitateNavHost(
                    viewModel = vm,
                    launchAction = widgetLaunchAction,
                    onConsumeLaunchAction = { widgetLaunchAction = null },
                    sharedAiText = sharedAiText,
                    onConsumeSharedAiText = { sharedAiText = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        widgetLaunchAction = intent?.getStringExtra(YakitateWidgetProvider.EXTRA_LAUNCH_ACTION)
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!shared.isNullOrEmpty()) {
                sharedAiText = shared
            }
        }
    }
}
