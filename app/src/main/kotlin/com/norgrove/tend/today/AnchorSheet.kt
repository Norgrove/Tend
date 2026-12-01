package com.norgrove.tend.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendHaptics
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.SheetOption
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Copy
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Long-press options: the smallest version, swap to another day, change the cue, a rest day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnchorSheet(
    sheet: SheetUi,
    haptics: TendHaptics,
    onDismiss: () -> Unit,
    onSmallest: () -> Unit,
    onSwap: (LocalDate) -> Unit,
    onChangeCue: () -> Unit,
    onRest: () -> Unit,
) {
    // Hidden or fully open: no half-way stop.
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit = {}) {
        scope.launch { state.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Tend.surfaces.sheet,
        shape = RoundedCornerShape(topStart = TendRadius.cornerExtraLarge, topEnd = TendRadius.cornerExtraLarge),
        dragHandle = { DragHandle() },
    ) {
        AnchorSheetContent(
            sheet = sheet,
            onSmallest = { haptics.confirm(); onSmallest(); close() },
            onSwap = { haptics.toggleOn(); onSwap(it); close() },
            onChangeCue = { close(onChangeCue) },
            onRest = { haptics.lightTick(); onRest(); close() },
        )
    }
}

@Composable
internal fun DragHandle() {
    Box(Modifier.padding(top = 8.dp, bottom = 16.dp)) {
        Box(
            Modifier
                .size(width = 32.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
        )
    }
}

@Composable
fun AnchorSheetContent(
    sheet: SheetUi,
    onSmallest: () -> Unit,
    onSwap: (LocalDate) -> Unit,
    onChangeCue: () -> Unit,
    onRest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .grain()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        SerifTitle(sheet.title, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.headlineSmall)
        Text(
            sheet.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
        )
        SheetOption(TendIcons.Timer, sheet.smallestTitle, subtitle = sheet.smallestSubtitle, highlighted = true, onClick = onSmallest)
        Column(Modifier.padding(start = 0.dp, top = 8.dp, bottom = 0.dp)) {
            SheetOption(TendIcons.Swap, "Swap to another day")
            FlowRow(
                Modifier.padding(start = 64.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sheet.swapOptions.forEach { option ->
                    TendChip(
                        label = option.label,
                        selected = sheet.currentSwap == option.to,
                        onClick = { onSwap(option.to) },
                        height = 32.dp,
                        showCheck = true,
                    )
                }
            }
        }
        SheetOption(TendIcons.Edit, "Change the cue", subtitle = sheet.cueLabel, onClick = onChangeCue)
        SheetOption(TendIcons.Moon, "Make today a rest day", subtitle = Copy.REST_DAY_LINE, onClick = onRest)
    }
}
