package com.norgrove.tend.thoughts

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.photos.ThoughtPhotos
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Thoughts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** A kept photo, read from Tend's own storage at about the size it's shown. Null until it's ready. */
@Composable
fun rememberThoughtPhoto(name: String?, maxPx: Int = 900): ImageBitmap? {
    val context = LocalContext.current
    val photo by produceState<ImageBitmap?>(null, name, maxPx) {
        value = if (name == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = File(File(context.filesDir, ThoughtPhotos.DIR), name)
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, bounds)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
                    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return photo
}

/** A photo's shape, kept so the grid doesn't jump while it loads. */
private val Thought.ratio: Float get() = 0.8f

/**
 * One kept thought on the grid: a photo edge to edge, a few words, or a link. No dates, counts
 * or labels. Every card is the white card with the grain, an outline and the 28 radius.
 */
@Composable
fun ThoughtCard(thought: Thought, onClick: (() -> Unit)?, modifier: Modifier = Modifier, height: Dp? = null) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open", onClick = onClick) else Modifier)
    val url = thought.url
    when {
        thought.imagePath != null -> {
            val photo = rememberThoughtPhoto(thought.imagePath)
            val tone = thought.colour?.let { Color(it) } ?: colors.surfaceContainerHigh
            Box(
                base
                    .then(if (height != null) Modifier.height(height) else Modifier.aspectRatio(photo?.let { it.width.toFloat() / it.height } ?: thought.ratio))
                    .background(tone)
                    .semantics { contentDescription = thought.text.ifBlank { "Photo" } },
            ) {
                photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        url != null -> Column(
            base
                .then(if (height != null) Modifier.height(height) else Modifier)
                .background(Tend.surfaces.rowToDo)
                .grain()
                .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(TendIcons.Link, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
            Text(
                thought.linkTitle ?: thought.text.ifBlank { url },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = if (height != null) 2 else 5,
                overflow = TextOverflow.Ellipsis,
            )
            Thoughts.siteOf(url)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1) }
        }
        else -> Box(
            base
                .then(if (height != null) Modifier.height(height) else Modifier)
                .background(Tend.surfaces.rowToDo)
                .grain()
                .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.TopStart,
        ) {
            Text(
                thought.text,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = if (height != null) 3 else 10,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A short row of kept thoughts, three across, for Projects and a project's moodboard. Tapping
 * one opens it in Thoughts, with the whole grid behind it.
 */
@Composable
fun ThoughtsRow(thoughts: List<Thought>, onOpen: (Long) -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        thoughts.take(3).forEach { t ->
            ThoughtCard(t, onClick = { onOpen(t.id) }, modifier = Modifier.weight(1f), height = 112.dp)
        }
        repeat(3 - thoughts.take(3).size) { Box(Modifier.weight(1f)) }
    }
}
