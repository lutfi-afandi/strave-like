package com.mecut.track.ui.detail

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mecut.track.container
import com.mecut.track.data.ActivityDetail
import com.mecut.track.domain.Format
import com.mecut.track.export.GpxWriter
import com.mecut.track.ui.components.AreaChart
import com.mecut.track.ui.components.RouteMap
import com.mecut.track.ui.components.Stat
import com.mecut.track.ui.share.ShareActions
import com.mecut.track.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(activityId: Long, onBack: () -> Unit, onShare: (Long) -> Unit) {
    val context = LocalContext.current
    val repo = context.container.activities
    val scope = rememberCoroutineScope()
    val detail by produceState<ActivityDetail?>(null, activityId) { value = repo.detail(activityId) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(detail?.activity?.title ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali") } },
                actions = {
                    IconButton(onClick = { onShare(activityId) }) { Icon(Icons.Rounded.Share, "Bagikan") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Lainnya") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Ekspor GPX") },
                            leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                            onClick = {
                                menu = false
                                val d = detail ?: return@DropdownMenuItem
                                scope.launch {
                                    val uri = withContext(Dispatchers.IO) {
                                        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                                        val file = File(dir, "jejak_${d.activity.id}.gpx")
                                        file.writer().use { GpxWriter.write(it, d.activity.title, d.type.name.lowercase(), d.points) }
                                        FileProvider.getUriForFile(context, ShareActions.authority(context), file)
                                    }
                                    ShareActions.shareGeneric(context, uri, "application/gpx+xml", "Ekspor GPX")
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val d = detail
        if (d == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val s = d.stats
        val (avg, unit) = Format.speedValue(d.type, s.avgSpeedMps)
        val (max, _) = Format.speedValue(d.type, s.maxSpeedMps)
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).navigationBarsPadding(),
        ) {
            RouteMap(
                d.points,
                Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(16.dp))
            Text(Format.date(d.activity.startTime), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Jarak", Format.distanceKm(s.distanceM), Modifier.weight(1f), unit = "km", valueSize = MaterialTheme.typography.headlineMedium.fontSize)
                Stat(if (d.type.usesPace) "Pace rata-rata" else "Kecepatan rata-rata", avg, Modifier.weight(1f), unit = unit, valueSize = MaterialTheme.typography.headlineMedium.fontSize)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Waktu bergerak", Format.duration(s.movingTimeMs), Modifier.weight(1f))
                Stat("Elevasi naik", "${s.elevationGainM.toInt()}", Modifier.weight(1f), unit = "m")
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat(if (d.type.usesPace) "Pace terbaik" else "Kecepatan maks", max, Modifier.weight(1f), unit = unit)
                Stat("Kalori", "${s.calories}", Modifier.weight(1f), unit = "kkal")
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onShare(activityId) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand),
            ) {
                Icon(Icons.Rounded.Share, null); Spacer(Modifier.size(8.dp)); Text("Buat gambar untuk dibagikan")
            }
            Spacer(Modifier.height(24.dp))
            if (s.speedSeries.size > 2) {
                AreaChart(
                    "Kecepatan", s.speedSeries.map { it.copy(value = it.value * 3.6) }, Brand,
                    "0", "${Format.speedKmh(s.maxSpeedMps)} km/j",
                )
                Spacer(Modifier.height(24.dp))
            }
            if (s.elevationSeries.size > 2) {
                AreaChart(
                    "Elevasi", s.elevationSeries, Color(0xFF3D8BFD),
                    "${s.elevationSeries.minOf { it.value }.toInt()} m", "${s.elevationSeries.maxOf { it.value }.toInt()} m",
                )
                Spacer(Modifier.height(24.dp))
            }
            if (s.splits.isNotEmpty()) {
                Text("Split", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val fastest = s.splits.filter { it.distanceM >= 1000 }.minOfOrNull { it.paceSecPerKm }
                s.splits.forEach { sp ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (sp.distanceM >= 1000) "${sp.index}" else String.format("%.2f", sp.distanceM / 1000),
                            Modifier.weight(0.6f), fontWeight = FontWeight.Bold)
                        val value = if (d.type.usesPace) Format.paceFromSeconds(sp.paceSecPerKm) + " /km"
                        else Format.speedKmh(sp.distanceM / (sp.durationMs / 1000.0)) + " km/j"
                        Text(value, Modifier.weight(1.4f),
                            color = if (sp.paceSecPerKm == fastest) Brand else Color.Unspecified,
                            fontWeight = if (sp.paceSecPerKm == fastest) FontWeight.Bold else FontWeight.Normal)
                        Text("${if (sp.elevationDeltaM >= 0) "+" else ""}${sp.elevationDeltaM.toInt()} m", Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider()
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Hapus aktivitas?") },
        text = { Text("Rute dan statistiknya akan dihapus permanen.") },
        confirmButton = { TextButton(onClick = { scope.launch { repo.delete(activityId); onBack() } }) { Text("Hapus") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal") } },
    )
}
