package com.norgrove.tend.projects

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
import com.norgrove.tend.data.db.Season
import com.norgrove.tend.design.components.BottomButton
import com.norgrove.tend.design.components.FormLabel
import com.norgrove.tend.design.components.PushedScreen
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.SeasonKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject

@HiltViewModel
class SeasonViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    var loaded by mutableStateOf(false)
        private set
    var editing: Season? by mutableStateOf(null)
        private set
    val name = TextFieldState()
    var kind by mutableStateOf(SeasonKind.TIME_OFF)
    var start: LocalDate by mutableStateOf(repo.today().plusMonths(1).withDayOfMonth(1))
    var end: LocalDate by mutableStateOf(repo.today().plusMonths(1).let { it.withDayOfMonth(it.lengthOfMonth()) })
    var confirmed by mutableStateOf(true)

    fun load(id: Long, prefill: String?) {
        if (loaded) return
        viewModelScope.launch {
            repo.snapshot().first().seasons.firstOrNull { it.id == id }?.let { s ->
                editing = s; name.setTextAndPlaceCursorAtEnd(s.name); kind = s.kind; start = s.start; end = s.end; confirmed = s.confirmed
            } ?: prefill?.let { name.setTextAndPlaceCursorAtEnd(it) }
            loaded = true
        }
    }

    val canSave get() = name.text.isNotBlank() && !end.isBefore(start)

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val base = editing ?: Season(name = "", kind = kind, start = start, end = end, createdOn = repo.today())
        repo.saveSeason(base.copy(name = name.text.toString().trim(), kind = kind, start = start, end = end, confirmed = confirmed))
        onDone()
    }

    fun remove(onDone: () -> Unit) = viewModelScope.launch { editing?.let { repo.deleteSeason(it.id) }; onDone() }
}

@Composable
fun SeasonRoute(seasonId: Long, prefill: String?, onDone: () -> Unit, vm: SeasonViewModel = hiltViewModel()) {
    LaunchedEffect(seasonId) { vm.load(seasonId, prefill) }
    if (!vm.loaded) return
    SeasonContent(vm, onDone)
}

/** A stretch of life with dates: what it is, what kind, when, and whether it's settled. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonContent(vm: SeasonViewModel, onDone: () -> Unit) {
    val haptics = rememberTendHaptics()
    var picking by remember { mutableStateOf<String?>(null) }
    val isNew = vm.editing == null
    PushedScreen(
        title = if (isNew) "Coming up" else vm.editing!!.name,
        onBack = onDone,
        bottom = { BottomButton(if (isNew) "Add it" else "Save", { haptics.confirm(); vm.save(onDone) }, enabled = vm.canSave) },
    ) {
        TendTextField("What", vm.name, placeholder = "Sabbatical", imeAction = ImeAction.Done)
        Spacer(Modifier.height(TendSpacing.card))
        Group("What kind") {
            SeasonKind.entries.forEach { k -> TendChip(k.label, vm.kind == k, { haptics.toggleOn(); vm.kind = k }) }
        }
        Spacer(Modifier.height(TendSpacing.card))
        Group("When") {
            TendChip("From ${Copy.dayMonth(vm.start)}", false, { picking = "start" })
            TendChip("Until ${Copy.dayMonth(vm.end)}", false, { picking = "end" })
        }
        Spacer(Modifier.height(TendSpacing.card))
        Group("Settled") {
            TendChip("Yes", vm.confirmed, { haptics.toggleOn(); vm.confirmed = true })
            TendChip("Maybe", !vm.confirmed, { haptics.toggleOn(); vm.confirmed = false })
        }
        if (!isNew) {
            Spacer(Modifier.height(TendSpacing.card))
            TextButton(onClick = { vm.remove(onDone) }) { Text("Remove", style = MaterialTheme.typography.labelLarge) }
        }
    }
    picking?.let { which ->
        val initial = if (which == "start") vm.start else vm.end
        val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") { vm.start = d; if (vm.end.isBefore(d)) vm.end = d.withDayOfMonth(d.lengthOfMonth()) } else vm.end = d
                    }
                    picking = null
                }) { Text("Set day") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Group(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        FormLabel(label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) { content() }
    }
}
