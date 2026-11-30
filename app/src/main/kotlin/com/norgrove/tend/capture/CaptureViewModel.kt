package com.norgrove.tend.capture

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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
}
