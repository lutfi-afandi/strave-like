package com.mecut.track.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mecut.track.domain.ActivityType
import com.mecut.track.ui.components.InkButton
import com.mecut.track.ui.components.ScriptText
import com.mecut.track.ui.components.brandBrush
import com.mecut.track.ui.theme.Jejak

const val TITLE_MAX = 40

/** Quick picks per activity type, in the casual tone people actually use on Strava. */
private fun suggestions(type: ActivityType) = when (type) {
    ActivityType.RUN -> listOf("Lari pagi di taman", "Long run santai", "Interval biar kencang", "OTW 70 kg")
    ActivityType.WALK -> listOf("Jalan pagi di taman", "Jalan santai sore", "Keliling komplek", "OTW 70 kg")
    ActivityType.RIDE -> listOf("Gowes pagi", "Gowes santai sore", "Bike to work", "Nanjak terus")
}

/**
 * Bottom sheet to name an activity. Opens with the current title selected, so typing replaces it.
 * Saving an empty field restores the automatic title ([defaultTitle]).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TitleSheet(
    current: String,
    defaultTitle: String,
    type: ActivityType,
    prompt: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var field by remember { mutableStateOf(TextFieldValue(current, TextRange(0, current.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = { onSave(field.text.trim().ifEmpty { defaultTitle }) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            ScriptText(prompt, fontSize = 32.sp, brush = brandBrush(), modifier = Modifier.semantics { heading() })
            Text(
                "Kosongkan untuk memakai judul otomatis.",
                style = MaterialTheme.typography.bodySmall, color = Jejak.colors.muted,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = field,
                onValueChange = { if (it.text.length <= TITLE_MAX) field = it },
                label = { Text("Judul aktivitas") },
                placeholder = { Text(defaultTitle) },
                singleLine = true,
                supportingText = { Text("${field.text.length}/$TITLE_MAX") },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(4.dp))
            Text("Atau pilih cepat", style = MaterialTheme.typography.labelMedium, color = Jejak.colors.muted)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions(type).forEach { s ->
                    SuggestionChip(
                        onClick = { field = TextFieldValue(s, TextRange(s.length)) },
                        label = { Text(s) },
                        shape = RoundedCornerShape(12.dp),
                        colors = SuggestionChipDefaults.suggestionChipColors(containerColor = Jejak.colors.card),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            InkButton("Simpan judul", save, Modifier.fillMaxWidth())
            TextButton(onDismiss, Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text("Nanti saja", color = Jejak.colors.muted)
            }
        }
    }
}
