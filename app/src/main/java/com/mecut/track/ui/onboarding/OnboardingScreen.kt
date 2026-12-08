package com.mecut.track.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mecut.track.container
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.JCard
import com.mecut.track.ui.components.ScriptText
import com.mecut.track.ui.components.SquareIconButton
import com.mecut.track.ui.components.Wordmark
import com.mecut.track.ui.components.brandBrush
import com.mecut.track.ui.components.topoBackground
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle
import kotlinx.coroutines.launch

private const val STEPS = 3

/**
 * First-run setup: welcome → profile (name, weight) → permissions.
 * Everything here can be changed later in Pengaturan; skipping is always allowed.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val repo = context.container.settings
    // App-wide scope: these writes must finish even though this screen is torn down on completion.
    val appScope = context.container.appScope
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableFloatStateOf(65f) }

    BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        // Header: back + progress segments
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp)) {
                if (step > 0) SquareIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", { step-- })
            }
            Spacer(Modifier.size(16.dp))
            Progress(step, Modifier.weight(1f).semantics { contentDescription = "Langkah ${step + 1} dari $STEPS" })
            Spacer(Modifier.size(64.dp))
        }

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(320)) { it / 4 * dir } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 4 * dir } + fadeOut(tween(200)))
            },
            label = "onboarding",
            modifier = Modifier.weight(1f),
        ) { s ->
            when (s) {
                0 -> Welcome(onNext = { step = 1 })
                1 -> Profile(
                    name = name, onName = { name = it.take(24) },
                    weight = weight, onWeight = { weight = it },
                    onNext = {
                        appScope.launch {
                            if (name.isNotBlank()) repo.setName(name)
                            repo.setWeight(weight.toInt().toDouble())
                        }
                        step = 2
                    },
                )
                else -> Permissions(onFinish = onDone)
            }
        }
    }
}

@Composable
private fun Progress(step: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(STEPS) { i ->
            val color by animateColorAsState(
                if (i <= step) MaterialTheme.colorScheme.primary else Jejak.colors.cardLine, label = "seg",
            )
            Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(color))
        }
    }
}

/** Shared layout: scrollable content with a sticky primary action at the bottom. */
@Composable
private fun StepScaffold(action: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        ) { content() }
        Column(Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 16.dp)) { action() }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    StepScaffold(action = { InkButton("Mulai", onNext, Modifier.fillMaxWidth()) }) {
        Box(
            Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(28.dp)).background(Jejak.colors.mint)
                .topoBackground(Jejak.colors.topo.copy(alpha = 0.16f), seed = 31, hills = 2, rings = 8),
            contentAlignment = Alignment.Center,
        ) { Wordmark(fontSize = 64.sp) }
        Spacer(Modifier.height(24.dp))
        Text(
            "Rekam setiap langkah, bagikan jejakmu.",
            style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Lari, jalan, atau gowes. Jejak mencatat rute, jarak, dan pace-mu, lalu mengubahnya jadi gambar yang siap dipamerkan.",
            style = MaterialTheme.typography.bodyLarge, color = Jejak.colors.muted,
        )
        Spacer(Modifier.height(24.dp))
        Feature(Icons.Rounded.Route, "Rute GPS akurat", "Tetap merekam walau layar mati")
        Feature(Icons.Rounded.Insights, "Statistik lengkap", "Pace, split per km, elevasi, kalori")
        Feature(Icons.Rounded.IosShare, "Siap dibagikan", "Gambar 9:16 untuk Story dalam sekali ketuk")
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(14.dp), color = Jejak.colors.mint, modifier = Modifier.size(44.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = Jejak.colors.onMint) }
        }
        Spacer(Modifier.size(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
        }
    }
}

