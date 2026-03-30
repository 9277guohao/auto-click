package com.example.autoclicker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [AutoClickConfigEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun autoClickConfigDao(): AutoClickConfigDao
}
