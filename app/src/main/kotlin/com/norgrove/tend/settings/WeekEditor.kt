package com.norgrove.tend.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.DayType
import com.norgrove.tend.rules.WakeRamp
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

fun DayType.label() = when (this) {
    DayType.HOME -> "Home"
    DayType.OFFICE -> "Office"
    DayType.WEEKEND -> "Weekend"
}

/** The week pattern as day chips: each day is a home, office or weekend day. */
@Composable
fun WeekPatternEditor(days: List<DayPattern>, onChange: (DayPattern) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberTendHaptics()
    GroupedList(modifier) {
        days.sortedBy { it.weekday }.forEachIndexed { i, d ->
            if (i > 0) GroupedDivider()
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
                Text(
                    DayOfWeek.of(d.weekday).getDisplayName(TextStyle.FULL, Locale.UK),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                    listOf(DayType.HOME, DayType.OFFICE, DayType.WEEKEND).forEach { type ->
                        TendChip(type.label(), selected = d.type == type, height = 32.dp, onClick = {
                            if (d.type != type) {
                                haptics.toggleOn()
                                onChange(
                                    d.copy(
                                        type = type,
                                        fixedWake = if (type == DayType.OFFICE) d.fixedWake ?: WakeRamp.GOAL else null,
                                    ),
                                )
                            }
                        })
                    }
                }
            }
        }
    }
}
