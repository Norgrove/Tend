package com.norgrove.tend.today

import androidx.compose.runtime.Immutable
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.ActivityKind
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.data.toWeek
import com.norgrove.tend.rules.LooseEnds
import com.norgrove.tend.rules.Refs
import com.norgrove.tend.rules.Upkeep
import com.norgrove.tend.design.components.WeekDiscUi
import com.norgrove.tend.rules.AnchorSpec
import com.norgrove.tend.rules.AnchorStatus
import com.norgrove.tend.rules.Comeback
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Event
import com.norgrove.tend.rules.EventKind
import com.norgrove.tend.rules.NextUp
import com.norgrove.tend.rules.Schedule
import com.norgrove.tend.rules.ScheduledAnchor
import com.norgrove.tend.rules.WakeRamp
import com.norgrove.tend.rules.WeekStrip
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Immutable
data class TodayUi(
    val date: LocalDate,
    val dateLine: String,
    val greeting: Copy.Greeting,
    val name: String,
    val week: List<WeekDiscUi>,
    val weekDescription: String,
    val comeback: Boolean,
    val hero: HeroUi?,
    val rows: List<RowUi>,
    /** Every countable anchor today is done: the day's disc is filled. */
    val dayFilled: Boolean,
)

@Immutable
sealed interface HeroUi {
    val key: String

    data class Anchor(
        val anchorId: Long,
        val label: String,
        val title: String,
        val line: String,
        /** "10 min version", or "Swap day" when the smallest version isn't timed. */
        val secondary: String,
        val secondaryIsSmallest: Boolean,
        val smallestChosen: Boolean,
    ) : HeroUi {
        override val key get() = "anchor-$anchorId"
    }

    data object AllDone : HeroUi {
        override val key get() = "all-done"
    }
}

@Immutable
sealed interface RowUi {
    val key: String

    data class Wake(val detail: String) : RowUi {
        override val key get() = "wake"
    }

    data class Watch(val ref: String, val title: String, val detail: String, val done: Boolean) : RowUi {
        override val key get() = "watch"
    }

    /** A loose end given today in Sennight, or upkeep that's due: ticked like an anchor, by its ref. */
    data class Thing(val ref: String, val title: String, val detail: String, val done: Boolean) : RowUi {
        override val key get() = ref
    }

    data class Anchor(
        val anchorId: Long,
        val title: String,
        val detail: String,
        val done: Boolean,
        val resting: Resting?,
        val spokenName: String,
    ) : RowUi {
        override val key get() = "anchor-$anchorId"
    }
}

enum class Resting { REST_DAY, MOVED }

/** Everything the options sheet needs about one anchor. */
@Immutable
data class SheetUi(
    val anchorId: Long,
    val title: String,
    val subtitle: String,
    val smallestTitle: String,
    val smallestSubtitle: String,
    val cueLabel: String,
    val swapOptions: List<SwapOption>,
    val currentSwap: LocalDate?,
)

@Immutable
data class SwapOption(val label: String, val to: LocalDate)

/** Turns the database and the clock into what Today shows. Pure: tested and screenshotted directly. */
object TodayBuilder {
    fun events(snap: TendSnapshot, zone: ZoneId): List<Event> = snap.activities.map { it.toEvent(zone) }

    fun build(
        snap: TendSnapshot,
        now: LocalDateTime,
        zone: ZoneId,
        smallestChosen: Set<Long> = emptySet(),
        optimistic: Map<Long, Boolean> = emptyMap(),
    ): TodayUi {
        val today = now.toLocalDate()
        val anchors = snap.anchorSpecsOn(today)
        val events = applyOptimistic(events(snap, zone), optimistic, today, now)
        val day = Schedule.on(today, anchors, events)
        val started = snap.profile?.startedOn ?: today
        val comeback = Comeback.isComebackDay(today, anchors, events, started)
        val discs = WeekStrip.week(today, anchors, events, started, comeback)
        val pattern = snap.pattern()

        val next = NextUp.pick(day, now)
        val heroId = (next as? NextUp.Anchor)?.item?.anchor?.id
        val hero = when (next) {
            is NextUp.Anchor -> heroFor(next, smallestChosen, busy = com.norgrove.tend.rules.Seasons.isBusy(today, snap.seasonSpecs()))
            NextUp.AllDone -> HeroUi.AllDone
            NextUp.Empty -> null
        }

        val rows = buildList {
            wakeRow(snap, today, zone, pattern)?.let(::add)
            watchRow(snap, today, events)?.let(::add)
            day.filter { it.anchor.id != heroId }.forEach { add(anchorRow(it, today)) }
            addAll(thingRows(snap, today, events))
        }

        return TodayUi(
            date = today,
            dateLine = Copy.date(today),
            greeting = Copy.greeting(now.toLocalTime()),
            name = snap.profile?.name ?: "",
            week = discs.map { WeekDiscUi(letter(it.date.dayOfWeek), it.filled, it.isToday, it.heart, if (it.isToday) progress(day) else 0f) },
            weekDescription = weekDescription(discs),
            comeback = comeback,
            hero = hero,
            rows = rows,
            dayFilled = WeekStrip.isFilled(today, anchors, events),
        )
    }

