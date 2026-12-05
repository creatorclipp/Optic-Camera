package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PhotoRecordEntity::class], version = 1, exportSchema = false)
abstract class OpticDatabase : RoomDatabase() {
    abstract fun photoRecordDao(): PhotoRecordDao

    companion object {
        @Volatile
        private var instance: OpticDatabase? = null

        fun getInstance(context: Context): OpticDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OpticDatabase::class.java,
                    "opticai_ledger.db"
                ).build().also { instance = it }
            }
        }
    }
}
