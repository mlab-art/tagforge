package com.tagforge.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uidHex: String,
    val uidByteLength: Int,
    val isRandomUid: Boolean,
    val uidNote: String,
    val manufacturer: String,
    val chipName: String,
    val chipFamily: String,
    val techListCsv: String,
    val usedBytes: Int,
    val maxNdefBytes: Int,
    val totalUserBytes: Int,
    val isWritable: Boolean,
    val isNdefFormatted: Boolean,
    val ndefSummary: String,
    val recordsJson: String,
    val scannedAtEpochMs: Long,
    val customLabel: String? = null
)
