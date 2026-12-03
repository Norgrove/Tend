package com.norgrove.tend.nav

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.habit.HabitRoute as HabitScreen
import com.norgrove.tend.home.MainScreen
import com.norgrove.tend.settings.SettingsScreen
import com.norgrove.tend.settings.WeekScreen
import com.norgrove.tend.upkeep.UpkeepRoute as UpkeepScreen
import com.norgrove.tend.sennight.SennightRoute as SennightScreen
import com.norgrove.tend.setup.SetupScreen
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(repo: TendRepository) : ViewModel() {
    init {
        viewModelScope.launch { repo.seedIfEmpty() }
    }

    /** Null while loading: the splash stays until we know where to go. */
    val setUp: StateFlow<Boolean?> = repo.isSetUp().stateIn(viewModelScope, SharingStarted.Eagerly, null)
}

@Composable
fun TendRoot(open: String? = null, onOpened: () -> Unit = {}, vm: RootViewModel = hiltViewModel()) {
    val setUp by vm.setUp.collectAsStateWithLifecycle()
    when (setUp) {
        null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        else -> TendNav(start = if (setUp == true) MainRoute else SetupRoute, open = open.takeIf { setUp == true }, onOpened = onOpened)
    }
}

@Composable
private fun TendNav(start: NavKey, open: String?, onOpened: () -> Unit) {
    val backStack = rememberNavBackStack(start)
    // A notification's screen, opened once on top of Today.
    androidx.compose.runtime.LaunchedEffect(open) {
        if (open == com.norgrove.tend.notify.Notifications.SENNIGHT) {
            if (backStack.lastOrNull() != SennightRoute) backStack.add(SennightRoute)
            onOpened()
        }
        // Something shared to Tend: back to the main screen, where the capture sheet opens with it.
        if (open == com.norgrove.tend.capture.ShareInbox.OPEN) {
            while (backStack.size > 1 && backStack.last() != MainRoute) backStack.removeAt(backStack.lastIndex)
            onOpened()
        }
    }
    val enter = TendMotion.slowSpatial<IntOffset>()
    val effects = TendMotion.effects<Float>()
    val fast = TendMotion.fastEffects<Float>()
    val spatial = TendMotion.spatial<Float>()

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        // Pushed screens arrive with a short slide and a fade; they leave with a quicker fade.
        transitionSpec = {
            ContentTransform(
                fadeIn(effects) + slideInHorizontally(enter) { it / 12 },
                fadeOut(fast),
            )
        },
        popTransitionSpec = { fadeIn(effects) togetherWith fadeOut(fast) },
        // Predictive back: the screen shrinks towards 90% as you swipe, and the one behind shows through.
        predictivePopTransitionSpec = { fadeIn(effects) togetherWith (scaleOut(spatial, targetScale = 0.9f) + fadeOut(effects)) },
        entryProvider = entryProvider {
            entry<SetupRoute> {
                SetupScreen(
                    onEditAnchor = { backStack.add(HabitRoute(it)) },
                    onFinished = { backStack.replaceAll(MainRoute) },
                )
            }
            entry<MainRoute> {
                MainScreen(
                    onOpenSettings = { backStack.add(SettingsRoute) },
                    onEditAnchor = { backStack.add(HabitRoute(it)) },
                    onEditUpkeep = { backStack.add(UpkeepRoute(it)) },
                    onStartSennight = { backStack.add(SennightRoute) },
                    onEditWeek = { backStack.add(WeekRoute) },
                    onOpenProject = { backStack.add(ProjectRoute(it)) },
                    onNewProject = { backStack.add(ProjectSetupRoute()) },
                    onSeason = { backStack.add(SeasonRoute(it)) },
                    onThoughts = { backStack.add(ThoughtsRoute(it)) },
                )
            }
            entry<ThoughtsRoute> { key -> com.norgrove.tend.thoughts.ThoughtsRoute(key.openId, onBack = { backStack.removeLastOrNull() }) }
            entry<HabitRoute> { key ->
                HabitScreen(anchorId = key.anchorId, onDone = { backStack.removeLastOrNull() })
            }
            entry<SettingsRoute> {
                SettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    onEditWeek = { backStack.add(WeekRoute) },
                    onEditAnchor = { backStack.add(HabitRoute(it)) },
                    onClaude = { backStack.add(ClaudeRoute) },
                )
            }
            entry<ClaudeRoute> { com.norgrove.tend.claude.ClaudeRoute(onBack = { backStack.removeLastOrNull() }) }
            entry<WeekRoute> { WeekScreen(onBack = { backStack.removeLastOrNull() }) }
            entry<UpkeepRoute> { key -> UpkeepScreen(upkeepId = key.upkeepId, onDone = { backStack.removeLastOrNull() }) }
            entry<SennightRoute> {
                SennightScreen(
                    onClose = { backStack.removeLastOrNull() },
                    onSeason = { id, name -> backStack.add(SeasonRoute(id, name)) },
                )
            }
            entry<ProjectRoute> { key ->
                com.norgrove.tend.projects.ProjectRoute(key.projectId, onBack = { backStack.removeLastOrNull() }, onThought = { backStack.add(ThoughtsRoute(it)) })
            }
            entry<ProjectSetupRoute> { key ->
                com.norgrove.tend.projects.ProjectSetupRoute(
                    prefill = key.prefill,
                    onClose = { backStack.removeLastOrNull() },
                    onStarted = { id -> backStack.removeLastOrNull(); backStack.add(ProjectRoute(id)) },
                )
            }
            entry<SeasonRoute> { key -> com.norgrove.tend.projects.SeasonRoute(key.seasonId, key.prefill, onDone = { backStack.removeLastOrNull() }) }
        },
    )
}

private fun NavBackStack<NavKey>.replaceAll(key: NavKey) {
    add(key)
    while (size > 1) removeAt(0)
}
