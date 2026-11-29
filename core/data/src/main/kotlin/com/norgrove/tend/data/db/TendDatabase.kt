package com.norgrove.tend.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [DayPattern::class, WakeRamp::class, Anchor::class, Activity::class, Profile::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class TendDatabase : RoomDatabase() {
    abstract fun dao(): TendDao

    companion object {
        const val NAME = "tend.db"
    }
}
