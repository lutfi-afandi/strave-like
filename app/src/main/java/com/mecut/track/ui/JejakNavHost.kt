package com.mecut.track.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mecut.track.ui.detail.DetailScreen
import com.mecut.track.ui.history.HistoryScreen
import com.mecut.track.ui.record.RecordScreen
import com.mecut.track.ui.settings.SettingsScreen
import com.mecut.track.ui.share.ShareScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("record", "Rekam", Icons.Rounded.FiberManualRecord),
    Tab("history", "Riwayat", Icons.Rounded.History),
    Tab("settings", "Pengaturan", Icons.Rounded.Settings),
)

@Composable
fun JejakNavHost() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "record", modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable("record") {
                RecordScreen(snackbar, onFinished = { id -> nav.navigate("detail/$id") })
            }
            composable("history") { HistoryScreen(onOpen = { nav.navigate("detail/$it") }) }
            composable("settings") { SettingsScreen() }
            composable("detail/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                DetailScreen(
                    activityId = it.arguments!!.getLong("id"),
                    onBack = { nav.popBackStack() },
                    onShare = { id -> nav.navigate("share/$id") },
                )
            }
            composable("share/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                ShareScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
            }
        }
    }
}
