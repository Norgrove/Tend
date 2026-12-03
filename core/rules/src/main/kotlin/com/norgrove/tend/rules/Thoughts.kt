package com.norgrove.tend.rules

import java.net.URI
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A kept thought, as far as the rules care: when it was kept and when it last came back. */
data class KeptThought(val id: Long, val keptOn: LocalDate, val cameBackOn: LocalDate?)

/** What a share from another app holds: a link, its title, and any words around it. */
data class Shared(val url: String?, val title: String?, val note: String)

/** Kept thoughts: what comes back in Sennight, what a share holds, and search. Plain code, never AI. */
object Thoughts {
    /** A thought has to be kept this long before it can come back. */
    const val MIN_AGE_DAYS = 60

    /** At most one thought comes back in this many days. */
    const val REST_DAYS = 28

    /** Once a thought has come back, it rests this long. */
    const val AGAIN_AFTER_DAYS = 180

    /**
     * The one kept thought Sennight may bring back, or null. At most one every four weeks, only
     * thoughts kept a while ago. One that has never come back goes first, oldest first; then the
     * one that came back longest ago.
     */
    fun comesBack(kept: List<KeptThought>, today: LocalDate): Long? {
        val last = kept.mapNotNull { it.cameBackOn }.maxOrNull()
        if (last != null && days(last, today) < REST_DAYS) return null
        return kept
            .filter { days(it.keptOn, today) >= MIN_AGE_DAYS }
            .filter { it.cameBackOn == null || days(it.cameBackOn, today) >= AGAIN_AFTER_DAYS }
            .minWithOrNull(compareBy<KeptThought>({ it.cameBackOn != null }, { it.cameBackOn ?: it.keptOn }, { it.id }))
            ?.id
    }

    private val link = Regex("""https?://\S+""")

    fun parseShare(text: String?, subject: String?): Shared {
        val body = text.orEmpty().trim()
        val url = link.find(body)?.value?.trimEnd('.', ',', ')', ';')
        val note = (if (url == null) body else body.replace(url, " ")).replace(Regex("\\s+"), " ").trim()
        val title = subject?.trim()?.takeIf { it.isNotEmpty() && it != url && it != note }
        return Shared(url, title, note)
    }

    /** "example.com" for https://www.example.com/a, or null when it isn't a link. */
    fun siteOf(url: String): String? = runCatching { URI(url.trim()).host }.getOrNull()
        ?.removePrefix("www.")
        ?.takeIf { it.isNotEmpty() }

    /** Every word of the search appears somewhere in the thought, in any order, any case. */
    fun matches(query: String, vararg fields: String?): Boolean {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val hay = fields.filterNotNull().joinToString(" ").lowercase()
        return words.all { it in hay }
    }

    private fun days(from: LocalDate, to: LocalDate) = ChronoUnit.DAYS.between(from, to)
}

/** Colour families for search by colour, each with a calm tone to show as its swatch. */
enum class Swatch(val label: String, val argb: Long) {
    GREEN("Green", 0xFF9FB59A),
    BLUE("Blue", 0xFF9FB0C2),
    WARM("Warm", 0xFFD8B79E),
    GREY("Grey", 0xFFB5B8B4),
    DARK("Dark", 0xFF3B4640),
    LIGHT("Light", 0xFFEEF0EA);

    companion object {
        /** The family a photo's main colour belongs to. */
        fun of(argb: Int): Swatch {
            val r = (argb shr 16 and 0xFF) / 255f
            val g = (argb shr 8 and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val light = (max + min) / 2f
            val d = max - min
            val sat = if (d == 0f) 0f else d / (1f - kotlin.math.abs(2f * light - 1f))
            if (light < 0.18f) return DARK
            if (light > 0.88f && sat < 0.5f) return LIGHT
            if (sat < 0.18f) return GREY
            val hue = when (max) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }.let { if (it < 0f) it + 360f else it }
            return when {
                hue < 65f || hue >= 300f -> WARM
                hue < 170f -> GREEN
                else -> BLUE
            }
        }
    }
}
