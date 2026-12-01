package com.norgrove.tend.capture

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The capture button and its sheet. What you type is kept as a draft if you close without
 * saving. Saving makes a thought; Sennight is the only place thoughts are sorted.
 */
@HiltViewModel
class CaptureViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    val draft = TextFieldState()

    var open by mutableStateOf(false)
        private set

    /** The thought being edited from Week, if any. Its own field, so the new-thought draft survives. */
    var editing: Long? by mutableStateOf(null)
        private set
    val edit = TextFieldState()

    /** A thought just cleared, offered back with Undo. */
    var cleared: Long? by mutableStateOf(null)
        private set

    /** A thought went to Week since Week was last opened. */
    var weekDot by mutableStateOf(false)
        private set

    fun openSheet() {
        open = true
    }

    /** Close without saving: the draft stays. */
    fun close() {
        open = false
    }

    /** Returns false for an empty thought, which saves nothing and keeps the sheet open. */
    fun save(): Boolean {
        val text = draft.text.toString()
        if (text.isBlank()) return false
        viewModelScope.launch { repo.saveThought(text) }
        draft.clearText()
        open = false
        weekDot = true
        return true
    }

    fun weekSeen() {
        weekDot = false
    }

    fun startEdit(id: Long, text: String) {
        edit.setTextAndPlaceCursorAtEnd(text)
        editing = id
    }

    fun stopEdit() {
        editing = null
    }

    /** Saves the edit. An empty edit saves nothing and keeps the sheet open. */
    fun saveEdit(): Boolean {
        val id = editing ?: return false
        val text = edit.text.toString()
        if (text.isBlank()) return false
        viewModelScope.launch { repo.editThought(id, text) }
        editing = null
        return true
    }

    /** Clears the thought being edited, with Undo. */
    fun clearEditing() {
        val id = editing ?: return
        editing = null
        cleared = id
        viewModelScope.launch { repo.clearThought(id) }
    }

    /** Clears a thought from Week (a swipe), with Undo. */
    fun clear(id: Long) {
        cleared = id
        viewModelScope.launch { repo.clearThought(id) }
    }

    fun undoClear() {
        val id = cleared ?: return
        cleared = null
        viewModelScope.launch { repo.restoreThought(id) }
    }

    fun clearShown() {
        cleared = null
    }
}
