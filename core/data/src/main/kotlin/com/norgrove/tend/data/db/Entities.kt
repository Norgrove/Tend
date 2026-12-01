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
    /** What Sennight turned it into ("upkeep", "step", "season", "cleared"). Null while it waits. */
    val turnedInto: String? = null,
)
