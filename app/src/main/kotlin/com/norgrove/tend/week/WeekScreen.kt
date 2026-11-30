package com.norgrove.tend.week

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SectionHeading
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
data class ThoughtUi(val id: Long, val text: String, val saved: String)

@HiltViewModel
class WeekViewModel @Inject constructor(repo: TendRepository, clock: Clock) : ViewModel() {
    val thoughts: StateFlow<List<ThoughtUi>> = repo.waitingThoughts().map { list ->
        val now = LocalDateTime.now(clock)
        list.map { ThoughtUi(it.id, it.text, Copy.savedWhen(LocalDateTime.ofInstant(it.created, clock.zone), now)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Composable
fun WeekRoute(padding: PaddingValues, onEdit: (ThoughtUi) -> Unit, vm: WeekViewModel = hiltViewModel()) {
    val thoughts by vm.thoughts.collectAsStateWithLifecycle()
    WeekContent(thoughts, padding, onEdit)
}

/**
 * Week, until Sennight arrives: the title, one calm line, and the thoughts you've saved, newest
 * first, with no counts. The section is hidden when there are none.
 */
@Composable
fun WeekContent(thoughts: List<ThoughtUi>, padding: PaddingValues, onEdit: (ThoughtUi) -> Unit = {}) {
    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = TendSpacing.screenTop, bottom = TendSpacing.fabClearance),
        ) {
            // An empty overline keeps tab titles on the same baseline across tabs.
            Overline(" ")
            Spacer(Modifier.height(4.dp))
            SerifTitle("Week")
            Spacer(Modifier.height(TendSpacing.group))
            Text("Coming soon: your weekly review", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (thoughts.isNotEmpty()) {
                SectionHeading(Copy.WAITING_FOR_SENNIGHT, inset = true)
                GroupedList {
                    thoughts.forEachIndexed { i, t ->
                        if (i > 0) GroupedDivider()
                        // Tap to edit or clear it before Sennight.
                        GroupedRow(t.text, detail = t.saved, onClick = { onEdit(t) }, trailing = null)
                    }
                }
            }
        }
    }
}
