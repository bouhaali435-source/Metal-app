package com.example.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AnalysisHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BasiraDatabase : RoomDatabase() {
    abstract fun analysisHistoryDao(): AnalysisHistoryDao
}
