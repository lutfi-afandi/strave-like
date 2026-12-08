package com.mecut.track.ui.detail

import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.IconButton
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import com.mecut.track.ui.components.brandBrush
import com.mecut.track.ui.components.HandNote
import com.mecut.track.ui.components.ScriptText
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mecut.track.container
import com.mecut.track.data.ActivityDetail
import com.mecut.track.domain.Format
import com.mecut.track.domain.Split
import com.mecut.track.export.GpxWriter
import com.mecut.track.ui.components.AreaChart
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.JCard
import com.mecut.track.ui.components.MetricRow
import com.mecut.track.ui.components.RouteMap
import com.mecut.track.ui.components.SectionHeader
import com.mecut.track.ui.components.SquareIconButton
import com.mecut.track.ui.components.StatItem
import com.mecut.track.ui.components.StatPill
import com.mecut.track.ui.share.ShareActions
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DetailScreen(activityId: Long, onBack: () -> Unit, onShare: (Long) -> Unit, fresh: Boolean = false) {
    val context = LocalContext.current
    val repo = context.container.activities
    val scope = rememberCoroutineScope()
    val detail by produceState<ActivityDetail?>(null, activityId) { value = repo.detail(activityId) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Straight after finishing a recording, ask for a title (like Strava's save screen). Saveable so
    // it doesn't pop up again on rotation once dismissed.
    var editingTitle by rememberSaveable { mutableStateOf(fresh) }

    fun exportGpx(d: ActivityDetail, title: String) = scope.launch {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, "jejak_${d.activity.id}.gpx")
            file.writer().use { GpxWriter.write(it, title, d.type.name.lowercase(), d.points) }
            FileProvider.getUriForFile(context, ShareActions.authority(context), file)
        }
        ShareActions.shareGeneric(context, uri, "application/gpx+xml", "Ekspor GPX")
    }

    val d = detail
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    var title by remember(d.activity.id) { mutableStateOf(d.activity.title) }
    val s = d.stats
    val (avg, unit) = Format.speedValue(d.type, s.avgSpeedMps)
    val (best, _) = Format.speedValue(d.type, s.maxSpeedMps)
    val mapHeight = 380.dp
    val pillOverlap = 44.dp
    val bottomInset = with(LocalDensity.current) { (pillOverlap + 48.dp).roundToPx() }
    val scroll = rememberScrollState()
    val mapPx = with(LocalDensity.current) { mapHeight.roundToPx() }
    val scrolledPastMap by remember { derivedStateOf { scroll.value > mapPx - 260 } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box {
                RouteMap(d.points, Modifier.fillMaxWidth().height(mapHeight), bottomInsetPx = bottomInset,
                    topInsetPx = with(LocalDensity.current) { 72.dp.roundToPx() })
                // Fade the map into the page so the overlapping pill reads as part of the content.
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(
                    Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))))
            }
            Column(Modifier.padding(horizontal = 20.dp).offset(y = -pillOverlap)) {
                StatPill(listOf(
                    StatItem("Durasi", Format.duration(s.movingTimeMs)),
                    StatItem("Jarak", Format.distanceKm(s.distanceM), "km"),
                    StatItem(if (d.type.usesPace) "Pace" else "Kecepatan", avg, unit),
                ))
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScriptText(
                        title, fontSize = 38.sp, brush = brandBrush(), maxLines = 2,
                        shadow = Shadow(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), Offset(0f, 6f), 12f),
                        modifier = Modifier.weight(1f, fill = false).clickable(onClickLabel = "Ubah judul") { editingTitle = true }
                            .semantics { heading() },
                    )
                    IconButton({ editingTitle = true }) {
                        Icon(Icons.Rounded.Edit, "Ubah judul", tint = Jejak.colors.muted, modifier = Modifier.size(20.dp))
                    }
                }
                Text(Format.date(d.activity.startTime), style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricRow(if (d.type.usesPace) "Pace terbaik" else "Kecepatan terbaik", "Rata-rata 10 detik tercepat", best, unit,
                        accent = MaterialTheme.colorScheme.primary)
                    MetricRow("Kalori", "Perkiraan energi terbakar", "${s.calories}", "kkal")
                    MetricRow("Elevasi naik", "Total tanjakan", "${s.elevationGainM.toInt()}", "m")
                    if (d.type.usesPace) MetricRow("Kecepatan rata-rata", "Selama bergerak", Format.speedKmh(s.avgSpeedMps), "km/j")
                }
                if (s.splits.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    SectionHeader("Split per km")
                    JCard(Modifier.fillMaxWidth()) { Splits(s.splits, d.type.usesPace) }
                }
                if (s.speedSeries.size > 2) {
                    Spacer(Modifier.height(24.dp))
                    JCard(Modifier.fillMaxWidth()) {
                        AreaChart("Kecepatan", s.speedSeries.map { it.copy(value = it.value * 3.6) }, MaterialTheme.colorScheme.primary,
                            "0", "${Format.speedKmh(s.maxSpeedMps)} km/j")
                    }
                }
                if (s.elevationSeries.size > 2) {
                    Spacer(Modifier.height(12.dp))
                    JCard(Modifier.fillMaxWidth()) {
                        AreaChart("Elevasi", s.elevationSeries, Jejak.colors.mistDeep,
                            "${s.elevationSeries.minOf { it.value }.toInt()} m", "${s.elevationSeries.maxOf { it.value }.toInt()} m")
                    }
                }
                Spacer(Modifier.height(96.dp))
            }
        }

        // Floating top controls over the map; they gain a solid backdrop once content scrolls under them.
        val barBg by animateColorAsState(
            if (scrolledPastMap) MaterialTheme.colorScheme.background else Color.Transparent, label = "topbar")
        Row(Modifier.fillMaxWidth().background(barBg).statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            SquareIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
            Spacer(Modifier.weight(1f))
            Text("Ringkasan", style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.clip(CircleShape).background(Jejak.colors.card).padding(horizontal = 14.dp, vertical = 6.dp))
            Spacer(Modifier.weight(1f))
            Box {
                SquareIconButton(Icons.Rounded.MoreHoriz, "Lainnya", { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Ubah judul") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        onClick = { menu = false; editingTitle = true })
                    DropdownMenuItem(text = { Text("Ekspor GPX") }, leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                        onClick = { menu = false; exportGpx(d, title) })
                    DropdownMenuItem(text = { Text("Hapus") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                        onClick = { menu = false; confirmDelete = true })
                }
            }
        }

        // Sticky share CTA with a fade so content scrolls under it gracefully.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)))
            .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 16.dp)) {
            InkButton("Bagikan Hasil", { onShare(activityId) }, leading = Icons.Rounded.Share)
        }
    }

    if (editingTitle) TitleSheet(
        current = title,
        defaultTitle = Format.defaultTitle(d.type, d.activity.startTime),
        type = d.type,
        prompt = if (fresh && title == d.activity.title) "Beri judul, yuk" else "Ubah judul",
        onSave = { t ->
            title = t
            editingTitle = false
            context.container.appScope.launch { repo.rename(activityId, t) }
        },
        onDismiss = { editingTitle = false },
    )

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Hapus aktivitas?") },
        text = { Text("Rute dan statistiknya akan dihapus permanen.") },
        confirmButton = { TextButton(onClick = { scope.launch { repo.delete(activityId); onBack() } }) { Text("Hapus") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal") } },
    )
}

