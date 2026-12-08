package com.mecut.track.ui.components

import com.mecut.track.ui.theme.Poppins
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.mecut.track.ui.theme.Jejak
import com.mecut.track.ui.theme.statStyle

/** Plain content card: white, hairline border, no heavy shadow. */
@Composable
fun JCard(
    modifier: Modifier = Modifier,
    color: Color = Jejak.colors.card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val border = if (color == Jejak.colors.card) BorderStroke(1.dp, Jejak.colors.cardLine) else null
    if (onClick != null) Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border) {
        Column(Modifier.padding(20.dp), content = content)
    } else Surface(modifier = modifier, shape = shape, color = color, border = border) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

/** Row card: title + helper text on the left, big value + unit on the right. */
@Composable
fun MetricRow(title: String, helper: String, value: String, unit: String, modifier: Modifier = Modifier, accent: Color? = null) {
    Surface(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$title $value $unit" },
        shape = RoundedCornerShape(20.dp), color = Jejak.colors.card, border = BorderStroke(1.dp, Jejak.colors.cardLine),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(helper, style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(value, style = statStyle(24), color = accent ?: MaterialTheme.colorScheme.onSurface)
                Text(unit, style = MaterialTheme.typography.labelSmall, color = Jejak.colors.muted)
            }
        }
    }
}

/** Tinted tile with icon badge (reference: colourful stat tiles). */
@Composable
fun StatTile(
    icon: ImageVector, value: String, unit: String, label: String,
    container: Color, accent: Color, modifier: Modifier = Modifier,
) {
    Surface(modifier.clearAndSetSemantics { contentDescription = "$label $value $unit" },
        shape = RoundedCornerShape(22.dp), color = container) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(20.dp), tint = accent) }
            }
            Column {
                // Value and unit share one line; on narrow tiles the figure shrinks instead of the unit wrapping.
                val muted = Jejak.colors.muted
                BasicText(
                    buildAnnotatedString {
                        append(value)
                        withStyle(SpanStyle(fontFamily = Poppins, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.sp, color = muted)) {
                            append(" $unit")
                        }
                    },
                    style = statStyle(22).copy(color = MaterialTheme.colorScheme.onSurface),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 22.sp),
                )
                Text(label, style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted)
            }
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}
