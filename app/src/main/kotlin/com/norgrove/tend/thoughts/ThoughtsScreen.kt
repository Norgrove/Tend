package com.norgrove.tend.thoughts

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.components.TendIconButton
import com.norgrove.tend.design.components.TendOutlinedButton
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Swatch

/**
 * Thoughts: everything kept, as a calm two-column grid of cards. Search by words or by colour.
 * Tapping a card grows it into the thought (a container transform); back shrinks it home.
 */
@Composable
fun ThoughtsRoute(openId: Long, onBack: () -> Unit, vm: ThoughtsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    ThoughtsContent(
        ui = ui,
        openId = openId,
        onBack = onBack,
        actions = ThoughtsActions(
            onSearch = vm::search,
            onSwatch = vm::pick,
            onSetProject = { id, p -> vm.setProject(id, p) },
            onLetGo = vm::letGo,
            onUndoLetGo = vm::undoLetGo,
            onLetGoShown = vm::letGoShown,
        ),
        letGo = vm.letGo,
    )
}

data class ThoughtsActions(
    val onSearch: (String) -> Unit = {},
    val onSwatch: (Swatch?) -> Unit = {},
    val onSetProject: (Long, Long?) -> Unit = { _, _ -> },
    val onLetGo: (Long) -> Unit = {},
    val onUndoLetGo: () -> Unit = {},
    val onLetGoShown: () -> Unit = {},
)

/**
 * Thoughts: everything kept, as a calm two-column grid of cards. Search by words or by colour.
 * Tapping a card grows it into the thought (a container transform); back shrinks it home.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ThoughtsContent(ui: ThoughtsUi, openId: Long, onBack: () -> Unit, actions: ThoughtsActions = ThoughtsActions(), letGo: Long? = null) {
    var open by rememberSaveable { mutableLongStateOf(openId) }
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberTendHaptics()
    val query = rememberTextFieldState()
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.collect(actions.onSearch) }
    BackHandler(enabled = open != 0L) { open = 0L }
    LaunchedEffect(letGo) {
        if (letGo == null) return@LaunchedEffect
        val result = snackbar.showSnackbar("Let go", actionLabel = "Undo", withDismissAction = false)
        if (result == SnackbarResult.ActionPerformed) actions.onUndoLetGo() else actions.onLetGoShown()
    }
    var picking by remember { mutableStateOf<Thought?>(null) }

    TendPage {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            val spatial = TendMotion.spatial<androidx.compose.ui.geometry.Rect>()
            val effects = TendMotion.effects<Float>()
            val fast = TendMotion.fastEffects<Float>()
            AnimatedContent(
                targetState = ui.all.firstOrNull { it.id == open },
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(fast) },
                contentKey = { it?.id ?: 0L },
                label = "thought",
            ) { thought ->
                @Composable
                fun Modifier.shared(id: Long) = sharedBounds(
                    rememberSharedContentState("thought-$id"),
                    animatedVisibilityScope = this@AnimatedContent,
                    enter = fadeIn(effects),
                    exit = fadeOut(fast),
                    boundsTransform = { _, _ -> spatial },
                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                )
                if (thought == null) {
                    Grid(ui, query = { QueryField(query) }, onSwatch = actions.onSwatch, onBack = onBack) { t ->
                        ThoughtCard(t, onClick = { open = t.id }, modifier = Modifier.shared(t.id))
                    }
                } else {
                    Opened(
                        thought = thought,
                        projectName = ui.projectNames[thought.projectId],
                        onBack = { open = 0L },
                        onAddToProject = { picking = thought },
                        onLetGo = { haptics.lightTick(); open = 0L; actions.onLetGo(thought.id) },
                        mediaModifier = Modifier.shared(thought.id),
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    picking?.let { t ->
        ProjectPicker(
            projects = ui.projects,
            current = t.projectId,
            onPick = { actions.onSetProject(t.id, it); picking = null },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun Grid(
    ui: ThoughtsUi,
    query: @Composable () -> Unit,
    onSwatch: (Swatch?) -> Unit,
    onBack: () -> Unit,
    card: @Composable (Thought) -> Unit,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
        contentPadding = PaddingValues(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = 8.dp, bottom = TendSpacing.section),
        horizontalArrangement = Arrangement.spacedBy(TendSpacing.group),
        verticalItemSpacing = TendSpacing.group,
    ) {
        item(span = StaggeredGridItemSpan.FullLine, key = "head") {
            Column {
                Box(Modifier.offset(x = (-12).dp)) { TendIconButton(TendIcons.Back, "Back", onBack, tint = MaterialTheme.colorScheme.onSurface) }
                SerifTitle("Thoughts", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(TendSpacing.card))
                query()
                if (ui.swatches.size > 1) {
                    Spacer(Modifier.height(TendSpacing.group))
                    Swatches(ui.swatches, ui.swatch, onSwatch)
                }
            }
        }
        items(ui.visible, key = { it.id }) { t -> Box(Modifier.animateItem()) { card(t) } }
    }
}

@Composable
private fun QueryField(state: androidx.compose.foundation.text.input.TextFieldState) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(TendIcons.Search, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        Box(Modifier.weight(1f)) {
            if (state.text.isEmpty()) Text("Search", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            BasicTextField(
                state = state,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search thoughts" },
            )
        }
    }
}

/** One swatch per colour family that's in the photos. Tap again to show everything. */
@Composable
private fun Swatches(swatches: List<Swatch>, picked: Swatch?, onPick: (Swatch?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.offset(x = (-12).dp), horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        swatches.forEach { s ->
            val on = s == picked
            Box(
                Modifier
                    .size(48.dp)
                    .toggleable(value = on, role = Role.RadioButton, onValueChange = { onPick(if (on) null else s) })
                    .semantics { contentDescription = s.label },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (on) 28.dp else 24.dp)
                        .clip(CircleShape)
                        .background(Color(s.argb.toInt()))
                        .then(if (on) Modifier.border(2.dp, colors.onSurface, CircleShape) else if (s == Swatch.LIGHT) Modifier.border(1.dp, colors.outlineVariant, CircleShape) else Modifier),
                )
            }
        }
    }
}

