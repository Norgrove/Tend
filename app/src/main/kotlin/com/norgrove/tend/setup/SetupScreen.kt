package com.norgrove.tend.setup

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.health.SleepAccess
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.Flower
import com.norgrove.tend.design.components.FlowFrame
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.settings.WeekPatternEditor
import com.norgrove.tend.settings.anchorLine

@Composable
fun SetupScreen(onEditAnchor: (Long) -> Unit, onFinished: () -> Unit, vm: SetupViewModel = hiltViewModel()) {
    val step by vm.step.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()
    val anchors by vm.anchors.collectAsStateWithLifecycle()
    val sleep by vm.sleepAccess.collectAsStateWithLifecycle()
    val name by vm.name.collectAsStateWithLifecycle()
    val haptics = rememberTendHaptics()

    val sleepPermission = rememberLauncherForActivityResult(SleepReader.permissionContract()) { vm.onSleepResult() }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.finish(onFinished) }

    BackHandler(enabled = step > 0) { vm.back() }

    SetupContent(
        step = step,
        week = week,
        anchors = anchors,
        sleep = sleep,
        name = name,
        onNext = { haptics.segmentTick(); vm.next() },
        onBack = { haptics.segmentTick(); vm.back() },
        onAllowSleep = { sleepPermission.launch(SleepReader.PERMISSIONS) },
        onFinish = {
            haptics.confirm()
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        onSaveDay = vm::saveDay,
        onEditAnchor = onEditAnchor,
    )
}

@Composable
fun SetupContent(
    step: Int,
    week: List<DayPattern>,
    anchors: List<Anchor>,
    sleep: SleepAccess,
    name: String,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onAllowSleep: () -> Unit,
    onFinish: () -> Unit,
    onSaveDay: (DayPattern) -> Unit,
    onEditAnchor: (Long) -> Unit,
) {
    val (label, action) = when (step) {
        0 -> "Start" to onNext
        1, 2 -> "Next" to onNext
        3 -> if (sleep == SleepAccess.GRANTED || sleep == SleepAccess.UNAVAILABLE) "Next" to onNext
        else "Allow sleep access" to onAllowSleep
        else -> "Open Today" to onFinish
    }

    FlowFrame(
        step = step,
        steps = SetupViewModel.STEPS,
        buttonLabel = label,
        onButton = action,
        onBack = if (step > 0) onBack else null,
    ) {
        StepContent(step) { s ->
            when (s) {
                0 -> Hello(name)
                1 -> YourWeek(week, onSaveDay)
                2 -> YourAnchors(anchors, onEditAnchor)
                3 -> YourSleep(sleep, onNotNow = onNext)
                else -> YoureSet()
            }
        }
    }
}

/** Each step slides 24dp sideways with a fade. Back reverses it. */
@Composable
private fun StepContent(step: Int, content: @Composable (Int) -> Unit) {
    val shift = with(LocalDensity.current) { 24.dp.roundToPx() }
    val reduced = Tend.reducedMotion
    val spatial = TendMotion.spatial<IntOffset>()
    val effects = TendMotion.effects<Float>()
    val fast = TendMotion.fastEffects<Float>()
    AnimatedContent(
        targetState = step,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            if (reduced) fadeIn(effects) togetherWith fadeOut(fast)
            else (fadeIn(effects) + slideInHorizontally(spatial) { shift * dir }) togetherWith
                (fadeOut(fast) + slideOutHorizontally(spatial) { -shift * dir })
        },
        label = "setupStep",
    ) { content(it) }
}

@Composable
private fun Hello(name: String) {
    Column(Modifier.padding(top = 48.dp)) {
        Flower(size = 80.dp)
        Spacer(Modifier.height(32.dp))
        SerifTitle("Hello, $name", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "A calm place for your days. One small step at a time.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun YourWeek(week: List<DayPattern>, onChange: (DayPattern) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SerifTitle("Your week", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Office days are up at 6:30. Home days start at 8:00 and ease earlier as mornings go well.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WeekPatternEditor(week, onChange)
    }
}

@Composable
private fun YourAnchors(anchors: List<Anchor>, onEdit: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SerifTitle("Your anchors", style = MaterialTheme.typography.headlineMedium)
        GroupedList {
            anchors.forEachIndexed { i, a ->
                if (i > 0) GroupedDivider()
                GroupedRow(a.name, detail = anchorLine(a), onClick = { onEdit(a.id) })
            }
            GroupedDivider()
            GroupedRow("New habit", onClick = { onEdit(0L) })
        }
    }
}

@Composable
private fun YourSleep(access: SleepAccess, onNotNow: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SerifTitle("Your sleep", style = MaterialTheme.typography.headlineMedium)
        Text(
            when (access) {
                SleepAccess.GRANTED -> "All set. Tend will read when you woke up from your watch."
                SleepAccess.UNAVAILABLE -> "Health Connect isn't on this phone, so wake times won't show. Everything else works."
                SleepAccess.NEEDS_UPDATE -> "Health Connect needs an update from the Play Store first."
                SleepAccess.NOT_GRANTED -> "Tend reads when you woke up from your watch, so it can ease your wake time earlier, gently. Nothing else."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (access == SleepAccess.NOT_GRANTED || access == SleepAccess.NEEDS_UPDATE) {
            TextButton(onClick = onNotNow, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Not now") }
        }
    }
}

@Composable
private fun YoureSet() {
    Column(Modifier.padding(top = 48.dp)) {
        Flower(size = 80.dp, bloom = true)
        Spacer(Modifier.height(32.dp))
        SerifTitle("You're set.", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Start with whatever's next. The smallest version always counts.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
