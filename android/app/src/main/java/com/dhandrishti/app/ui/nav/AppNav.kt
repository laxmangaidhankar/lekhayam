package com.dhandrishti.app.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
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

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val UDHAAR = "udhaar"
    const val STOCK = "stock"
    const val PASSPORT = "passport"
    const val INTEGRITY = "integrity"
    const val SETTINGS = "settings"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Live", Icons.Filled.Home),
    Tab(Routes.LEDGER, "Ledger", Icons.Filled.List),
    Tab(Routes.PASSPORT, "Passport", Icons.Filled.QrCode),
    Tab(Routes.INTEGRITY, "Integrity", Icons.Filled.VerifiedUser),
    Tab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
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
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME, Modifier.padding(padding)) {
            composable(Routes.ONBOARDING) { PlaceholderScreen("Onboarding") }
            composable(Routes.HOME) { PlaceholderScreen("Live") }
            composable(Routes.LEDGER) { PlaceholderScreen("Ledger") }
            composable(Routes.UDHAAR) { PlaceholderScreen("Udhaar book") }
            composable(Routes.STOCK) { PlaceholderScreen("Stock") }
            composable(Routes.PASSPORT) { PlaceholderScreen("Passport") }
            composable(Routes.INTEGRITY) { PlaceholderScreen("Integrity") }
            composable(Routes.SETTINGS) { PlaceholderScreen("Settings") }
        }
    }
}
