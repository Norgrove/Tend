package com.norgrove.tend.data.backup

import com.norgrove.tend.data.db.Activity
import com.norgrove.tend.data.db.AnchorWeek
import com.norgrove.tend.data.db.Project
import com.norgrove.tend.data.db.Season
import com.norgrove.tend.data.db.Step
import com.norgrove.tend.data.db.CheckIn
import com.norgrove.tend.data.db.LooseEndItem
import com.norgrove.tend.data.db.UpkeepItem
import com.norgrove.tend.data.db.Anchor
import com.norgrove.tend.data.db.DayPattern
import com.norgrove.tend.data.db.Profile
import com.norgrove.tend.data.db.TendDao
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.db.WakeRamp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Everything Tend knows, in one file. */
@Serializable
data class TendExport(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val profile: Profile?,
    val ramp: WakeRamp?,
    val week: List<DayPattern>,
    val anchors: List<Anchor>,
    val activity: List<Activity>,
    /** Added in version 2. Version 1 files have none. */
    val thoughts: List<Thought> = emptyList(),
    /** Added in version 3: upkeep, loose ends, Sennight check-ins and chosen days. */
    val upkeep: List<UpkeepItem> = emptyList(),
    val looseEnds: List<LooseEndItem> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
    val anchorWeeks: List<AnchorWeek> = emptyList(),
    /** Added in version 4. */
    val projects: List<Project> = emptyList(),
    val steps: List<Step> = emptyList(),
    val seasons: List<Season> = emptyList(),
    /** Added in version 5. Claude's key is never exported. */
    val notes: List<com.norgrove.tend.data.db.NoteAboutMe> = emptyList(),
) {
    companion object {
        const val FORMAT = "tend"
        const val VERSION = 5
    }
}

@Singleton
class Backup @Inject constructor(private val dao: TendDao) {
    companion object {
        val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun encode(export: TendExport): String = json.encodeToString(TendExport.serializer(), export)

        fun decode(text: String): TendExport {
            val export = json.decodeFromString(TendExport.serializer(), text)
            require(export.format == TendExport.FORMAT) { "Not a Tend file" }
            require(export.version <= TendExport.VERSION) { "Made by a newer Tend" }
            return export
        }
    }

    suspend fun export(): String = encode(
        TendExport(
            profile = dao.profileNow(),
            ramp = dao.rampNow(),
            week = dao.dayPatternsNow(),
            anchors = dao.anchorsNow(),
            activity = dao.allActivities(),
            thoughts = dao.allThoughts(),
            upkeep = dao.allUpkeep(),
            looseEnds = dao.allLooseEnds(),
            checkIns = dao.allCheckIns(),
            anchorWeeks = dao.allAnchorWeeks(),
            projects = dao.projectsNow(),
            steps = dao.stepsNow(),
            seasons = dao.seasonsNow(),
            notes = dao.notesNow(),
        ),
    )

    /** Replaces everything with the file's contents, all at once. */
    suspend fun import(text: String) {
        val e = decode(text)
        dao.replaceAll(e.profile, e.ramp, e.week, e.anchors, e.activity, e.thoughts, e.upkeep, e.looseEnds, e.checkIns, e.anchorWeeks, e.projects, e.steps, e.seasons, e.notes)
    }
}
