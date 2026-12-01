package com.norgrove.tend.claude

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.ai.AiJobs
import com.norgrove.tend.ai.ClaudeKey
import com.norgrove.tend.ai.Spend
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.NoteAboutMe
import com.norgrove.tend.design.components.FormLabel
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.PushedScreen
import com.norgrove.tend.design.components.SectionHeading
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ClaudeViewModel @Inject constructor(
    private val key: ClaudeKey,
    private val repo: TendRepository,
    private val jobs: AiJobs,
) : ViewModel() {
    val on: StateFlow<Boolean> = key.on
    private val _hasKey = MutableStateFlow(key.hasKey())
    val hasKey: StateFlow<Boolean> = _hasKey
    private val _limit = MutableStateFlow(key.limitMicros())
    val limit: StateFlow<Long> = _limit
    val spent: StateFlow<Long> = repo.usage().map { it?.costMicros ?: 0L }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)
    val notes: StateFlow<List<NoteAboutMe>> = repo.notes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _pack = MutableStateFlow("")
    val pack: StateFlow<String> = _pack
    val keyField = TextFieldState()
    val noteField = TextFieldState()

    init {
        refreshPack()
    }

    fun refreshPack() = viewModelScope.launch { _pack.value = jobs.pack() }

    fun saveKey() {
        key.save(keyField.text.toString())
        keyField.clearText()
        _hasKey.value = key.hasKey()
        if (_hasKey.value) key.setOn(true)
    }

    fun forget() {
        key.forget()
        _hasKey.value = false
    }

    fun setOn(on: Boolean) = key.setOn(on)

    fun setLimit(micros: Long) {
        key.setLimitMicros(micros)
        _limit.value = micros
    }

    fun addNote() = viewModelScope.launch {
        repo.addNote(noteField.text.toString())
        noteField.clearText()
        refreshPack()
    }

    fun deleteNote(id: Long) = viewModelScope.launch { repo.deleteNote(id); refreshPack() }
}

@Composable
fun ClaudeRoute(onBack: () -> Unit, vm: ClaudeViewModel = hiltViewModel()) {
    val on by vm.on.collectAsStateWithLifecycle()
    val hasKey by vm.hasKey.collectAsStateWithLifecycle()
    val limit by vm.limit.collectAsStateWithLifecycle()
    val spent by vm.spent.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val pack by vm.pack.collectAsStateWithLifecycle()
    val haptics = rememberTendHaptics()
    ClaudeContent(
        ClaudeUi(on, hasKey, limit, spent, notes.map { it.id to it.text }, pack),
        keyField = vm.keyField,
        noteField = vm.noteField,
        onBack = onBack,
        onOn = { if (it) haptics.toggleOn() else haptics.toggleOff(); vm.setOn(it) },
        onSaveKey = { haptics.confirm(); vm.saveKey() },
        onForget = { haptics.lightTick(); vm.forget() },
        onLimit = { haptics.toggleOn(); vm.setLimit(it) },
        onAddNote = { haptics.toggleOn(); vm.addNote() },
        onDeleteNote = { haptics.lightTick(); vm.deleteNote(it) },
    )
}

data class ClaudeUi(
    val on: Boolean,
    val hasKey: Boolean,
    val limit: Long,
    val spent: Long,
    val notes: List<Pair<Long, String>>,
    val pack: String,
)

/**
 * Claude, optional: suggestions for sorting thoughts, project drafts with sources, a Sennight
 * reflection, and rechecking facts. Off by default; Tend works fully without it.
 */
@Composable
fun ClaudeContent(
    ui: ClaudeUi,
    keyField: TextFieldState,
    noteField: TextFieldState,
    onBack: () -> Unit,
    onOn: (Boolean) -> Unit = {},
    onSaveKey: () -> Unit = {},
    onForget: () -> Unit = {},
    onLimit: (Long) -> Unit = {},
    onAddNote: () -> Unit = {},
    onDeleteNote: (Long) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    var showPack by remember { mutableStateOf(false) }
    PushedScreen(title = "Claude", onBack = onBack) {
        Text(
            "Claude can suggest where thoughts go, draft a project's steps, and offer a thought on your week. It suggests; you decide.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
        )
        SectionHeading("Use Claude", inset = false)
        GroupedList {
            GroupedRow(
                "Claude",
                detail = when {
                    !ui.hasKey -> "Add your key below to turn it on"
                    ui.on -> "On · ${Spend.line(ui.spent)} this month"
                    else -> "Off"
                },
                trailing = {
                    Switch(checked = ui.on, onCheckedChange = onOn, enabled = ui.hasKey, modifier = Modifier.semantics { contentDescription = "Use Claude" })
                },
            )
        }
        SectionHeading("Your key", inset = false)
        if (ui.hasKey) {
            GroupedList {
                GroupedRow("Saved on this phone", detail = "Encrypted, never exported or shown again", trailing = {
                    TextButton(onClick = onForget) { Text("Remove") }
                })
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                FormLabel("Claude API key")
                OutlinedSecureTextField(
                    state = keyField,
                    textObfuscationMode = TextObfuscationMode.RevealLastTyped,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Claude API key" },
                )
                Text("From the Claude Console. Set a monthly spend limit there too.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                TendButton("Save key", onSaveKey, enabled = keyField.text.isNotBlank())
            }
        }
        SectionHeading("Monthly limit", inset = false)
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                listOf(1_000_000L, 2_000_000L, 5_000_000L).forEach { m -> TendChip(Spend.dollars(m), ui.limit == m, { onLimit(m) }) }
            }
            Text("Claude rests once this month's use reaches it. Expect about 40 cents.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        SectionHeading("Notes about you", inset = false)
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            if (ui.notes.isNotEmpty()) {
                GroupedList {
                    ui.notes.forEachIndexed { i, (id, text) ->
                        if (i > 0) GroupedDivider()
                        GroupedRow(text, trailing = { TextButton(onClick = { onDeleteNote(id) }) { Text("Remove") } })
                    }
                }
            }
            TendTextField("Add a note", noteField, placeholder = "Alarms on the watch only", imeAction = ImeAction.Done)
            TendButton("Add note", onAddNote, enabled = noteField.text.isNotBlank())
        }
        SectionHeading("What Claude sees", inset = false)
        if (showPack) {
            Text(ui.pack, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(TendSpacing.group))
            Text("Plus the one thing in hand: a thought, a week, a project. Never your full log.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            GroupedList { GroupedRow("Show it", detail = "Exactly as it's sent", onClick = { showPack = true }) }
        }
    }
}
