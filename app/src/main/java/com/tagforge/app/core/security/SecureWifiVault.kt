package com.tagforge.app.core.security

import com.tagforge.app.core.wifi.SavedWifiEntry
import com.tagforge.app.core.wifi.WifiSecurityType
import com.tagforge.app.data.db.SavedWifiDao
import com.tagforge.app.data.db.SavedWifiEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class DecryptedWifiCredential(
    val id: Long,
    val ssid: String,
    val password: String,
    val security: WifiSecurityType,
    val isHidden: Boolean
)

/**
 * Encrypted Wi-Fi network vault backed by Room + Android Keystore AES-256-GCM.
 */
class SecureWifiVault(
    private val dao: SavedWifiDao,
    private val crypto: KeystoreCryptoManager
) {
    fun observeSavedNetworks(): Flow<List<SavedWifiEntry>> =
        dao.observeAll().map { list ->
            list.map { entity ->
                SavedWifiEntry(
                    id = entity.id,
                    ssid = entity.ssid,
                    security = WifiSecurityType.fromNameOrDefault(entity.securityType),
                    isHidden = entity.isHidden,
                    requiresBiometricReveal = entity.requiresBiometricReveal,
                    updatedAtEpochMs = entity.updatedAtEpochMs
                )
            }
        }

    suspend fun saveNetwork(
        ssid: String,
        password: String,
        security: WifiSecurityType,
        isHidden: Boolean = false,
        requiresBiometricReveal: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        val cleanSsid = ssid.trim()
        val existing = dao.getBySsid(cleanSsid)
        val encrypted = if (security.requiresPassword && password.isNotEmpty()) {
            crypto.encrypt(password)
        } else {
            KeystoreCryptoManager.EncryptedPayload("", "")
        }
        val now = System.currentTimeMillis()
        val entity = SavedWifiEntity(
            id = existing?.id ?: 0L,
            ssid = cleanSsid,
            securityType = security.name,
            isHidden = isHidden,
            encryptedPasswordBase64 = encrypted.ciphertextBase64,
            ivBase64 = encrypted.ivBase64,
            requiresBiometricReveal = requiresBiometricReveal,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now
        )
        dao.upsert(entity)
    }

    suspend fun decryptNetwork(id: Long): DecryptedWifiCredential? = withContext(Dispatchers.IO) {
        val entity = dao.getById(id) ?: return@withContext null
        val security = WifiSecurityType.fromNameOrDefault(entity.securityType)
        val password = if (security.requiresPassword && entity.encryptedPasswordBase64.isNotBlank()) {
            runCatching {
                crypto.decrypt(entity.encryptedPasswordBase64, entity.ivBase64)
            }.getOrDefault("")
        } else {
            ""
        }
        DecryptedWifiCredential(
            id = entity.id,
            ssid = entity.ssid,
            password = password,
            security = security,
            isHidden = entity.isHidden
        )
    }

    suspend fun deleteNetwork(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }
}
