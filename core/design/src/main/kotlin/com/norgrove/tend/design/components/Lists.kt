package com.norgrove.tend.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius

/** Several rows in one container (radius 20), divided by hairlines. */
@Composable
fun GroupedList(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val surfaces = Tend.surfaces
    val shape = RoundedCornerShape(TendRadius.cornerLargeIncreased)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaces.rowToDo)
            .grain()
            .border(1.dp, surfaces.rowToDoEdge, shape),
        content = content,
    )
}

/** A hairline between rows, running the full width of the grouped list. */
@Composable
fun GroupedDivider() {
    HorizontalDivider(thickness = 1.dp, color = Tend.surfaces.rowToDoEdge)
}

/** A row inside a grouped list. */
@Composable
fun GroupedRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = if (onClick != null) {
        { Icon(TendIcons.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    } else null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) { trailing() }
    }
}

/** An option in a sheet: a quiet icon, a title and an optional second line. */
@Composable
fun SheetOption(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerLarge)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (highlighted) 72.dp else 56.dp)
            .clip(shape)
            .background(if (highlighted) colors.primaryContainer else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .then(if (highlighted) Modifier.background(colors.primary, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(22.dp), tint = if (highlighted) colors.onPrimary else colors.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            val fg = if (highlighted) colors.onPrimaryContainer else colors.onSurface
            Text(title, style = MaterialTheme.typography.titleMedium, color = fg)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = if (highlighted) fg else colors.onSurfaceVariant)
            }
        }
    }
}
