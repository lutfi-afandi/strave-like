package com.mecut.track.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural topographic contour lines: a few "hills", each drawn as nested wobbly
 * loops. Deterministic per seed, resolution-independent (unit square), and shared by
 * the Compose UI and the share-image renderer.
 */
object TopoLines {
    /** Each loop is a list of x,y points in a 0..1 square (may extend past the edges). */
    fun loops(seed: Int = 7, hills: Int = 3, rings: Int = 9): List<List<Pair<Float, Float>>> {
        val rnd = java.util.Random(seed.toLong())
        val out = mutableListOf<List<Pair<Float, Float>>>()
        repeat(hills) {
            val cx = rnd.nextFloat()
            val cy = rnd.nextFloat()
            val base = 0.05f + rnd.nextFloat() * 0.05f
            val waves = List(3) { Triple(2 + rnd.nextInt(4), 0.04f + rnd.nextFloat() * 0.10f, rnd.nextFloat() * 2 * PI.toFloat()) }
            for (ring in 1..rings) {
                val r = base * ring
                out += List(97) { i ->
                    val t = (i / 96f) * 2 * PI.toFloat()
                    // Wobble grows with the ring so outer lines look looser, like real terrain.
                    val wobble = waves.sumOf { (n, a, p) -> (a * sin(n * t + p + ring * 0.35f)).toDouble() }.toFloat()
                    val rr = r * (1 + wobble * (0.6f + ring * 0.08f))
                    (cx + rr * cos(t)) to (cy + rr * sin(t) * 0.8f)
                }
            }
        }
        return out
    }
}

/** Draws the contour pattern behind content, clipped by the parent's shape. */
fun Modifier.topoBackground(color: Color, seed: Int = 7, strokePx: Float = 2.2f, hills: Int = 3, rings: Int = 9): Modifier = this.drawBehind {
    val side = maxOf(size.width, size.height)
    TopoLines.loops(seed, hills, rings).forEach { loop ->
        val path = Path()
        loop.forEachIndexed { i, (x, y) ->
            val px = x * side; val py = y * side
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, color, style = Stroke(strokePx))
    }
}

@Composable
fun TopoBox(color: Color, modifier: Modifier = Modifier, seed: Int = 7, content: @Composable () -> Unit) {
    val m = remember(color, seed) { Modifier.topoBackground(color, seed) }
    Box(modifier.then(m)) { content() }
}

/** Opaque strip behind the status bar so scrolled content never collides with system icons. */
@Composable
fun StatusBarScrim(color: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Spacer(
        modifier.then(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(color))
    )
}
