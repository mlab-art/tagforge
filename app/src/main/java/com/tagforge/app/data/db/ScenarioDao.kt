package com.tagforge.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScenarioDao {
    @Query("SELECT * FROM automation_scenarios ORDER BY pinnedToWidget DESC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<ScenarioEntity>>

    @Query("SELECT * FROM automation_scenarios WHERE enabled = 1")
    suspend fun getEnabledScenarios(): List<ScenarioEntity>

    @Query("SELECT * FROM automation_scenarios WHERE pinnedToWidget = 1 ORDER BY createdAtEpochMs DESC LIMIT 4")
    suspend fun getWidgetScenarios(): List<ScenarioEntity>

    @Query("SELECT * FROM automation_scenarios WHERE pinnedToWidget = 1 ORDER BY createdAtEpochMs DESC LIMIT 4")
    fun observeWidgetScenarios(): Flow<List<ScenarioEntity>>

    @Query("SELECT * FROM automation_scenarios WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScenarioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScenarioEntity): Long

    @Query("UPDATE automation_scenarios SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE automation_scenarios SET pinnedToWidget = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE automation_scenarios SET runCount = runCount + 1, lastRunAtEpochMs = :timestampMs WHERE id = :id")
    suspend fun markExecuted(id: Long, timestampMs: Long)

    @Query("DELETE FROM automation_scenarios WHERE id = :id")
    suspend fun deleteById(id: Long)
}
