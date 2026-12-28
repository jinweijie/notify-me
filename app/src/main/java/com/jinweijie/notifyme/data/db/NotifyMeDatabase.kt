package com.jinweijie.notifyme.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CapturedEventEntity::class,
        DeliveryAttemptEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class NotifyMeDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        fun build(context: Context): NotifyMeDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NotifyMeDatabase::class.java,
                "notifyme.db",
            )
                .fallbackToDestructiveMigration()
                .build()
    }
}
