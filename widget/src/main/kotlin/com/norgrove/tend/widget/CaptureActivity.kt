package com.norgrove.tend.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.CaptureCard
import com.norgrove.tend.design.components.ContentMaxWidth
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The small capture window the widget opens, with the keyboard already up. */
@AndroidEntryPoint
class CaptureActivity : ComponentActivity() {
    @Inject lateinit var repo: TendRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TendTheme {
                CaptureWindow(
                    onSave = { text -> repo.saveThought(text).also { if (it) TendWidgets.updateAll(this) } },
                    onClose = ::finish,
                )
            }
        }
    }
}

@Composable
fun CaptureWindow(onSave: suspend (String) -> Boolean, onClose: () -> Unit, draft: TextFieldState = remember { TextFieldState() }) {
    val haptics = rememberTendHaptics()
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        AnimatedVisibility(
            shown,
            enter = fadeIn(TendMotion.effects()) + slideInVertically(TendMotion.spatial()) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = ContentMaxWidth).imePadding(),
        ) {
            CaptureCard(
                draft = draft,
                placeholder = Copy.NEW_THOUGHT,
                saveLabel = Copy.SAVE_THOUGHT,
                onSave = {
                    scope.launch {
                        // An empty save does nothing; the field keeps focus.
                        if (onSave(draft.text.toString())) {
                            haptics.confirm()
                            saved = true
                            delay(1_400)
                            onClose()
                        }
                    }
                },
                modifier = Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                footer = if (saved) {
                    {
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                            Text(
                                Copy.THOUGHT_SAVED,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                } else null,
            )
        }
    }
}
