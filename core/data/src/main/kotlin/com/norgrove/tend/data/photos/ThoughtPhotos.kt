package com.norgrove.tend.data.photos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.norgrove.tend.rules.Swatch
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A photo copied into Tend: its file name, and its main colour for search by colour. */
data class SavedPhoto(val name: String, val colour: Int)

/**
 * Photos in thoughts. Each one is copied into Tend's private storage and downscaled, so it stays
 * there even if the original is deleted, and nothing outside Tend can read it. All on the phone.
 */
@Singleton
class ThoughtPhotos @Inject constructor(@ApplicationContext private val context: Context) {
    companion object {
        const val DIR = "thoughts"
        const val LONG_EDGE = 1600
        private const val QUALITY = 85
    }

    val dir: File get() = File(context.filesDir, DIR).apply { mkdirs() }

    fun file(name: String): File = File(dir, name)

    /** Copies a photo from the picker or a share into Tend. Null if it can't be read. */
    suspend fun save(uri: Uri): SavedPhoto? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = LONG_EDGE.toFloat() / maxOf(w, h)
                if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val name = "${UUID.randomUUID()}.jpg"
            file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            SavedPhoto(name, mainColour(bitmap)).also { bitmap.recycle() }
        }.getOrNull()
    }

    /** Removes a photo that was picked but never saved in a thought. */
    fun discard(name: String) {
        file(name).delete()
    }

    /**
     * The photo's main colour: the colour family most of a small copy falls into, and the
     * average of those pixels. Plain code, no library.
     */
    private fun mainColour(bitmap: Bitmap): Int {
        val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val pixels = IntArray(24 * 24).also { small.getPixels(it, 0, 24, 0, 0, 24, 24) }
        if (small != bitmap) small.recycle()
        val families = pixels.groupBy { Swatch.of(it) }
        val main = families.maxByOrNull { it.value.size }?.value ?: return pixels.first()
        var r = 0L; var g = 0L; var b = 0L
        for (p in main) { r += p shr 16 and 0xFF; g += p shr 8 and 0xFF; b += p and 0xFF }
        val n = main.size
        return (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
    }
}
