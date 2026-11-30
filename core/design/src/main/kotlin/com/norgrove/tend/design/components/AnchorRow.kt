package com.norgrove.tend.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.tabular
import com.norgrove.tend.design.tokens.TendRadius

/**
 * A row on Today. To-do: white, outlined, empty ring. Done: soft grey, no outline, dark text,
 * filled tick. Done rows stay where they are.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnchorRow(
    title: String,
    detail: String,
    done: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    /** "Gym, 12:30" for TalkBack; the state and action are added. */
    spokenName: String = "$title, $detail",
    /** Replaces the ring, for rows that are neither to-do nor done (a rest day, a swap). */
    restingIcon: ImageVector? = null,
    longPressLabel: String = "Options",
    /** The words alone, with no surface, edge or ring: for the handover's flying copies. */
    bare: Boolean = false,
    /** Lets Today hide the ring while a tick is still landing in it. */
    ringModifier: Modifier = Modifier,
) {
    if (bare) {
        Row(
            modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(detail, style = MaterialTheme.typography.bodyMedium.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.size(48.dp))
        }
        return
    }
    val surfaces = Tend.surfaces
    val colors = MaterialTheme.colorScheme
    val effects = TendMotion.effects<Color>()
    val quiet = done || restingIcon != null
    val bg by animateColorAsState(if (quiet) surfaces.rowDone else surfaces.rowToDo, effects, label = "rowBg")
    val edge by animateColorAsState(if (quiet) surfaces.rowToDoEdge.copy(alpha = 0f) else surfaces.rowToDoEdge, effects, label = "rowEdge")

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && onLongPress != null) 0.98f else 1f, TendMotion.spatial(), label = "press")
    val shape = RoundedCornerShape(TendRadius.cornerLarge)

    val state = when {
        restingIcon != null -> detail
        done -> "Done"
        else -> "Not done"
    }
    val action = when {
        onToggle == null -> null
        restingIcon != null -> "Bring it back"
        done -> "Mark not done"
        else -> "Mark done"
    }

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .border(1.dp, edge, shape)
            .then(
                if (onToggle != null || onLongPress != null) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(),
                        onClick = { onToggle?.invoke() },
                        onLongClick = onLongPress,
                    )
                } else Modifier,
            )
            .clearAndSetSemantics {
                contentDescription = spokenName
                stateDescription = state
                if (onToggle != null) {
                    role = Role.Checkbox
                    onClick(label = action) { onToggle(); true }
                }
                if (onLongPress != null) {
                    customActions = listOf(CustomAccessibilityAction(longPressLabel) { onLongPress(); true })
                }
            }
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            val enter = TendMotion.enter(4)
            val exit = TendMotion.exit()
            AnimatedContent(
                targetState = detail,
                transitionSpec = { enter togetherWith exit },
                label = "detail",
            ) {
                Text(it, style = MaterialTheme.typography.bodyMedium.tabular(), color = colors.onSurfaceVariant)
            }
        }
        if (restingIcon != null) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(restingIcon, contentDescription = null, tint = colors.onSurfaceVariant)
            }
        } else {
            TickRing(
                done = done,
                ringColor = colors.outline,
                fillColor = colors.primary,
                tickColor = colors.onPrimary,
                modifier = ringModifier,
            )
        }
    }
}

/** A row that leads somewhere, with a chevron. */
@Composable
fun LinkRow(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    onClick: () -> Unit,
) {
    val surfaces = Tend.surfaces
    val shape = RoundedCornerShape(TendRadius.cornerLarge)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(surfaces.rowToDo)
            .border(1.dp, surfaces.rowToDoEdge, shape)
            .combinedClickable(onClick = onClick)
            .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            if (overline != null) Overline(overline)
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(TendIcons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal val Circle = CircleShape
