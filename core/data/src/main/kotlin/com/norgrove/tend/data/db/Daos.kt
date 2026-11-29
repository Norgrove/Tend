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
    ) {
        clearActivities(); clearAnchors(); clearDayPatterns(); clearRamp(); clearProfile()
        profile?.let { upsertProfile(it) }
        ramp?.let { upsertRamp(it) }
        upsertDayPatterns(days)
        upsertAnchors(anchors)
        insertActivities(activities)
    }
}
