package com.mecut.track.ui.record

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.container
import com.mecut.track.data.Settings
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.tracking.LiveStats
import com.mecut.track.tracking.TrackingStatus
import com.mecut.track.ui.components.RouteMap
import com.mecut.track.ui.components.Stat
import com.mecut.track.ui.theme.Brand
import com.mecut.track.ui.theme.StatNumber
import kotlinx.coroutines.launch

@Composable
fun RecordScreen(snackbar: SnackbarHostState, onFinished: (Long) -> Unit) {
    val context = LocalContext.current
    val manager = context.container.trackingManager
    val live by manager.state.collectAsStateWithLifecycle()
    val settings by context.container.settings.settings.collectAsStateWithLifecycle(Settings())
    var type by rememberSaveable { mutableStateOf(ActivityType.RUN) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        manager.finished.collect { result ->
            val id = result.activityId
            if (id != null) onFinished(id)
            else snackbar.showSnackbar("Aktivitas terlalu pendek, tidak disimpan")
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
    val startClicked = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) manager.start(type) else launcher.launch(permissions)
    }

    AnimatedContent(targetState = live.isActive, label = "record") { active ->
        if (active) ActiveRecording(live, onPause = manager::pause, onResume = manager::resume, onStop = manager::stop,
            onStopHint = { scope.launch { snackbar.showSnackbar("Tahan tombol untuk menyelesaikan") } })
        else IdleRecording(type, onType = { type = it }, onStart = startClicked)
    }
}

@Composable
private fun IdleRecording(type: ActivityType, onType: (ActivityType) -> Unit, onStart: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        RouteMap(points = emptyList(), modifier = Modifier.fillMaxSize())
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            tonalElevation = 2.dp, shadowElevation = 12.dp,
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Siap bergerak?", style = MaterialTheme.typography.headlineSmall)
                Text("Pilih olahraga lalu tekan mulai", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ActivityType.entries.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = t == type, onClick = { onType(t) },
                            shape = SegmentedButtonDefaults.itemShape(i, ActivityType.entries.size),
                            icon = { Icon(t.icon(), null, Modifier.size(18.dp)) },
                        ) { Text(t.label) }
                    }
                }
                Spacer(Modifier.height(24.dp))
                RoundButton(Icons.Rounded.PlayArrow, "Mulai", Brand, size = 96, onClick = onStart)
                Spacer(Modifier.height(8.dp))
                Text("MULAI", style = MaterialTheme.typography.labelLarge, color = Brand)
            }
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
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(0.9f)) {
            RouteMap(points = live.points, follow = true, modifier = Modifier.fillMaxSize())
            StatusChip(live, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp))
        }
        Surface(Modifier.fillMaxWidth().weight(1.1f), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Format.distanceKm(live.distanceM), style = StatNumber.copy(fontSize = 84.sp))
                    Text("KILOMETER", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("Waktu", Format.duration(live.movingTimeMs), alignment = Alignment.CenterHorizontally)
                    Stat(if (live.type.usesPace) "Pace rata-rata" else "Kecepatan rata-rata", speed, unit = unit,
                        alignment = Alignment.CenterHorizontally)
                    Stat("Elevasi", "${live.elevationGainM.toInt()}", unit = "m", alignment = Alignment.CenterHorizontally)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (live.status == TrackingStatus.PAUSED) {
                        RoundButton(Icons.Rounded.PlayArrow, "Lanjut", Brand, 84, onClick = onResume)
                        HoldToStopButton(onStop = onStop, onTap = onStopHint)
                    } else {
                        RoundButton(Icons.Rounded.Pause, "Jeda", MaterialTheme.colorScheme.secondary, 84, onClick = onPause)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(live: LiveStats, modifier: Modifier) {
    val (text, color) = when (live.status) {
        TrackingStatus.PAUSED -> "DIJEDA" to Color(0xFF5C5F66)
        TrackingStatus.AUTO_PAUSED -> "JEDA OTOMATIS" to Color(0xFF5C5F66)
        else -> {
            val acc = live.gpsAccuracyM
            when {
                live.points.isEmpty() -> "MENCARI GPS…" to Color(0xFFB26A00)
                acc != null && acc > 15f -> "GPS LEMAH · ${live.type.label.uppercase()}" to Color(0xFFB26A00)
                else -> "MEREKAM · ${live.type.label.uppercase()}" to Brand
            }
        }
    }
    Text(
        text,
        modifier = modifier.clip(CircleShape).background(color).padding(horizontal = 16.dp, vertical = 8.dp),
        color = Color.White, style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, color: Color, size: Int, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        shape = CircleShape, color = color, shadowElevation = 6.dp,
        modifier = Modifier.size(size.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size((size * 0.45f).dp))
        }
    }
}

/** Nike-Run-Club style: finishing needs a long press so it never happens by accident. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HoldToStopButton(onStop: () -> Unit, onTap: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 1.12f else 1f, label = "scale")
    Box(
        Modifier.size(84.dp).scale(scale).clip(CircleShape).background(Color(0xFF111214))
            .combinedClickable(
                onClick = { onTap() },
                onLongClick = { pressed = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStop() },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Stop, "Selesai", tint = Color.White, modifier = Modifier.size(38.dp))
    }
}

fun ActivityType.icon(): ImageVector = when (this) {
    ActivityType.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    ActivityType.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    ActivityType.RIDE -> Icons.AutoMirrored.Rounded.DirectionsBike
}
