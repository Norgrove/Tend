package com.norgrove.tend.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DayPattern::class, WakeRamp::class, Anchor::class, Activity::class, Profile::class, Thought::class,
        UpkeepItem::class, LooseEndItem::class, CheckIn::class, AnchorWeek::class],
    version = 3,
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

        val MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
    }
}
