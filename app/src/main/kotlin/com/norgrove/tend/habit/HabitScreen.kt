package com.norgrove.tend.habit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.BottomButton
import com.norgrove.tend.design.components.DayPicker
import com.norgrove.tend.design.components.FormLabel
import com.norgrove.tend.design.components.PushedScreen
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Cues
import java.time.LocalTime

@Composable
fun HabitRoute(anchorId: Long, onDone: () -> Unit, vm: HabitViewModel = hiltViewModel()) {
    LaunchedEffect(anchorId) { vm.load(anchorId) }
    if (!vm.loaded) return
    val haptics = rememberTendHaptics()
    HabitContent(
        vm = vm,
        onBack = onDone,
        onSave = {
            haptics.confirm()
            vm.save(onDone)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitContent(vm: HabitViewModel, onBack: () -> Unit, onSave: () -> Unit) {
    val haptics = rememberTendHaptics()
    var picking by remember { mutableStateOf(false) }
    val isNew = vm.editing == null

    PushedScreen(
        title = if (isNew) "New habit" else vm.editing!!.name,
        onBack = onBack,
        bottom = { BottomButton(if (isNew) "Add to my week" else "Save", onSave, enabled = vm.canSave) },
    ) {
        Statement(Copy.statement(vm.cue, vm.action.text.toString()), Copy.days(vm.days))
        Spacer(Modifier.height(TendSpacing.card + TendSpacing.group))

        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            FormLabel("When")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                vm.cueChoices.forEach { c ->
                    TendChip(Cues.label(c), selected = vm.cue == c, onClick = { haptics.toggleOn(); vm.pickPreset(c) })
                }
                val timed = Cues.timeOf(vm.cue)
                TendChip(
                    if (timed != null) "At ${Copy.time(timed)}" else "Pick a time",
                    selected = timed != null,
                    onClick = { picking = true },
                )
            }
        }
        Spacer(Modifier.height(TendSpacing.card))
        TendTextField("I'll", vm.action, placeholder = "go to the gym")
        Spacer(Modifier.height(TendSpacing.card))
        TendTextField("Smallest version", vm.smallest, placeholder = "10 minutes", imeAction = ImeAction.Done)
        Spacer(Modifier.height(TendSpacing.card))
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            FormLabel("Days")
            DayPicker(vm.days, { d -> if (d in vm.days) haptics.toggleOff() else haptics.toggleOn(); vm.toggleDay(d) })
        }
    }

    if (picking) {
        val initial = vm.cueTime ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    vm.pickTime(LocalTime.of(state.hour, state.minute))
                    picking = false
                }) { Text("Set time") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
            text = { TimePicker(state, colors = TimePickerDefaults.colors()) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
    }
}

/** "When I finish lunch, I'll go to the gym." It reads back as you type. */
@Composable
private fun Statement(text: String, days: String) {
    val colors = MaterialTheme.colorScheme
    val fadeIn = fadeIn(TendMotion.effects())
    val fadeOut = fadeOut(TendMotion.fastEffects())
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TendRadius.cornerExtraLarge))
            .background(colors.primaryContainer)
            .grain()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(16.dp),
    ) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
        AnimatedContent(days, transitionSpec = { fadeIn togetherWith fadeOut }, label = "days") {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
