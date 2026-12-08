package com.mecut.track.ui.history

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.container
import com.mecut.track.data.ActivityEntity
import com.mecut.track.domain.ActivityBrief
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.domain.WeekCalc
import com.mecut.track.ui.components.ActivityRow
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.JCard
import com.mecut.track.ui.components.PillTabs
import com.mecut.track.ui.components.StatusBarScrim
import com.mecut.track.ui.components.WeeklyBars
import com.mecut.track.ui.components.topoBackground
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Filter(val label: String, val type: ActivityType?) {
    ALL("Semua", null), RUN("Lari", ActivityType.RUN), WALK("Jalan", ActivityType.WALK), RIDE("Sepeda", ActivityType.RIDE)
}

@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, onStartNew: () -> Unit) {
    val repo = LocalContext.current.container.activities
    val all by repo.observeHistory().collectAsStateWithLifecycle(emptyList())
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    val items = remember(all, filter) { val t = filter.type; all.filter { t == null || it.type == t.name } }
    val week = remember(all) {
        WeekCalc.summarize(all.map { ActivityBrief(it.startTime, it.distanceM, it.movingTimeMs, it.calories) }, System.currentTimeMillis())
    }
    val months = remember(items) { groupByMonth(items) }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Riwayat", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
                Text("${all.size} aktivitas · ${Format.distanceKm(all.sumOf { it.distanceM })} km total",
                    style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
            }
        }
        if (all.isEmpty()) {
            item { EmptyHistory(onStartNew) }
            return@LazyColumn
        }
        item {
            JCard(Modifier.fillMaxWidth()) {
                Text("Minggu ini", style = MaterialTheme.typography.labelLarge, color = Jejak.colors.muted)
                Row(verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                    Text(Format.distanceKm(week.distanceM), style = statStyle(36))
                    Text(" km · ${week.count} aktivitas", style = MaterialTheme.typography.bodySmall,
                        color = Jejak.colors.muted, modifier = Modifier.padding(bottom = 7.dp))
                }
                Spacer(Modifier.height(16.dp))
                WeeklyBars(week.days)
            }
        }
        item {
            PillTabs(Filter.entries, filter, { it.label }, { filter = it }, Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surfaceVariant)
        }
        if (items.isEmpty()) item {
            Text("Belum ada aktivitas ${filter.label.lowercase()}.", style = MaterialTheme.typography.bodyMedium,
                color = Jejak.colors.muted, modifier = Modifier.padding(vertical = 24.dp))
        }
        months.forEach { (month, list) ->
            item(key = "m-$month") {
                Text(month, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
            }
            items(list, key = { it.id }) { ActivityRow(it, onClick = { onOpen(it.id) }) }
        }
    }
    StatusBarScrim(MaterialTheme.colorScheme.background)
    }
}

@Composable
private fun EmptyHistory(onStart: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(28.dp)).background(Jejak.colors.mint)
            .topoBackground(Jejak.colors.topo.copy(alpha = 0.14f), seed = 23, hills = 2, rings = 7),
    ) {
        Column(Modifier.padding(24.dp)) {
            com.mecut.track.ui.components.ScriptText(
                "Jejak pertamamu\nmenunggu.", fontSize = 32.sp, color = Jejak.colors.onMint, maxLines = 2,
            )
            Spacer(Modifier.height(8.dp))
            Text("Setiap lari, jalan, dan gowes akan tersimpan di sini bersama peta rutenya.",
                style = MaterialTheme.typography.bodyMedium, color = Jejak.colors.onMint.copy(alpha = 0.75f))
            Spacer(Modifier.height(20.dp))
            InkButton("Mulai merekam", onStart, leading = Icons.Rounded.PlayArrow)
        }
    }
}

private fun groupByMonth(items: List<ActivityEntity>): List<Pair<String, List<ActivityEntity>>> {
    val fmt = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID"))
    return items.groupBy { fmt.format(Date(it.startTime)).replaceFirstChar { c -> c.uppercase() } }.toList()
}
