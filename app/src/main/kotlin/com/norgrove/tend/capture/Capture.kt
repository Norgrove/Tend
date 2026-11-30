package com.norgrove.tend.capture

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.CaptureButton
import com.norgrove.tend.design.components.ContentMaxWidth
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Copy

/**
 * The capture button, and the sheet it grows into (a container transform). The keyboard rises
 * with the sheet. Closing without saving drops the sheet back into the button and keeps the draft.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CaptureLayer(
    open: Boolean,
    draft: TextFieldState,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Boolean,
    buttonBottom: Dp,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberTendHaptics()
    BackHandler(enabled = open, onBack = onClose)
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(TendMotion.effects()), exit = fadeOut(TendMotion.fastEffects())) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .semantics { contentDescription = "Close" },
            )
        }
        SharedTransitionLayout(Modifier.align(Alignment.BottomCenter)) {
            val spatial = TendMotion.spatial<androidx.compose.ui.geometry.Rect>()
            val effects = TendMotion.effects<Float>()
            val fast = TendMotion.fastEffects<Float>()
            AnimatedContent(
                targetState = open,
                contentAlignment = Alignment.BottomEnd,
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(fast) },
                label = "capture",
                modifier = Modifier.widthIn(max = ContentMaxWidth),
            ) { isOpen ->
                // The container grows and the contents re-lay out inside it, never stretched:
                // the pencil fades out quickly and the field fades in once there's room for it.
                val shared = Modifier.sharedBounds(
                    rememberSharedContentState("capture"),
                    animatedVisibilityScope = this,
                    enter = fadeIn(effects),
                    exit = fadeOut(fast),
                    boundsTransform = { _, _ -> spatial },
                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                )
                if (isOpen) {
                    CaptureSheet(
                        draft = draft,
                        onSave = { if (onSave()) haptics.confirm() },
                        modifier = Modifier.imePadding().then(shared),
                    )
                } else {
                    Box(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = buttonBottom), contentAlignment = Alignment.BottomEnd) {
                        CaptureButton(onClick = onOpen, modifier = shared)
                    }
                }
            }
        }
    }
}

/** The capture card: one field, ready to type, and Save thought. */
@Composable
fun CaptureSheet(draft: TextFieldState, onSave: () -> Unit, modifier: Modifier = Modifier, autoFocus: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    val shape = RoundedCornerShape(topStart = TendRadius.cornerExtraLarge, topEnd = TendRadius.cornerExtraLarge)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(3.dp, shape)
            .clip(shape)
            .background(colors.surfaceContainerHighest)
            .grain()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 96.dp).padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
            if (draft.text.isEmpty()) {
                Text(Copy.NEW_THOUGHT, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }
            BasicTextField(
                state = draft,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { contentDescription = Copy.NEW_THOUGHT },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TendButton(Copy.SAVE_THOUGHT, onSave, enabled = draft.text.isNotBlank())
        }
    }
}

