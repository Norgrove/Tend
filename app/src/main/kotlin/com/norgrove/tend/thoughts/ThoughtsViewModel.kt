package com.norgrove.tend.thoughts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.rules.ProjectState
import com.norgrove.tend.rules.Swatch
import com.norgrove.tend.rules.Thoughts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ThoughtsUi(
    val all: List<Thought> = emptyList(),
    val visible: List<Thought> = emptyList(),
    /** Colour families that are in the photos, in a fixed order. */
    val swatches: List<Swatch> = emptyList(),
    val swatch: Swatch? = null,
    /** Projects a thought can belong to: everything not finished. */
    val projects: List<Pair<Long, String>> = emptyList(),
    val projectNames: Map<Long?, String> = emptyMap(),
)

@HiltViewModel
class ThoughtsViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val swatch = MutableStateFlow<Swatch?>(null)

    /** A thought just let go, offered back with Undo. */
    var letGo: Long? by mutableStateOf(null)
        private set

    val ui: StateFlow<ThoughtsUi> = combine(repo.galleryThoughts(), repo.snapshot(), query, swatch) { kept, snap, q, s ->
        val swatches = kept.mapNotNull { t -> t.colour?.let { Swatch.of(it) } }.toSet()
        val picked = s?.takeIf { it in swatches }
        ThoughtsUi(
            all = kept,
            visible = kept.filter { t ->
                Thoughts.matches(q, t.text, t.linkTitle, t.url) && (picked == null || t.colour?.let { Swatch.of(it) } == picked)
            },
            swatches = Swatch.entries.filter { it in swatches },
            swatch = picked,
            projects = snap.projects.filter { it.state != ProjectState.DONE }.sortedBy { it.sortOrder }.map { it.id to it.name },
            projectNames = snap.projects.associate { it.id as Long? to it.name },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThoughtsUi())

    fun search(text: String) {
        query.value = text
    }

    fun pick(s: Swatch?) {
        swatch.value = s
    }

    fun setProject(id: Long, projectId: Long?) = viewModelScope.launch { repo.setThoughtProject(id, projectId) }

    /** What the let-go thought was before, so Undo puts it back as it was. */
    private var before: String? = null

    fun letGo(id: Long) {
        before = ui.value.all.firstOrNull { it.id == id }?.turnedInto
        letGo = id
        viewModelScope.launch { repo.letThoughtGo(id) }
    }

    fun undoLetGo() {
        val id = letGo ?: return
        letGo = null
        viewModelScope.launch { repo.restoreThoughtTo(id, before) }
    }

    fun letGoShown() {
        letGo = null
    }
}
