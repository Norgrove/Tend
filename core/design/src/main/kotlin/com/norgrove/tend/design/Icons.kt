package com.norgrove.tend.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Rounded, 1.8-stroke icons drawn to match the screens. Tinted by Icon(). */
object TendIcons {
    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0Z"

    private fun icon(name: String, stroke: Float = 1.8f, vararg paths: String, filled: List<String> = emptyList()) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            filled.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = stroke,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Check = icon("check", 2.4f, "M5 12.5l4.5 4.5L19 7.5")
    val CheckBold = icon("check-bold", 2.6f, "M5 12.5l4.5 4.5L19 7.5")
    val Heart = icon("heart", 2.2f, "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")

    val Settings = icon(
        "settings", 1.8f, circle(12f, 12f, 3f),
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    )

    private const val SUN_RAYS = "M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
    val Today = icon("today", 1.8f, circle(12f, 12f, 4f), SUN_RAYS)
    val TodayFilled = icon("today-filled", 1.8f, circle(12f, 12f, 4f), SUN_RAYS, filled = listOf(circle(12f, 12f, 4f)))

    private val flowerDots = listOf(
        circle(12f, 4.5f, 2f), circle(18.5f, 8.3f, 2f), circle(18.5f, 15.7f, 2f),
        circle(12f, 19.5f, 2f), circle(5.5f, 15.7f, 2f), circle(5.5f, 8.3f, 2f),
    )
    val Week = icon("week", 1.8f, circle(12f, 12f, 3.2f), *flowerDots.toTypedArray())
    val WeekFilled = icon("week-filled", 1.8f, circle(12f, 12f, 3.2f), *flowerDots.toTypedArray(), filled = flowerDots + circle(12f, 12f, 3.2f))

    val Projects = icon("projects", 1.8f, "M6 21V4", "M6 4.5h11.5l-2.5 4 2.5 4H6")
    val ProjectsFilled = icon("projects-filled", 1.8f, "M6 21V4", "M6 4.5h11.5l-2.5 4 2.5 4H6", filled = listOf("M6 4.5h11.5l-2.5 4 2.5 4H6z"))

    val Capture = icon("capture", 1.8f, "M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z")
    val Chevron = icon("chevron", 1.8f, "M9 6l6 6-6 6")
    val Back = icon("back", 1.8f, "M19 12H5M11 6l-6 6 6 6")
    val Close = icon("close", 1.8f, "M6 6l12 12M18 6L6 18")
    val Timer = icon("timer", 1.8f, circle(12f, 13f, 8f), "M12 9v4l2.5 2.5M9.5 2.5h5")
    val Swap = icon("swap", 1.8f, "M6.5 5h11a3 3 0 0 1 3 3v9.5a3 3 0 0 1-3 3h-11a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M8 3v4M16 3v4M3.5 10h17M9 15h6M13 13l2 2-2 2")
    val Edit = icon("edit", 1.8f, "M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4")
    val Moon = icon("moon", 1.8f, "M20 15.5A8.5 8.5 0 0 1 8.5 4a8.5 8.5 0 1 0 11.5 11.5z")
    val Watch = icon("watch", 1.8f, "M8.5 6.5h7a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z", "M9 6.5l.6-3.5h4.8l.6 3.5M9 17.5l.6 3.5h4.8l.6-3.5M12 10v2.2l1.4 1.3")
    val Plus = icon("plus", 1.8f, "M12 5v14M5 12h14")
    val Minus = icon("minus", 1.8f, "M5 12h14")
    val More = icon("more", 2.4f, circle(12f, 5f, 0.6f), circle(12f, 12f, 0.6f), circle(12f, 19f, 0.6f))
    val Share = icon("share", 1.8f, "M12 3v12", "M7 8l5-5 5 5", "M5 14v5a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-5")
    val Undo = icon("undo", 1.8f, "M9 14L4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 0 11H11")
    val Photo = icon("photo", 1.8f, "M6.5 4.5h11a3 3 0 0 1 3 3v9a3 3 0 0 1-3 3h-11a3 3 0 0 1-3-3v-9a3 3 0 0 1 3-3z", circle(9f, 10f, 1.6f), "M4 17l5-4.5 4 3.5 3-2.5 4 3.5")
    val Link = icon("link", 1.8f, "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1", "M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1")
    val Search = icon("search", 1.8f, circle(11f, 11f, 6.5f), "M20 20l-4.2-4.2")
}
