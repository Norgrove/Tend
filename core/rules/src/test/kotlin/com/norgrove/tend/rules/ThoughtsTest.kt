package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ThoughtsTest {
    private val today = LocalDate.of(2026, 12, 6)

    private fun kept(id: Long, keptOn: LocalDate, cameBackOn: LocalDate? = null) = KeptThought(id, keptOn, cameBackOn)

    // One thing comes back

    @Test fun nothingComesBackWhenNothingIsKept() {
        assertNull(Thoughts.comesBack(emptyList(), today))
    }

    @Test fun aThoughtKeptRecentlyDoesNotComeBack() {
        assertNull(Thoughts.comesBack(listOf(kept(1, today.minusDays(30))), today))
    }

    @Test fun aThoughtKeptAWhileAgoComesBack() {
        assertEquals(1L, Thoughts.comesBack(listOf(kept(1, today.minusDays(Thoughts.MIN_AGE_DAYS.toLong()))), today))
    }

    @Test fun atMostOneEveryFourWeeks() {
        val shown = kept(1, today.minusDays(200), cameBackOn = today.minusDays(10))
        val waiting = kept(2, today.minusDays(300))
        assertNull(Thoughts.comesBack(listOf(shown, waiting), today))
        assertEquals(2L, Thoughts.comesBack(listOf(shown, waiting), today.plusDays(18)))
    }

    @Test fun theOneUnseenLongestComesFirst() {
        val a = kept(1, today.minusDays(100))
        val b = kept(2, today.minusDays(400), cameBackOn = today.minusDays(200))
        val c = kept(3, today.minusDays(150))
        assertEquals(3L, Thoughts.comesBack(listOf(a, b, c), today))
    }

    @Test fun aThoughtThatCameBackRestsForHalfAYear() {
        val once = kept(1, today.minusDays(400), cameBackOn = today.minusDays(100))
        assertNull(Thoughts.comesBack(listOf(once), today))
        assertEquals(1L, Thoughts.comesBack(listOf(once), today.plusDays(80)))
    }

    // Sharing

    @Test fun aSharedLinkKeepsItsAddressAndTitle() {
        val s = Thoughts.parseShare("https://example.com/rooflights", "Rooflights guide")
        assertEquals("https://example.com/rooflights", s.url)
        assertEquals("Rooflights guide", s.title)
        assertEquals("", s.note)
    }

    @Test fun wordsAroundALinkBecomeTheNote() {
        val s = Thoughts.parseShare("Worth a look https://example.com/a", null)
        assertEquals("https://example.com/a", s.url)
        assertNull(s.title)
        assertEquals("Worth a look", s.note)
    }

    @Test fun aTitleThatIsJustTheAddressIsDropped() {
        val s = Thoughts.parseShare("https://example.com/a", "https://example.com/a")
        assertNull(s.title)
    }

    @Test fun plainWordsStayWords() {
        val s = Thoughts.parseShare("Check when touch rugby restarts", null)
        assertNull(s.url)
        assertEquals("Check when touch rugby restarts", s.note)
    }

    @Test fun theSiteIsTheHostWithoutWww() {
        assertEquals("example.com", Thoughts.siteOf("https://www.example.com/a/b?c=1"))
        assertEquals("shop.example.co.uk", Thoughts.siteOf("http://shop.example.co.uk"))
        assertNull(Thoughts.siteOf("not a link"))
    }

    // Search

    @Test fun searchFindsEveryWordInAnyOrderIgnoringCase() {
        assertTrue(Thoughts.matches("rugby touch", "Check when touch rugby restarts"))
        assertTrue(Thoughts.matches("", "Anything"))
        assertFalse(Thoughts.matches("rugby gym", "Check when touch rugby restarts"))
        assertTrue(Thoughts.matches("rooflights", "", "Rooflights guide", "https://example.com/r"))
    }

    // Colour

    @Test fun coloursFallIntoCalmFamilies() {
        assertEquals(Swatch.GREEN, Swatch.of(0xFF4C8C3F.toInt()))
        assertEquals(Swatch.BLUE, Swatch.of(0xFF3D6FB0.toInt()))
        assertEquals(Swatch.WARM, Swatch.of(0xFFD0603A.toInt()))
        assertEquals(Swatch.WARM, Swatch.of(0xFFE8C547.toInt()))
        assertEquals(Swatch.DARK, Swatch.of(0xFF15181A.toInt()))
        assertEquals(Swatch.LIGHT, Swatch.of(0xFFF4F2EE.toInt()))
        assertEquals(Swatch.GREY, Swatch.of(0xFF8A8C8E.toInt()))
    }
}
