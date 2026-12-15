package com.dhandrishti.app.ui.nav

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.stringResource
import com.dhandrishti.app.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dhandrishti.app.ui.components.PlaceholderScreen
import com.dhandrishti.app.ui.home.HomeScreen
import com.dhandrishti.app.ui.home.CaptureControls
import com.dhandrishti.app.ui.passport.PassportScreen
import com.dhandrishti.app.ui.onboarding.OnboardingScreen
import com.dhandrishti.app.ui.integrity.IntegrityScreen
import com.dhandrishti.app.ui.ledger.LedgerScreen
import com.dhandrishti.app.ui.calibrate.CalibrationScreen
import com.dhandrishti.app.ui.components.BigOutlinedButton
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val UDHAAR = "udhaar"
    const val STOCK = "stock"
    const val PASSPORT = "passport"
    const val INTEGRITY = "integrity"
    const val SETTINGS = "settings"
    const val CALIBRATE = "calibrate"
}

private data class Tab(val route: String, @param:StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.nav_live, Icons.Filled.Home),
    Tab(Routes.LEDGER, R.string.nav_ledger, Icons.AutoMirrored.Filled.List),
    Tab(Routes.PASSPORT, R.string.nav_passport, Icons.Filled.QrCode),
    Tab(Routes.INTEGRITY, R.string.nav_integrity, Icons.Filled.VerifiedUser),
    Tab(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun AppNav(startOnboarding: Boolean) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    Scaffold(
        bottomBar = {
            if (current != Routes.ONBOARDING) NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true; restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.label)) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME, Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onDone = { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } })
            }
            composable(Routes.HOME) { HomeScreen(captureControls = { CaptureControls() }) }
            composable(Routes.LEDGER) { LedgerScreen() }
            composable(Routes.UDHAAR) { PlaceholderScreen("Udhaar book") }
            composable(Routes.STOCK) { PlaceholderScreen("Stock") }
            composable(Routes.PASSPORT) { PassportScreen() }
            composable(Routes.INTEGRITY) { IntegrityScreen() }
            composable(Routes.SETTINGS) {
                Column(Modifier.padding(16.dp)) {
                    BigOutlinedButton(stringResource(R.string.calib_title)) { nav.navigate(Routes.CALIBRATE) }
                }
            }
            composable(Routes.CALIBRATE) { CalibrationScreen(onDone = { nav.popBackStack() }) }
        }
    }
}
