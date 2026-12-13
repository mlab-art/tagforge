package com.tagforge.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedWifiDao {
    @Query("SELECT * FROM saved_wifi_vault ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<SavedWifiEntity>>

    @Query("SELECT * FROM saved_wifi_vault WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedWifiEntity?

    @Query("SELECT * FROM saved_wifi_vault WHERE ssid = :ssid LIMIT 1")
    suspend fun getBySsid(ssid: String): SavedWifiEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedWifiEntity): Long

    @Query("DELETE FROM saved_wifi_vault WHERE id = :id")
    suspend fun deleteById(id: Long)
}
