package com.mecut.track.ui.intro

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecut.track.ui.components.Wordmark
import com.mecut.track.ui.components.writeOn
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.Palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The launcher icon's route, in its 108-unit adaptive-icon viewport (visible disc = units 18..90). */
private const val ROUTE = "M36,70 C36,56 50,58 52,48 C54,38 44,36 48,30 C52,25 62,28 66,34 C70,40 64,48 70,54"
private val START = Offset(36f, 70f)
private val FINISH = Offset(70f, 54f)

/** Measured size of the system splash disc (API 31+: 240 dp icon area, disc 192 dp), centred on screen. */
private val DISC = 192.dp

/**
 * Animated brand intro shown right after the system splash (~1.7 s, tap to skip).
 * The system splash shows a plain emerald disc at the same size and position (192 dp, centred),
 * so the hand-off is invisible: the route then draws itself into the disc, the disc lifts,
 * and the "jejak." wordmark is written underneath.
 */
@Composable
fun BrandIntro(onDone: () -> Unit) {
    val draw = remember { Animatable(0f) }
    val finish = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    val write = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)

    LaunchedEffect(Unit) {
        launch { draw.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { delay(540); finish.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f)) }
        launch { delay(500); lift.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        launch { delay(720); write.animateTo(1f, tween(640, easing = LinearOutSlowInEasing)) }
        launch { delay(1150); tagline.animateTo(1f, tween(320)) }
        delay(1750)
        done()
    }

    val route = remember { PathParser().parsePathString(ROUTE).toPath() }
    val measure = remember { PathMeasure().apply { setPath(route, false) } }
    val segment = remember { Path() }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { done() } }
            .semantics { contentDescription = "Jejak, memuat" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.size(DISC).graphicsLayer {
                val l = lift.value
                val s = 1f - 0.45f * l
                scaleX = s; scaleY = s
                translationY = -l * 84.dp.toPx()
            },
        ) {
            // Same direction as the launcher/splash gradient: dark top-left → light bottom-right.
            drawCircle(Brush.linearGradient(listOf(Palette.Emerald900, Palette.Emerald500), Offset.Zero, Offset(size.width, size.height)))
            val k = size.width / 72f
            withTransform({ scale(k, k, pivot = Offset.Zero); translate(-18f, -18f) }) {
                segment.reset()
                measure.getSegment(0f, measure.length * draw.value, segment, true)
                drawPath(segment, Color.White, style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(Color.White, 5f, START)
                val f = finish.value
                if (f > 0f) {
                    drawCircle(Palette.Emerald900, 5f * f, FINISH)
                    drawCircle(Color.White, 5f * f, FINISH, style = Stroke(3f))
                }
            }
        }
        Wordmark(Modifier.offset(y = 36.dp).writeOn({ write.value }), fontSize = 56.sp)
        Text(
            "Rekam setiap langkahmu.",
            style = MaterialTheme.typography.bodyLarge, color = Jejak.colors.muted,
            modifier = Modifier.offset(y = 96.dp).graphicsLayer {
                alpha = tagline.value
                translationY = (1f - tagline.value) * 8.dp.toPx()
            },
        )
    }
}
