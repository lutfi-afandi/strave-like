package com.mecut.track.ui.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.container
import com.mecut.track.data.Settings
import com.mecut.track.domain.ActivityBrief
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.domain.WeekCalc
import com.mecut.track.tracking.LiveStats
import com.mecut.track.tracking.TrackingStatus
import com.mecut.track.ui.components.RoundAction
import com.mecut.track.ui.components.RouteMap
import com.mecut.track.ui.components.StatItem
import com.mecut.track.ui.components.StatPill
import com.mecut.track.ui.home.HomeDashboard
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.Palette
import com.mecut.track.ui.theme.statStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun RecordScreen(
    snackbar: SnackbarHostState,
    onFinished: (Long) -> Unit,
    onOpenActivity: (Long) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val manager = context.container.trackingManager
    val live by manager.state.collectAsStateWithLifecycle()
    val settings by context.container.settings.settings.collectAsStateWithLifecycle(Settings())
    val history by context.container.activities.observeHistory().collectAsStateWithLifecycle(emptyList())
    var type by rememberSaveable { mutableStateOf(ActivityType.RUN) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        manager.finished.collect { result ->
            val id = result.activityId
            if (id != null) onFinished(id) else snackbar.showSnackbar("Aktivitas terlalu pendek, tidak disimpan")
        }
    }

    val view = LocalView.current
    DisposableEffect(live.isActive, settings.keepScreenOn) {
        view.keepScreenOn = live.isActive && settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val permissions = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true) manager.start(type)
        else scope.launch { snackbar.showSnackbar("Izin lokasi presisi dibutuhkan untuk merekam rute") }
    }
    val start = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) manager.start(type) else launcher.launch(permissions)
    }

    // Greeting animation plays once per launch, not on every return to this tab.
    var greeted by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(live.isActive, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "record") { active ->
        if (active) {
            ActiveRecording(
                live, onPause = manager::pause, onResume = manager::resume, onStop = manager::stop,
                onStopHint = { scope.launch { snackbar.showSnackbar("Tahan tombol selesai sampai lingkaran penuh") } },
            )
        } else {
            val now = remember(history) { System.currentTimeMillis() }
            val week = remember(history) {
                WeekCalc.summarize(history.map { ActivityBrief(it.startTime, it.distanceM, it.movingTimeMs, it.calories) }, now)
            }
            HomeDashboard(
                greeting = WeekCalc.greeting(now), name = settings.name, week = week, latest = history.firstOrNull(),
                type = type, onType = { type = it }, onStart = start,
                onOpenActivity = onOpenActivity, onOpenHistory = onOpenHistory,
                playGreeting = !greeted, onGreetingPlayed = { greeted = true },
            )
        }
    }
}

@Composable
private fun ActiveRecording(
    live: LiveStats,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onStopHint: () -> Unit,
) {
    val (speed, unit) = Format.speedValue(live.type, live.avgSpeedMps)
    var sheetHeight by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize()) {
        RouteMap(points = live.points, follow = true, modifier = Modifier.fillMaxSize(), bottomInsetPx = sheetHeight)
        StatusChip(live, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp))

        Surface(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { sheetHeight = it.height },
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = MaterialTheme.colorScheme.background, shadowElevation = 16.dp,
        ) {
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(40.dp, 4.dp).background(Jejak.colors.cardLine, CircleShape))
                Spacer(Modifier.height(12.dp))
                Text("Jarak", style = MaterialTheme.typography.labelLarge, color = Jejak.colors.muted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Format.distanceKm(live.distanceM), style = statStyle(76, androidx.compose.ui.text.font.FontWeight.Bold))
                    Text(" km", style = MaterialTheme.typography.titleMedium, color = Jejak.colors.muted,
                        modifier = Modifier.padding(bottom = 14.dp))
                }
                Spacer(Modifier.height(8.dp))
                StatPill(listOf(
                    StatItem("Waktu", Format.duration(live.movingTimeMs)),
                    StatItem(if (live.type.usesPace) "Pace" else "Kecepatan", speed, unit),
                    StatItem("Elevasi", "${live.elevationGainM.toInt()}", "m"),
                ), valueSize = 20)
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Top) {
                    if (live.status == TrackingStatus.PAUSED) {
                        Control("Lanjut") {
                            RoundAction(Icons.Rounded.PlayArrow, "Lanjutkan", MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.onPrimary, 80, onResume)
                        }
                        Control("Tahan untuk selesai") { HoldToFinish(onFinish = onStop, onTap = onStopHint) }
                    } else {
                        Control("Jeda") {
                            RoundAction(Icons.Rounded.Pause, "Jeda", Jejak.colors.ink, Jejak.colors.onInk, 80, onPause)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Control(caption: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Spacer(Modifier.height(6.dp))
        Text(caption, style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted)
    }
}

@Composable
private fun StatusChip(live: LiveStats, modifier: Modifier) {
    val (text, dot) = when (live.status) {
        TrackingStatus.PAUSED -> "Dijeda" to Palette.Amber
        TrackingStatus.AUTO_PAUSED -> "Jeda otomatis" to Palette.Amber
        else -> {
            val acc = live.gpsAccuracyM
            when {
                live.points.isEmpty() -> "Mencari sinyal GPS…" to Palette.Amber
                acc != null && acc > 15f -> "GPS lemah · ${live.type.label}" to Palette.Coral
                else -> "Merekam · ${live.type.label}" to Palette.Emerald400
            }
        }
    }
    Surface(modifier, shape = CircleShape, color = Palette.Ink, contentColor = Color.White, shadowElevation = 4.dp) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Spacer(Modifier.size(8.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Finishing requires holding until the ring fills (~1 s) so it never happens by accident.
 * Screen readers get a plain click action instead.
 */
@Composable
private fun HoldToFinish(onFinish: () -> Unit, onTap: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ring = Palette.Coral
    val track = Jejak.colors.cardLine
    Box(
        Modifier.size(80.dp)
            .semantics { contentDescription = "Selesai dan simpan"; onClick { onFinish(); true } }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    var job: Job? = null
                    job = scope.launch {
                        progress.animateTo(1f, tween(900))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onFinish()
                    }
                    tryAwaitRelease()
                    if (progress.value < 1f) {
                        job.cancel()
                        if (progress.value < 0.2f) onTap()
                        scope.launch { progress.animateTo(0f, tween(200)) }
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2
            drawArc(track, 0f, 360f, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
            drawArc(ring, -90f, 360f * progress.value, false, Offset(inset, inset),
                Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Surface(shape = CircleShape, color = Jejak.colors.ink, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Stop, null, Modifier.size(30.dp), tint = Jejak.colors.onInk)
            }
        }
    }
}
