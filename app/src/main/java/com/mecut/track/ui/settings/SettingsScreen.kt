package com.mecut.track.ui.settings

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mecut.track.BuildConfig
import com.mecut.track.container
import com.mecut.track.data.Settings
import com.mecut.track.ui.components.JCard
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val repo = LocalContext.current.container.settings
    val settings by repo.settings.collectAsStateWithLifecycle(Settings())
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var weight by remember { mutableFloatStateOf(settings.weightKg.toFloat()) }
    var name by remember { mutableStateOf(settings.name) }
    LaunchedEffect(settings.weightKg) { weight = settings.weightKg.toFloat() }
    LaunchedEffect(settings.name) { name = settings.name }
    // Save only real edits. onFocusChanged also fires when the field first appears (unfocused), and
    // at that moment `name` may still be the empty default because DataStore hasn't loaded yet;
    // saving then used to wipe the stored name. appScope so a save survives leaving the screen.
    val appScope = LocalContext.current.container.appScope
    var hadFocus by remember { mutableStateOf(false) }
    val saveName = { if (name.trim() != settings.name) appScope.launch { repo.setName(name) } }
    val latestName by rememberUpdatedState(name)
    val savedName by rememberUpdatedState(settings.name)
    val edited by rememberUpdatedState(hadFocus)
    DisposableEffect(Unit) {
        // Typed a name and switched tab without pressing Done: keep it.
        onDispose { if (edited && latestName.trim() != savedName) appScope.launch { repo.setName(latestName) } }
    }

    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })

        Group("Profil")
        JCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(24) },
                label = { Text("Nama panggilan") }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { saveName(); focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().onFocusChanged {
                    if (hadFocus && !it.isFocused) saveName()
                    if (it.isFocused) hadFocus = true
                },
            )
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Berat badan", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${weight.toInt()}", style = statStyle(22))
                Text(" kg", style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted, modifier = Modifier.padding(bottom = 3.dp))
            }
            Text("Dipakai untuk memperkirakan kalori", style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
            Slider(
                value = weight, onValueChange = { weight = it }, valueRange = 35f..130f,
                onValueChangeFinished = { scope.launch { repo.setWeight(weight.toInt().toDouble()) } },
            )
        }

        Group("Perekaman")
        JCard(Modifier.fillMaxWidth()) {
            ToggleRow("Jeda otomatis", "Waktu berhenti dihitung saat kamu diam", settings.autoPause) {
                scope.launch { repo.setAutoPause(it) }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Jejak.colors.cardLine)
            ToggleRow("Layar tetap menyala", "Selama merekam, lebih boros baterai", settings.keepScreenOn) {
                scope.launch { repo.setKeepScreenOn(it) }
            }
        }

        Group("Tentang")
        JCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom) {
                com.mecut.track.ui.components.Wordmark(fontSize = 34.sp)
                Text("versi ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted,
                    modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
            }
            Text("Peta © OpenFreeMap, data © kontributor OpenStreetMap. Font Poppins, Raleway, Kaushan Script & Caveat (SIL Open Font License).",
                style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
        }
    }
    com.mecut.track.ui.components.StatusBarScrim(MaterialTheme.colorScheme.background)
    }
}

@Composable
private fun Group(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 12.dp).semantics { heading() })
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // Whole row toggles, so the label is part of the touch target and read with the switch.
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
