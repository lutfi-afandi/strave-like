package com.mecut.track.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.mecut.track.domain.DayStat
import com.mecut.track.domain.Format
import com.mecut.track.ui.theme.Jejak

/** Mon..Sun strip: today is a raised pill, active days get an emerald dot. */
@Composable
fun WeekStrip(days: List<DayStat>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { day ->
            val active = day.distanceM > 0
            val description = "${day.label} ${day.dayOfMonth}" + if (active) ", ${Format.distanceKm(day.distanceM)} km" else ""
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (day.isToday) Jejak.colors.card else Color.Transparent,
                shadowElevation = if (day.isToday) 3.dp else 0.dp,
                modifier = Modifier.width(44.dp).clearAndSetSemantics { contentDescription = description },
            ) {
                Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.label, style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) MaterialTheme.colorScheme.onSurface else Jejak.colors.muted)
                    Text("${day.dayOfMonth}", style = MaterialTheme.typography.titleSmall,
                        color = if (day.isFuture) Jejak.colors.muted else MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(6.dp).background(
                        when {
                            active -> MaterialTheme.colorScheme.primary
                            day.isFuture -> Color.Transparent
                            else -> Jejak.colors.cardLine
                        }, CircleShape))
                }
            }
        }
    }
}

/** Seven rounded bars of km per day; today's bar is solid emerald, others mint. */
@Composable
fun WeeklyBars(days: List<DayStat>, modifier: Modifier = Modifier) {
    val max = days.maxOf { it.distanceM }.coerceAtLeast(1.0)
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(if (started) 1f else 0f, label = "bars")
    val primary = MaterialTheme.colorScheme.primary
    val mint = Jejak.colors.mint
    val empty = Jejak.colors.cardLine
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / days.size
            val barW = slot * 0.46f
            days.forEachIndexed { i, d ->
                val h = if (d.distanceM > 0) (d.distanceM / max * size.height * progress).toFloat().coerceAtLeast(10f) else 8f
                val x = i * slot + (slot - barW) / 2
                drawRoundRect(
                    color = when { d.distanceM <= 0 -> empty; d.isToday -> primary; else -> mint },
                    topLeft = Offset(x, size.height - h), size = Size(barW, h), cornerRadius = CornerRadius(barW / 2),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            days.forEach {
                Text(it.label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = if (it.isToday) MaterialTheme.colorScheme.onSurface else Jejak.colors.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
