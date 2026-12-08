package com.mecut.track.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mecut.track.container
import com.mecut.track.ui.components.JejakBottomBar
import com.mecut.track.ui.components.NavItem
import com.mecut.track.ui.detail.DetailScreen
import com.mecut.track.ui.history.HistoryScreen
import com.mecut.track.ui.record.RecordScreen
import com.mecut.track.ui.settings.SettingsScreen
import com.mecut.track.ui.share.ShareScreen

private val tabs = listOf(
    NavItem("record", "Aktivitas", Icons.AutoMirrored.Rounded.DirectionsRun),
    NavItem("history", "Riwayat", Icons.Rounded.CalendarMonth),
    NavItem("settings", "Pengaturan", Icons.Rounded.Tune),
)

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun JejakNavHost() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val live by LocalContext.current.container.trackingManager.state.collectAsStateWithLifecycle()
    // While recording, the map owns the whole screen.
    val showBar = tabs.any { it.route == route } && !live.isActive

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Each screen handles system-bar insets itself; avoid double bottom padding.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { if (showBar) JejakBottomBar(tabs, route) { nav.switchTab(it.route) } },
    ) { padding ->
        NavHost(nav, startDestination = "record", modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable("record") {
                RecordScreen(
                    snackbar,
                    onFinished = { id -> nav.navigate("detail/$id") },
                    onOpenActivity = { id -> nav.navigate("detail/$id") },
                    onOpenHistory = { nav.switchTab("history") },
                )
            }
            composable("history") {
                HistoryScreen(onOpen = { nav.navigate("detail/$it") }, onStartNew = { nav.switchTab("record") })
            }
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
