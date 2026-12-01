package com.norgrove.tend.rules

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LooseEndsTest {
    private val tuesday = LocalDate.of(2026, 12, 8)
    private val end = LooseEnd(7, "Book a haircut", tuesday)

    private fun e(kind: EventKind, seq: Long) = Event(null, kind, tuesday.atTime(9, 0), tuesday, ref = LooseEnds.ref(end.id), seq = seq)

    @Test fun showsOnItsDayAndTicks() {
        assertEquals(listOf(end), LooseEnds.on(tuesday, listOf(end)))
        assertEquals(emptyList<LooseEnd>(), LooseEnds.on(tuesday.plusDays(1), listOf(end)))
        assertEquals(false, LooseEnds.isDone(end, emptyList()))
        assertEquals(true, LooseEnds.isDone(end, listOf(e(EventKind.DONE, 1))))
        assertEquals(false, LooseEnds.isDone(end, listOf(e(EventKind.DONE, 1), e(EventKind.UNDONE, 2))))
    }
}
