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
        /** Version 6: thoughts can carry a photo, a link and when they were kept. */
        const val VERSION = 6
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

        const val ZIP_JSON = "tend.json"
        const val ZIP_PHOTOS = "photos/"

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

    /**
     * Phase 6: one zip with the JSON as `tend.json` and each thought's photo under `photos/`.
     * Photos that no thought points to stay out.
     */
    suspend fun exportZip(out: java.io.OutputStream, photos: java.io.File) {
        val text = export()
        val names = dao.allThoughts().mapNotNull { it.imagePath }.toSet()
        java.util.zip.ZipOutputStream(out).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry(ZIP_JSON))
            zip.write(text.toByteArray())
            zip.closeEntry()
            for (name in names) {
                val f = java.io.File(photos, name)
                if (!f.isFile) continue
                zip.putNextEntry(java.util.zip.ZipEntry("$ZIP_PHOTOS$name"))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Imports either a zip from [exportZip] or an older single JSON file. Photos are restored
     * first, so the thoughts that point to them find them.
     */
    suspend fun importAny(bytes: ByteArray, photos: java.io.File) {
        val isZip = bytes.size > 3 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (!isZip) return import(bytes.decodeToString())
        var text: String? = null
        photos.mkdirs()
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                when {
                    e.name == ZIP_JSON -> text = zip.readBytes().decodeToString()
                    e.name.startsWith(ZIP_PHOTOS) && !e.isDirectory -> {
                        // Only a plain file name, so nothing can be written outside Tend's photo folder.
                        val name = e.name.removePrefix(ZIP_PHOTOS)
                        if (name.isNotEmpty() && !name.contains('/') && !name.contains('\\') && name != "." && name != "..") {
                            java.io.File(photos, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
        }
        import(requireNotNull(text) { "Not a Tend file" })
    }

    /** Replaces everything with the file's contents, all at once. */
    suspend fun import(text: String) {
        val e = decode(text)
        dao.replaceAll(e.profile, e.ramp, e.week, e.anchors, e.activity, e.thoughts, e.upkeep, e.looseEnds, e.checkIns, e.anchorWeeks, e.projects, e.steps, e.seasons, e.notes)
    }
}
