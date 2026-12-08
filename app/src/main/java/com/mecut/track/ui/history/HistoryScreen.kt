package com.mecut.track.ui.history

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.container
import com.mecut.track.data.ActivityEntity
import com.mecut.track.data.ActivityRepository
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.ui.components.RouteShape
import com.mecut.track.ui.components.Stat
import com.mecut.track.ui.record.icon
import com.mecut.track.ui.theme.Brand
import java.util.Calendar

@Composable
fun HistoryScreen(onOpen: (Long) -> Unit) {
    val repo = LocalContext.current.container.activities
    val items by repo.observeHistory().collectAsStateWithLifecycle(emptyList())

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Riwayat", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 8.dp))
        }
        item { WeekSummary(items) }
        if (items.isEmpty()) item {
            Text(
                "Belum ada aktivitas. Rekam lari, jalan, atau sepeda pertamamu dari tab Rekam.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 32.dp),
            )
        }
        items(items, key = { it.id }) { ActivityCard(it, onClick = { onOpen(it.id) }) }
    }
}

@Composable
private fun WeekSummary(items: List<ActivityEntity>) {
    val weekStart = remember {
        Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val week = items.filter { it.startTime >= weekStart }
    Card(
        colors = CardDefaults.cardColors(containerColor = Brand),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text("Minggu ini", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
            Text("${Format.distanceKm(week.sumOf { it.distanceM })} km",
                style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimary)
            Text("${week.size} aktivitas · ${Format.duration(week.sumOf { it.movingTimeMs })}",
                color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun ActivityCard(a: ActivityEntity, onClick: () -> Unit) {
    val type = ActivityType.from(a.type)
    val route = remember(a.preview) { ActivityRepository.decodePreview(a.preview) }
    val (speed, unit) = Format.speedValue(type, a.avgSpeedMps)
    Card(onClick = onClick, shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) { RouteShape(route, Modifier.fillMaxSize(), strokeWidth = 5f) }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(type.icon(), null, Modifier.size(16.dp), tint = Brand)
                    Spacer(Modifier.size(6.dp))
                    Text(Format.shortDate(a.startTime), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(a.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Stat("km", Format.distanceKm(a.distanceM), valueSize = MaterialTheme.typography.titleMedium.fontSize)
                    Stat(unit, speed, valueSize = MaterialTheme.typography.titleMedium.fontSize)
                    Stat("waktu", Format.duration(a.movingTimeMs), valueSize = MaterialTheme.typography.titleMedium.fontSize)
                }
            }
        }
    }
}
