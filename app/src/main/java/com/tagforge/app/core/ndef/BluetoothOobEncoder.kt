package com.tagforge.app.core.ndef

import java.util.Locale

data class BluetoothOobData(
    val macAddress: String,
    val deviceName: String = ""
)

data class PairedBluetoothDevice(
    val name: String,
    val macAddress: String
)

/**
 * Pure-Kotlin NFC Forum / Bluetooth SIG Simple Secure Pairing Out-of-Band (OOB) NDEF encoder/decoder
 * (`application/vnd.bluetooth.ep.oob`).
 *
 * Binary layout:
 * - Bytes 0..1: Total OOB payload length (uint16 little-endian, inclusive of these 2 bytes)
 * - Bytes 2..7: 6-byte Bluetooth BD_ADDR in little-endian (reversed) order
 * - Bytes 8..N: Optional EIR blocks `[len, adType, data...]` (0x09 = Complete Local Name)
 */
object BluetoothOobEncoder {

    const val MIME_TYPE = "application/vnd.bluetooth.ep.oob"
    private const val AD_TYPE_SHORTENED_LOCAL_NAME = 0x08
    private const val AD_TYPE_COMPLETE_LOCAL_NAME = 0x09
    private const val MAX_NAME_UTF8_BYTES = 48

    fun normalizeMac(raw: String): String? {
        val hex = raw.trim().replace(":", "").replace("-", "").replace(" ", "")
        if (hex.length != 12 || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            return null
        }
        val upper = hex.uppercase(Locale.US)
        return buildString(17) {
            for (i in 0 until 12 step 2) {
                if (i > 0) append(':')
                append(upper[i])
                append(upper[i + 1])
            }
        }
    }

    fun isValidMac(raw: String): Boolean = normalizeMac(raw) != null

    fun encode(macAddress: String, deviceName: String = ""): ByteArray? {
        val normalized = normalizeMac(macAddress) ?: return null
        val hex = normalized.replace(":", "")
        val macBytes = ByteArray(6) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }

        val cleanName = truncateUtf8Safe(deviceName.trim(), MAX_NAME_UTF8_BYTES)
        val nameBytes = cleanName.toByteArray(Charsets.UTF_8)
        val eirSize = if (nameBytes.isNotEmpty()) 2 + nameBytes.size else 0
        val totalLen = 2 + 6 + eirSize

        val out = ByteArray(totalLen)
        // Little-endian total length
        out[0] = (totalLen and 0xFF).toByte()
        out[1] = ((totalLen ushr 8) and 0xFF).toByte()
        // Little-endian (reversed) Bluetooth MAC address
        for (i in 0 until 6) {
            out[2 + i] = macBytes[5 - i]
        }
        if (nameBytes.isNotEmpty()) {
            out[8] = (1 + nameBytes.size).toByte()
            out[9] = AD_TYPE_COMPLETE_LOCAL_NAME.toByte()
            nameBytes.copyInto(out, destinationOffset = 10)
        }
        return out
    }

    fun decode(payload: ByteArray): BluetoothOobData? {
        if (payload.size < 8) return null
        val declaredLen = (payload[0].toInt() and 0xFF) or ((payload[1].toInt() and 0xFF) shl 8)
        val end = if (declaredLen in 8..payload.size) declaredLen else payload.size

        // Reverse little-endian BD_ADDR back to canonical AA:BB:CC:DD:EE:FF
        val mac = buildString(17) {
            for (i in 5 downTo 0) {
                if (i < 5) append(':')
                append(String.format(Locale.US, "%02X", payload[2 + i].toInt() and 0xFF))
            }
        }

        var name = ""
        var pos = 8
        while (pos < end) {
            val blockLen = payload[pos].toInt() and 0xFF
            if (blockLen == 0) break
            val dataStart = pos + 2
            val blockEnd = pos + 1 + blockLen
            if (blockEnd > end || dataStart > blockEnd) break
            val adType = payload[pos + 1].toInt() and 0xFF
            if (adType == AD_TYPE_COMPLETE_LOCAL_NAME || (adType == AD_TYPE_SHORTENED_LOCAL_NAME && name.isEmpty())) {
                name = String(payload, dataStart, blockEnd - dataStart, Charsets.UTF_8).trim()
            }
            pos = blockEnd
        }

        return BluetoothOobData(macAddress = mac, deviceName = name)
    }

    private fun truncateUtf8Safe(input: String, maxBytes: Int): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder()
        var used = 0
        for (ch in input) {
            val charBytes = ch.toString().toByteArray(Charsets.UTF_8).size
            if (used + charBytes > maxBytes) break
            sb.append(ch)
            used += charBytes
        }
        return sb.toString()
    }
}
