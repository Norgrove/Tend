package com.norgrove.tend.data

import android.content.Context
import androidx.room.Room
import com.norgrove.tend.data.db.TendDao
import com.norgrove.tend.data.db.TendDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TendDatabase =
        Room.databaseBuilder(context, TendDatabase::class.java, TendDatabase.NAME)
            .addMigrations(*TendDatabase.MIGRATIONS)
            .build()

    @Provides
    fun dao(db: TendDatabase): TendDao = db.dao()

    @Provides
    fun clock(): Clock = Clock.systemDefaultZone()
}
