package com.norgrove.tend.design

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.remember
import java.util.Random

/**
 * The paper grain: one static noise tile, drawn behind content as a tiled shader. It never
 * animates and never sits on top of text. Dark specks at 3.5% in light, pale specks at 3% in dark.
 */
object Grain {
    private const val SIZE = 240
    private const val LIGHT_ALPHA = 0.035f
    private const val DARK_ALPHA = 0.03f

    private val tiles = HashMap<Boolean, ImageBitmap>()

    /** The tile holds the speck colour with noise in its alpha channel. */
    fun tile(dark: Boolean): ImageBitmap = synchronized(tiles) {
        tiles.getOrPut(dark) {
            val speck = if (dark) 0x00F3F6EE else 0x000F1713
            val random = Random(0x7E4D) // the same grain every time
            val pixels = IntArray(SIZE * SIZE) {
                val a = random.nextInt(256)
                (a shl 24) or speck
            }
            Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    }

    fun alpha(dark: Boolean) = if (dark) DARK_ALPHA else LIGHT_ALPHA
}

/** Draws the grain behind this surface's content. Use on pages and containers, never on controls. */
fun Modifier.grain(): Modifier = composed {
    val dark = Tend.surfaces.dark
    val brush = remember(dark) {
        ShaderBrush(ImageShader(Grain.tile(dark), TileMode.Repeated, TileMode.Repeated))
    }
    val alpha = Grain.alpha(dark)
    drawBehind { drawRect(brush = brush, alpha = alpha) }
}
