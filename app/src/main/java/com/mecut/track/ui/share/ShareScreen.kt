package com.mecut.track.ui.share

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mecut.track.container
import com.mecut.track.data.ActivityDetail
import com.mecut.track.domain.Format
import com.mecut.track.ui.theme.Brand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Background(val label: String) { PHOTO("Foto"), TRANSPARENT("Transparan"), SOLID("Polos") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(activityId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val detail by produceState<ActivityDetail?>(null, activityId) {
        value = context.container.activities.detail(activityId)
    }
    var template by remember { mutableStateOf(ShareTemplate.MINIMAL) }
    var color by remember { mutableStateOf(OverlayColor.WHITE) }
    var background by remember { mutableStateOf(Background.TRANSPARENT) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var rendered by remember { mutableStateOf<Bitmap?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun usePhoto(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            photo = withContext(Dispatchers.IO) { ShareActions.loadPhoto(context, uri) }
            if (photo != null) background = Background.PHOTO
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { usePhoto(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) usePhoto(cameraUri) }

    val content = remember(detail) { detail?.toShareContent() }
    LaunchedEffect(content, template, color, background, photo) {
        val c = content ?: return@LaunchedEffect
        rendered = withContext(Dispatchers.Default) {
            ShareRenderer.render(
                c, template, color,
                photo = if (background == Background.PHOTO) photo else null,
                transparent = background == Background.TRANSPARENT,
            )
        }
    }
    val transparent = background == Background.TRANSPARENT

    suspend fun exportUri(): Uri? = rendered?.let { bmp ->
        withContext(Dispatchers.IO) { ShareActions.toCacheUri(context, bmp, png = transparent) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bagikan") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            // Preview, with a checkerboard so transparency is visible.
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.aspectRatio(9f / 16f).clip(RoundedCornerShape(20.dp))) {
                    if (transparent) Checkerboard(Modifier.fillMaxSize())
                    val bmp = rendered
                    if (bmp != null) Image(bmp.asImageBitmap(), "Pratinjau", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChipRow("Gaya", ShareTemplate.entries, template, { it.label }) { template = it }
                ChipRow("Warna", OverlayColor.entries, color, { it.label }) { color = it }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Latar", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
                    FilterChip(selected = transparent, onClick = { background = Background.TRANSPARENT }, label = { Text("Transparan") })
                    FilterChip(selected = background == Background.SOLID, onClick = { background = Background.SOLID }, label = { Text("Polos") })
                    FilterChip(
                        selected = background == Background.PHOTO,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp)) },
                        label = { Text("Galeri") },
                    )
                    FilterChip(
                        selected = false,
                        onClick = { ShareActions.newCameraUri(context).also { cameraUri = it; camera.launch(it) } },
                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp)) },
                        label = { Text("Kamera") },
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ShareActions.isInstagramInstalled(context)) {
                        Button(
                            onClick = { scope.launch { exportUri()?.let { ShareActions.shareToInstagramStory(context, it, asSticker = transparent) } } },
                            modifier = Modifier.weight(1f).height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Brand),
                        ) { Text("Story IG") }
                    }
                    Button(
                        onClick = { scope.launch { exportUri()?.let { ShareActions.shareGeneric(context, it, if (transparent) "image/png" else "image/jpeg") } } },
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Brand),
                    ) { Icon(Icons.Rounded.Share, null); Spacer(Modifier.size(6.dp)); Text("Bagikan") }
                    OutlinedButton(
                        onClick = {
                            val bmp = rendered ?: return@OutlinedButton
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { ShareActions.saveToGallery(context, bmp, png = transparent) }
                                Toast.makeText(context, if (ok) "Tersimpan di Pictures/Jejak" else "Gagal menyimpan", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.height(52.dp),
                    ) { Icon(Icons.Rounded.Download, "Simpan") }
                }
            }
        }
    }
}

@Composable
private fun <T> ChipRow(label: String, items: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 4.dp))
        items.forEach { FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(name(it)) }) }
    }
}

@Composable
private fun Checkerboard(modifier: Modifier) {
    Canvas(modifier) {
        val cell = 24f
        drawRect(Color(0xFF3A3B40))
        var y = 0f; var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) { drawRect(Color(0xFF2A2B2F), Offset(x, y), Size(cell, cell)); x += cell * 2 }
            y += cell; row++
        }
    }
}

private fun ActivityDetail.toShareContent(): ShareContent {
    val (speed, unit) = Format.speedValue(type, stats.avgSpeedMps)
    return ShareContent(
        title = activity.title,
        subtitle = Format.shortDate(activity.startTime),
        distanceKm = Format.distanceKm(stats.distanceM),
        duration = Format.duration(stats.movingTimeMs),
        speedValue = speed,
        speedUnit = if (unit == "/km") " /km" else " $unit",
        speedLabel = if (type.usesPace) "Pace" else "Kecepatan",
        elevation = "${stats.elevationGainM.toInt()} m",
        calories = "${stats.calories} kkal",
        route = points.map { it.lat to it.lon },
    )
}
