package com.tagforge.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "automation_scenarios")
data class ScenarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val enabled: Boolean = true,
    val pinnedToWidget: Boolean = false,
    val triggerType: String,
    val triggerValue: String,
    val actionsJson: String,
    val runCount: Int = 0,
    val lastRunAtEpochMs: Long? = null,
    val createdAtEpochMs: Long
)
