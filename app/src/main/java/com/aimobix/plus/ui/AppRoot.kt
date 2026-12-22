package com.aimobix.plus.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aimobix.plus.ui.components.str
import com.aimobix.plus.ui.home.HomeScreen
import com.aimobix.plus.ui.logs.LogsScreen
import com.aimobix.plus.ui.profile.ProfileScreen
import com.aimobix.plus.ui.services.ServicesScreen
import com.aimobix.plus.ui.settings.SettingsScreen

private data class Destination(val route: String, val titleRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val destinations = listOf(
    Destination("home", com.aimobix.plus.R.string.nav_home, Icons.Filled.Home),
    Destination("services", com.aimobix.plus.R.string.nav_services, Icons.Filled.Dns),
    Destination("settings", com.aimobix.plus.R.string.nav_settings, Icons.Filled.Settings),
    Destination("logs", com.aimobix.plus.R.string.nav_logs, Icons.Filled.ReceiptLong),
    Destination("profile", com.aimobix.plus.R.string.nav_profile, Icons.Filled.Person)
)

@Composable
fun AppRoot() {
    val navController: NavHostController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            if (currentRoute != destination.route) {
                                navController.navigate(destination.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(destination.icon, contentDescription = null) },
                        label = {
                            Text(
                                str(destination.titleRes),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(onNavigateToServices = { navController.navigate("services") })
            }
            composable("services") {
                ServicesScreen(onNavigateToSettings = { navController.navigate("settings") })
            }
            composable("settings") {
                SettingsScreen(onNavigateToLogs = { navController.navigate("logs") })
            }
            composable("logs") {
                LogsScreen()
            }
            composable("profile") {
                ProfileScreen(onNavigateToSettings = { navController.navigate("settings") })
            }
        }
    }
}
