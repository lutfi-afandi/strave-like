package com.mecut.track.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.Poppins
import com.mecut.track.ui.theme.statStyle

data class StatItem(val label: String, val value: String, val unit: String = "")

/** Dark rounded bar with up to four stats separated by hairlines (reference: "Summary" screen). */
@Composable
fun StatPill(items: List<StatItem>, modifier: Modifier = Modifier, valueSize: Int = 24) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Jejak.colors.ink)
            .padding(horizontal = 8.dp, vertical = 16.dp).height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight(0.7f).background(Jejak.colors.onInkMuted.copy(alpha = 0.35f)))
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp)
                    .clearAndSetSemantics { contentDescription = "${item.label} ${item.value} ${item.unit}" },
            ) {
                Text(item.label, style = MaterialTheme.typography.labelMedium, color = Jejak.colors.onInkMuted)
                ValueWithUnit(item.value, item.unit, valueSize, Jejak.colors.onInk, Jejak.colors.onInkMuted)
            }
        }
    }
}

/**
 * A figure with its unit on one line ("2:40 /km"). On narrow layouts the whole line shrinks
 * (down to ~60%) instead of the unit wrapping onto a second line.
 */
@Composable
fun ValueWithUnit(value: String, unit: String, size: Int, color: Color, unitColor: Color, modifier: Modifier = Modifier) {
    BasicText(
        buildAnnotatedString {
            append(value)
            if (unit.isNotEmpty()) withStyle(
                SpanStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.sp, color = unitColor),
            ) { append(" $unit") }
        },
        modifier,
        style = statStyle(size).copy(color = color),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = (size * 0.6f).sp, maxFontSize = size.sp),
    )
}
