package com.norgrove.tend.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius

/**
 * The shape of it: a lane per stretch (the project, then seasons), each label over its bar,
 * and the months underneath with this month in bold. Read out as one description.
 */
@Composable
fun TimelineCard(t: TimelineUi, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerLargeIncreased)
    val spoken = t.lanes.joinToString(". ") { it.label } + ". " + t.months.first() + " to " + t.months.last()
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Tend.surfaces.rowToDo)
            .grain()
            .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = maxWidth
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                t.lanes.forEach { lane ->
                    val first = lane.bars.minOf { it.first }
                    val last = lane.bars.maxOf { it.second }
                    // The label sits over the bar, right-aligned when the bar is near the end.
                    val rightAligned = first > 0.6f
                    Text(
                        lane.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        textAlign = if (rightAligned) TextAlign.End else TextAlign.Start,
                        modifier = if (rightAligned) Modifier.width(w * last) else Modifier.offset(x = w * first).width(w * (1f - first)),
                    )
                    Box(Modifier.fillMaxWidth().height(16.dp)) {
                        lane.bars.zip(lane.tones).forEach { (bar, tone) ->
                            val (bg, edge) = when (tone) {
                                BarTone.DONE -> colors.primary to Color.Transparent
                                BarTone.AHEAD -> colors.primaryContainer to Color.Transparent
                                BarTone.BUSY -> colors.surfaceContainerHigh to colors.outlineVariant
                                BarTone.TIME_OFF -> colors.secondaryContainer to Color.Transparent
                                BarTone.OTHER -> colors.tertiaryContainer to Color.Transparent
                            }
                            val barShape = RoundedCornerShape(8.dp)
                            Box(
                                Modifier
                                    .offset(x = w * bar.first)
                                    .width((w * (bar.second - bar.first) - 2.dp).coerceAtLeast(8.dp))
                                    .height(16.dp)
                                    .clip(barShape)
                                    .background(bg)
                                    .border(1.dp, edge, barShape),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            t.months.forEachIndexed { i, m ->
                Text(
                    m,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (i == t.currentMonth) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (i == t.currentMonth) colors.onSurface else colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
