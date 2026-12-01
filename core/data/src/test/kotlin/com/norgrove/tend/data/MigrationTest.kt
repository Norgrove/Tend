package com.norgrove.tend.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.norgrove.tend.data.db.TendDatabase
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
            assertEquals(listOf("Haircut", "Manscaping"), upkeep.map { it.name })
            assertEquals(listOf(42, 14), upkeep.map { it.everyDays })
            assertEquals(listOf(true, false), upkeep.map { it.needsBooking })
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
}
