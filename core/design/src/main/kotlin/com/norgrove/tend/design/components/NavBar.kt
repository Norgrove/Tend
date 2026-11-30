package com.norgrove.tend.design.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendMotion

@Immutable
data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    /** A small dot, shown once, to say something went here (a saved thought on Week). */
    val dot: Boolean = false,
)

/**
 * The navigation bar. The indicator pill stretches across to the new tab (its leading edge
 * moves first), the icon cross-fades to its filled version and the label goes semibold.
 */
@Composable
fun TendNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val surfaces = Tend.surfaces
    Box(
        modifier
            .fillMaxWidth()
            .background(surfaces.navBar)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(80.dp)
                .padding(horizontal = 8.dp),
        ) {
            val slot = maxWidth / items.size
            val pill = 64.dp
            val targetLeft = slot * selected + (slot - pill) / 2
            val targetRight = targetLeft + pill
            // Stretch: the edge in the direction of travel uses the faster spring.
            val left by animateDpAsState(targetLeft, TendMotion.fastSpatial<Dp>(), label = "pillLeft")
            val right by animateDpAsState(targetRight, TendMotion.spatial<Dp>(), label = "pillRight")
            val l = minOf(left, right - pill / 2)
            val r = maxOf(right, l + pill / 2)
            Box(
                Modifier
                    .offset(x = l, y = 12.dp)
                    .width(r - l)
                    .height(32.dp)
                    .background(surfaces.navPill, RoundedCornerShape(16.dp)),
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight().selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
                items.forEachIndexed { i, item ->
                    val isSelected = i == selected
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { if (item.dot) stateDescription = "New thought saved here" }
                            .selectable(
                                selected = isSelected,
                                onClick = { onSelect(i) },
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, radius = 32.dp),
                            )
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val tint = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(Modifier.size(width = 64.dp, height = 32.dp), contentAlignment = Alignment.Center) {
                            Crossfade(isSelected, animationSpec = TendMotion.effects(), label = "navIcon") { on ->
                                Icon(if (on) item.selectedIcon else item.icon, contentDescription = null, tint = tint)
                            }
                            val dot by animateFloatAsState(if (item.dot) 1f else 0f, TendMotion.celebrate(), label = "navDot")
                            if (dot > 0f) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(x = 14.dp, y = 2.dp)
                                        .size(8.dp)
                                        .graphicsLayer { scaleX = dot; scaleY = dot; alpha = dot.coerceIn(0f, 1f) }
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                                )
                            }
                        }
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                            color = tint,
                        )
                    }
                }
            }
        }
    }
}
