package com.mecut.track.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecut.track.ui.theme.Caveat
import com.mecut.track.ui.theme.KaushanScript
import com.mecut.track.ui.theme.Palette

/** Emerald → mist-blue sweep used on script lettering; lighter stops in dark mode to keep contrast. */
@Composable
fun brandBrush(): Brush = if (isSystemInDarkTheme()) {
    Brush.linearGradient(listOf(Palette.Emerald400, Color(0xFF8FD3E8)))
} else {
    Brush.linearGradient(listOf(Palette.Emerald700, Palette.Emerald600, Palette.MistDeep))
}

/**
 * Brush-script text with optional gradient fill, outline and shadow.
 * The outline is a second, identical layout drawn underneath with a stroke, so both layers line up
 * exactly; only the fill layer is exposed to accessibility services.
 */
@Composable
fun ScriptText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    brush: Brush? = null,
    color: Color = Color.Unspecified,
    outline: Color? = null,
    outlineWidth: Dp = 3.dp,
    shadow: Shadow? = null,
    family: FontFamily = KaushanScript,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
) {
    val base = TextStyle(fontFamily = family, fontSize = fontSize, lineHeight = fontSize * 1.3, textAlign = textAlign ?: TextAlign.Unspecified)
    // Script swashes overhang their advance width; a little side room stops them being clipped.
    Box(modifier.padding(start = 2.dp, end = 8.dp)) {
        if (outline != null) {
            val px = with(LocalDensity.current) { outlineWidth.toPx() }
            Text(
                text, Modifier.clearAndSetSemantics { },
                style = base.copy(color = outline, shadow = shadow, drawStyle = Stroke(width = px, join = StrokeJoin.Round)),
                maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            )
        }
        val fill = if (brush != null) base.merge(TextStyle(brush = brush)) else base.copy(color = color)
        Text(
            text,
            style = if (outline == null) fill.copy(shadow = shadow) else fill,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The "jejak." wordmark: brush lettering with an amber full stop, like a finish marker. */
@Composable
fun Wordmark(modifier: Modifier = Modifier, fontSize: TextUnit = 30.sp, color: Color = Color.Unspecified) {
    // A TextStyle brush would paint over every span, so the gradient goes on the word's own span.
    val brush = brandBrush()
    val word = buildAnnotatedString {
        withStyle(if (color == Color.Unspecified) SpanStyle(brush = brush) else SpanStyle(color = color)) { append("jejak") }
        withStyle(SpanStyle(color = Palette.Amber)) { append(".") }
    }
    Text(
        word, modifier.padding(end = 6.dp),
        style = TextStyle(fontFamily = KaushanScript, fontSize = fontSize, lineHeight = fontSize * 1.3),
    )
}

/** A small handwritten aside, slightly tilted like a note scribbled in the margin. */
@Composable
fun HandNote(text: String, color: Color, modifier: Modifier = Modifier, fontSize: TextUnit = 18.sp, tilt: Float = -4f) {
    Text(
        text, modifier.rotate(tilt),
        style = TextStyle(fontFamily = Caveat, fontSize = fontSize, lineHeight = fontSize, shadow = Shadow(Color.Black.copy(alpha = 0.12f), Offset(0f, 2f), 4f)),
        color = color, maxLines = 1,
    )
}

/**
 * Reveals content left → right like ink being written, with a soft feathered pen edge.
 * [progress] is read at draw time, so animating it only redraws (no recomposition).
 */
fun Modifier.writeOn(progress: () -> Float, feather: Float = 0.18f): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val p = progress().coerceIn(0f, 1f)
        if (p >= 1f) return@drawWithContent
        val band = size.width * feather
        val edge = -band + (size.width + band) * p
        drawRect(
            Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = edge, endX = edge + band),
            blendMode = BlendMode.DstIn,
        )
    }
