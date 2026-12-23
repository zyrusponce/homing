package com.homing.messenger.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Local offline cache for SMS and Homing Online messages. */
@Database(entities = [MessageEntity::class], version = 1, exportSchema = false)
abstract class HomingDatabase : RoomDatabase() {

    abstract fun homingDao(): HomingDao

    companion object {
        private const val DB_NAME = "homing.db"

        @Volatile
        private var instance: HomingDatabase? = null

        fun get(context: Context): HomingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HomingDatabase::class.java,
                    DB_NAME,
                ).build().also { instance = it }
            }
    }
}
