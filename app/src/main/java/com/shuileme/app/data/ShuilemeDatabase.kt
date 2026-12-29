package com.shuileme.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SleepRecordEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ShuilemeDatabase : RoomDatabase() {
    abstract fun sleepRecordDao(): SleepRecordDao

    companion object {
        fun create(context: Context): ShuilemeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ShuilemeDatabase::class.java,
                "shuileme.db",
            ).build()
        }
    }
}
