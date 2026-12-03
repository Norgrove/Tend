package com.norgrove.tend.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.NavItem
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendNavBar
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.today.TodayRoute
import com.norgrove.tend.capture.CaptureLayer
import com.norgrove.tend.capture.CaptureViewModel
import com.norgrove.tend.week.WeekRoute
import com.norgrove.tend.week.WeekActions
import com.norgrove.tend.week.RoutineTap
import com.norgrove.tend.week.AddToRoutineSheet
import androidx.compose.runtime.mutableStateOf
import com.norgrove.tend.rules.Copy
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

private fun tabs(weekDot: Boolean) = listOf(
    NavItem("Today", TendIcons.Today, TendIcons.TodayFilled),
    NavItem("Week", TendIcons.Week, TendIcons.WeekFilled, dot = weekDot),
    NavItem("Projects", TendIcons.Projects, TendIcons.ProjectsFilled),
)

/** The three tabs, ordered by time span. Projects arrive in a later phase. */
@Composable
fun MainScreen(
    onOpenSettings: () -> Unit,
    onEditAnchor: (Long) -> Unit,
    onEditUpkeep: (Long) -> Unit = {},
    onStartSennight: () -> Unit = {},
    onEditWeek: () -> Unit = {},
    onOpenProject: (Long) -> Unit = {},
    onNewProject: () -> Unit = {},
    onSeason: (Long) -> Unit = {},
    onThoughts: (Long) -> Unit = {},
    capture: CaptureViewModel = hiltViewModel(),
) {
    var adding by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val padding = PaddingValues(top = top, bottom = 80.dp + bottomInset)
    val effects = TendMotion.effects<Float>()
    val fast = TendMotion.fastEffects<Float>()

    TendPage {
        // Switching tabs cross-fades with a 2% scale: the same app changing view.
        AnimatedContent(
            targetState = tab,
            transitionSpec = { (fadeIn(effects) + scaleIn(effects, initialScale = 0.98f)) togetherWith (fadeOut(fast) + scaleOut(fast, targetScale = 1.02f)) },
            label = "tabs",
        ) { t ->
            when (t) {
                0 -> TodayRoute(onOpenSettings = onOpenSettings, onChangeCue = onEditAnchor, contentPadding = padding)
                1 -> WeekRoute(
                    padding,
                    WeekActions(
                        onEdit = { capture.startEdit(it.id, it.words) },
                        onClear = { capture.clear(it.id) },
                        onStartSennight = onStartSennight,
                        onAdd = { adding = true },
                        onThoughts = onThoughts,
                        onRoutine = { tap ->
                            when (tap) {
                                RoutineTap.Wake -> onEditWeek()
                                is RoutineTap.Anchor -> onEditAnchor(tap.id)
                                is RoutineTap.Upkeep -> onEditUpkeep(tap.id)
                            }
                        },
                    ),
                )
                else -> com.norgrove.tend.projects.ProjectsRoute(
                    padding,
                    com.norgrove.tend.projects.ProjectsActions(onNew = onNewProject, onOpen = onOpenProject, onSeason = onSeason, onThoughts = onThoughts),
                )
            }
        }
        TendNavBar(tabs(capture.weekDot), tab, {
            tab = it
            if (it == 1) capture.weekSeen()
        }, Modifier.align(Alignment.BottomCenter))
        // The capture button lives on Today and Week; it only ever makes a thought.
        if (tab != 2) {
            CaptureLayer(
                open = capture.open,
                draft = capture.draft,
                onOpen = capture::openSheet,
                onClose = capture::close,
                onSave = capture::save,
                buttonBottom = 80.dp + bottomInset + 16.dp,
                editing = capture.editing != null,
                edit = capture.edit,
                onEditSave = capture::saveEdit,
                onEditClear = capture::clearEditing,
                onEditClose = capture::stopEdit,
                photoName = capture.photo?.name,
                photoColour = capture.photo?.colour,
                link = capture.link,
                canSave = capture.canSave,
                onAddPhoto = { capture.addPhoto(it) },
                onRemoveAttachment = capture::removeAttachment,
            )
        }
        // "Cleared", with Undo, just above the nav bar.
        val snackbars = remember { SnackbarHostState() }
        // A share lands on Week, beside the other thoughts waiting for Sennight.
        LaunchedEffect(capture.fromShare) {
            if (capture.fromShare) {
                tab = 1
                capture.shareShown()
            }
        }
        LaunchedEffect(capture.cleared) {
            if (capture.cleared != null) {
                val result = snackbars.showSnackbar(Copy.CLEARED, actionLabel = Copy.UNDO, duration = SnackbarDuration.Short)
                if (result == SnackbarResult.ActionPerformed) capture.undoClear() else capture.clearShown()
            }
        }
        SnackbarHost(snackbars, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp + bottomInset + 8.dp))
        // Add to your routine: a habit or upkeep.
        if (adding) {
            AddToRoutineSheet(
                onHabit = { adding = false; onEditAnchor(0L) },
                onUpkeep = { adding = false; onEditUpkeep(0L) },
                onDismiss = { adding = false },
            )
        }
    }
}