@Composable
private fun Profile(name: String, onName: (String) -> Unit, weight: Float, onWeight: (Float) -> Unit, onNext: () -> Unit) {
    val focus = LocalFocusManager.current
    StepScaffold(action = { InkButton("Lanjut", { focus.clearFocus(); onNext() }, Modifier.fillMaxWidth()) }) {
        Spacer(Modifier.height(12.dp))
        ScriptText("Kenalan dulu, yuk", fontSize = 36.sp, brush = brandBrush(), modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(
            "Namamu dipakai untuk menyapa, berat badan untuk menghitung kalori. Bisa diubah kapan saja di Pengaturan.",
            style = MaterialTheme.typography.bodyMedium, color = Jejak.colors.muted,
        )
        Spacer(Modifier.height(24.dp))
        JCard(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = name, onValueChange = onName,
                label = { Text("Nama panggilan") }, placeholder = { Text("mis. Raka") }, singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Berat badan", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${weight.toInt()}", style = statStyle(22))
                Text(" kg", style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted, modifier = Modifier.padding(bottom = 3.dp))
            }
            Slider(
                value = weight, onValueChange = onWeight, valueRange = 35f..130f,
                modifier = Modifier.semantics { contentDescription = "Berat badan ${weight.toInt()} kilogram" },
            )
        }
    }
}

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

@Composable
private fun Permissions(onFinish: () -> Unit) {
    val context = LocalContext.current
    val wantsNotif = Build.VERSION.SDK_INT >= 33
    var location by rememberSaveable { mutableStateOf(context.granted(Manifest.permission.ACCESS_FINE_LOCATION)) }
    var notif by rememberSaveable { mutableStateOf(!wantsNotif || context.granted(Manifest.permission.POST_NOTIFICATIONS)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        location = context.granted(Manifest.permission.ACCESS_FINE_LOCATION)
        notif = !wantsNotif || context.granted(Manifest.permission.POST_NOTIFICATIONS)
        asked = true
    }
    val allGranted = location && notif
    // Everything already allowed (e.g. reinstall with granted permissions): nothing to ask.
    LaunchedEffect(Unit) { if (allGranted) asked = true }

    StepScaffold(action = {
        if (allGranted || asked) {
            InkButton(if (allGranted) "Selesai, ayo bergerak!" else "Lanjut ke aplikasi", onFinish, Modifier.fillMaxWidth())
        } else {
            InkButton("Izinkan", {
                launcher.launch(buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (wantsNotif) add(Manifest.permission.POST_NOTIFICATIONS)
                }.toTypedArray())
            }, Modifier.fillMaxWidth())
            TextButton(onFinish, Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Nanti saja", color = Jejak.colors.muted)
            }
        }
    }) {
        Spacer(Modifier.height(12.dp))
        ScriptText("Satu langkah lagi", fontSize = 36.sp, brush = brandBrush(), modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(
            "Supaya rekamanmu akurat dan tidak terputus, Jejak butuh dua izin ini. Datamu tetap di HP, tidak dikirim ke mana pun.",
            style = MaterialTheme.typography.bodyMedium, color = Jejak.colors.muted,
        )
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PermissionCard(
                Icons.Rounded.LocationOn, "Lokasi presisi",
                "Untuk menggambar rute dan menghitung jarak. Hanya dipakai saat kamu merekam.", location,
            )
            if (wantsNotif) PermissionCard(
                Icons.Rounded.Notifications, "Notifikasi",
                "Menampilkan jarak dan waktu selama merekam, dan menjaga rekaman tetap jalan saat layar mati.", notif,
            )
        }
        if (asked && !allGranted) {
            Spacer(Modifier.height(16.dp))
            Text(
                "Tidak apa-apa. Kamu bisa mengizinkannya nanti saat pertama kali menekan Mulai.",
                style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted,
            )
        }
    }
}

@Composable
private fun PermissionCard(icon: ImageVector, title: String, body: String, granted: Boolean) {
    JCard(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = Jejak.colors.mint, modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(22.dp), tint = Jejak.colors.onMint) }
            }
            Spacer(Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
            }
            if (granted) {
                Spacer(Modifier.size(8.dp))
                Icon(Icons.Rounded.CheckCircle, "Diizinkan", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
