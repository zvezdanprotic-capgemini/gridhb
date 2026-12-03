package com.antihb.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [ConsumptionEntity::class, HeartburnEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entries(): EntryDao
}
