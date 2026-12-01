package com.norgrove.tend.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DayPattern::class, WakeRamp::class, Anchor::class, Activity::class, Profile::class, Thought::class],
    version = 2,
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

        val MIGRATIONS = arrayOf(MIGRATION_1_2)
    }
}
