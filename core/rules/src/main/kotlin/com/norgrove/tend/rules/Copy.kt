package com.norgrove.tend.rules

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Cues: the "When I…" part of an anchor. */
object Cues {
    /** The cue chips on the New habit screen, as stored phrases. */
    val presets = listOf("finish breakfast", "finish lunch", "lock the bike", "get into bed")

    /** Typical times for the presets, so Today can order them and nudge at the right moment. */
    val presetTimes: Map<String, LocalTime?> = mapOf(
        "finish breakfast" to LocalTime.of(8, 0),
        "finish lunch" to LocalTime.of(12, 30),
        "lock the bike" to LocalTime.of(8, 30),
        "get into bed" to null,
        "finish dinner" to LocalTime.of(19, 30),
    )

    private val timeCue = Regex("^it's (\\d{1,2}:\\d{2})$")

    fun isBedtime(cue: String) = cue.trim().equals("get into bed", ignoreCase = true)

    fun timeOf(cue: String): LocalTime? = timeCue.find(cue.trim())?.let { LocalTime.parse(it.groupValues[1].padStart(5, '0')) }

    fun forTime(t: LocalTime) = "it's ${Copy.time(t)}"

    /** "After lunch", "After locking the bike", "When I get into bed". */
    fun label(cue: String): String {
        val c = cue.trim()
        timeOf(c)?.let { return Copy.time(it) }
        return when {
            c.startsWith("finish ") -> "After " + c.removePrefix("finish ")
            c == "lock the bike" -> "After locking the bike"
            else -> "When I $c"
        }
    }

    /** A short version for rows: "In bed" for bedtime. */
    fun short(cue: String): String = if (isBedtime(cue)) "In bed" else label(cue)

    /** For the hero, spoken to Jake: "After lunch", "When you get into bed". Null for clock-time cues. */
    fun spoken(cue: String): String? {
        val c = cue.trim()
        if (timeOf(c) != null) return null
        return when {
            c.startsWith("finish ") || c == "lock the bike" -> label(c)
            c.first().isUpperCase() -> c
            else -> "When you $c"
        }
    }
}

/** Every line Tend says, in one place, so the language guide is easy to check. */
object Copy {
    const val ALL_DONE = "All done for today"
    const val ALL_DONE_LINE = "Rest is part of the plan."
    const val COMEBACK_TITLE = "Back at it."
    const val COMEBACK_LINE = "That's the bit that matters most."
    const val STILL_COUNTS_IN_FULL = "Still counts in full"
    const val REST_DAY_LINE = "Rest is part of the plan"

    /** Small warm asides for a good wake time. They rotate gently, one per day. */
    val wakeAsides = listOf("lovely", "right on plan", "a good start", "nice and easy")

    data class Greeting(val full: String, val short: String)

    fun greeting(t: LocalTime): Greeting = when {
        t.isBefore(LocalTime.NOON) -> Greeting("Good morning", "Morning")
        t.isBefore(LocalTime.of(18, 0)) -> Greeting("Good afternoon", "Afternoon")
        else -> Greeting("Good evening", "Evening")
    }

    fun time(t: LocalTime): String = "${t.hour}:${t.minute.toString().padStart(2, '0')}"

    /** "26 October". */
    fun dayMonth(d: LocalDate): String = "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.UK)}"

