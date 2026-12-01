package com.norgrove.tend.ai

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.norgrove.tend.data.Seed
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.Season
import com.norgrove.tend.data.db.TendDatabase
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.toState
import com.norgrove.tend.rules.SeasonKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A stand-in for Claude that answers with what each test gives it, and records what it was asked. */
class FakeClaude(var answer: String, var searches: Long = 0) : Claude {
    val asked = mutableListOf<AiRequest>()
    override suspend fun ask(request: AiRequest): AiReply {
        asked += request
        return AiReply(answer, inputTokens = 2000, outputTokens = 100, searches = searches)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AiJobsTest {
    private val zone = ZoneId.of("Europe/London")
    private val clock = Clock.fixed(Instant.parse("2026-12-06T17:00:00Z"), zone)
    private lateinit var repo: TendRepository
    private lateinit var key: ClaudeKey

    @Before fun setUp() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TendDatabase::class.java).allowMainThreadQueries().build()
        repo = TendRepository(db.dao(), clock)
        key = ClaudeKey(ApplicationProvider.getApplicationContext())
        runBlocking { repo.seedIfEmpty() }
    }

    private val thoughts = listOf(
        Thought(1, "Check when touch rugby restarts", Instant.EPOCH),
        Thought(2, "Look up the provisional licence form", Instant.EPOCH),
    )

    @Test fun sortingSuggestionsComeBackForKnownThoughtsOnly() = runBlocking {
        val fake = FakeClaude("""{"suggestions":[{"id":1,"choice":"day","day":"Wednesday","every_weeks":0,"why":"Before rugby"},{"id":9,"choice":"clear","day":"","every_weeks":0,"why":"?"}]}""")
        val s = AiJobs(fake, repo, key).sort(thoughts, LocalDate.of(2026, 12, 7))
        assertEquals(listOf(1L), s.map { it.id })
        assertEquals("Wednesday", s.single().day)
        val req = fake.asked.single()
        assertEquals(AiModel.HAIKU, req.model)
        assertTrue(req.schema != null)
        assertTrue(req.user.contains("Look up the provisional licence form"))
    }

    @Test fun everyCallCarriesTheContextPackAndTheLanguageGuide() = runBlocking {
        val fake = FakeClaude("""{"observation":"Lunchtime gym seems to suit you.","suggestion":"Keep Thursday light."}""")
        AiJobs(fake, repo, key).reflect(listOf("4 of 5 weekdays up on time"), "Good", "", "Up at 7:30.")
        val system = fake.asked.single().system
        assertTrue(system.contains("No streaks, no zeros, no shame"))
        assertTrue(system.contains("What Tend knows about them"))
        assertTrue(system.contains("Tuesday: office day"))
        assertEquals(AiModel.SONNET, fake.asked.single().model)
    }

    @Test fun aDraftWrappedInWordsStillReads() = runBlocking {
        val fake = FakeClaude(
            """Here's a draft. {"steps":[{"text":"Check you have a provisional licence","hint":"Wallet first, then GOV.UK.","source":"https://www.gov.uk/apply-first-provisional-driving-licence","checked":"2026-12-06"}],"obstacles":[{"label":"The extension takes over","plan":"If the extension takes over, I'll get the admin done in December."}]}""",
            searches = 4,
        )
        val d = AiJobs(fake, repo, key).draft("Learn to drive", "April", "Being able to just go.")
        assertEquals("Check you have a provisional licence", d.steps.single().text)
        assertEquals(1, d.obstacles.size)
        assertEquals(6, fake.asked.single().webSearches)
        // 2,000 in and 100 out on Sonnet, plus 4 searches: $0.004 + $0.001 + $0.04.
        assertEquals(45_000L, repo.usageNow()!!.costMicros)
    }

    @Test fun anUnclearAnswerSaysSoAndChangesNothing() = runBlocking {
        try {
            AiJobs(FakeClaude("I'm not sure."), repo, key).reflect(emptyList(), null, "", "")
            fail("should not read")
        } catch (e: AiProblem) {
            assertEquals(AiProblem.Kind.UNREADABLE, e.kind)
        }
    }

    @Test fun theMonthsLimitStopsCallsBeforeTheyHappen() = runBlocking {
        key.setLimitMicros(10_000)
        repo.addUsage(0, 0, 0, 10_000)
        val fake = FakeClaude("{}")
        try {
            AiJobs(fake, repo, key).sort(thoughts, LocalDate.of(2026, 12, 7))
            fail("should stop")
        } catch (e: AiProblem) {
            assertEquals(AiProblem.Kind.OVER_LIMIT, e.kind)
        }
        assertTrue(fake.asked.isEmpty())
    }

    @Test fun thePackHasNoLogAndNamesOnlyWhatsStored() {
        val snap = TendSnapshot(
            profile = Seed.profile(), ramp = Seed.ramp().toState(), week = Seed.week(), anchors = Seed.anchors(LocalDate.of(2026, 11, 23)), activities = emptyList(),
            seasons = listOf(Season(1, "Sabbatical", SeasonKind.TIME_OFF, LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 30), createdOn = LocalDate.of(2026, 12, 1))),
        )
        val pack = ContextPack.build(snap, emptyList(), LocalDate.of(2026, 12, 6))
        assertTrue(pack.contains("Sabbatical (time off): April 2027"))
        assertTrue(pack.contains("Tuesday: office day, up at 6:30, cycle in"))
        assertFalse(pack.contains("Notes from"))
        assertFalse(pack.contains("Gym"))
    }
}
