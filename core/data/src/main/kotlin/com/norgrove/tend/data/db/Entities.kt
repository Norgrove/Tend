package com.norgrove.tend.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.norgrove.tend.rules.DayType
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** The normal week, per weekday (1 = Monday … 7 = Sunday). */
@Serializable
@Entity
data class DayPattern(
    @PrimaryKey val weekday: Int,
    val type: DayType,
    @Serializable(LocalTimeSerializer::class) val fixedWake: LocalTime?,
    /** "Cycle" on office days. */
    val commute: String? = null,
)

/** The home-day wake target and how it's moving. One row. */
@Serializable
@Entity
data class WakeRamp(
    @PrimaryKey val id: Int = 0,
    @Serializable(LocalTimeSerializer::class) val homeTarget: LocalTime,
    @Serializable(LocalTimeSerializer::class) val goal: LocalTime = LocalTime.of(6, 30),
    @Serializable(LocalDateSerializer::class) val lastStepped: LocalDate?,
    @Serializable(LocalDateSerializer::class) val lastEvaluated: LocalDate? = null,
)

/** A habit tied to a cue: "When I finish lunch, I'll go to the gym." */
@Serializable
@Entity
data class Anchor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** The "When I…" phrase without "When I": "finish lunch", "get into bed", "it's 22:30". */
    val cue: String,
    @Serializable(LocalTimeSerializer::class) val cueTime: LocalTime?,
    val days: Set<DayOfWeek>,
    val smallest: String,
    @Serializable(LocalDateSerializer::class) val pausedUntil: LocalDate?,
    val sortOrder: Int,
    /** The "I'll…" phrase: "go to the gym". */
    val action: String = "",
    @Serializable(LocalDateSerializer::class) val createdOn: LocalDate = LocalDate.of(2026, 1, 1),
)

enum class ActivityKind { DONE, UNDONE, WOKE, REST_DAY, SWAPPED }

enum class Via { APP, WIDGET, HEALTH, NOTIFICATION }

/**
 * Something that happened. Never deleted: unticking writes UNDONE, and the screen shows the
 * latest state.
 */
@Serializable
@Entity(indices = [Index("forDate"), Index("anchorId")])
data class Activity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val anchorId: Long?,
    val kind: ActivityKind,
    @Serializable(InstantSerializer::class) val at: Instant,
    val via: Via,
    val smallest: Boolean = false,
    /** The day this is about. */
    @Serializable(LocalDateSerializer::class) val forDate: LocalDate,
    /** For SWAPPED: the day the anchor moved to. */
    @Serializable(LocalDateSerializer::class) val swapTo: LocalDate? = null,
    /** For rows that aren't anchors, like "watch:7:30". */
    val ref: String? = null,
)

/** Things set once. One row. */
@Serializable
@Entity
data class Profile(
    @PrimaryKey val id: Int = 0,
    val name: String,
    /** The day first-run setup finished. Days before it are never counted. */
    @Serializable(LocalDateSerializer::class) val startedOn: LocalDate?,
    val nudgesOn: Boolean = true,
)

/**
 * A one-off capture: a thought or a to-do. Saved from the capture button or the widget, sorted
 * only in Sennight. Never deleted: sorting records what it became.
 */
@Serializable
@Entity(indices = [Index("created")])
data class Thought(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @Serializable(InstantSerializer::class) val created: Instant,
    /** What Sennight turned it into ("upkeep", "step", "season", "kept", "cleared"). Null while it waits. */
    val turnedInto: String? = null,
    /** A photo, copied into Tend's own storage: a file name under filesDir/thoughts. Phase 6. */
    val imagePath: String? = null,
    /** A shared link, never fetched. */
    val url: String? = null,
    /** The link's title, as the sharing app handed it over. */
    val linkTitle: String? = null,
    /** The photo's main colour (ARGB), worked out on the phone when it's saved, for search by colour. */
    val colour: Int? = null,
    /** The project it belongs to, if any. */
    val projectId: Long? = null,
    /** When Sennight kept it. */
    @Serializable(LocalDateSerializer::class) val keptOn: LocalDate? = null,
    /** When it last came back in Sennight. */
    @Serializable(LocalDateSerializer::class) val cameBackOn: LocalDate? = null,
)

