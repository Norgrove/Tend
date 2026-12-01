package com.norgrove.tend.design.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import java.time.DayOfWeek

/** A choice chip: outlined when off, the quiet secondary fill when on. */
@Composable
fun TendChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp,
    showCheck: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val effects = TendMotion.effects<Color>()
    val bg by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent, effects, label = "chipBg")
    val edge by animateColorAsState(if (selected) colors.outline.copy(alpha = 0f) else colors.outline, effects, label = "chipEdge")
    val fg = if (selected) colors.onSecondaryContainer else colors.onSurface
    val shape = RoundedCornerShape(TendRadius.cornerSmall)
    Box(
        modifier
            .heightIn(min = TendSpacing.step12) // a 48dp target around the visible chip
            .toggleable(value = selected, onValueChange = { onClick() }, role = Role.RadioButton),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(height)
                .clip(shape)
                .background(bg)
                .border(1.dp, edge, shape)
                .padding(start = if (showCheck && selected) 8.dp else 14.dp, end = if (showCheck && selected) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(showCheck && selected, enter = expandHorizontally(TendMotion.fastSpatial()), exit = shrinkHorizontally(TendMotion.fastSpatial())) {
                Row {
                    Icon(TendIcons.Check, null, Modifier.size(18.dp), tint = fg)
                    Spacer(Modifier.width(6.dp))
                }
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

/** Seven day discs to pick days with. */
@Composable
fun DayPicker(
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { day ->
            val on = day in selected
            val bg by animateColorAsState(if (on) colors.primary else Color.Transparent, TendMotion.effects(), label = "day")
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.94f else 1f, TendMotion.fastSpatial(), label = "dayPress")
            Box(
                Modifier
                    .weight(1f)
                    .height(48.dp)
                    .toggleable(on, interactionSource = interaction, indication = null, role = Role.Checkbox) { onToggle(day) }
                    .semantics { contentDescription = day.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.UK) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .background(bg, CircleShape)
                        .border(1.dp, if (on) Color.Transparent else colors.outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.UK),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) colors.onPrimary else colors.onSurface,
                    )
                }
            }
        }
    }
}

/** A labelled text field: the label 16/600 above, the field white with an outline. */
@Composable
fun TendTextField(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    /** More than one line for words in Jake's own voice: they wrap instead of scrolling sideways. */
    minLines: Int = 1,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val edge by animateColorAsState(if (focused) colors.primary else colors.outline, TendMotion.effects(), label = "fieldEdge")
    val shape = RoundedCornerShape(TendRadius.cornerMedium)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        FormLabel(label)
        BasicTextField(
            state = state,
            lineLimits = if (minLines > 1) TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = 6) else TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = imeAction),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label },
            decorator = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(Tend.surfaces.field, shape)
                        .border(if (focused) 2.dp else 1.dp, edge, shape)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    contentAlignment = if (minLines > 1) Alignment.TopStart else Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty() && placeholder != null) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    inner()
                }
            },
        )
    }
}

/** Form labels are 16/600, so fields are easy to scan. */
@Composable
fun FormLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

/** The capture button. Only it and sheets carry a shadow. */
@Composable
fun CaptureButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val surfaces = Tend.surfaces
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(56.dp)
            .shadow(2.dp, RoundedCornerShape(16.dp))
            .semantics { contentDescription = "New thought" },
        shape = RoundedCornerShape(16.dp),
        color = surfaces.capture,
        contentColor = surfaces.onCapture,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(TendIcons.Capture, contentDescription = null) }
    }
}

/** A round 48dp icon button with no container. */
@Composable
fun TendIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick, role = Role.Button, onClickLabel = description)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

