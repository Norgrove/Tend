package com.norgrove.tend.week

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.SheetOption
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.today.DragHandle
import kotlinx.coroutines.launch

/** "Add to your routine": a habit tied to a cue, or upkeep on a schedule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToRoutineSheet(onHabit: () -> Unit, onUpkeep: () -> Unit, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { then() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Tend.surfaces.sheet,
        shape = RoundedCornerShape(topStart = TendRadius.cornerExtraLarge, topEnd = TendRadius.cornerExtraLarge),
        dragHandle = { DragHandle() },
    ) {
        AddToRoutineContent(onHabit = { close(onHabit) }, onUpkeep = { close(onUpkeep) })
    }
}

@Composable
fun AddToRoutineContent(onHabit: () -> Unit, onUpkeep: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SheetOption(TendIcons.Week, "A habit", subtitle = "Tied to something you already do", onClick = onHabit)
        SheetOption(TendIcons.Swap, "Upkeep", subtitle = "Something that comes round, like a haircut", onClick = onUpkeep)
    }
}
