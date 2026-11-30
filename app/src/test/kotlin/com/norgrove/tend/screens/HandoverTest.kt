package com.norgrove.tend.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.norgrove.tend.TodayFixtures
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.today.Handover
import com.norgrove.tend.today.HeroUi
import com.norgrove.tend.today.TodayActions
import com.norgrove.tend.today.TodayBuilder
import com.norgrove.tend.today.TodayContent
import com.norgrove.tend.today.rememberHandover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The handover between one Next up and the next, stepped frame by frame on the test clock.
 * Key frames are kept as screenshots; the whole film goes to build/film for looking at by eye.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class HandoverTest(private val dark: Boolean) {
    @get:Rule val compose = createComposeRule()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    private val theme get() = if (dark) "dark" else "light"

    private fun setUp(start: Map<Long, Boolean>): Pair<() -> Map<Long, Boolean>, () -> Handover> {
        val (snap, now) = TodayFixtures.morning
        var done by mutableStateOf(start)
        var handover: Handover? = null
        val actions = object : TodayActions by TodayActions.None {
            override fun heroDone(anchorId: Long) { done = done + (anchorId to true) }
            override fun toggle(anchorId: Long) { done = done + (anchorId to !(done[anchorId] ?: false)) }
        }
        compose.setContent {
            TendTheme(darkTheme = dark, reducedMotion = false) {
                TendPage {
                    val h = rememberHandover(java.time.Clock.fixed(now.atZone(TodayFixtures.zone).toInstant(), TodayFixtures.zone)).also { handover = it }
                    TodayContent(TodayBuilder.build(snap, now, TodayFixtures.zone, optimistic = done), actions, PaddingValues(), handover = h)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        return { done } to { handover!! }
    }

    /**
     * Steps the clock, keeping the frames named in [keep] as screenshots. With -Dtend.film=true
     * every frame is also written to build/film, to watch the motion frame by frame.
     */
    private fun film(name: String, keep: Map<Int, String>, until: Int = 1200) {
        val all = System.getProperty("tend.film") == "true"
        var t = 0
        while (t <= until) {
            if (all) compose.onRoot().captureRoboImage("build/film/$name-$theme-%04d.png".format(t))
            keep[t]?.let { compose.onRoot().captureRoboImage("screenshots/Handover-$name-$it-$theme.png") }
            compose.mainClock.advanceTimeBy(33)
            t += 33
        }
    }

    @Test fun doneHandsOverToTheNextAnchor() {
        val (_, handover) = setUp(emptyMap())
        compose.onNodeWithText("Done").performClick()
        film("done", mapOf(198 to "1-tick", 363 to "2-crossing", 1617 to "3-landed"), until = 1650)
        val h = handover()
        assertFalse(h.busy)
        assertTrue(h.flights.isEmpty())
        assertEquals("Wind down", (h.shown!!.hero as HeroUi.Anchor).title)
    }

    @Test fun lastAnchorOfTheDay() {
        val (_, handover) = setUp(mapOf(1L to true, 3L to true))
        compose.onNodeWithText("Done").performClick()
        film("last", mapOf(363 to "1-crossing", 1617 to "2-landed"), until = 1650)
        assertEquals(HeroUi.AllDone, handover().shown!!.hero)
    }

    @Test fun untickingSendsAnAnchorBackUp() {
        val (_, handover) = setUp(mapOf(1L to true))
        compose.onNodeWithContentDescription("Gym, 9:00").performClick()
        film("untick", mapOf(99 to "1-crossing", 1617 to "2-landed"), until = 1650)
        assertEquals("Gym", (handover().shown!!.hero as HeroUi.Anchor).title)
    }
}
