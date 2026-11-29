package com.norgrove.tend.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendSpacing

/** Content caps at 560dp and centres on large screens, rather than stretching. */
val ContentMaxWidth = 560.dp

/** A page: the surface colour with the grain behind everything. */
@Composable
fun TendPage(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(color)
            .grain(),
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = ContentMaxWidth)
                .fillMaxSize(),
            content = content,
        )
    }
}

/** A section heading: 14/600 in the main text colour, 32 above and 8 below. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier, inset: Boolean = true) {
    Column(modifier) {
        Spacer(Modifier.height(TendSpacing.section))
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(start = if (inset) TendSpacing.inset else 0.dp)
                .semantics { heading() },
        )
        Spacer(Modifier.height(TendSpacing.group))
    }
}

/** A Young Serif heading pulled in 1dp, so its capitals line up with Figtree text. */
@Composable
fun SerifTitle(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineLarge,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier
            .offset(x = (-1).dp)
            .semantics { heading() },
    )
}

/** The overline above a title. Only used when it carries a time or a state. */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = color, modifier = modifier)
}

@Composable
fun FullWidthColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), content = content)
}
