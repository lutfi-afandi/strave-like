package com.mecut.track.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.max

/**
 * Projects lat/lon pairs into a box keeping the route's real proportions.
 * Shared by list thumbnails and the share image renderer.
 */
object RouteProjection {
    /** Returns x,y pairs normalised to [0,1] inside a square, centred. */
    fun normalize(latLon: List<Pair<Double, Double>>): List<Pair<Float, Float>> {
        if (latLon.size < 2) return emptyList()
        val midLat = latLon.sumOf { it.first } / latLon.size
        val k = cos(Math.toRadians(midLat))
        val xs = latLon.map { it.second * k }
        val ys = latLon.map { -it.first }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val span = max(maxX - minX, maxY - minY).takeIf { it > 0 } ?: return emptyList()
        val offX = (span - (maxX - minX)) / 2
        val offY = (span - (maxY - minY)) / 2
        return xs.indices.map { i ->
            (((xs[i] - minX + offX) / span).toFloat()) to (((ys[i] - minY + offY) / span).toFloat())
        }
    }
}

/** Lightweight route outline drawn without a map, e.g. for history thumbnails. */
@Composable
fun RouteShape(
    latLon: List<Pair<Double, Double>>,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF059669),
    strokeWidth: Float = 6f,
) {
    val normalized = remember(latLon) { RouteProjection.normalize(latLon) }
    Canvas(modifier) {
        if (normalized.isEmpty()) return@Canvas
        val pad = strokeWidth * 2
        val size = minOf(size.width, size.height) - pad * 2
        val dx = (this.size.width - size) / 2
        val dy = (this.size.height - size) / 2
        val path = Path()
        normalized.forEachIndexed { i, (x, y) ->
            val px = dx + x * size; val py = dy + y * size
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val (sx, sy) = normalized.first()
        drawCircle(Color.White, strokeWidth * 1.1f, Offset(dx + sx * size, dy + sy * size))
        drawCircle(color, strokeWidth * 0.7f, Offset(dx + sx * size, dy + sy * size))
    }
}