    /** How much of today's countable anchors are done, for the arc on today's disc. */
    private fun progress(day: List<ScheduledAnchor>): Float {
        val countable = Schedule.countable(day)
        return if (countable.isEmpty()) 0f else countable.count { it.isDone }.toFloat() / countable.size
    }

    /** Taps show at once; the write catches up a moment later. */
    private fun applyOptimistic(events: List<Event>, optimistic: Map<Long, Boolean>, today: LocalDate, now: LocalDateTime): List<Event> {
        if (optimistic.isEmpty()) return events
        val maxSeq = (events.maxOfOrNull { it.seq } ?: 0) + 1
        return events + optimistic.entries.mapIndexed { i, (id, done) ->
            Event(id, if (done) EventKind.DONE else EventKind.UNDONE, now.plusNanos(1), today, seq = maxSeq + i)
        }
    }

    /** In a busy season the smallest version comes first; the button then offers the full one back. */
    private fun heroFor(next: NextUp.Anchor, chosen: Set<Long>, busy: Boolean = false): HeroUi.Anchor {
        val a = next.item.anchor
        val smallestButton = Copy.smallestButton(a)
        val isChosen = ((a.id in chosen) != busy) && smallestButton != null
        return HeroUi.Anchor(
            anchorId = a.id,
            label = next.label,
            title = a.name,
            line = if (isChosen) Copy.smallestChosen(a) else Copy.heroLine(a),
            secondary = smallestButton ?: Copy.SWAP_DAY,
            secondaryIsSmallest = smallestButton != null,
            smallestChosen = isChosen,
        )
    }

    private fun wakeRow(snap: TendSnapshot, today: LocalDate, zone: ZoneId, pattern: com.norgrove.tend.rules.WeekPattern): RowUi.Wake? {
        val woke = snap.activities.filter { it.kind == ActivityKind.WOKE && it.forDate == today }.maxByOrNull { it.id } ?: return null
        val t = woke.at.atZone(zone).toLocalTime()
        val good = WakeRamp.isGoodMorning(today, t, pattern, snap.ramp)
        return RowUi.Wake(Copy.wakeLine(today, t, good))
    }

    private fun watchRow(snap: TendSnapshot, today: LocalDate, events: List<Event>): RowUi.Watch? {
        val target = WakeRamp.watchReminder(snap.ramp, today) ?: return null
        val ref = WakeRamp.watchRef(target)
        val latest = events.filter { it.ref == ref }.maxWithOrNull(compareBy({ it.at }, { it.seq }))
        val done = latest?.kind == EventKind.DONE
        // Once ticked, it stays for that day and then goes.
        if (done && latest.forDate != today) return null
        return RowUi.Watch(ref, Copy.watchLine(target), "Four good mornings out of five", done)
    }

    /**
     * Today's loose ends from Sennight, then upkeep that's due and done by hand (booked upkeep
     * arrives as a loose end on its day instead). Once ticked, a row stays for the day.
     */
    private fun thingRows(snap: TendSnapshot, today: LocalDate, events: List<Event>): List<RowUi.Thing> = buildList {
        // Project steps given today in Sennight, done or not, with the project as their detail.
        snap.steps.filter { it.plannedOn == today && (it.doneOn == null || it.doneOn == today) }.forEach { st ->
            val project = snap.projects.firstOrNull { it.id == st.projectId } ?: return@forEach
            add(RowUi.Thing(com.norgrove.tend.rules.Projects.ref(st.id), st.text, project.name, st.doneOn != null))
        }
        val ends = LooseEnds.on(today, snap.looseEnds.map { it.toSpec() })
        val upkeep = snap.upkeep.map { it.toSpec() }
        ends.forEach { e ->
            val detail = e.upkeepId?.let { id -> upkeep.firstOrNull { it.id == id }?.let { Upkeep.interval(it.everyDays) } } ?: "Planned in Sennight"
            add(RowUi.Thing(LooseEnds.ref(e.id), e.text, detail, LooseEnds.isDone(e, events)))
        }
        val booked = snap.looseEnds.filter { !it.date.isBefore(today) }.mapNotNull { it.upkeepId }.toSet()
        upkeep.filter { !it.needsBooking && it.id !in booked }.forEach { u ->
            val ref = Upkeep.ref(u.id)
            val doneToday = today in Refs.doneDates(ref, events)
            val withoutToday = events.filterNot { it.ref == ref && it.forDate == today }
            if (doneToday || !Upkeep.dueOn(u, withoutToday).isAfter(today)) {
                add(RowUi.Thing(ref, u.name, Upkeep.interval(u.everyDays), doneToday))
            }
        }
    }

