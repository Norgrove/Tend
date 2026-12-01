package com.norgrove.tend.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * A design review sheet, not a regression test: every widget at the sizes a Pixel launcher
 * gives it, with its hardest real content, in light and dark, at 100% and 200% text.
 * Run with -Ptend.crit; writes build/crit/<widget>-<theme>-<scale>/<size>-<case>.png.
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-420dpi")
class WidgetCritTest(private val dark: Boolean, private val scale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0},scale={1}")
        fun modes() = listOf(false, true).flatMap { d -> listOf(1f, 2f).map { arrayOf<Any>(d, it) } }

        /** Pixel cell sizes measured from Jake's home screen: about 93dp a column and 101dp a row. */
        fun cells(cols: Int, rows: Int) = DpSize((cols * 96 - 8).dp, (rows * 107 - 12).dp)
    }

    private val morning = WidgetFixtures.thursday.atTime(9, 0)

    @Before fun setUp() {
        assumeTrue(System.getProperty("tend.crit") == "true")
        RuntimeEnvironment.setQualifiers(if (dark) "+night" else "+notnight")
        RuntimeEnvironment.setFontScale(scale)
    }

    private fun dir(widget: String) = File("build/crit/$widget-${if (dark) "dark" else "light"}-${(scale * 100).toInt()}").apply { mkdirs() }

    private fun render(file: File, size: DpSize, content: @Composable () -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val views = runBlocking { GlanceRemoteViews().compose(context, size, content = content) }.remoteViews
        val d = context.resources.displayMetrics.density
        val pad = (12 * d).toInt()
        val host = FrameLayout(context).apply { setBackgroundColor(if (dark) 0xFF1F2A24.toInt() else 0xFF515E4D.toInt()); setPadding(pad, pad, pad, pad) }
        host.addView(views.apply(context, host), FrameLayout.LayoutParams((size.width.value * d).toInt(), (size.height.value * d).toInt()))
        val w = ((size.width.value + 24) * d).toInt()
        val h = ((size.height.value + 24) * d).toInt()
        host.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bitmap))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val nextUpSizes = listOf(2 to 2, 3 to 2, 4 to 2, 2 to 3, 3 to 3, 4 to 3, 5 to 2)
    private val captureSizes = listOf(2 to 2, 3 to 2, 4 to 2, 2 to 3, 4 to 3, 5 to 2)
    private val weekSizes = listOf(3 to 1, 4 to 1, 5 to 1, 3 to 2, 4 to 2, 5 to 2)

    @Test fun nextUp() {
        val cases = mapOf(
            "gym" to (WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone) to null),
            // As on Jake's phone: the longest seed anchor, with its smallest version.
            "pack" to (WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone).copy(label = "Next up · 19:30", title = "Pack for tomorrow", line = "Just the cycling kit.") to null),
            "alldone" to (WidgetStates.nextUp(WidgetFixtures.allDoneToday(), WidgetFixtures.thursday.atTime(23, 40), WidgetFixtures.zone).copy(label = "", title = "All done for today", line = "Rest is part of the plan.") to null),
            "ticked" to (WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone) to 1L),
            "tomorrow" to (WidgetStates.nextUp(WidgetFixtures.allDoneToday(), WidgetFixtures.thursday.atTime(23, 40), WidgetFixtures.zone) to null),
        )
        for ((c, r) in nextUpSizes) for ((name, v) in cases) {
            render(File(dir("nextup"), "${c}x$r-$name.png"), cells(c, r)) { NextUpContent(v.first, v.second) }
        }
    }

    @Test fun capture() {
        for ((c, r) in captureSizes) render(File(dir("capture"), "${c}x$r.png"), cells(c, r)) { CaptureContent() }
    }

    @Test fun week() {
        val snap = WidgetFixtures.snapshot(listOf(WidgetFixtures.done(1, WidgetFixtures.thursday, 12)))
        for ((c, r) in weekSizes) render(File(dir("week"), "${c}x$r.png"), cells(c, r)) {
            WeekContent(WidgetStates.week(snap, morning, WidgetFixtures.zone))
        }
    }
}
