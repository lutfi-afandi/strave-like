package com.mecut.track.ui.share

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.mecut.track.ui.share.ShareRenderer.Sticker
import com.mecut.track.ui.share.ShareRenderer.StickerTransform
import kotlin.math.abs
import kotlin.math.roundToInt

private val W = ShareRenderer.WIDTH.toFloat()
private val H = ShareRenderer.HEIGHT.toFloat()
const val STICKER_MIN_SCALE = 0.3f
/** Above ~1.6× the bitmap starts to look soft; the overlay is rendered at 1×. */
const val STICKER_MAX_SCALE = 1.6f
/** Snap distance to the centre lines, in canvas pixels (1080-wide). */
private const val SNAP = 18f

/**
 * Live 9:16 preview where the record overlay behaves like an Instagram story sticker:
 * drag to move, pinch to resize, twist to rotate, double-tap to put it back.
 * Centre guides appear (with a light haptic tick) when it snaps to the middle.
 * Coordinates are kept in the 1080×1920 canvas space, so export matches the preview exactly.
 */
@Composable
fun StickerCanvas(
    background: Bitmap?,
    sticker: Sticker?,
    transform: StickerTransform?,
    onTransform: (StickerTransform) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val bgImage = remember(background) { background?.asImageBitmap() }
    val stImage = remember(sticker) { sticker?.bitmap?.asImageBitmap() }
    val current by rememberUpdatedState(transform)
    val currentSticker by rememberUpdatedState(sticker)
    val update by rememberUpdatedState(onTransform)
    var guideX by remember { mutableStateOf(false) }
    var guideY by remember { mutableStateOf(false) }

    fun reset() { currentSticker?.let { update(StickerTransform.home(it)) } }
    fun rescale(f: Float) { current?.let { update(it.copy(scale = (it.scale * f).coerceIn(STICKER_MIN_SCALE, STICKER_MAX_SCALE))) } }

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    val t = current ?: return@detectTransformGestures
                    val k = size.width / W
                    var cx = (t.cx + pan.x / k).coerceIn(0f, W)
                    var cy = (t.cy + pan.y / k).coerceIn(0f, H)
                    val snapX = abs(cx - W / 2) < SNAP
                    val snapY = abs(cy - H / 2) < SNAP
                    if (snapX) cx = W / 2
                    if (snapY) cy = H / 2
                    if ((snapX && !guideX) || (snapY && !guideY)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    guideX = snapX; guideY = snapY
                    update(
                        StickerTransform(
                            cx, cy,
                            scale = (t.scale * zoom).coerceIn(STICKER_MIN_SCALE, STICKER_MAX_SCALE),
                            rotation = t.rotation + rotation,
                        ),
                    )
                }
            }
            // Hide the guides once every finger is lifted (observed without consuming anything).
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                    guideX = false; guideY = false
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { reset() }) }
            .semantics {
                contentDescription = "Pratinjau. Seret untuk memindahkan stiker, cubit untuk mengubah ukuran, ketuk dua kali untuk mengatur ulang."
                customActions = listOf(
                    CustomAccessibilityAction("Perbesar stiker") { rescale(1.15f); true },
                    CustomAccessibilityAction("Perkecil stiker") { rescale(1 / 1.15f); true },
                    CustomAccessibilityAction("Atur ulang posisi stiker") { reset(); true },
                )
            },
    ) {
        val k = size.width / W
        bgImage?.let {
            drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
        }
        val t = transform
        val img = stImage
        if (t != null && img != null) {
            withTransform({
                translate(t.cx * k, t.cy * k)
                rotate(t.rotation, pivot = Offset.Zero)
                scale(t.scale * k, t.scale * k, pivot = Offset.Zero)
            }) {
                drawImage(
                    img, dstOffset = IntOffset(-img.width / 2, -img.height / 2),
                    dstSize = IntSize(img.width, img.height), filterQuality = FilterQuality.Medium,
                )
            }
        }
        val guide = Color(0xFFF4A63B)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))
        if (guideX) drawLine(guide, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 1.5.dp.toPx(), pathEffect = dash)
        if (guideY) drawLine(guide, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.5.dp.toPx(), pathEffect = dash)
    }
}
