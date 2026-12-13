package com.tagforge.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "saved_wifi_vault",
    indices = [Index(value = ["ssid"], unique = true)]
)
data class SavedWifiEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ssid: String,
    val securityType: String,
    val isHidden: Boolean,
    val encryptedPasswordBase64: String,
    val ivBase64: String,
    val requiresBiometricReveal: Boolean = true,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
