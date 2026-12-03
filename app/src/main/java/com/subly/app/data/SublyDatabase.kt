package com.subly.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Subscription::class, Payment::class], version = 1, exportSchema = false)
abstract class SublyDatabase : RoomDatabase() {
    abstract fun dao(): SubscriptionDao

    companion object {
        @Volatile private var INSTANCE: SublyDatabase? = null
        fun get(context: Context): SublyDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SublyDatabase::class.java,
                    "subly.db"
                ).build().also { INSTANCE = it }
            }
    }
}
