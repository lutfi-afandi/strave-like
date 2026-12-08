package com.mecut.track.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.mecut.track.domain.SeriesPoint

/** Minimal area chart drawn on Canvas; avoids pulling in a charting library. */
@Composable
fun AreaChart(
    title: String,
    series: List<SeriesPoint>,
    color: Color,
    minLabel: String,
    maxLabel: String,
    modifier: Modifier = Modifier,
) {
    // Leading/trailing zeros are start/stop artefacts, not real data.
    val series = series.dropWhile { it.value <= 0.0 }.dropLastWhile { it.value <= 0.0 }
    Column(modifier) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$minLabel – $maxLabel", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp)) {
            if (series.size < 2) return@Canvas
            val minX = series.first().distanceM
            val spanX = (series.last().distanceM - minX).takeIf { it > 0 } ?: 1.0
            val minY = series.minOf { it.value }
            val spanY = (series.maxOf { it.value } - minY).takeIf { it > 0 } ?: 1.0
            fun x(p: SeriesPoint) = ((p.distanceM - minX) / spanX * size.width).toFloat()
            fun y(p: SeriesPoint) = (size.height - (p.value - minY) / spanY * size.height * 0.9).toFloat()
            val line = Path()
            series.forEachIndexed { i, p -> if (i == 0) line.moveTo(x(p), y(p)) else line.lineTo(x(p), y(p)) }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
            drawPath(line, color, style = Stroke(width = 5f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}
