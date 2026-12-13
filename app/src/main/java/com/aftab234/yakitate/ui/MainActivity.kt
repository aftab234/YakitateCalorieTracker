package com.aftab234.yakitate.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aftab234.yakitate.YakitateApp
import com.aftab234.yakitate.ui.theme.YakitateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as YakitateApp).container
        setContent {
            YakitateTheme {
                val vm: YakitateViewModel = viewModel(
                    factory = YakitateViewModel.Factory(
                        repository = container.repository,
                        updateChecker = container.updateChecker
                    )
                )
                YakitateNavHost(viewModel = vm)
            }
        }
    }
}