    private fun anchorRow(item: ScheduledAnchor, today: LocalDate): RowUi.Anchor {
        val a = item.anchor
        return when (val s = item.status) {
            is AnchorStatus.Done -> {
                val detail = Copy.doneDetail(a, s.at.toLocalTime(), s.smallest)
                RowUi.Anchor(a.id, a.name, detail, done = true, resting = null, spokenName = "${a.name}, $detail")
            }
            AnchorStatus.Rested ->
                RowUi.Anchor(a.id, a.name, "Rest day", done = false, resting = Resting.REST_DAY, spokenName = a.name)
            is AnchorStatus.SwappedAway -> {
                val line = Copy.swappedLine(s.to, today)
                RowUi.Anchor(a.id, a.name, line, done = false, resting = Resting.MOVED, spokenName = a.name)
            }
            AnchorStatus.ToDo -> {
                val detail = Copy.rowCue(a, item.tonight)
                RowUi.Anchor(a.id, a.name, detail, done = false, resting = null, spokenName = "${a.name}, $detail")
            }
        }
    }

    fun sheet(snap: TendSnapshot, anchorId: Long, now: LocalDateTime, zone: ZoneId): SheetUi? {
        val anchor = snap.anchorSpecs().firstOrNull { it.id == anchorId } ?: return null
        val today = now.toLocalDate()
        val events = events(snap, zone)
        val current = (Schedule.statusOf(anchor, today, events) as? AnchorStatus.SwappedAway)?.to
        return SheetUi(
            anchorId = anchor.id,
            title = anchor.name,
            subtitle = Copy.sheetSubtitle(anchor),
            smallestTitle = Copy.smallestTitle(anchor),
            smallestSubtitle = Copy.smallestSubtitle(anchor),
            cueLabel = com.norgrove.tend.rules.Cues.label(anchor.cue),
            swapOptions = swapOptions(anchor, now),
            currentSwap = current,
        )
    }

    /** Tonight (if it isn't already an evening thing), the next free day, and Sunday. */
    fun swapOptions(a: AnchorSpec, now: LocalDateTime): List<SwapOption> {
        val today = now.toLocalDate()
        val options = mutableListOf<SwapOption>()
        val eveningAlready = a.cueTime == null || !a.cueTime!!.isBefore(Schedule.TONIGHT)
        if (!eveningAlready && now.toLocalTime().isBefore(Schedule.TONIGHT)) options += SwapOption("Tonight", today)
        val free = (1L..6L).map { today.plusDays(it) }.firstOrNull { it.dayOfWeek !in a.days }
        if (free != null) options += SwapOption(dayName(free, today), free)
        val sunday = (1L..7L).map { today.plusDays(it) }.first { it.dayOfWeek == DayOfWeek.SUNDAY }
        if (options.none { it.to == sunday }) options += SwapOption(dayName(sunday, today), sunday)
        return options
    }

    private fun dayName(d: LocalDate, today: LocalDate) =
        if (d == today.plusDays(1)) "Tomorrow" else d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)

    private fun letter(d: DayOfWeek) = d.getDisplayName(TextStyle.NARROW, Locale.UK)

    private fun weekDescription(discs: List<com.norgrove.tend.rules.DayDisc>): String {
        val filled = discs.filter { it.filled && !it.isToday }.map { it.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK) }
        val today = discs.first { it.isToday }
        val todayPart = when {
            today.heart -> "today, back at it"
            today.filled -> "today done"
            else -> "today in progress"
        }
        val done = when (filled.size) {
            0 -> null
            1 -> "${filled.single()} done"
            else -> filled.dropLast(1).joinToString(", ") + " and ${filled.last()} done"
        }
        return "This week: " + listOfNotNull(done, todayPart).joinToString(", ")
    }
}
