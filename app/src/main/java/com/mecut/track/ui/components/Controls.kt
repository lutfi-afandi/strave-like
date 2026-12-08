package com.mecut.track.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mecut.track.ui.theme.Jejak

/** Segmented control in a soft track; the selected option is a raised white pill. */
@Composable
fun <T> PillTabs(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
    trackColor: Color = Color.White.copy(alpha = 0.55f),
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(trackColor).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val bg by animateColorAsState(if (isSelected) Jejak.colors.card else Color.Transparent, label = "pill")
            Row(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                    .selectable(isSelected, role = Role.Tab, onClick = { onSelect(option) }),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.let {
                    Icon(it(option), null, Modifier.size(18.dp),
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else Jejak.colors.muted)
                    Spacer(Modifier.size(6.dp))
                }
                Text(label(option), style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Jejak.colors.muted)
            }
        }
    }
}

/** Primary call-to-action: ink pill with a double chevron, as in the reference "Start" buttons. */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, leading: ImageVector? = null) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
        color = Jejak.colors.ink, contentColor = Jejak.colors.onInk,
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            leading?.let { Icon(it, null, Modifier.size(20.dp)); Spacer(Modifier.size(8.dp)) }
            Text(text, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.size(6.dp))
            DoubleChevron()
        }
    }
}

@Composable
fun DoubleChevron(tint: Color = Jejak.colors.onInk) {
    Box {
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = tint)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.padding(start = 6.dp).size(18.dp), tint = tint)
    }
}

/** Small square button floating over maps (back, star, menu). */
@Composable
fun SquareIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick, modifier = modifier.size(48.dp), shape = RoundedCornerShape(14.dp),
        color = Jejak.colors.card, shadowElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size(22.dp)) }
    }
}

/** Big round control used while recording. */
@Composable
fun RoundAction(
    icon: ImageVector, description: String, color: Color, contentColor: Color,
    size: Int, onClick: () -> Unit, modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        shape = CircleShape, color = color, contentColor = contentColor, modifier = modifier.size(size.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size((size * 0.42f).dp)) }
    }
}
