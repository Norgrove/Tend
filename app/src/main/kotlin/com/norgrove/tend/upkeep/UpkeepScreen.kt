package com.norgrove.tend.upkeep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.UpkeepItem
import com.norgrove.tend.design.components.BottomButton
import com.norgrove.tend.design.components.FormLabel
import com.norgrove.tend.design.components.PushedScreen
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Upkeep
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

@HiltViewModel
class UpkeepViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    var loaded by mutableStateOf(false)
        private set
    var editing: UpkeepItem? by mutableStateOf(null)
        private set
    val name = TextFieldState()
    var everyDays by mutableStateOf(42)
    var lastDone: LocalDate? by mutableStateOf(null)
    var needsBooking by mutableStateOf(false)
    val today: LocalDate get() = repo.today()

    fun load(id: Long) {
        if (loaded) return
        viewModelScope.launch {
            repo.upkeep().first().firstOrNull { it.id == id }?.let { u ->
                editing = u
                name.setTextAndPlaceCursorAtEnd(u.name)
                everyDays = u.everyDays
                lastDone = u.lastDone
                needsBooking = u.needsBooking
            }
            loaded = true
        }
    }

    val canSave get() = name.text.isNotBlank()

    fun save(onSaved: () -> Unit) {
        val base = editing ?: UpkeepItem(name = "", everyDays = everyDays, lastDone = null, createdOn = today)
        viewModelScope.launch {
            repo.saveUpkeep(base.copy(name = name.text.toString().trim(), everyDays = everyDays, lastDone = lastDone, needsBooking = needsBooking))
            onSaved()
        }
    }

    fun putAway(onDone: () -> Unit) {
        val u = editing ?: return
        viewModelScope.launch { repo.retireUpkeep(u); onDone() }
    }
}

@Composable
fun UpkeepRoute(upkeepId: Long, onDone: () -> Unit, vm: UpkeepViewModel = hiltViewModel()) {
    LaunchedEffect(upkeepId) { vm.load(upkeepId) }
    if (!vm.loaded) return
    UpkeepContent(vm, onDone)
}

/** Something that comes round: what, how often, when it was last done, and whether it's booked ahead. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpkeepContent(vm: UpkeepViewModel, onDone: () -> Unit) {
    val haptics = rememberTendHaptics()
    var picking by remember { mutableStateOf(false) }
    val isNew = vm.editing == null
    PushedScreen(
        title = if (isNew) "New upkeep" else vm.editing!!.name,
        onBack = onDone,
        bottom = { BottomButton(if (isNew) "Add to my routine" else "Save", { haptics.confirm(); vm.save(onDone) }, enabled = vm.canSave) },
    ) {
        TendTextField("What", vm.name, placeholder = "Haircut", imeAction = ImeAction.Done)
        Spacer(Modifier.height(TendSpacing.card))
        Choices("How often") {
            val options = (listOf(7, 14, 28, 42, 56) + vm.everyDays).distinct().sorted()
            options.forEach { d -> TendChip(Upkeep.interval(d), selected = vm.everyDays == d, onClick = { haptics.toggleOn(); vm.everyDays = d }) }
        }
        Spacer(Modifier.height(TendSpacing.card))
        Choices("Last done") {
            val today = vm.today
            val presets = listOf("Not sure" to null, "This week" to today, "Last week" to today.minusWeeks(1), "A month ago" to today.minusWeeks(4))
            presets.forEach { (label, date) ->
                TendChip(label, selected = vm.lastDone == date, onClick = { haptics.toggleOn(); vm.lastDone = date })
            }
            val other = vm.lastDone?.takeIf { d -> presets.none { it.second == d } }
            TendChip(other?.let { Copy.dayMonth(it) } ?: "Pick a day", selected = other != null, onClick = { picking = true })
        }
        Spacer(Modifier.height(TendSpacing.card))
        Choices("Booked ahead") {
            TendChip("Yes", selected = vm.needsBooking, onClick = { haptics.toggleOn(); vm.needsBooking = true })
            TendChip("No", selected = !vm.needsBooking, onClick = { haptics.toggleOn(); vm.needsBooking = false })
        }
        if (!isNew) {
            Spacer(Modifier.height(TendSpacing.card))
            TextButton(onClick = { haptics.lightTick(); vm.putAway(onDone) }) { Text("Put away", style = MaterialTheme.typography.labelLarge) }
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (vm.lastDone ?: vm.today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { vm.lastDone = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    picking = false
                }) { Text("Set day") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Choices(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        FormLabel(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) { content() }
    }
}
