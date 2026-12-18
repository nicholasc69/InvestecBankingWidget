package com.example.wear.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.wear.compose.foundation.LocalAmbientModeManager
import androidx.wear.compose.foundation.rememberAmbientModeManager
import dagger.hilt.android.AndroidEntryPoint

/**
 * Entry Activity for the Wear OS banking app.
 *
 * Instantiates and provides [LocalAmbientModeManager] once at the root of the Compose hierarchy
 * before rendering [WearBankingAppUi].
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val ambientModeManager = rememberAmbientModeManager()
            CompositionLocalProvider(LocalAmbientModeManager provides ambientModeManager) {
                WearBankingAppUi()
            }
        }
    }
}