/** Upkeep: one action on a schedule. "Haircut, every 6 weeks." Never deleted: ticks live in the log. */
@Serializable
@Entity
data class UpkeepItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val everyDays: Int,
    /** When it was last done before Tend was told. Null when it isn't known. */
    @Serializable(LocalDateSerializer::class) val lastDone: LocalDate?,
    /** Booked ahead (a haircut), so Sennight offers Book rather than a tick. */
    val needsBooking: Boolean = false,
    val sortOrder: Int = 0,
    @Serializable(LocalDateSerializer::class) val createdOn: LocalDate,
    /** Set when it's put away. It stops showing, but its history stays. */
    @Serializable(LocalDateSerializer::class) val retiredOn: LocalDate? = null,
)

/** A one-off given a day in Sennight, from a thought or an upkeep booking. It shows on Today that day. */
@Serializable
@Entity(indices = [Index("date")])
data class LooseEndItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val upkeepId: Long? = null,
    val thoughtId: Long? = null,
    @Serializable(InstantSerializer::class) val created: Instant,
)

/** One Sennight, by the Monday of the week it looks back on. */
@Serializable
@Entity
data class CheckIn(
    @PrimaryKey @Serializable(LocalDateSerializer::class) val weekStart: LocalDate,
    /** "Rough", "Okay" or "Good", or null when skipped. */
    val feel: String?,
    val note: String,
    /** The "Week sorted" line, as it was. */
    val summary: String,
    @Serializable(InstantSerializer::class) val finishedAt: Instant,
    /** Claude's one observation and suggestion, kept only if Jake chose to keep it. */
    val reflection: String? = null,
)

/** An anchor's days chosen in Sennight for one week. Other weeks keep the anchor's own days. */
@Serializable
@Entity(primaryKeys = ["anchorId", "weekStart"])
data class AnchorWeek(
    val anchorId: Long,
    @Serializable(LocalDateSerializer::class) val weekStart: LocalDate,
    val days: Set<DayOfWeek>,
)

/** A goal with an end. States, never deletions: active, up next, waiting, resting, done. */
@Serializable
@Entity
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** "Picture it done": in Jake's words. */
    val why: String,
    val state: com.norgrove.tend.rules.ProjectState,
    @Serializable(LocalDateSerializer::class) val targetDate: LocalDate?,
    /** Pinned to a season: the target follows it. */
    val seasonId: Long?,
    /** "What's most likely to get in the way?" */
    val obstacle: String,
    /** "If it gets hard": the plan for when it does. */
    val ifHard: String,
    val waitingOn: String? = null,
    @Serializable(LocalDateSerializer::class) val waitingSince: LocalDate? = null,
    @Serializable(LocalDateSerializer::class) val nudgeOn: LocalDate? = null,
    @Serializable(LocalDateSerializer::class) val createdOn: LocalDate,
    @Serializable(LocalDateSerializer::class) val changedOn: LocalDate,
    val sortOrder: Int = 0,
)

/** One action inside a project. */
@Serializable
@Entity(indices = [Index("projectId"), Index("plannedOn")])
data class Step(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val sortOrder: Int,
    val text: String,
    /** A short hint under the step: "Wallet first, then GOV.UK." */
    val hint: String = "",
    @Serializable(LocalDateSerializer::class) val doneOn: LocalDate? = null,
    @Serializable(LocalDateSerializer::class) val plannedOn: LocalDate? = null,
    @Serializable(LocalDateSerializer::class) val createdOn: LocalDate,
    /** Where a looked-up fact came from (a draft from Claude), and when it was last checked. */
    @androidx.room.ColumnInfo(defaultValue = "") val source: String = "",
    @Serializable(LocalDateSerializer::class) val checkedOn: LocalDate? = null,
)

/** A stretch of life with dates. */
@Serializable
@Entity
data class Season(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: com.norgrove.tend.rules.SeasonKind,
    @Serializable(LocalDateSerializer::class) val start: LocalDate,
    @Serializable(LocalDateSerializer::class) val end: LocalDate,
    val confirmed: Boolean = true,
    @Serializable(LocalDateSerializer::class) val createdOn: LocalDate,
)

/** Free-text context for Claude, written by Jake. Readable in Settings with the rest of the pack. */
@Serializable
@Entity
data class NoteAboutMe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    @Serializable(InstantSerializer::class) val added: Instant,
)

/** What Claude cost in a month ("2026-12"), from each response's usage. */
@Serializable
@Entity
data class AiUsage(
    @PrimaryKey val month: String,
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    val searches: Long = 0,
    /** In millionths of a US dollar, so it adds up exactly. */
    val costMicros: Long = 0,
)
