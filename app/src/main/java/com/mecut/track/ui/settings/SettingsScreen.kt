package com.mecut.track.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.BuildConfig
import com.mecut.track.container
import com.mecut.track.data.Settings
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val repo = LocalContext.current.container.settings
    val settings by repo.settings.collectAsStateWithLifecycle(Settings())
    val scope = rememberCoroutineScope()
    var weight by remember { mutableFloatStateOf(settings.weightKg.toFloat()) }
    LaunchedEffect(settings.weightKg) { weight = settings.weightKg.toFloat() }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(8.dp))
        Text("Berat badan: ${weight.toInt()} kg", style = MaterialTheme.typography.titleMedium)
        Text("Dipakai untuk memperkirakan kalori", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = weight, onValueChange = { weight = it }, valueRange = 35f..130f,
            onValueChangeFinished = { scope.launch { repo.setWeight(weight.toInt().toDouble()) } },
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        ToggleRow("Jeda otomatis", "Berhenti menghitung waktu saat kamu berhenti bergerak", settings.autoPause) {
            scope.launch { repo.setAutoPause(it) }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        ToggleRow("Layar tetap menyala", "Selama merekam (lebih boros baterai)", settings.keepScreenOn) {
            scope.launch { repo.setKeepScreenOn(it) }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(16.dp))
        Text("Jejak ${BuildConfig.VERSION_NAME} · Peta © OpenFreeMap, OpenStreetMap",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
