package com.norgrove.tend.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius

/**
 * The capture card: one field, ready to type, and one button. Shared by the capture sheet in
 * the app and the capture window the widget opens. [footer] replaces the button row, for the
 * quiet confirmation after saving.
 */
@Composable
fun CaptureCard(
    draft: TextFieldState,
    placeholder: String,
    saveLabel: String,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    /** A sheet by default; the widget's capture window uses a whole card, in the stack's tone. */
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(topStart = TendRadius.cornerExtraLarge, topEnd = TendRadius.cornerExtraLarge),
    containerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    sheet: Boolean = true,
    /** A photo or link shown above the words (phase 6). */
    attachment: (@Composable () -> Unit)? = null,
    /** Save is offered once there's something to save: words, or an attachment. */
    canSave: Boolean = draft.text.isNotBlank(),
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (sheet) 3.dp else 0.dp, shape)
            .clip(shape)
            .background(containerColor)
            .grain()
            .then(if (sheet) Modifier.navigationBarsPadding() else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        attachment?.invoke()
        Box(Modifier.fillMaxWidth().heightIn(min = if (attachment != null) 48.dp else 96.dp).padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
            if (draft.text.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
            BasicTextField(
                state = draft,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = if (attachment != null) 1 else 3, maxHeightInLines = 8),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { contentDescription = placeholder },
            )
        }
        if (footer != null) {
            footer()
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TendButton(saveLabel, onSave, enabled = canSave)
            }
        }
    }
}
