package com.tagforge.app.core.ndef

import com.tagforge.app.core.wifi.WifiSecurityType
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * Pure Kotlin encoder & decoder for Wi-Fi Alliance Simple Configuration (WSC) NDEF records
 * (`application/vnd.wfa.wsc`), compatible with native Android Wi-Fi NFC connection dialogs.
 */
object WifiWscEncoder {

    const val MIME_TYPE = "application/vnd.wfa.wsc"

    // WSC Attribute Type IDs (2 bytes big-endian)
    private const val ATTR_VERSION = 0x104A
    private const val ATTR_CREDENTIAL = 0x100E
    private const val ATTR_NETWORK_INDEX = 0x1026
    private const val ATTR_SSID = 0x1045
    private const val ATTR_AUTH_TYPE = 0x1003
    private const val ATTR_ENC_TYPE = 0x100F
    private const val ATTR_NETWORK_KEY = 0x1027
    private const val ATTR_MAC_ADDRESS = 0x1020

    // WSC Authentication Types
    private const val AUTH_OPEN = 0x0001
    private const val AUTH_WPA_PERSONAL = 0x0002
    private const val AUTH_SHARED = 0x0004
    private const val AUTH_WPA2_PERSONAL = 0x0020
    private const val AUTH_WPA_WPA2_PERSONAL = 0x0022

    // WSC Encryption Types
    private const val ENC_NONE = 0x0001
    private const val ENC_WEP = 0x0002
    private const val ENC_TKIP = 0x0004
    private const val ENC_AES = 0x0008
    private const val ENC_AES_TKIP = 0x000C

    data class DecodedWsc(
        val ssid: String,
        val password: String,
        val security: WifiSecurityType,
        val encryptionLabel: String
    )

    fun encode(
        ssid: String,
        password: String,
        security: WifiSecurityType
    ): ByteArray {
        val ssidBytes = ssid.toByteArray(Charsets.UTF_8)
        val keyBytes = if (security.requiresPassword) password.toByteArray(Charsets.UTF_8) else ByteArray(0)

        val (authType, encType) = when (security) {
            WifiSecurityType.OPEN -> AUTH_OPEN to ENC_NONE
            WifiSecurityType.WEP -> AUTH_SHARED to ENC_WEP
            WifiSecurityType.WPA_PSK -> AUTH_WPA_PERSONAL to ENC_TKIP
            WifiSecurityType.WPA2_PSK -> AUTH_WPA2_PERSONAL to ENC_AES
            // Android's native WSC handler maps WPA2/WPA3 personal credentials via WPA2_PERSONAL + AES
            WifiSecurityType.WPA2_WPA3_PSK -> AUTH_WPA2_PERSONAL to ENC_AES
        }

        val credentialBody = ByteArrayOutputStream().apply {
            // Network Index = 0x01
            writeTlv(ATTR_NETWORK_INDEX, byteArrayOf(0x01))
            // SSID
            writeTlv(ATTR_SSID, ssidBytes)
            // Authentication Type
            writeTlvUint16(ATTR_AUTH_TYPE, authType)
            // Encryption Type
            writeTlvUint16(ATTR_ENC_TYPE, encType)
            // Network Key (password)
            if (keyBytes.isNotEmpty()) {
                writeTlv(ATTR_NETWORK_KEY, keyBytes)
            }
            // Wildcard MAC Address FF:FF:FF:FF:FF:FF
            writeTlv(ATTR_MAC_ADDRESS, ByteArray(6) { 0xFF.toByte() })
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            // WSC Version 1.0 (0x10) header for maximum compatibility across Android OEMs
            writeTlv(ATTR_VERSION, byteArrayOf(0x10))
            writeTlv(ATTR_CREDENTIAL, credentialBody)
        }.toByteArray()
    }

    fun decode(payload: ByteArray): DecodedWsc? {
        if (payload.size < 4) return null
        val buffer = ByteBuffer.wrap(payload)
        var credentialBytes = payload

        // Unwrap outer Credential TLV (0x100E) if present
        while (buffer.remaining() >= 4) {
            val type = buffer.short.toInt() and 0xFFFF
            val length = buffer.short.toInt() and 0xFFFF
            if (length < 0 || length > buffer.remaining()) break
            val data = ByteArray(length)
            buffer.get(data)
            if (type == ATTR_CREDENTIAL) {
                credentialBytes = data
                break
            }
        }

        var ssid = ""
        var password = ""
        var authType = AUTH_OPEN
        var encType = ENC_NONE

        val inner = ByteBuffer.wrap(credentialBytes)
        while (inner.remaining() >= 4) {
            val type = inner.short.toInt() and 0xFFFF
            val length = inner.short.toInt() and 0xFFFF
            if (length < 0 || length > inner.remaining()) break
            val data = ByteArray(length)
            inner.get(data)

            when (type) {
                ATTR_SSID -> ssid = String(data, Charsets.UTF_8)
                ATTR_NETWORK_KEY -> password = String(data, Charsets.UTF_8)
                ATTR_AUTH_TYPE -> if (data.size >= 2) {
                    authType = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
                }
                ATTR_ENC_TYPE -> if (data.size >= 2) {
                    encType = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
                }
            }
        }

        if (ssid.isEmpty()) return null

        val security = when (authType) {
            AUTH_WPA2_PERSONAL, AUTH_WPA_WPA2_PERSONAL -> WifiSecurityType.WPA2_PSK
            AUTH_WPA_PERSONAL -> WifiSecurityType.WPA_PSK
            AUTH_SHARED -> WifiSecurityType.WEP
            else -> if (encType == ENC_WEP) WifiSecurityType.WEP else WifiSecurityType.OPEN
        }

        val encLabel = when (encType) {
            ENC_AES -> "AES (CCMP)"
            ENC_AES_TKIP -> "AES + TKIP"
            ENC_TKIP -> "TKIP"
            ENC_WEP -> "WEP"
            else -> "Нет"
        }

        return DecodedWsc(
            ssid = ssid,
            password = password,
            security = security,
            encryptionLabel = encLabel
        )
    }

    private fun ByteArrayOutputStream.writeTlv(type: Int, value: ByteArray) {
        write((type shr 8) and 0xFF)
        write(type and 0xFF)
        write((value.size shr 8) and 0xFF)
        write(value.size and 0xFF)
        write(value)
    }

    private fun ByteArrayOutputStream.writeTlvUint16(type: Int, value: Int) {
        writeTlv(type, byteArrayOf(((value shr 8) and 0xFF).toByte(), (value and 0xFF).toByte()))
    }
}
