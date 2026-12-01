package com.norgrove.tend.capture

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material3.TextButton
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
import com.norgrove.tend.design.components.CaptureCard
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
    editing: Boolean = false,
    edit: TextFieldState? = null,
    onEditSave: () -> Boolean = { false },
    onEditClear: () -> Unit = {},
    onEditClose: () -> Unit = {},
) {
    val haptics = rememberTendHaptics()
    BackHandler(enabled = open, onBack = onClose)
    BackHandler(enabled = editing, onBack = onEditClose)
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(open || editing, enter = fadeIn(TendMotion.effects()), exit = fadeOut(TendMotion.fastEffects())) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = if (editing) onEditClose else onClose)
                    .semantics { contentDescription = "Close" },
            )
        }
        // Editing a saved thought: the same card, rising from the bottom, with Clear beside Save.
        if (edit != null) {
            AnimatedVisibility(
                editing,
                enter = fadeIn(TendMotion.effects()) + slideInVertically(TendMotion.spatial()) { it / 2 },
                exit = fadeOut(TendMotion.fastEffects()) + slideOutVertically(TendMotion.spatial()) { it / 3 },
                modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = ContentMaxWidth).imePadding(),
            ) {
                CaptureCard(
                    draft = edit,
                    placeholder = Copy.NEW_THOUGHT,
                    saveLabel = Copy.SAVE,
                    onSave = {},
                    footer = {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { haptics.lightTick(); onEditClear() }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(Copy.CLEAR, style = MaterialTheme.typography.labelLarge)
                            }
                            TendButton(Copy.SAVE, { if (onEditSave()) haptics.confirm() }, enabled = edit.text.isNotBlank())
                        }
                    },
                )
            }
        }
        // The capture button steps aside while a saved thought is being edited.
        if (!editing) SharedTransitionLayout(Modifier.align(Alignment.BottomCenter)) {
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
                    CaptureCard(
                        draft = draft,
                        placeholder = Copy.NEW_THOUGHT,
                        saveLabel = Copy.SAVE_THOUGHT,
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