    /** "two", "five": small counts read better as words. */
    fun count(n: Int): String = listOf("no", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten").getOrElse(n) { n.toString() }

    /** "Tuesday and Wednesday", "A, B and C". */
    fun list(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items.single()
        else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
    }

    fun weekday(d: java.time.DayOfWeek): String = d.getDisplayName(TextStyle.FULL, Locale.UK)

    fun date(d: LocalDate): String =
        "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.UK)}"

    private val numbers = mapOf(
        1 to "one", 2 to "two", 3 to "three", 4 to "four", 5 to "five", 6 to "six", 7 to "seven",
        8 to "eight", 9 to "nine", 10 to "ten", 15 to "fifteen", 20 to "twenty", 30 to "thirty",
    )
    private val leadingNumber = Regex("^(\\d+)\\s+(.*)$")
    private val minutes = Regex("^(\\d+)\\s*min(ute)?s?$", RegexOption.IGNORE_CASE)

    /** "10 minutes" → "Ten minutes". */
    private fun spelled(smallest: String): String {
        val s = smallest.trim()
        val m = leadingNumber.find(s) ?: return s.replaceFirstChar(Char::uppercase)
        val word = numbers[m.groupValues[1].toInt()] ?: return s
        return "$word ${m.groupValues[2]}".replaceFirstChar(Char::uppercase)
    }

    private fun isQuantity(smallest: String): Boolean {
        val first = smallest.trim().substringBefore(' ').lowercase()
        return first.toIntOrNull() != null || first in numbers.values
    }

    private fun minutesOf(smallest: String): Int? = minutes.find(smallest.trim())?.groupValues?.get(1)?.toInt()

    private fun smallestPhrase(smallest: String): String? = when {
        smallest.isBlank() -> null
        isQuantity(smallest) -> "${spelled(smallest)} still counts."
        else -> smallest.trim().replaceFirstChar(Char::uppercase).trimEnd('.') + "."
    }

    /** The hero's line: "After lunch. Ten minutes still counts." */
    fun heroLine(a: AnchorSpec): String =
        listOfNotNull(Cues.spoken(a.cue)?.let { "$it." }, smallestPhrase(a.smallest)).joinToString(" ")

    /** The Next up widget's line, short enough for a small widget: "10 minutes counts", "Phone away." */
    fun widgetLine(a: AnchorSpec): String = when {
        a.smallest.isBlank() -> Cues.short(a.cue)
        isQuantity(a.smallest) -> "${a.smallest.trim()} counts"
        else -> a.smallest.trim().replaceFirstChar(Char::uppercase).trimEnd('.') + "."
    }

    /** The Next up widget once today is done: tomorrow's first anchor. */
    fun tomorrowLabel(a: AnchorSpec): String = a.cueTime?.let { "Tomorrow · ${time(it)}" } ?: "Tomorrow"

    /** The nudge: "Gym after lunch. Ten minutes still counts." */
    fun nudgeLine(a: AnchorSpec): String {
        val time = Cues.timeOf(a.cue)
        val first = when {
            time != null -> "${a.name} at ${time(time)}."
            else -> Cues.spoken(a.cue)?.let { "${a.name} ${it.replaceFirstChar(Char::lowercase)}." } ?: "${a.name}."
        }
        return listOfNotNull(first, smallestPhrase(a.smallest)).joinToString(" ")
    }

    /** "10 min version" for timed smallest versions. Null when the smallest isn't a time: the hero offers "Swap day". */
    fun smallestButton(a: AnchorSpec): String? = minutesOf(a.smallest)?.let { "$it min version" }

    const val SWAP_DAY = "Swap day"

    /** What the cue cross-fades to after choosing the smallest version. */
    fun smallestChosen(a: AnchorSpec): String = "${spelled(a.smallest).trimEnd('.')}. Still counts."

    fun smallestTitle(a: AnchorSpec): String =
        minutesOf(a.smallest)?.let { "Do the ${numbers[it] ?: it.toString()}-minute version" } ?: "Do the smallest version"

    fun smallestSubtitle(a: AnchorSpec): String =
        if (minutesOf(a.smallest) != null || a.smallest.isBlank()) STILL_COUNTS_IN_FULL
        else "${a.smallest.trim().trimEnd('.')}. ${STILL_COUNTS_IN_FULL.replaceFirstChar(Char::lowercase)}"

    /** A to-do row's second line: the cue time, or the short cue. */
    fun rowCue(a: AnchorSpec, tonight: Boolean = false): String = when {
        tonight -> "Tonight"
        a.cueTime != null -> time(a.cueTime)
        else -> Cues.short(a.cue)
    }

    /** "12:30 · after lunch". */
    fun sheetSubtitle(a: AnchorSpec): String {
        val label = Cues.short(a.cue)
        val t = a.cueTime ?: return label
        return if (Cues.timeOf(a.cue) != null) time(t) else "${time(t)} · ${label.replaceFirstChar(Char::lowercase)}"
    }

    /** A done row's second line: "12:40", or "12:40 · 10 min" for the smallest version. */
    fun doneDetail(a: AnchorSpec, at: LocalTime, smallest: Boolean): String {
        if (!smallest) return time(at)
        val short = minutesOf(a.smallest)?.let { "$it min" } ?: a.smallest.trim().replaceFirstChar(Char::lowercase)
        return if (short.isBlank()) time(at) else "${time(at)} · $short"
    }

    fun wakeLine(date: LocalDate, wake: LocalTime, good: Boolean): String =
        if (!good) time(wake) else "${time(wake)} · ${wakeAsides[Math.floorMod(date.toEpochDay(), wakeAsides.size.toLong()).toInt()]}"

    /** "When I finish lunch, I'll go to the gym." */
    fun statement(cue: String, action: String): String {
        val act = action.trim().trimEnd('.').ifBlank { "…" }
        val time = Cues.timeOf(cue)
        val lead = if (time != null) "At ${time(time)}" else "When I ${cue.trim()}"
        return "$lead, I'll $act."
    }

    /** "Monday, Thursday and Friday", "Every day", "Weekdays". */
    fun days(days: Set<DayOfWeek>): String {
        if (days.size == 7) return "Every day"
        val weekdays = DayOfWeek.entries.take(5).toSet()
        if (days == weekdays) return "Weekdays"
        if (days == setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)) return "Weekends"
        val names = days.sorted().map { it.getDisplayName(TextStyle.FULL, Locale.UK) }
        return when (names.size) {
            0 -> "No days yet"
            1 -> names.single()
            else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
        }
    }

