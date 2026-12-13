package com.tagforge.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScanHistoryEntity::class,
        SavedWifiEntity::class,
        ScenarioEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class TagForgeDatabase : RoomDatabase() {
    abstract fun scanHistoryDao(): ScanHistoryDao
    abstract fun savedWifiDao(): SavedWifiDao
    abstract fun scenarioDao(): ScenarioDao

    companion object {
        private const val DB_NAME = "tagforge.db"

        fun create(context: Context): TagForgeDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                TagForgeDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
