package com.mecut.track.ui.home

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mecut.track.data.ActivityEntity
import com.mecut.track.domain.ActivityType
import com.mecut.track.domain.Format
import com.mecut.track.domain.WeekSummary
import com.mecut.track.ui.components.ActivityRow
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.JCard
import com.mecut.track.ui.components.PillTabs
import com.mecut.track.ui.components.SectionHeader
import com.mecut.track.ui.components.StatTile
import com.mecut.track.ui.components.StatusBarScrim
import com.mecut.track.ui.components.WeekStrip
import com.mecut.track.ui.components.WeeklyBars
import com.mecut.track.ui.components.icon
import com.mecut.track.ui.components.topoBackground
import com.mecut.track.ui.components.ScriptText
import com.mecut.track.ui.components.brandBrush
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle

@Composable
fun HomeDashboard(
    greeting: String,
    name: String,
    week: WeekSummary,
    latest: ActivityEntity?,
    type: ActivityType,
    onType: (ActivityType) -> Unit,
    onStart: () -> Unit,
    onOpenActivity: (Long) -> Unit,
    onOpenHistory: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp),
    ) {
        // Greeting
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                ScriptText("$greeting,", fontSize = 26.sp, brush = brandBrush())
                Text(
                    if (name.isBlank()) "Siap bergerak hari ini?" else "Halo, $name!",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Avatar(name)
        }
        Spacer(Modifier.height(20.dp))
        WeekStrip(week.days)
        Spacer(Modifier.height(20.dp))

        // Hero: start recording
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Jejak.colors.mint)
                .topoBackground(Jejak.colors.topo.copy(alpha = 0.14f), seed = 11, strokePx = 2f, hills = 2, rings = 7),
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Rekam Aktivitas", style = MaterialTheme.typography.headlineSmall, color = Jejak.colors.onMint)
                        Text(
                            if (week.count == 0) "Belum ada aktivitas minggu ini" else "${week.count} aktivitas minggu ini",
                            style = MaterialTheme.typography.bodySmall, color = Jejak.colors.onMint.copy(alpha = 0.7f),
                        )
                    }
                    StreakBadge(week.streakDays)
                }
                Spacer(Modifier.height(16.dp))
                PillTabs(ActivityType.entries, type, { it.label }, onType, Modifier.fillMaxWidth(), icon = { it.icon() })
                Spacer(Modifier.height(12.dp))
                InkButton("Mulai ${type.label}", onStart, leading = Icons.Rounded.PlayArrow)
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader("Minggu ini")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(Icons.Rounded.Route, Format.distanceKm(week.distanceM), "km", "Jarak",
                Jejak.colors.mint, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            StatTile(Icons.Rounded.Timer, Format.duration(week.movingTimeMs), "", "Waktu",
                Jejak.colors.mist, Jejak.colors.mistDeep, Modifier.weight(1f))
            StatTile(Icons.Rounded.LocalFireDepartment, "${week.calories}", "kkal", "Kalori",
                Jejak.colors.amberSoft, Jejak.colors.amber, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        JCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Format.distanceKm(week.distanceM), style = statStyle(32))
                Text(" km minggu ini", style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted,
                    modifier = Modifier.padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            WeeklyBars(week.days)
        }

        Spacer(Modifier.height(28.dp))
        SectionHeader("Terakhir") {
            TextButton(onClick = onOpenHistory) { Text("Lihat semua", style = MaterialTheme.typography.labelLarge) }
        }
        if (latest != null) ActivityRow(latest, onClick = { onOpenActivity(latest.id) })
        else JCard(Modifier.fillMaxWidth()) {
            Text("Belum ada rekaman", style = MaterialTheme.typography.titleMedium)
            Text("Aktivitas pertamamu akan muncul di sini, lengkap dengan peta rutenya.",
                style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
        }
    }
    StatusBarScrim(MaterialTheme.colorScheme.background)
    }
}

@Composable
private fun Avatar(name: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.firstOrNull()?.uppercase() ?: "J", style = statStyle(20), color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun StreakBadge(days: Int) {
    Surface(
        shape = RoundedCornerShape(16.dp), color = Jejak.colors.card,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "Streak $days hari" },
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(20.dp), tint = Jejak.colors.amber)
            Text("$days hari", style = MaterialTheme.typography.labelSmall)
        }
    }
}