    fun watchLine(target: LocalTime) = "Set your watch to ${time(target)}"

    const val NEW_THOUGHT = "New thought"
    const val SAVE_THOUGHT = "Save thought"
    const val THOUGHT_SAVED = "Saved. It's in the app for your Sennight."
    const val WAITING_FOR_SENNIGHT = "Waiting for your Sennight"
    const val SAVE = "Save"
    const val CLEAR = "Clear"
    const val CLEARED = "Cleared"
    const val UNDO = "Undo"

    /** When a thought was saved: "Today, 9:02", "Yesterday", "Tuesday", "3 December". */
    fun savedWhen(at: java.time.LocalDateTime, now: java.time.LocalDateTime): String {
        val days = java.time.temporal.ChronoUnit.DAYS.between(at.toLocalDate(), now.toLocalDate())
        return when {
            days <= 0L -> "Today, ${time(at.toLocalTime())}"
            days == 1L -> "Yesterday"
            days < 7L -> at.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)
            else -> "${at.dayOfMonth} ${at.month.getDisplayName(TextStyle.FULL, Locale.UK)}"
        }
    }

    fun swappedLine(to: LocalDate, today: LocalDate): String = when (to) {
        today.plusDays(1) -> "Moved to tomorrow"
        else -> "Moved to ${to.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)}"
    }

    /** "Back in January", for a resting anchor on Week. */
    fun backLine(until: LocalDate): String =
        "Back in ${until.month.getDisplayName(TextStyle.FULL, Locale.UK)}" + if (until.dayOfMonth != 1) " ${until.dayOfMonth}" else ""

    /** "Mon, Thu, Fri". */
    fun daysShort(days: Set<DayOfWeek>): String = days.sorted().joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.UK) }

    /** "4 thoughts", "1 thought". */
    fun countOf(n: Int, noun: String): String = "$n $noun${if (n == 1) "" else "s"}"

    /** "6:30 office days, 7:30 home days", or one time when every day is the same. */
    fun wakeRoutine(pattern: WeekPattern, ramp: RampState): String {
        val office = pattern.days.values.filter { it.type == DayType.OFFICE }.mapNotNull { it.fixedWake }.distinct()
        val home = time(ramp.homeTarget)
        return if (office.isEmpty()) "$home every day" else office.joinToString(", ") { "${time(it)} office days" } + ", $home home days"
    }

    fun pausedLine(until: LocalDate): String =
        "Resting until ${until.month.getDisplayName(TextStyle.FULL, Locale.UK)}" +
            if (until.dayOfMonth != 1) " ${until.dayOfMonth}" else ""
}
