package com.norgrove.tend.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.week.ThoughtUi
import com.norgrove.tend.week.WeekContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Swiping a thought towards the left clears it, after the row closes up. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class WeekSwipeTest(private val dark: Boolean) {
    @get:Rule val compose = createComposeRule()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    private val theme get() = if (dark) "dark" else "light"

    @Test fun swipeToClear() {
        var thoughts by mutableStateOf(
            listOf(
                ThoughtUi(3, "Check when touch rugby restarts", "Today, 9:02"),
                ThoughtUi(2, "Book a haircut", "Yesterday"),
                ThoughtUi(1, "Look up the provisional licence form", "Monday"),
            ),
        )
        val cleared = mutableListOf<Long>()
        compose.setContent {
            TendTheme(darkTheme = dark, reducedMotion = false) {
                TendPage {
                    WeekContent(
                        com.norgrove.tend.week.WeekUi(range = "30 November to 6 December", thoughts = thoughts),
                        PaddingValues(bottom = 80.dp),
                        com.norgrove.tend.week.WeekActions(onClear = { t ->
                            cleared += t.id
                            thoughts = thoughts - t
                        }),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        // Partway: the "Clear" behind shows.
        compose.onNodeWithText("Book a haircut").performTouchInput {
            down(centerRight)
            moveBy(androidx.compose.ui.geometry.Offset(-width * 0.35f, 0f))
        }
        compose.mainClock.advanceTimeBy(100)
        compose.onRoot().captureRoboImage("screenshots/Week-swipe-1-reveal-$theme.png")
        compose.onNodeWithText("Book a haircut").performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        // A full swipe clears it once the row has closed up.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Book a haircut").performTouchInput { swipeLeft(durationMillis = 150) }
        val all = System.getProperty("tend.film") == "true"
        var t = 0
        while (t <= 900) {
            if (all) compose.onRoot().captureRoboImage("build/film/swipe-$theme-%04d.png".format(t))
            compose.mainClock.advanceTimeBy(33)
            t += 33
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/Week-swipe-2-cleared-$theme.png")
        assertEquals(listOf(2L), cleared)
    }
}
