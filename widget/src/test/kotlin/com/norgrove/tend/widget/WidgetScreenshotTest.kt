package com.norgrove.tend.widget

import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Each widget rendered the way a launcher would, in light and dark, to compare with HomeScreen.png. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class WidgetScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    private val theme get() = if (dark) "dark" else "light"

    private fun shoot(name: String, size: DpSize, content: @Composable () -> Unit) {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val views = runBlocking { GlanceRemoteViews().compose(context, size, content = content) }.remoteViews
        val density = context.resources.displayMetrics.density
        val host = FrameLayout(context).apply { setBackgroundColor(if (dark) 0xFF1F2A24.toInt() else 0xFF515E4D.toInt()) }
        val view = views.apply(context, host)
        val pad = (16 * density).toInt()
        host.setPadding(pad, pad, pad, pad)
        host.addView(view, FrameLayout.LayoutParams((size.width.value * density).toInt(), (size.height.value * density).toInt()))
        val w = ((size.width.value + 32) * density).toInt()
        val h = ((size.height.value + 32) * density).toInt()
        host.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        host.draw(android.graphics.Canvas(bitmap))
        bitmap.captureRoboImage("screenshots/Widget-$name-$theme.png")
    }

    private val morning = WidgetFixtures.thursday.atTime(9, 0)

    @Test fun nextUp() = shoot("NextUp", DpSize(173.dp, 176.dp)) {
        NextUpContent(WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone), ticked = null)
    }

    @Test fun nextUpTicked() = shoot("NextUp-ticked", DpSize(173.dp, 176.dp)) {
        NextUpContent(WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone), ticked = 1L)
    }

    @Test fun nextUpWide() = shoot("NextUp-wide", DpSize(358.dp, 176.dp)) {
        NextUpContent(WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone), ticked = null)
    }

    /** A long title beside Done, as on Jake's phone: it wraps short of the button. */
    @Test fun nextUpWideLongTitle() = shoot("NextUp-wide-long", DpSize(358.dp, 176.dp)) {
        NextUpContent(WidgetStates.nextUp(WidgetFixtures.snapshot(), morning, WidgetFixtures.zone).copy(title = "Pack for tomorrow"), ticked = null)
    }

    @Test fun nextUpTomorrow() = shoot("NextUp-tomorrow", DpSize(173.dp, 176.dp)) {
        NextUpContent(WidgetStates.nextUp(WidgetFixtures.allDoneToday(), WidgetFixtures.thursday.atTime(23, 40), WidgetFixtures.zone), ticked = null)
    }

    @Test fun capture() = shoot("Capture", DpSize(173.dp, 176.dp)) { CaptureContent() }

    @Test fun captureWide() = shoot("Capture-wide", DpSize(238.dp, 220.dp)) { CaptureContent() }

    @Test fun week() = shoot("Week", DpSize(358.dp, 150.dp)) {
        WeekContent(WidgetStates.week(WidgetFixtures.snapshot(listOf(WidgetFixtures.done(1, WidgetFixtures.thursday, 12))), morning, WidgetFixtures.zone))
    }

    @Test fun weekOneRow() = shoot("Week-one-row", DpSize(358.dp, 84.dp)) {
        WeekContent(WidgetStates.week(WidgetFixtures.snapshot(listOf(WidgetFixtures.done(1, WidgetFixtures.thursday, 12))), morning, WidgetFixtures.zone))
    }
}
