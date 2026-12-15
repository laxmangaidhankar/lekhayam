package com.dhandrishti.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.dhandrishti.app.capture.CaptureService
import com.dhandrishti.app.data.ProfileRepository
import com.dhandrishti.app.ui.auth.LoginScreen
import com.dhandrishti.app.ui.auth.RegistrationScreen
import com.dhandrishti.app.ui.nav.AppNav
import com.dhandrishti.app.ui.theme.DhanDrishtiTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** First run: registration. Every later start: mobile + PIN login. Then the app. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var profiles: ProfileRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DhanDrishtiTheme {
                val registered by profiles.isRegistered.collectAsState(initial = null)
                val profile by profiles.profile.collectAsState(initial = null)
                var unlocked by rememberSaveable { mutableStateOf(false) }
                when {
                    registered == null || profile == null -> Unit
                    registered == false -> RegistrationScreen(profiles, onDone = { unlocked = true })
                    !unlocked -> LoginScreen(profiles, profile!!, onSuccess = { unlocked = true })
                    else -> AppNav(onLock = {
                        CaptureService.stop(this@MainActivity)
                        unlocked = false
                    })
                }
            }
        }
    }
}
