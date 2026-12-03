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
class CaptureViewModel @Inject constructor(
    private val repo: TendRepository,
    private val photos: com.norgrove.tend.data.photos.ThoughtPhotos,
    private val shares: ShareInbox,
) : ViewModel() {
    val draft = TextFieldState()

    /** A photo in the draft, already copied into Tend (phase 6). */
    var photo: com.norgrove.tend.data.photos.SavedPhoto? by mutableStateOf(null)
        private set

    /** A shared link in the draft, with its title. Never fetched. */
    var link: com.norgrove.tend.rules.Shared? by mutableStateOf(null)
        private set

    /** Set when a share opens the sheet, so the main screen can bring Week forward. */
    var fromShare by mutableStateOf(false)
        private set

    val canSave: Boolean get() = draft.text.isNotBlank() || photo != null || link?.url != null

    private fun listenForShares() {
        viewModelScope.launch {
            shares.pending.collect { share ->
                if (share != null) {
                    shares.pending.value = null
                    receive(share)
                }
            }
        }
    }

    private suspend fun receive(share: IncomingShare) {
        when (share) {
            is IncomingShare.Words -> {
                val s = com.norgrove.tend.rules.Thoughts.parseShare(share.text, share.subject)
                if (s.url != null) attachLink(s)
                if (s.note.isNotEmpty()) draft.setTextAndPlaceCursorAtEnd(s.note)
            }
            is IncomingShare.Photo -> {
                photos.save(share.uri)?.let { attachPhoto(it) }
                share.text?.trim()?.takeIf { it.isNotEmpty() }?.let { draft.setTextAndPlaceCursorAtEnd(it) }
            }
        }
        fromShare = true
        open = true
    }

    fun shareShown() {
        fromShare = false
    }

    /** A photo from the picker. One per thought: a new one takes the place of the old. */
    fun addPhoto(uri: android.net.Uri) = viewModelScope.launch {
        photos.save(uri)?.let { attachPhoto(it) }
    }

    private fun attachPhoto(p: com.norgrove.tend.data.photos.SavedPhoto) {
        photo?.let { photos.discard(it.name) }
        photo = p
        link = null
    }

    private fun attachLink(s: com.norgrove.tend.rules.Shared) {
        photo?.let { photos.discard(it.name) }
        photo = null
        link = s
    }

    /** Takes the photo or link out of the draft. */
    fun removeAttachment() {
        photo?.let { photos.discard(it.name) }
        photo = null
        link = null
    }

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
        if (!canSave) return false
        val text = draft.text.toString()
        val p = photo
        val l = link
        viewModelScope.launch { repo.saveThought(text, p?.name, l?.url, l?.title, p?.colour) }
        photo = null
        link = null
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

    // Last, so every property above is ready before a waiting share arrives.
    init {
        listenForShares()
    }
}
