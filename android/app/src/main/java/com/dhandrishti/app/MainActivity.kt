package com.dhandrishti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.dhandrishti.app.data.SettingsRepository
import com.dhandrishti.app.ui.nav.AppNav
import com.dhandrishti.app.ui.theme.DhanDrishtiTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsRepo: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DhanDrishtiTheme {
                val settings by settingsRepo.settings.collectAsState(initial = null)
                settings?.let { AppNav(startOnboarding = !it.onboarded) }
            }
        }
    }
}
