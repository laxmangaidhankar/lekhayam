package com.dhandrishti.app.ui.nav

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.navigation.NavHostController
import com.dhandrishti.app.ui.theme.Ink
import com.dhandrishti.app.ui.theme.Muted
import com.dhandrishti.app.ui.theme.Paper
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dhandrishti.app.R
import com.dhandrishti.app.ui.calibrate.CalibrationScreen
import com.dhandrishti.app.ui.home.HomeScreen
import com.dhandrishti.app.ui.ledger.LedgerScreen
import com.dhandrishti.app.ui.settings.SettingsScreen
import com.dhandrishti.app.ui.udhaar.UdhaarScreen

object Routes {
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val UDHAAR = "udhaar"
    const val SETTINGS = "settings"
    const val CALIBRATE = "calibrate"
}

private data class Tab(val route: String, @param:StringRes val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, R.string.nav_live, Icons.Filled.Home),
    Tab(Routes.LEDGER, R.string.nav_ledger, Icons.AutoMirrored.Filled.List),
    Tab(Routes.UDHAAR, R.string.nav_udhaar, Icons.Filled.MenuBook),
    Tab(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun AppNav(onLock: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Paper) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route,
                        onClick = { nav.goTab(tab.route) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Paper, indicatorColor = Ink, selectedTextColor = Ink,
                            unselectedIconColor = Muted, unselectedTextColor = Muted,
                        ),
                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.label)) },
                        label = { Text(stringResource(tab.label)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, Modifier.padding(padding)) {
            composable(Routes.HOME) { HomeScreen(onSetupCamera = { nav.navigate(Routes.CALIBRATE) }, onSeeAll = { nav.goTab(Routes.LEDGER) }) }
            composable(Routes.LEDGER) { LedgerScreen() }
            composable(Routes.UDHAAR) { UdhaarScreen() }
            composable(Routes.SETTINGS) { SettingsScreen(onSetupCamera = { nav.navigate(Routes.CALIBRATE) }, onLock = onLock) }
            composable(Routes.CALIBRATE) { CalibrationScreen(onDone = { nav.popBackStack() }) }
        }
    }
}

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true; restoreState = true
}
