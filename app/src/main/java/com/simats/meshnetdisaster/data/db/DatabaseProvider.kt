package com.simats.meshnetdisaster.data.db

import android.content.Context
import androidx.room.Room
import com.simats.meshnetdisaster.data.AppDatabase

object DatabaseProvider {

    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun get(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "meshnet.db"
            )
                .fallbackToDestructiveMigration() // ok for student project / v1
                .build()
                .also { INSTANCE = it }
        }
    }
}