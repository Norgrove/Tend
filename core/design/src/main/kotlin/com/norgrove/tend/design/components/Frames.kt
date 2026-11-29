package com.norgrove.tend.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.tokens.TendSpacing

/**
 * The flow frame shared by setup and Sennight: back on the left, close on the right, progress
 * between them, one full-width button at the bottom. No "Step 2 of 6": the bar says it.
 */
@Composable
fun FlowFrame(
    step: Int,
    steps: Int,
    buttonLabel: String,
    onButton: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    buttonEnabled: Boolean = true,
    progressLabel: String = "Setup",
    content: @Composable ColumnScope.() -> Unit,
) {
    TendPage(modifier, color = Tend.surfaces.flow) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onBack != null) {
                    TendIconButton(TendIcons.Back, "Back", onBack, tint = MaterialTheme.colorScheme.onSurface)
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Progress(step, steps, progressLabel, Modifier.weight(1f))
                if (onClose != null) TendIconButton(TendIcons.Close, "Close", onClose) else Spacer(Modifier.size(48.dp))
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = TendSpacing.screenMargin)
                    .padding(top = TendSpacing.screenTop),
                verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
                content = content,
            )
            Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)) {
                BottomButton(buttonLabel, onButton, enabled = buttonEnabled)
            }
        }
    }
}

@Composable
private fun Progress(step: Int, steps: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo((step + 1).toFloat(), 1f..steps.toFloat(), steps)
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(steps) { i ->
            val c by animateColorAsState(
                if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                TendMotion.effects<Color>(),
                label = "segment",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .background(c, RoundedCornerShape(2.dp)),
            )
        }
    }
}

/** A pushed screen: back, then a 28 title, then content that scrolls. */
@Composable
fun PushedScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    TendPage(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .imePadding(),
        ) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                Box(Modifier.offset(x = (-12).dp)) {
                    TendIconButton(TendIcons.Back, "Back", onBack, tint = MaterialTheme.colorScheme.onSurface)
                }
                SerifTitle(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineMedium)
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = TendSpacing.screenMargin)
                    .padding(top = TendSpacing.screenTop, bottom = if (bottom == null) 32.dp else 0.dp)
                    .then(if (bottom == null) Modifier.navigationBarsPadding() else Modifier),
                content = content,
            )
            if (bottom != null) {
                Box(
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                ) { bottom() }
            }
        }
    }
}

