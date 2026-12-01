package com.norgrove.tend.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TendDao {
    @Query("SELECT * FROM DayPattern ORDER BY weekday")
    fun dayPatterns(): Flow<List<DayPattern>>

    @Query("SELECT * FROM DayPattern ORDER BY weekday")
    suspend fun dayPatternsNow(): List<DayPattern>

    @Upsert suspend fun upsertDayPatterns(days: List<DayPattern>)

    @Query("SELECT * FROM WakeRamp WHERE id = 0")
    fun ramp(): Flow<WakeRamp?>

    @Query("SELECT * FROM WakeRamp WHERE id = 0")
    suspend fun rampNow(): WakeRamp?

    @Upsert suspend fun upsertRamp(ramp: WakeRamp)

    @Query("SELECT * FROM Anchor ORDER BY sortOrder, id")
    fun anchors(): Flow<List<Anchor>>

    @Query("SELECT * FROM Anchor ORDER BY sortOrder, id")
    suspend fun anchorsNow(): List<Anchor>

    @Query("SELECT * FROM Anchor WHERE id = :id")
    suspend fun anchor(id: Long): Anchor?

    @Upsert suspend fun upsertAnchor(anchor: Anchor): Long

    @Upsert suspend fun upsertAnchors(anchors: List<Anchor>)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM Anchor")
    suspend fun nextSortOrder(): Int

    @Insert suspend fun insertActivity(activity: Activity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertActivities(activities: List<Activity>)

    /** The log from [since] on: enough for the week strip, the comeback and the ramp. */
    @Query("SELECT * FROM Activity WHERE forDate >= :since ORDER BY at, id")
    fun activitiesSince(since: LocalDate): Flow<List<Activity>>

    @Query("SELECT * FROM Activity WHERE forDate >= :since ORDER BY at, id")
    suspend fun activitiesSinceNow(since: LocalDate): List<Activity>

    @Query("SELECT * FROM Activity ORDER BY at, id")
    suspend fun allActivities(): List<Activity>

    @Query("SELECT * FROM Profile WHERE id = 0")
    fun profile(): Flow<Profile?>

    @Query("SELECT * FROM Profile WHERE id = 0")
    suspend fun profileNow(): Profile?

    @Upsert suspend fun upsertProfile(profile: Profile)

    @Insert suspend fun insertThought(thought: Thought): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertThoughts(thoughts: List<Thought>)

    /** Thoughts waiting for Sennight, newest first. */
    @Query("SELECT * FROM Thought WHERE turnedInto IS NULL ORDER BY created DESC, id DESC")
    fun waitingThoughts(): Flow<List<Thought>>

    @Query("UPDATE Thought SET text = :text WHERE id = :id")
    suspend fun updateThoughtText(id: Long, text: String)

    @Query("UPDATE Thought SET turnedInto = :turnedInto WHERE id = :id")
    suspend fun setThoughtTurnedInto(id: Long, turnedInto: String?)

    @Query("SELECT COUNT(*) FROM Thought WHERE turnedInto IS NULL")
    suspend fun waitingThoughtCount(): Int

    @Query("SELECT * FROM Thought ORDER BY created, id")
    suspend fun allThoughts(): List<Thought>

    @Query("DELETE FROM Thought") suspend fun clearThoughts()

    @Query("DELETE FROM Activity") suspend fun clearActivities()
    @Query("DELETE FROM Anchor") suspend fun clearAnchors()
    @Query("DELETE FROM DayPattern") suspend fun clearDayPatterns()
    @Query("DELETE FROM WakeRamp") suspend fun clearRamp()
    @Query("DELETE FROM Profile") suspend fun clearProfile()

    /** Import replaces everything at once, so a half-read file can't leave a mix. */
    @Transaction
    suspend fun replaceAll(
        profile: Profile?,
        ramp: WakeRamp?,
        days: List<DayPattern>,
        anchors: List<Anchor>,
        activities: List<Activity>,
        thoughts: List<Thought>,
    ) {
        clearActivities(); clearAnchors(); clearDayPatterns(); clearRamp(); clearProfile(); clearThoughts()
        profile?.let { upsertProfile(it) }
        ramp?.let { upsertRamp(it) }
        upsertDayPatterns(days)
        upsertAnchors(anchors)
        insertActivities(activities)
        insertThoughts(thoughts)
    }
}
