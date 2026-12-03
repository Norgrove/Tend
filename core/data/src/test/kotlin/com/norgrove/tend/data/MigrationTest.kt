package com.norgrove.tend.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.norgrove.tend.data.db.TendDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Phase 1 data survives the move to version 2, and thoughts can be saved afterwards. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), TendDatabase::class.java)

    @Test fun oneToTwoKeepsEverything() {
        helper.createDatabase(name, 1).use { db ->
            db.execSQL("INSERT INTO Profile (id, name, startedOn, nudgesOn) VALUES (0, 'Jake', '2026-11-29', 1)")
            db.execSQL("INSERT INTO Anchor (id, name, cue, cueTime, days, smallest, pausedUntil, sortOrder, action, createdOn) VALUES (1, 'Gym', 'finish lunch', '12:30', '1,4,5', '10 minutes', NULL, 0, 'go to the gym', '2026-11-29')")
            db.execSQL("INSERT INTO Activity (id, anchorId, kind, at, via, smallest, forDate, swapTo, ref) VALUES (1, 1, 'DONE', 1764763200000, 'APP', 0, '2026-12-03', NULL, NULL)")
        }
        helper.runMigrationsAndValidate(name, 2, true, TendDatabase.MIGRATION_1_2).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val dao = db.dao()
            assertEquals("Jake", dao.profileNow()!!.name)
            assertEquals("Gym", dao.anchorsNow().single().name)
            assertEquals(1, dao.allActivities().size)
            val repo = TendRepository(dao, java.time.Clock.systemUTC())
            assertTrue(repo.saveThought("Check when touch rugby restarts"))
            assertEquals(false, repo.saveThought("   "))
            assertEquals(1, dao.waitingThoughtCount())
        }
        db.close()
    }

    @Test fun twoToThreeKeepsEverythingAndAddsUpkeep() {
        helper.createDatabase(name, 2).use { db ->
            db.execSQL("INSERT INTO Profile (id, name, startedOn, nudgesOn) VALUES (0, 'Jake', '2026-11-29', 1)")
            db.execSQL("INSERT INTO Anchor (id, name, cue, cueTime, days, smallest, pausedUntil, sortOrder, action, createdOn) VALUES (1, 'Gym', 'finish lunch', '12:30', '1,4,5', '10 minutes', NULL, 0, 'go to the gym', '2026-11-29')")
            db.execSQL("INSERT INTO Thought (id, text, created, turnedInto) VALUES (1, 'Check when touch rugby restarts', 1764763200000, NULL)")
        }
        helper.runMigrationsAndValidate(name, 3, true, TendDatabase.MIGRATION_2_3).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val dao = db.dao()
            assertEquals("Gym", dao.anchorsNow().single().name)
            assertEquals(1, dao.waitingThoughtCount())
            val upkeep = dao.allUpkeep()
            assertEquals(listOf("Haircut"), upkeep.map { it.name })
            assertEquals(listOf(42), upkeep.map { it.everyDays })
            assertEquals(listOf(true), upkeep.map { it.needsBooking })
            assertTrue(upkeep.all { it.lastDone == null })

            // A thought given a day becomes a loose end, and Sennight's choices are kept.
            val repo = TendRepository(dao, java.time.Clock.systemUTC())
            val thought = dao.waitingThoughtsNow().single()
            repo.giveThoughtADay(thought, java.time.LocalDate.of(2026, 12, 8))
            assertEquals(0, dao.waitingThoughtCount())
            assertEquals("Check when touch rugby restarts", dao.allLooseEnds().single().text)
            repo.finishSennight(
                java.time.LocalDate.of(2026, 11, 30), "Good", "Lunchtime gym worked.", "Up at 7:30.",
                mapOf(1L to setOf(java.time.DayOfWeek.TUESDAY)), java.time.LocalTime.of(7, 30),
            )
            assertEquals("Good", dao.allCheckIns().single().feel)
            assertEquals(java.time.LocalDate.of(2026, 12, 7), dao.allAnchorWeeks().single().weekStart)
            assertEquals(java.time.LocalTime.of(7, 30), dao.rampNow()!!.homeTarget)
            assertEquals(java.time.LocalDate.of(2026, 12, 6), dao.rampNow()!!.lastEvaluated)
        }
        db.close()
    }

    @Test fun threeToFourKeepsEverythingAndAddsProjects() {
        helper.createDatabase(name, 3).use { db ->
            db.execSQL("INSERT INTO Profile (id, name, startedOn, nudgesOn) VALUES (0, 'Jake', '2026-11-29', 1)")
            db.execSQL("INSERT INTO UpkeepItem (id, name, everyDays, lastDone, needsBooking, sortOrder, createdOn, retiredOn) VALUES (1, 'Haircut', 42, NULL, 1, 0, '2026-12-01', NULL)")
            db.execSQL("INSERT INTO CheckIn (weekStart, feel, note, summary, finishedAt) VALUES ('2026-11-30', 'Good', '', 'Up at 7:30.', 0)")
        }
        helper.runMigrationsAndValidate(name, 4, true, TendDatabase.MIGRATION_3_4).close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val dao = db.dao()
            assertEquals("Haircut", dao.allUpkeep().single().name)
            assertEquals(1, dao.allCheckIns().size)
            assertTrue(dao.projectsNow().isEmpty() && dao.seasonsNow().isEmpty())
            val repo = TendRepository(dao, java.time.Clock.systemUTC())
            val season = repo.saveSeason(com.norgrove.tend.data.db.Season(name = "Sabbatical", kind = com.norgrove.tend.rules.SeasonKind.TIME_OFF, start = java.time.LocalDate.of(2027, 4, 1), end = java.time.LocalDate.of(2027, 4, 30), createdOn = java.time.LocalDate.of(2026, 12, 3)))
            val id = repo.saveProject(
                com.norgrove.tend.data.db.Project(
                    name = "Learn to drive", why = "Being able to just go.", state = com.norgrove.tend.rules.ProjectState.ACTIVE,
                    targetDate = null, seasonId = season, obstacle = "The extension takes over", ifHard = "I'll get the admin done in December.",
                    createdOn = java.time.LocalDate.of(2026, 12, 3), changedOn = java.time.LocalDate.of(2026, 12, 3),
                ),
            )
            repo.addStep(id, "Check you have a provisional licence")
            repo.addStep(id, "Book your theory test")
            assertEquals(listOf(0, 1), dao.stepsNow().map { it.sortOrder })
            assertEquals(season, dao.projectsNow().single().seasonId)
        }
        db.close()
    }

    @Test fun fourToFivePutsManscapingAway() {
        helper.createDatabase(name, 4).use { db ->
            db.execSQL("INSERT INTO UpkeepItem (id, name, everyDays, lastDone, needsBooking, sortOrder, createdOn, retiredOn) VALUES (1, 'Haircut', 42, NULL, 1, 0, '2026-12-01', NULL)")
            db.execSQL("INSERT INTO UpkeepItem (id, name, everyDays, lastDone, needsBooking, sortOrder, createdOn, retiredOn) VALUES (2, 'Manscaping', 14, NULL, 0, 1, '2026-12-01', NULL)")
        }
        helper.runMigrationsAndValidate(name, 5, true, TendDatabase.MIGRATION_4_5).close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val all = db.dao().allUpkeep()
            assertEquals(2, all.size)
            assertEquals(listOf("Haircut"), db.dao().upkeep().first().map { it.name })
        }
        db.close()
    }

    @Test fun fiveToSixAddsNotesAndStepSources() {
        helper.createDatabase(name, 5).use { db ->
            db.execSQL("INSERT INTO Project (id, name, why, state, targetDate, seasonId, obstacle, ifHard, waitingOn, waitingSince, nudgeOn, createdOn, changedOn, sortOrder) VALUES (1, 'Learn to drive', '', 'ACTIVE', NULL, NULL, '', '', NULL, NULL, NULL, '2026-12-01', '2026-12-01', 0)")
            db.execSQL("INSERT INTO Step (id, projectId, sortOrder, text, hint, doneOn, plannedOn, createdOn) VALUES (1, 1, 0, 'Check you have a provisional licence', '', NULL, NULL, '2026-12-01')")
        }
        helper.runMigrationsAndValidate(name, 6, true, TendDatabase.MIGRATION_5_6).close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val step = db.dao().stepsNow().single()
            assertEquals("", step.source)
            val repo = TendRepository(db.dao(), java.time.Clock.systemUTC())
            repo.addNote("Husband is a light sleeper: alarms on the watch only")
            repo.addUsage(1000, 200, 1, 12_000)
            repo.addUsage(500, 100, 0, 3_000)
            assertEquals(1, db.dao().notesNow().size)
            assertEquals(15_000L, repo.usageNow()!!.costMicros)
        }
        db.close()
    }

    @Test fun sixToSevenPutsEveryThoughtInTheGallery() {
        helper.createDatabase(name, 6).use { db ->
            db.execSQL("INSERT INTO Thought (id, text, created, turnedInto) VALUES (1, 'Check when touch rugby restarts', 1764763200000, NULL)")
        }
        helper.runMigrationsAndValidate(name, 7, true, TendDatabase.MIGRATION_6_7).close()
        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java, name)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val dao = db.dao()
            val thought = dao.waitingThoughtsNow().single()
            assertEquals(null, thought.imagePath)
            val repo = TendRepository(dao, java.time.Clock.systemUTC())
            // A waiting thought is in the gallery straight away.
            assertEquals(1, repo.galleryThoughts().first().size)
            // Sorted into a project, it stays in the gallery, tagged to that project.
            repo.thoughtToProject(thought)
            val tagged = dao.thoughtNow(thought.id)!!
            assertEquals("project", tagged.turnedInto)
            assertEquals(listOf(thought.id), repo.galleryThoughtsFor(tagged.projectId!!).first().map { it.id })
            // Let go, it leaves; Undo puts it back as it was.
            repo.letThoughtGo(thought.id)
            assertEquals(0, repo.galleryThoughts().first().size)
            repo.restoreThoughtTo(thought.id, "project")
            assertEquals(1, repo.galleryThoughts().first().size)
            // Left unsorted at the end of Sennight, it stops waiting and stays in the gallery.
            repo.saveThought("Bowie needs a Christmas present")
            val waiting = dao.waitingThoughtsNow().single()
            repo.leaveInGallery(listOf(waiting.id))
            assertEquals(0, dao.waitingThoughtCount())
            assertEquals(2, repo.galleryThoughts().first().size)
            assertEquals(listOf(waiting.id), dao.keptThoughtsNow().map { it.id })
            // A photo or a link is enough on its own; nothing at all saves nothing.
            assertTrue(repo.saveThought("", imagePath = "a.jpg", url = null, linkTitle = null, colour = null))
            assertTrue(repo.saveThought("", imagePath = null, url = "https://example.com", linkTitle = "  ", colour = null))
            assertEquals(false, repo.saveThought(" ", imagePath = null, url = null, linkTitle = null, colour = null))
            assertEquals(null, dao.waitingThoughtsNow().last().linkTitle)
        }
        db.close()
    }
}