/** Horizontal pace bars: longer = faster, fastest full km highlighted with a trophy. */
@Composable
private fun Splits(splits: List<Split>, usesPace: Boolean) {
    val full = splits.filter { it.distanceM >= 1000 }
    val fastest = full.minOfOrNull { it.paceSecPerKm }
    val quickest = splits.minOf { it.paceSecPerKm }.coerceAtLeast(1.0)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        splits.forEach { sp ->
            val isBest = sp.paceSecPerKm == fastest
            val label = if (sp.distanceM >= 1000) "${sp.index}" else String.format("%.1f", sp.distanceM / 1000)
            val value = if (usesPace) Format.paceFromSeconds(sp.paceSecPerKm)
            else Format.speedKmh(sp.distanceM / (sp.durationMs / 1000.0))
            // Faster split = longer bar; keep a minimum so slow splits remain visible.
            val fraction = (0.35 + 0.65 * quickest / sp.paceSecPerKm.coerceAtLeast(1.0)).coerceIn(0.35, 1.0).toFloat()
            Row(Modifier.clearAndSetSemantics { contentDescription = "Kilometer $label, $value" + if (isBest) ", tercepat" else "" },
                verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(32.dp))
                Box(Modifier.weight(1f).height(28.dp)) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                        .background(if (isBest) MaterialTheme.colorScheme.primary else Jejak.colors.mint))
                    Row(Modifier.padding(start = 10.dp).align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                        Text(value, style = statStyle(13), color = if (isBest) MaterialTheme.colorScheme.onPrimary else Jejak.colors.onMint)
                        if (isBest) {
                            Spacer(Modifier.size(6.dp))
                            Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(14.dp), tint = Jejak.colors.amberSoft)
                            Spacer(Modifier.size(6.dp))
                            HandNote("tercepat!", Jejak.colors.amberSoft, fontSize = 17.sp)
                        }
                    }
                }
                Text(
                    "${if (sp.elevationDeltaM >= 0) "+" else ""}${sp.elevationDeltaM.toInt()} m",
                    style = MaterialTheme.typography.labelSmall, color = Jejak.colors.muted,
                    modifier = Modifier.width(48.dp).padding(start = 8.dp),
                )
            }
        }
    }
}
