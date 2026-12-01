package com.norgrove.tend.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import com.github.takahirom.roborazzi.captureRoboImage
import com.norgrove.tend.TodayFixtures
import com.norgrove.tend.capture.CaptureLayer
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.NavItem
import com.norgrove.tend.design.components.TendNavBar
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.today.TodayActions
import com.norgrove.tend.today.TodayBuilder
import com.norgrove.tend.today.TodayContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The capture button growing into its sheet, and a saved thought marking the Week tab. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class CaptureTest(private val dark: Boolean) {
    @get:Rule val compose = createComposeRule()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    private val theme get() = if (dark) "dark" else "light"

    @Test fun openWriteAndSave() {
        val (snap, now) = TodayFixtures.morning
        var open by mutableStateOf(false)
        var dot by mutableStateOf(false)
        val draft = TextFieldState()
        val saved = mutableListOf<String>()
        compose.setContent {
            TendTheme(darkTheme = dark, reducedMotion = false) {
                TendPage {
                    TodayContent(TodayBuilder.build(snap, now, TodayFixtures.zone), TodayActions.None, PaddingValues(bottom = 80.dp))
                    TendNavBar(
                        listOf(
                            NavItem("Today", TendIcons.Today, TendIcons.TodayFilled),
                            NavItem("Week", TendIcons.Week, TendIcons.WeekFilled, dot = dot),
                            NavItem("Projects", TendIcons.Projects, TendIcons.ProjectsFilled),
                        ),
                        0, {}, Modifier.align(Alignment.BottomCenter),
                    )
                    CaptureLayer(
                        open = open, draft = draft,
                        onOpen = { open = true }, onClose = { open = false },
                        onSave = {
                            val t = draft.text.toString()
                            if (t.isBlank()) false else {
                                saved += t; draft.edit { replace(0, length, "") }; open = false; dot = true; true
                            }
                        },
                        buttonBottom = 96.dp,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("New thought").performClick()
        film("open", mapOf(99 to "1-growing"), until = 700)
        capture("Capture-open-2-open")
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("New thought").performTextInput("Check when touch rugby restarts")
        compose.onNodeWithText("Save thought").performClick()
        compose.waitForIdle()
        capture("Capture-saved-week-dot")
        assertEquals(listOf("Check when touch rugby restarts"), saved)
    }

    @Test fun widgetWindowDropsTheCardIntoTheStack() {
        var closed = false
        compose.setContent {
            TendTheme(darkTheme = dark, reducedMotion = false) {
                androidx.compose.foundation.layout.Box(Modifier.background(androidx.compose.ui.graphics.Color(0xFF515E4D))) {
                    com.norgrove.tend.widget.CaptureWindow(
                        onSave = { it.isNotBlank() },
                        onClose = { closed = true },
                        draft = TextFieldState("Book a haircut"),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Save thought").performClick()
        film("window", mapOf(330 to "1-saved", 1023 to "2-dropping"), until = 1800)
        assertEquals(true, closed)
    }

    @Test fun widgetCardLiftsOffAndTucksBackUnder() {
        var closed = false
        // The capture stack's bounds on screen, as the launcher reports them (2x density).
        val source = androidx.compose.ui.geometry.Rect(402f, 320f, 748f, 672f)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            TendTheme(darkTheme = dark, reducedMotion = false) {
                androidx.compose.foundation.layout.Box(Modifier.background(androidx.compose.ui.graphics.Color(0xFF515E4D))) {
                    com.norgrove.tend.widget.CaptureWindow(
                        onSave = { it.isNotBlank() },
                        onClose = { closed = true },
                        draft = TextFieldState("Book a haircut"),
                        source = source,
                    )
                }
            }
        }
        film("lift", mapOf(132 to "1-lifting", 990 to "2-open"), until = 1000)
        compose.onNodeWithText("Save thought").performClick()
        film("tuck", mapOf(330 to "1-saved", 858 to "2-flying", 1155 to "3-tucking"), until = 2000)
        assertEquals(true, closed)
    }

    private fun capture(name: String) = compose.onRoot().captureRoboImage("screenshots/$name-$theme.png")

    private fun film(name: String, keep: Map<Int, String>, until: Int) {
        val all = System.getProperty("tend.film") == "true"
        var t = 0
        while (t <= until) {
            if (all) compose.onRoot().captureRoboImage("build/film/capture-$name-$theme-%04d.png".format(t))
            keep[t]?.let { capture("Capture-$name-$it") }
            compose.mainClock.advanceTimeBy(33)
            t += 33
        }
    }
}
