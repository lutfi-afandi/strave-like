package com.mecut.track.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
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

private val tabRoutes = tabs.map { it.route }.toSet()
private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes

// Material motion timings: the outgoing screen fades quickly, the incoming one takes the rest.
private const val MOTION_MS = 300
private const val OUT_MS = 90
private val emphasized = FastOutSlowInEasing

/** Fade through (tabs): siblings with no spatial relation, so no slide, just a soft zoom in. */
private val fadeThroughIn = fadeIn(tween(MOTION_MS - OUT_MS, delayMillis = OUT_MS, easing = LinearOutSlowInEasing)) +
    scaleIn(tween(MOTION_MS - OUT_MS, delayMillis = OUT_MS, easing = emphasized), initialScale = 0.92f)
private val fadeThroughOut = fadeOut(tween(OUT_MS, easing = FastOutLinearInEasing))

/** Shared axis X (drill-down): forward slides in from the right, back reverses it. */
private fun sharedAxisIn(slidePx: Int, forward: Boolean) =
    slideInHorizontally(tween(MOTION_MS, easing = emphasized)) { if (forward) slidePx else -slidePx } +
        fadeIn(tween(MOTION_MS - OUT_MS, delayMillis = OUT_MS, easing = LinearOutSlowInEasing))
private fun sharedAxisOut(slidePx: Int, forward: Boolean) =
    slideOutHorizontally(tween(MOTION_MS, easing = emphasized)) { if (forward) -slidePx else slidePx } +
        fadeOut(tween(OUT_MS, easing = FastOutLinearInEasing))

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
        val slide = with(LocalDensity.current) { 30.dp.roundToPx() }
        NavHost(
            nav, startDestination = "record",
            modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
            enterTransition = { if (betweenTabs()) fadeThroughIn else sharedAxisIn(slide, forward = true) },
            exitTransition = { if (betweenTabs()) fadeThroughOut else sharedAxisOut(slide, forward = true) },
            popEnterTransition = { if (betweenTabs()) fadeThroughIn else sharedAxisIn(slide, forward = false) },
            popExitTransition = { if (betweenTabs()) fadeThroughOut else sharedAxisOut(slide, forward = false) },
        ) {
            composable("record") {
                RecordScreen(
                    snackbar,
                    onFinished = { id -> nav.navigate("detail/$id?fresh=true") },
                    onOpenActivity = { id -> nav.navigate("detail/$id") },
                    onOpenHistory = { nav.switchTab("history") },
                )
            }
            composable("history") {
                HistoryScreen(onOpen = { nav.navigate("detail/$it") }, onStartNew = { nav.switchTab("record") })
            }
            composable("settings") { SettingsScreen() }
            composable(
                "detail/{id}?fresh={fresh}",
                listOf(
                    navArgument("id") { type = NavType.LongType },
                    // true only when arriving straight from a finished recording → asks for a title.
                    navArgument("fresh") { type = NavType.BoolType; defaultValue = false },
                ),
            ) {
                DetailScreen(
                    activityId = it.arguments!!.getLong("id"),
                    fresh = it.arguments!!.getBoolean("fresh"),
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
