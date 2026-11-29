package com.norgrove.tend.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius

/** The warm comeback card. Tertiary is only ever used here and in Sennight. */
@Composable
fun ComebackCard(title: String, line: String, modifier: Modifier = Modifier, bloom: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.tertiaryContainer)
            .grain()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Flower(size = 48.dp, bloom = bloom)
        Column {
            SerifTitle(title, style = MaterialTheme.typography.headlineSmall, color = colors.onTertiaryContainer)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.onTertiaryContainer)
        }
    }
}
