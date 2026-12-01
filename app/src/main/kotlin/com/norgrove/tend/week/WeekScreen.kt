package com.norgrove.tend.week

import androidx.compose.foundation.layout.Box
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.grain
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.foundation.background
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SectionHeading
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
data class ThoughtUi(val id: Long, val text: String, val saved: String)

@HiltViewModel
class WeekViewModel @Inject constructor(repo: TendRepository, clock: Clock) : ViewModel() {
    val thoughts: StateFlow<List<ThoughtUi>> = repo.waitingThoughts().map { list ->
        val now = LocalDateTime.now(clock)
        list.map { ThoughtUi(it.id, it.text, Copy.savedWhen(LocalDateTime.ofInstant(it.created, clock.zone), now)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun WeekRoute(padding: PaddingValues, onEdit: (ThoughtUi) -> Unit, onClear: (ThoughtUi) -> Unit, vm: WeekViewModel = hiltViewModel()) {
    val thoughts by vm.thoughts.collectAsStateWithLifecycle()
    WeekContent(thoughts, padding, onEdit, onClear)
}

/**
 * Week, until Sennight arrives: the title, one calm line, and the thoughts you've saved, newest
 * first, with no counts. The section is hidden when there are none.
 */
@Composable
fun WeekContent(
    thoughts: List<ThoughtUi>,
    padding: PaddingValues,
    onEdit: (ThoughtUi) -> Unit = {},
    onClear: (ThoughtUi) -> Unit = {},
) {
    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = TendSpacing.screenTop, bottom = TendSpacing.fabClearance),
        ) {
            // An empty overline keeps tab titles on the same baseline across tabs.
            Overline(" ")
            Spacer(Modifier.height(4.dp))
            SerifTitle("Week")
            Spacer(Modifier.height(TendSpacing.group))
            Text("Coming soon: your weekly review", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (thoughts.isNotEmpty()) {
                SectionHeading(Copy.WAITING_FOR_SENNIGHT, inset = true)
                GroupedList {
                    thoughts.forEachIndexed { i, t ->
                        key(t.id) { ThoughtRow(t, divider = i > 0, onEdit = onEdit, onClear = onClear) }
                    }
                }
            }
        }
    }
}

/**
 * A waiting thought. Tap to edit it; swipe it towards the left to clear it. A quiet "Clear"
 * shows behind as it slides, one light tick marks the point of no return, and the row closes
 * up before the thought is cleared, with Undo.
 */
@Composable
private fun ThoughtRow(t: ThoughtUi, divider: Boolean, onEdit: (ThoughtUi) -> Unit, onClear: (ThoughtUi) -> Unit) {
    val haptics = rememberTendHaptics()
    val visible = remember { MutableTransitionState(true) }
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipe.targetValue) {
        if (swipe.targetValue == SwipeToDismissBoxValue.EndToStart) haptics.lightTick()
    }
    // Once the row has closed up, the thought is cleared.
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (visible.isIdle && !visible.currentState) onClear(t)
    }
    AnimatedVisibility(
        visibleState = visible,
        exit = shrinkVertically(TendMotion.spatial()) + fadeOut(TendMotion.fastEffects()),
    ) {
        Column {
            if (divider) GroupedDivider()
            SwipeToDismissBox(
                state = swipe,
                enableDismissFromStartToEnd = false,
                onDismiss = { visible.targetState = false },
                backgroundContent = { ClearBehind(swipe.progress, swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) },
                modifier = Modifier.semantics {
                    customActions = listOf(CustomAccessibilityAction(Copy.CLEAR) { visible.targetState = false; true })
                },
            ) {
                // The row keeps its own surface, so it slides over the "Clear" behind it.
                Box(Modifier.background(Tend.surfaces.rowToDo).grain()) {
                    GroupedRow(t.text, detail = t.saved, onClick = { onEdit(t) }, trailing = null)
                }
            }
        }
    }
}

@Composable
private fun ClearBehind(progress: Float, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    val p = if (active) progress.coerceIn(0f, 1f) else 0f
    // "Clear" exists only while the row is moving left, so nothing shows at rest or the other way.
    Box(
        Modifier
            .fillMaxSize()
            .background(if (active && progress > 0f) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .padding(end = 24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            Copy.CLEAR,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSecondaryContainer,
            modifier = Modifier.graphicsLayer {
                alpha = (p * 2.5f).coerceIn(0f, 1f)
                val s = 0.9f + 0.1f * (p * 2f).coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
            },
        )
    }
}
