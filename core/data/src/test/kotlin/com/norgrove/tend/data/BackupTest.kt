package com.norgrove.tend.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.norgrove.tend.data.backup.Backup
import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.TendDatabase
import com.norgrove.tend.data.db.Via
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class BackupTest {
    private lateinit var db: TendDatabase
    private val clock = Clock.fixed(Instant.parse("2026-12-03T09:00:00Z"), ZoneId.of("Europe/London"))

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun tearDown() = db.close()

    @Test fun exportAndImportRoundTrip() = runTest {
        val repo = TendRepository(db.dao(), clock)
        repo.seedIfEmpty()
        repo.completeSetup()
        val today = LocalDate.of(2026, 12, 3)
        repo.done(1, today, smallest = true)
        repo.undone(2, today)
        repo.swap(1, today, today.plusDays(2))
        repo.woke(today, Instant.parse("2026-12-03T06:52:00Z"))
        db.dao().insertActivity(Activity(anchorId = null, kind = ActivityKind.DONE, at = clock.instant(), via = Via.APP, forDate = today, ref = "watch:7:30"))
        repo.saveThought("Check when touch rugby restarts")

        val backup = Backup(db.dao())
        val text = backup.export()
        val before = Backup.decode(text)

        // Into a fresh database, then out again: the same file.
        val other = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        Backup(other.dao()).import(text)
        val after = Backup.decode(Backup(other.dao()).export())
        other.close()

        assertEquals(before, after)
        assertEquals(5, after.anchors.size)
        assertEquals(5, after.activity.size)
        assertEquals(7, after.week.size)
        assertEquals(listOf("Check when touch rugby restarts"), after.thoughts.map { it.text })
    }

    @Test fun thoughtsCanBeEditedClearedAndRestored() = runTest {
        val repo = TendRepository(db.dao(), clock)
        repo.saveThought("Book a hiarcut")
        val id = db.dao().allThoughts().single().id
        assertEquals(true, repo.editThought(id, "Book a haircut"))
        assertEquals(false, repo.editThought(id, "  "))
        assertEquals("Book a haircut", db.dao().allThoughts().single().text)
        repo.clearThought(id)
        assertEquals(0, db.dao().waitingThoughtCount())
        assertEquals(1, db.dao().allThoughts().size) // cleared, not deleted
        repo.restoreThought(id)
        assertEquals(1, db.dao().waitingThoughtCount())
    }

    @Test fun versionOneFilesStillImport() = runTest {
        val v1 = """{"format":"tend","version":1,"profile":null,"ramp":null,"week":[],"anchors":[],"activity":[]}"""
        val e = Backup.decode(v1)
        assertEquals(emptyList<Any>(), e.thoughts)
    }

    @Test fun latestWakeWins() = runTest {
        val repo = TendRepository(db.dao(), clock)
        val today = LocalDate.of(2026, 12, 3)
        repo.woke(today, Instant.parse("2026-12-03T06:52:00Z"))
        // The same reading again isn't written twice.
        assertEquals(false, repo.woke(today, Instant.parse("2026-12-03T06:52:00Z")))
        repo.woke(today, Instant.parse("2026-12-03T07:10:00Z"))
        val wakes = repo.wakeTimes(db.dao().allActivities())
        assertEquals("07:10", wakes.getValue(today).toString())
    }

    @Test fun zipCarriesThePhotosAndJsonStillImports() = runTest {
        val repo = TendRepository(db.dao(), clock)
        val tmp = kotlin.io.path.createTempDirectory("tend").toFile()
        val photos = java.io.File(tmp, "thoughts").apply { mkdirs() }
        java.io.File(photos, "a.jpg").writeBytes(byteArrayOf(1, 2, 3))
        java.io.File(photos, "unused.jpg").writeBytes(byteArrayOf(9))
        repo.saveThought("", imagePath = "a.jpg", url = null, linkTitle = null, colour = 0xFF9FB59A.toInt())
        val backup = Backup(db.dao())
        val bytes = java.io.ByteArrayOutputStream().also { backup.exportZip(it, photos) }.toByteArray()

        val restored = java.io.File(tmp, "restored")
        db.dao().clearThoughts()
        backup.importAny(bytes, restored)
        assertEquals("a.jpg", db.dao().allThoughts().single().imagePath)
        assertEquals(listOf(1, 2, 3), java.io.File(restored, "a.jpg").readBytes().map { it.toInt() })
        assertEquals(false, java.io.File(restored, "unused.jpg").exists())

        // An older single JSON file still imports.
        backup.importAny(backup.export().toByteArray(), restored)
        assertEquals(1, db.dao().allThoughts().size)
    }
}
