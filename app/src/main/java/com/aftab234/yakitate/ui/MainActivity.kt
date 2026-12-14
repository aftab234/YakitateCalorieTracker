package com.aftab234.yakitate.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aftab234.yakitate.YakitateApp
import com.aftab234.yakitate.ui.theme.YakitateTheme
import com.aftab234.yakitate.ui.widget.YakitateWidgetProvider

class MainActivity : ComponentActivity() {
    private var widgetLaunchAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        widgetLaunchAction = intent?.getStringExtra(YakitateWidgetProvider.EXTRA_LAUNCH_ACTION)
        val container = (application as YakitateApp).container
        setContent {
            YakitateTheme {
                val vm: YakitateViewModel = viewModel(
                    factory = YakitateViewModel.Factory(
                        repository = container.repository,
                        updateChecker = container.updateChecker
                    )
                )
                YakitateNavHost(
                    viewModel = vm,
                    launchAction = widgetLaunchAction,
                    onConsumeLaunchAction = { widgetLaunchAction = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetLaunchAction = intent.getStringExtra(YakitateWidgetProvider.EXTRA_LAUNCH_ACTION)
    }
}
