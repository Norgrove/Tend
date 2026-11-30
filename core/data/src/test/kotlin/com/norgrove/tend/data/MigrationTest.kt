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
}
