package com.norgrove.tend.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DayPattern::class, WakeRamp::class, Anchor::class, Activity::class, Profile::class, Thought::class,
        UpkeepItem::class, LooseEndItem::class, CheckIn::class, AnchorWeek::class,
        Project::class, Step::class, Season::class, NoteAboutMe::class, AiUsage::class],
    version = 7,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TendDatabase : RoomDatabase() {
    abstract fun dao(): TendDao

    companion object {
        const val NAME = "tend.db"

        /** Phase 2: thoughts from the capture button and the widget. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `Thought` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`text` TEXT NOT NULL, `created` INTEGER NOT NULL, `turnedInto` TEXT)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_Thought_created` ON `Thought` (`created`)")
            }
        }

        /**
         * Phase 3: upkeep, loose ends, Sennight check-ins and a week's chosen days. Jake's two
         * upkeep items come in with no last-done date (Tend wasn't told one): they show as due
         * until the first tick or booking sets the clock.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `UpkeepItem` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`everyDays` INTEGER NOT NULL, `lastDone` TEXT, `needsBooking` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                        "`createdOn` TEXT NOT NULL, `retiredOn` TEXT)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `LooseEndItem` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, `upkeepId` INTEGER, `thoughtId` INTEGER, `created` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_LooseEndItem_date` ON `LooseEndItem` (`date`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `CheckIn` (`weekStart` TEXT NOT NULL, `feel` TEXT, `note` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, `finishedAt` INTEGER NOT NULL, PRIMARY KEY(`weekStart`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `AnchorWeek` (`anchorId` INTEGER NOT NULL, `weekStart` TEXT NOT NULL, " +
                        "`days` TEXT NOT NULL, PRIMARY KEY(`anchorId`, `weekStart`))",
                )
                for (u in com.norgrove.tend.data.Seed.upkeep(java.time.LocalDate.now())) {
                    db.execSQL(
                        "INSERT INTO UpkeepItem (name, everyDays, lastDone, needsBooking, sortOrder, createdOn, retiredOn) VALUES (?, ?, NULL, ?, ?, ?, NULL)",
                        arrayOf<Any>(u.name, u.everyDays, if (u.needsBooking) 1 else 0, u.sortOrder, u.createdOn.toString()),
                    )
                }
            }
        }

        /** Phase 4: projects, their steps, and seasons. Nothing is seeded: they're told in setup. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `Project` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `why` TEXT NOT NULL, " +
                        "`state` TEXT NOT NULL, `targetDate` TEXT, `seasonId` INTEGER, `obstacle` TEXT NOT NULL, `ifHard` TEXT NOT NULL, `waitingOn` TEXT, " +
                        "`waitingSince` TEXT, `nudgeOn` TEXT, `createdOn` TEXT NOT NULL, `changedOn` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `Step` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                        "`text` TEXT NOT NULL, `hint` TEXT NOT NULL, `doneOn` TEXT, `plannedOn` TEXT, `createdOn` TEXT NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_Step_projectId` ON `Step` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_Step_plannedOn` ON `Step` (`plannedOn`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `Season` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`start` TEXT NOT NULL, `end` TEXT NOT NULL, `confirmed` INTEGER NOT NULL, `createdOn` TEXT NOT NULL)",
                )
            }
        }

        /**
         * Manscaping is no longer added by default. Where the phase 3 update put it in, it's put
         * away: it stops showing, and any ticks stay in the history.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE UpkeepItem SET retiredOn = ? WHERE name = 'Manscaping' AND retiredOn IS NULL",
                    arrayOf<Any>(java.time.LocalDate.now().toString()),
                )
            }
        }

        /** Phase 5: notes about me, where a step's facts came from, Claude's reflection, and what Claude cost. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `Step` ADD COLUMN `source` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `Step` ADD COLUMN `checkedOn` TEXT")
                db.execSQL("ALTER TABLE `CheckIn` ADD COLUMN `reflection` TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `NoteAboutMe` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `text` TEXT NOT NULL, `added` INTEGER NOT NULL)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `AiUsage` (`month` TEXT NOT NULL, `inputTokens` INTEGER NOT NULL, `outputTokens` INTEGER NOT NULL, " +
                        "`searches` INTEGER NOT NULL, `costMicros` INTEGER NOT NULL, PRIMARY KEY(`month`))",
                )
            }
        }

        /** Phase 6: thoughts can hold a photo or a link, be kept, belong to a project, and come back. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (col in listOf("`imagePath` TEXT", "`url` TEXT", "`linkTitle` TEXT", "`colour` INTEGER", "`projectId` INTEGER", "`keptOn` TEXT", "`cameBackOn` TEXT")) {
                    db.execSQL("ALTER TABLE `Thought` ADD COLUMN $col")
                }
            }
        }

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
    }
}