/** A thought, opened: the photo or words large, when it was kept, its project, and two actions. */
@Composable
private fun Opened(
    thought: Thought,
    projectName: String?,
    onBack: () -> Unit,
    onAddToProject: () -> Unit,
    onLetGo: () -> Unit,
    mediaModifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
        Box(Modifier.padding(start = 4.dp, top = 8.dp)) { TendIconButton(TendIcons.Back, "Back", onBack, tint = colors.onSurface) }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = TendSpacing.screenMargin)
                .padding(top = TendSpacing.card),
        ) {
            val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
            when {
                thought.imagePath != null -> {
                    val photo = rememberThoughtPhoto(thought.imagePath, maxPx = 1600)
                    Box(
                        mediaModifier
                            .fillMaxWidth()
                            .aspectRatio(photo?.let { it.width.toFloat() / it.height } ?: 0.8f)
                            .clip(shape)
                            .background(thought.colour?.let { Color(it) } ?: colors.surfaceContainerHigh)
                            .semantics { contentDescription = thought.text.ifBlank { "Photo" } },
                    ) { photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
                }
                else -> Column(
                    mediaModifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(Tend.surfaces.rowToDo)
                        .grain()
                        .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val url = thought.url
                    if (url != null) {
                        Icon(TendIcons.Link, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
                        Text(thought.linkTitle ?: url, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        com.norgrove.tend.rules.Thoughts.siteOf(url)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
                    } else {
                        Text(thought.text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                    }
                }
            }
            run {
                val day = thought.created.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                val became = when (thought.turnedInto) {
                    "upkeep" -> "Upkeep"
                    "season" -> "A season"
                    else -> null
                }
                Spacer(Modifier.height(TendSpacing.screenTop))
                Overline(
                    listOfNotNull("${day.dayOfMonth} ${day.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK)}", became).joinToString(" · "),
                    Modifier.padding(start = TendSpacing.inset),
                )
            }
            if ((thought.imagePath != null || thought.url != null) && thought.text.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(thought.text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, modifier = Modifier.padding(horizontal = TendSpacing.inset))
            }
            if (projectName != null) {
                Spacer(Modifier.height(TendSpacing.card))
                Row(
                    Modifier
                        .padding(start = TendSpacing.inset)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClickLabel = "Change project", onClick = onAddToProject),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .height(32.dp)
                            .clip(RoundedCornerShape(TendRadius.cornerSmall))
                            .background(colors.primaryContainer)
                            .padding(start = 8.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(TendIcons.Projects, null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
                        Spacer(Modifier.width(6.dp))
                        Text(projectName, style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
                    }
                }
            }
            if (thought.url != null) {
                Spacer(Modifier.height(TendSpacing.card))
                TendOutlinedButton("Open", { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(thought.url))) } })
            }
        }
        Row(
            Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(TendSpacing.group),
        ) {
            TendButton(
                if (projectName == null) "Add to project" else "Move to project",
                onAddToProject,
                modifier = Modifier.weight(1f),
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            )
            TextButton(onClick = onLetGo, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Let go", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectPicker(projects: List<Pair<Long, String>>, current: Long?, onPick: (Long?) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tend.surfaces.sheet) {
        Column(Modifier.padding(horizontal = TendSpacing.screenMargin).padding(bottom = TendSpacing.section)) {
            SerifTitle("Which project?", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(TendSpacing.card))
            GroupedList {
                projects.forEachIndexed { i, (id, name) ->
                    if (i > 0) GroupedDivider()
                    GroupedRow(name, detail = if (id == current) "Here now" else null, onClick = { onPick(id) })
                }
                if (current != null) {
                    GroupedDivider()
                    GroupedRow("No project", onClick = { onPick(null) })
                }
            }
        }
    }
}
