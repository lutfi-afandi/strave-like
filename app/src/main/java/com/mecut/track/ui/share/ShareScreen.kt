package com.mecut.track.ui.share

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.selectable
import com.mecut.track.container
import com.mecut.track.data.ActivityDetail
import com.mecut.track.domain.Format
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.PillTabs
import com.mecut.track.ui.components.SquareIconButton
import com.mecut.track.ui.theme.Jejak
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Background(val label: String, val icon: ImageVector) {
    TRANSPARENT("Stiker", Icons.Rounded.GridOn),
    SOLID("Kontur", Icons.Rounded.Landscape),
    PHOTO("Galeri", Icons.Rounded.PhotoLibrary),
}

@Composable
fun ShareScreen(activityId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val detail by produceState<ActivityDetail?>(null, activityId) { value = context.container.activities.detail(activityId) }
    var template by remember { mutableStateOf(ShareTemplate.MINIMAL) }
    var color by remember { mutableStateOf(OverlayColor.WHITE) }
    var background by remember { mutableStateOf(Background.SOLID) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var bg by remember { mutableStateOf<Bitmap?>(null) }
    var sticker by remember { mutableStateOf<ShareRenderer.Sticker?>(null) }
    var transform by remember { mutableStateOf<ShareRenderer.StickerTransform?>(null) }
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
    // A new template has a different layout, so its sticker starts from its own home position.
    // Declared before the sticker effect so the reset lands first.
    LaunchedEffect(template) { transform = null }
    LaunchedEffect(background, photo, color) {
        bg = withContext(Dispatchers.Default) {
            ShareRenderer.renderBackground(
                color,
                photo = if (background == Background.PHOTO) photo else null,
                transparent = background == Background.TRANSPARENT,
            )
        }
    }
    LaunchedEffect(content, template, color, background, photo) {
        val c = content ?: return@LaunchedEffect
        // Over a photo or as a loose sticker the text needs a soft shadow to stay readable.
        val shadow = (background == Background.PHOTO && photo != null) || background == Background.TRANSPARENT
        val s = withContext(Dispatchers.Default) { ShareRenderer.renderSticker(context, c, template, color, shadow) }
        sticker = s
        if (transform == null) transform = ShareRenderer.StickerTransform.home(s)
    }
    val transparent = background == Background.TRANSPARENT
    val moved = sticker?.let { s -> transform?.let { it != ShareRenderer.StickerTransform.home(s) } } == true

    /** Flattens background + positioned sticker at full 1080×1920, exactly as previewed. */
    suspend fun finalBitmap(): Bitmap? {
        val s = sticker ?: return null
        val t = transform ?: return null
        val b = bg
        return withContext(Dispatchers.Default) { ShareRenderer.compose(b, s, t) }
    }
    suspend fun exportUri(): Uri? = finalBitmap()?.let { bmp ->
        withContext(Dispatchers.IO) { ShareActions.toCacheUri(context, bmp, png = transparent) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
            Spacer(Modifier.size(16.dp))
            Column {
                Text("Bagikan", style = MaterialTheme.typography.headlineSmall)
                Text(if (transparent) "PNG transparan · tempel sebagai stiker" else "Gambar 9:16 · siap untuk Story",
                    style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.aspectRatio(9f / 16f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(24.dp))) {
                if (transparent) Checkerboard(Modifier.fillMaxSize())
                StickerCanvas(bg, sticker, transform, { transform = it }, Modifier.fillMaxSize())
                if (sticker == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
                if (moved) {
                    Surface(
                        onClick = { sticker?.let { transform = ShareRenderer.StickerTransform.home(it) } },
                        shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), contentColor = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(40.dp),
                    ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.RestartAlt, "Atur ulang posisi stiker", Modifier.size(20.dp)) } }
                }
            }
        }
        Text(
            "Geser stiker · cubit untuk ubah ukuran · putar dengan dua jari · ketuk 2x untuk reset",
            style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
        )
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillTabs(ShareTemplate.entries, template, { it.label }, { template = it }, Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Background.entries.forEach { b ->
                    OptionChip(b.label, b.icon, b == background) {
                        if (b == Background.PHOTO) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        else background = b
                    }
                }
                OptionChip("Kamera", Icons.Rounded.PhotoCamera, false) {
                    ShareActions.newCameraUri(context).also { cameraUri = it; camera.launch(it) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Warna", style = MaterialTheme.typography.labelLarge, color = Jejak.colors.muted, modifier = Modifier.width(56.dp))
                OverlayColor.entries.forEach { c -> ColorDot(c, c == color) { color = c } }
                Spacer(Modifier.weight(1f))
                Text(color.label, style = MaterialTheme.typography.labelLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                InkButton("Bagikan", {
                    scope.launch { exportUri()?.let { ShareActions.shareGeneric(context, it, if (transparent) "image/png" else "image/jpeg") } }
                }, Modifier.weight(1f), leading = Icons.Rounded.Share)
                if (ShareActions.isInstagramInstalled(context)) {
                    Button(
                        onClick = { scope.launch { exportUri()?.let { ShareActions.shareToInstagramStory(context, it, asSticker = transparent) } } },
                        modifier = Modifier.height(56.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) { Text("Story") }
                }
                Surface(
                    onClick = {
                        scope.launch {
                            val bmp = finalBitmap() ?: return@launch
                            val ok = withContext(Dispatchers.IO) { ShareActions.saveToGallery(context, bmp, png = transparent) }
                            Toast.makeText(context, if (ok) "Tersimpan di Pictures/Jejak" else "Gagal menyimpan", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(16.dp), color = Jejak.colors.mint, contentColor = Jejak.colors.onMint,
                    modifier = Modifier.size(56.dp),
                ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Download, "Simpan ke galeri") } }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ColorDot(c: OverlayColor, selected: Boolean, onClick: () -> Unit) {
    val fill = when (c) {
        OverlayColor.WHITE -> Color.White
        OverlayColor.EMERALD -> Color(0xFF059669)
        OverlayColor.INK -> Color(0xFF0E1A16)
    }
    // Swatch with an outer ring when selected; the name is announced and shown beside the row.
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "Warna ${c.label}" }
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(fill).border(1.dp, Jejak.colors.cardLine, CircleShape))
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(16.dp),
            tint = if (c == OverlayColor.WHITE) Color(0xFF0E1A16) else Color.White)
    }
}

@Composable
private fun OptionChip(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.height(44.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Jejak.colors.ink else Jejak.colors.card,
        contentColor = if (selected) Jejak.colors.onInk else MaterialTheme.colorScheme.onSurface,
        border = if (selected) null else BorderStroke(1.dp, Jejak.colors.cardLine),
    ) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Checkerboard(modifier: Modifier) {
    Canvas(modifier) {
        val cell = 24f
        drawRect(Color(0xFF2A3430))
        var y = 0f; var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) { drawRect(Color(0xFF1E2724), Offset(x, y), Size(cell, cell)); x += cell * 2 }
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
