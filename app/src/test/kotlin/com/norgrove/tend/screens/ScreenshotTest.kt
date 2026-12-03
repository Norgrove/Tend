package com.norgrove.tend.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.robolectric.ParameterizedRobolectricTestRunner
import com.github.takahirom.roborazzi.captureRoboImage
import com.norgrove.tend.TodayFixtures
import com.norgrove.tend.data.Seed
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.TendDatabase
import com.norgrove.tend.data.health.SleepAccess
import com.norgrove.tend.data.toState
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.components.TendNavBar
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.design.components.NavItem
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.habit.HabitContent
import com.norgrove.tend.capture.CaptureLayer
import com.norgrove.tend.week.ThoughtUi
import com.norgrove.tend.week.WeekContent
import com.norgrove.tend.widget.CaptureWindow
import androidx.compose.foundation.text.input.TextFieldState
import com.norgrove.tend.habit.HabitViewModel
import com.norgrove.tend.settings.SettingsContent
import com.norgrove.tend.settings.SettingsUi
import com.norgrove.tend.setup.SetupContent
import com.norgrove.tend.today.AnchorSheetContent
import com.norgrove.tend.today.TodayActions
import com.norgrove.tend.today.TodayBuilder
import com.norgrove.tend.today.TodayContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Every phase 1 screen at 390×844 (the renders' size), in light, dark and 200% text. The
 * images land in app/screenshots, to compare by eye with screens/renders.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenshotTest(private val mode: Mode) {
    @get:Rule val compose = createComposeRule()

    enum class Mode(val suffix: String, val dark: Boolean, val fontScale: Float) {
        LIGHT("light", false, 1f),
        DARK("dark", true, 1f),
        LARGE("200", false, 2f),
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun modes() = Mode.entries.map { arrayOf<Any>(it) }
    }

    private fun setContent(content: @Composable () -> Unit) {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, mode.fontScale)) {
                TendTheme(darkTheme = mode.dark, reducedMotion = false) { content() }
            }
        }
    }

    private fun capture(name: String) = compose.onRoot().captureRoboImage("screenshots/$name-${mode.suffix}.png")

    private fun shootAll(name: String, content: @Composable () -> Unit) {
        setContent(content)
        capture(name)
    }

    private val tabs = listOf(
        NavItem("Today", TendIcons.Today, TendIcons.TodayFilled),
        NavItem("Week", TendIcons.Week, TendIcons.WeekFilled),
        NavItem("Projects", TendIcons.Projects, TendIcons.ProjectsFilled),
    )

    @Composable
    private fun Today(state: Pair<com.norgrove.tend.data.TendSnapshot, LocalDateTime>) {
        val ui = TodayBuilder.build(state.first, state.second, TodayFixtures.zone)
        TendPage {
            TodayContent(ui, TodayActions.None, androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp))
            TendNavBar(tabs, 0, {}, Modifier.align(Alignment.BottomCenter))
            CaptureLayer(open = false, draft = TextFieldState(), onOpen = {}, onClose = {}, onSave = { false }, buttonBottom = 96.dp)
        }
    }

    @Test fun main() = shootAll("Main") { Today(TodayFixtures.morning) }

    @Test fun todayEvening() = shootAll("TodayEvening") { Today(TodayFixtures.evening) }

    @Test fun comeback() = shootAll("Comeback") { Today(TodayFixtures.comeback) }

    @Test fun allDone() = shootAll("AllDone") { Today(TodayFixtures.allDoneToday) }

    @Test fun anchorSheet() = shootAll("AnchorSheet") {
        val (snap, now) = TodayFixtures.morning
        val sheet = TodayBuilder.sheet(snap, 1, now, TodayFixtures.zone)!!
        Box(Modifier.fillMaxSize()) {
            Today(TodayFixtures.morning)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(topStart = TendRadius.cornerExtraLarge, topEnd = TendRadius.cornerExtraLarge))
                    .background(Tend.surfaces.sheet)
                    .grain()
                    .padding(top = 28.dp),
            ) {
                AnchorSheetContent(sheet, {}, {}, {}, {})
            }
        }
    }

    @Test fun newHabit() {
        // A new habit, filled in as in the render.
        val vm = HabitViewModel(repo()).apply {
            show(null)
            pickPreset("finish lunch")
            action.edit { replace(0, length, "go to the gym") }
            smallest.edit { replace(0, length, "10 minutes") }
            days = Seed.anchors(TodayFixtures.thursday).first().days
        }
        shootAll("Setup") { HabitContent(vm, onBack = {}, onSave = {}) }
    }

    @Test fun firstRunSetup() {
        val week = Seed.week()
        val anchors = Seed.anchors(TodayFixtures.thursday)
        var step by mutableIntStateOf(0)
        setContent { SetupContent(step, week, anchors, SleepAccess.NOT_GRANTED, "Jake", {}, {}, {}, {}, {}, {}) }
        (0 until 5).forEach {
            step = it
            compose.waitForIdle()
            capture("FirstRun-$it")
        }
    }

    @Composable
    private fun WeekTab(ui: com.norgrove.tend.week.WeekUi) {
        TendPage {
            WeekContent(ui, androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp))
            TendNavBar(tabs, 1, {}, Modifier.align(Alignment.BottomCenter))
            CaptureLayer(open = false, draft = TextFieldState(), onOpen = {}, onClose = {}, onSave = { false }, buttonBottom = 96.dp)
        }
    }

    private val weekUi: com.norgrove.tend.week.WeekUi get() {
        val (snap, now) = TodayFixtures.week
        return com.norgrove.tend.week.WeekBuilder.build(snap, TodayFixtures.thoughts, null, now, TodayFixtures.zone)
    }

    /** Week.png: the dates, the Sennight card and your routine (thoughts sit below the fold). */
    @Test fun week() = shootAll("Week") { WeekTab(weekUi) }

    @Test fun weekSorted() = shootAll("Week-sorted") {
        val (snap, now) = TodayFixtures.week
        val done = com.norgrove.tend.data.db.CheckIn(TodayFixtures.monday, "Good", "", "Bags packed, haircut on the list. Gym Monday, Thursday and Friday. Up at 7:30.", now.atZone(TodayFixtures.zone).toInstant())
        WeekTab(com.norgrove.tend.week.WeekBuilder.build(snap, emptyList(), done, now, TodayFixtures.zone))
    }

    private val plan: com.norgrove.tend.sennight.SennightPlan get() {
        val (snap, now) = TodayFixtures.sennight
        return com.norgrove.tend.sennight.SennightPlan.build(snap, TodayFixtures.thoughts, now, TodayFixtures.zone)
    }

    private fun sennight(name: String, state: com.norgrove.tend.sennight.SennightState, note: String = "") = shootAll(name) {
        val p = plan
        val s = state.copy(days = state.days.ifEmpty { p.planned.associate { it.anchorId to it.days } }, wake = if (state.wake == java.time.LocalTime.of(8, 0)) p.wake.proposed else state.wake)
        val line = com.norgrove.tend.rules.Sennight.sorted(
            com.norgrove.tend.rules.Sennight.Choices(packedAll = true, booked = listOf("Haircut"), days = p.planned.map { it.name to (s.days[it.anchorId] ?: it.days) }, wake = s.wake),
        )
        com.norgrove.tend.sennight.SennightContent(p, s, TextFieldState(note), line, com.norgrove.tend.sennight.SennightActions())
    }

    private fun stepOf(step: com.norgrove.tend.sennight.Step) = plan.steps.indexOf(step)

    // Phase 4

    @Test fun projectsTab() = shootAll("ProjectsTab") {
        val (snap, now) = TodayFixtures.projects
        TendPage {
            com.norgrove.tend.projects.ProjectsContent(com.norgrove.tend.projects.ProjectsBuilder.tab(snap, now.toLocalDate()), androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp))
            TendNavBar(tabs, 2, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    private fun project(name: String, snap: com.norgrove.tend.data.TendSnapshot, now: LocalDateTime, waitingForm: Boolean = false) = shootAll(name) {
        val ui = com.norgrove.tend.projects.ProjectsBuilder.project(snap, 1, now.toLocalDate())!!
        com.norgrove.tend.projects.ProjectContent(ui, TextFieldState(), TextFieldState(), now.toLocalDate(), com.norgrove.tend.projects.ProjectActions(), startWaiting = waitingForm)
    }

    @Test fun project0() = TodayFixtures.projects.let { (s, n) -> project("Project-0", s, n) }

    @Test fun project1() = TodayFixtures.projects.let { (s, n) -> project("Project-1", s.copy(steps = TodayFixtures.driveLater), n.plusDays(2)) }

    @Test fun projectWaiting() = TodayFixtures.projects.let { (s, n) ->
        val waiting = TodayFixtures.drive.copy(
            state = com.norgrove.tend.rules.ProjectState.WAITING, waitingOn = "Your provisional licence",
            waitingSince = java.time.LocalDate.of(2026, 12, 3), nudgeOn = java.time.LocalDate.of(2026, 12, 17),
        )
        project("ProjectWaiting", s.copy(projects = listOf(waiting), steps = TodayFixtures.driveLater.take(1)), n)
    }

    private fun setupStep(shot: String, step: Int) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java).build()
        val clock = Clock.fixed(TodayFixtures.thursday.atTime(9, 0).atZone(TodayFixtures.zone).toInstant(), TodayFixtures.zone)
        val vm = com.norgrove.tend.projects.ProjectSetupViewModel(TendRepository(db.dao(), clock)).apply {
            use(TodayFixtures.projects.first)
            this.step = step
            name.edit { replace(0, length, "Learn to drive") }
            why.edit { replace(0, length, "Being able to just go.") }
            firstStep.edit { replace(0, length, "Check you have a provisional licence") }
            whenIndex = 2
            pickObstacle(0)
        }
        shootAll(shot) { com.norgrove.tend.projects.ProjectSetupContent(vm, {}, {}, {}) }
    }

    @Test fun projectSetup0() = setupStep("ProjectSetup-0", 0)
    @Test fun projectSetup1() = setupStep("ProjectSetup-1", 1)
    @Test fun projectSetup2() = setupStep("ProjectSetup-2", 2)
    @Test fun projectSetup3() = setupStep("ProjectSetup-3", 3)
    @Test fun projectSetup5() = setupStep("ProjectSetup-4", 5)

    // Phase 5: Claude, with its answers stubbed (nothing here touches the network).

    @Test fun claudeSettings() = shootAll("Claude") {
        com.norgrove.tend.claude.ClaudeContent(
            com.norgrove.tend.claude.ClaudeUi(
                on = true, hasKey = true, limit = 2_000_000L, spent = 120_000L,
                notes = listOf(1L to "Husband is a light sleeper: alarms on the watch only"),
                pack = "",
            ),
            keyField = TextFieldState(), noteField = TextFieldState(), onBack = {},
        )
    }

    @Test fun claudeSettingsNoKey() = shootAll("Claude-nokey") {
        com.norgrove.tend.claude.ClaudeContent(
            com.norgrove.tend.claude.ClaudeUi(on = false, hasKey = false, limit = 2_000_000L, spent = 0L, notes = emptyList(), pack = ""),
            keyField = TextFieldState(), noteField = TextFieldState(), onBack = {},
        )
    }

    @Test fun sennightSortingWithClaude() = shootAll("Sennight-sorting-claude") {
        val p = plan
        val s = com.norgrove.tend.sennight.SennightState(
            step = p.steps.indexOf(com.norgrove.tend.sennight.Step.UPKEEP), sorting = true, days = p.planned.associate { it.anchorId to it.days }, wake = p.wake.proposed,
            suggestions = mapOf(
                2L to com.norgrove.tend.ai.SortSuggestion(2, "day", "Wednesday", 0, "Before Wednesday's game"),
                1L to com.norgrove.tend.ai.SortSuggestion(1, "project", "", 0, "Part of learning to drive"),
            ),
        )
        com.norgrove.tend.sennight.SennightContent(p, s, TextFieldState(), "", com.norgrove.tend.sennight.SennightActions(claudeOn = true))
    }

    @Test fun sennightReflection() = shootAll("Sennight-7-claude") {
        val p = plan
        val s = com.norgrove.tend.sennight.SennightState(
            step = p.steps.indexOf(com.norgrove.tend.sennight.Step.SORTED), days = p.planned.associate { it.anchorId to it.days }, wake = p.wake.proposed,
            reflection = com.norgrove.tend.ai.Reflection("Lunchtime gym seems to fit your days well.", "Maybe keep Wednesday evening light, as it was last week."),
        )
        com.norgrove.tend.sennight.SennightContent(p, s, TextFieldState(), "Up at 7:30.", com.norgrove.tend.sennight.SennightActions(claudeOn = true))
    }

    @Test fun projectSourceAndRecheck() = TodayFixtures.projects.let { (snap, now) ->
        val sourced = TodayFixtures.driveSteps.map { it.copy(source = "https://www.gov.uk/apply-first-provisional-driving-licence", checkedOn = now.toLocalDate().minusDays(40)) }
        shootAll("Project-source") {
            val ui = com.norgrove.tend.projects.ProjectsBuilder.project(snap.copy(steps = sourced), 1, now.toLocalDate())!!
            com.norgrove.tend.projects.ProjectContent(ui, TextFieldState(), TextFieldState(), now.toLocalDate(), com.norgrove.tend.projects.ProjectActions(), recheck = com.norgrove.tend.projects.RecheckUi(claudeOn = true))
        }
    }

    @Test fun projectDraftReview() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java).build()
        val clock = Clock.fixed(TodayFixtures.thursday.atTime(9, 0).atZone(TodayFixtures.zone).toInstant(), TodayFixtures.zone)
        val vm = com.norgrove.tend.projects.ProjectSetupViewModel(TendRepository(db.dao(), clock)).apply {
            use(TodayFixtures.projects.first)
            step = 4
            name.edit { replace(0, length, "Learn to drive") }
            draft = com.norgrove.tend.ai.ProjectDraft(
                steps = listOf(
                    com.norgrove.tend.ai.DraftStep("Check you have a provisional licence", "Wallet first, then GOV.UK.", "https://www.gov.uk/apply-first-provisional-driving-licence", "2026-12-03"),
                    com.norgrove.tend.ai.DraftStep("Book your theory test", "About three weeks out works well.", "https://www.gov.uk/book-theory-test", "2026-12-03"),
                    com.norgrove.tend.ai.DraftStep("Try 10 theory practice questions", "Ten minutes still counts."),
                ),
            )
            keptSteps = setOf(0, 1)
        }
        shootAll("ProjectSetup-draft") { com.norgrove.tend.projects.ProjectSetupContent(vm, {}, {}, {}) }
    }

    @Test fun sennightProjects() = sennightWith("Sennight-5", com.norgrove.tend.sennight.Step.PROJECTS)

    @Test fun sennightAhead() = sennightWith("Sennight-ahead", com.norgrove.tend.sennight.Step.AHEAD)

    private fun sennightWith(name: String, step: com.norgrove.tend.sennight.Step) = shootAll(name) {
        val (snap, now) = TodayFixtures.sennight
        val withProjects = snap.copy(
            seasons = TodayFixtures.seasons.map { if (it.id == 1L) it.copy(confirmed = false) else it },
            projects = listOf(TodayFixtures.drive), steps = TodayFixtures.driveSteps,
        )
        val p = com.norgrove.tend.sennight.SennightPlan.build(withProjects, TodayFixtures.thoughts, now, TodayFixtures.zone)
        val s = com.norgrove.tend.sennight.SennightState(step = p.steps.indexOf(step), days = p.planned.associate { it.anchorId to it.days }, wake = p.wake.proposed)
        com.norgrove.tend.sennight.SennightContent(p, s, TextFieldState(), "", com.norgrove.tend.sennight.SennightActions())
    }

    @Test fun sennight0() = sennight("Sennight-0", com.norgrove.tend.sennight.SennightState(step = 0))
    @Test fun sennight1() = sennight("Sennight-1", com.norgrove.tend.sennight.SennightState(step = 1))
    @Test fun sennight2() = sennight("Sennight-2", com.norgrove.tend.sennight.SennightState(step = 2))
    @Test fun sennight3() = sennight("Sennight-3", com.norgrove.tend.sennight.SennightState(step = stepOf(com.norgrove.tend.sennight.Step.PACK)))
    @Test fun sennight4() = sennight("Sennight-4", com.norgrove.tend.sennight.SennightState(step = stepOf(com.norgrove.tend.sennight.Step.UPKEEP)))
    @Test fun sennightSorting() = sennight("Sennight-sorting", com.norgrove.tend.sennight.SennightState(step = stepOf(com.norgrove.tend.sennight.Step.UPKEEP), sorting = true, choosingFor = 2, choosing = "day"))
    @Test fun sennight6() = sennight("Sennight-6", com.norgrove.tend.sennight.SennightState(step = stepOf(com.norgrove.tend.sennight.Step.NEXT_WEEK)))
    @Test fun sennight7() = sennight("Sennight-7", com.norgrove.tend.sennight.SennightState(step = stepOf(com.norgrove.tend.sennight.Step.SORTED)))

    @Test fun editThought() = shootAll("EditThought") {
        TendPage {
            WeekContent(
                com.norgrove.tend.week.WeekUi(
                    range = "30 November to 6 December",
                    thoughts = listOf(
                        ThoughtUi(3, "Check when touch rugby restarts", "Today, 9:02"),
                        ThoughtUi(2, "Book a haircut", "Yesterday"),
                    ),
                ),
                androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp),
            )
            TendNavBar(tabs, 1, {}, Modifier.align(Alignment.BottomCenter))
            CaptureLayer(
                open = false, draft = TextFieldState(), onOpen = {}, onClose = {}, onSave = { false }, buttonBottom = 96.dp,
                editing = true, edit = TextFieldState("Book a haircut"),
            )
        }
    }

    @Test fun captureWindow() = shootAll("CaptureWindow") {
        Box(Modifier.fillMaxSize().background(Color(0xFF515E4D))) {
            CaptureWindow(onSave = { true }, onClose = {}, draft = TextFieldState("Book a haircut"))
        }
    }

    @Test fun settings() = shootAll("Settings") {
        val ui = SettingsUi(Seed.week(), Seed.ramp().toState(), Seed.anchors(TodayFixtures.thursday), nudgesOn = true)
        SettingsContent(ui, SleepAccess.GRANTED, true, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }

    private fun repo(): TendRepository {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java).build()
        return TendRepository(db.dao(), Clock.system(ZoneId.of("Europe/London")))
    }


    // Phase 6: visual thoughts. Photos show as their colour here: there are no photo files in tests.

    private val kept: List<com.norgrove.tend.data.db.Thought> get() {
        val at = java.time.Instant.parse("2026-12-01T09:00:00Z")
        val on = java.time.LocalDate.of(2026, 12, 1)
        fun t(id: Long, text: String, image: String? = null, colour: Long? = null, url: String? = null, title: String? = null) =
            com.norgrove.tend.data.db.Thought(id = id, text = text, created = at, turnedInto = "kept", imagePath = image, colour = colour?.toInt(), url = url, linkTitle = title, keptOn = on, projectId = if (id == 1L) 1L else null)
        return listOf(
            t(1, "", image = "a.jpg", colour = 0xFFA9BEA3),
            t(2, "Check when touch rugby restarts"),
            t(3, "", url = "https://example.com/page", title = "A shared page"),
            t(4, "", image = "b.jpg", colour = 0xFF9FB0B8),
            t(5, "", image = "c.jpg", colour = 0xFFD8CBB6),
        )
    }

    /** Week after Sennight, with nothing waiting: the newest thoughts as a row into the gallery. */
    @Test fun weekWithThoughts() = shootAll("Week-thoughts") {
        val (snap, now) = TodayFixtures.week
        val done = com.norgrove.tend.data.db.CheckIn(TodayFixtures.monday, "Good", "", "Bags packed, haircut on the list. Gym Monday, Thursday and Friday. Up at 7:30.", now.atZone(TodayFixtures.zone).toInstant())
        val ui = com.norgrove.tend.week.WeekBuilder.build(snap, emptyList(), done, now, TodayFixtures.zone).copy(gallery = kept.take(3))
        WeekTab(ui.copy(routine = ui.routine.take(2)))
    }

    @Test fun projectsTabWithThoughts() = shootAll("ProjectsTab-thoughts") {
        val (snap, now) = TodayFixtures.projects
        TendPage {
            com.norgrove.tend.projects.ProjectsContent(
                com.norgrove.tend.projects.ProjectsBuilder.tab(snap, now.toLocalDate()),
                androidx.compose.foundation.layout.PaddingValues(bottom = 80.dp),
                thoughts = kept.take(3),
            )
            TendNavBar(tabs, 2, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    private fun thoughtsUi() = kept.let { k ->
        com.norgrove.tend.thoughts.ThoughtsUi(
            all = k,
            visible = k,
            swatches = k.mapNotNull { it.colour?.let(com.norgrove.tend.rules.Swatch::of) }.distinct().sortedBy { it.ordinal },
            projects = listOf(1L to "Learn to drive"),
            projectNames = mapOf(1L to "Learn to drive"),
        )
    }

    @Test fun thoughtsGrid() = shootAll("Thoughts") {
        com.norgrove.tend.thoughts.ThoughtsContent(thoughtsUi(), openId = 0L, onBack = {})
    }

    @Test fun thoughtOpen() = shootAll("ThoughtOpen") {
        com.norgrove.tend.thoughts.ThoughtsContent(thoughtsUi(), openId = 1L, onBack = {})
    }

    @Test fun sennightComesBack() = shootAll("Sennight-comes-back") {
        val (snap, now) = TodayFixtures.sennight
        val p = com.norgrove.tend.sennight.SennightPlan.build(snap, TodayFixtures.thoughts, now, TodayFixtures.zone, comingBack = kept[1])
        val s = com.norgrove.tend.sennight.SennightState(step = p.steps.indexOf(com.norgrove.tend.sennight.Step.COMES_BACK), wake = p.wake.proposed)
        com.norgrove.tend.sennight.SennightContent(p, s, TextFieldState(), "", com.norgrove.tend.sennight.SennightActions())
    }
}
