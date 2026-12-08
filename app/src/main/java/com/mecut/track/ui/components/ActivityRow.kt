package com.mecut.track.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mecut.track.data.ActivityEntity
import com.mecut.track.data.ActivityRepository
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle

fun ActivityType.icon(): ImageVector = when (this) {
    ActivityType.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
    ActivityType.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
    ActivityType.RIDE -> Icons.AutoMirrored.Rounded.DirectionsBike
}

/** History list item: route thumbnail on a contour-lined mint tile, title, three key numbers. */
@Composable
fun ActivityRow(a: ActivityEntity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val type = ActivityType.from(a.type)
    val route = remember(a.preview) { ActivityRepository.decodePreview(a.preview) }
    val (speed, unit) = Format.speedValue(type, a.avgSpeedMps)
    JCard(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(76.dp).clip(RoundedCornerShape(18.dp)).background(Jejak.colors.mint)
                    .topoBackground(Jejak.colors.topo.copy(alpha = 0.16f), seed = a.id.toInt(), strokePx = 1.4f, hills = 1, rings = 6),
            ) { RouteShape(route, Modifier.fillMaxSize().padding(10.dp), color = Jejak.colors.route, strokeWidth = 5f) }
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(type.icon(), null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(4.dp))
                    Text(Format.shortDate(a.startTime), style = MaterialTheme.typography.labelSmall, color = Jejak.colors.muted)
                }
                Text(a.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MiniStat(Format.distanceKm(a.distanceM), "km")
                    MiniStat(speed, unit)
                    MiniStat(Format.duration(a.movingTimeMs), "")
                }
            }
        }
    }
}

@Composable
private fun MiniStat(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = statStyle(15))
        if (unit.isNotEmpty()) Text(" $unit", style = MaterialTheme.typography.labelSmall, color = Jejak.colors.muted,
            modifier = Modifier.padding(bottom = 1.dp))
    }
}
