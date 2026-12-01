package com.norgrove.tend

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.db.TendDatabase
import com.norgrove.tend.data.health.SleepReader
import com.norgrove.tend.notify.NudgeScheduler
import com.norgrove.tend.today.RowUi
import com.norgrove.tend.today.TodayViewModel
import com.norgrove.tend.work.DayRefresher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Fast repeated taps: every tap is logged in order and the screen ends where the taps did. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class TodayViewModelTest {
    private lateinit var db: TendDatabase
    private val clock = Clock.fixed(Instant.parse("2026-12-03T09:00:00Z"), ZoneId.of("Europe/London"))

    // One main thread, as on the phone: the view model's work never runs on Room's threads.
    private val main = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "main") }
    private val mainDispatcher = main.asCoroutineDispatcher()

    @Before fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java).build()
    }

    @After fun tearDown() {
        db.close()
        Dispatchers.resetMain()
        main.shutdown()
    }

    @Test fun fastRepeatedTapsSettleCorrectly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = TendRepository(db.dao(), clock)
        repo.seedIfEmpty()
        repo.completeSetup()
        val vm = withContext(Dispatchers.Main) {
            TodayViewModel(repo, DayRefresher(context, repo, SleepReader(context), NudgeScheduler(context, repo)), clock)
        }
        val collector = launch(Dispatchers.Main) { vm.state.collect {} }
        withTimeout(5_000) { vm.state.first { it != null } }

        // Seven quick taps on Wind down, in one go on the main thread, faster than the database can answer.
        withContext(Dispatchers.Main) { repeat(7) { vm.toggle(3) } }

        withTimeout(5_000) {
            while (db.dao().allActivities().count { it.anchorId == 3L } < 7) kotlinx.coroutines.delay(10)
        }
        val log = db.dao().allActivities().filter { it.anchorId == 3L }.map { it.kind }
        assertEquals(List(7) { if (it % 2 == 0) ActivityKind.DONE else ActivityKind.UNDONE }, log)

        val done = withTimeout(5_000) {
            vm.state.first { ui -> ui?.rows?.any { it is RowUi.Anchor && it.anchorId == 3L } == true }
        }!!.rows.first { it is RowUi.Anchor && it.anchorId == 3L } as RowUi.Anchor
        assertEquals(true, done.done)
        assertFalse(vm.state.value!!.rows.isEmpty())
        collector.cancel()
    }
}
