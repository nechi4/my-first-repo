package com.nktai.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.nktai.app.R
import com.nktai.app.ui.screens.detail.RecordingDetailScreen
import com.nktai.app.ui.screens.home.HomeScreen
import com.nktai.app.ui.screens.importfile.ImportScreen
import com.nktai.app.ui.screens.record.RecordScreen
import com.nktai.app.ui.screens.settings.SettingsScreen

private data class BottomTab(val destination: Destination, val icon: androidx.compose.ui.graphics.vector.ImageVector, val labelRes: Int)

private val bottomTabs = listOf(
    BottomTab(Destination.Home, Icons.Default.List, R.string.nav_recordings),
    BottomTab(Destination.Record, Icons.Default.Mic, R.string.nav_record),
    BottomTab(Destination.Import, Icons.Default.UploadFile, R.string.nav_import),
    BottomTab(Destination.Settings, Icons.Default.Settings, R.string.nav_settings)
)

@Composable
fun NktNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            val onTopLevelRoute = bottomTabs.any { tab -> currentRoute?.hierarchy?.any { it.route == tab.destination.route } == true }
            if (onTopLevelRoute) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute?.hierarchy?.any { it.route == tab.destination.route } == true,
                            onClick = {
                                navController.navigate(tab.destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Destination.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Destination.Home.route) {
                HomeScreen(onOpenRecording = { id -> navController.navigate(Destination.Detail.createRoute(id)) })
            }
            composable(Destination.Record.route) { RecordScreen() }
            composable(Destination.Import.route) {
                ImportScreen(onImported = { id -> navController.navigate(Destination.Detail.createRoute(id)) })
            }
            composable(Destination.Settings.route) { SettingsScreen() }
            composable(
                Destination.Detail.route,
                arguments = listOf(navArgument(Destination.Detail.ARG_RECORDING_ID) { type = NavType.StringType })
            ) {
                RecordingDetailScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
