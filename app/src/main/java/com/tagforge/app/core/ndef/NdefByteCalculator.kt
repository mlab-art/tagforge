package com.tagforge.app.core.ndef

enum class NtagTarget(
    val displayName: String,
    val shortName: String,
    val totalUserBytes: Int,
    val usableNdefBytes: Int
) {
    NTAG213("NTAG213", "213", 144, 137),
    NTAG215("NTAG215", "215", 504, 492),
    NTAG216("NTAG216", "216", 888, 872)
}

data class NdefByteEstimate(
    val ndefRawBytes: Int,
    val type2TlvOverheadBytes: Int,
    val totalTagBytes: Int
) {
    fun fits(target: NtagTarget): Boolean = totalTagBytes <= target.usableNdefBytes

    companion object {
        val EMPTY = NdefByteEstimate(0, 0, 0)
    }
}

/**
 * Computes exact NFC Forum NDEF record wire lengths and NFC Forum Type 2 Tag (NTAG213/215/216)
 * TLV container overhead (0x03 [1 or 3 length bytes] + NDEF + 0xFE terminator).
 * Pure Kotlin so it runs identically on Android and JVM unit tests.
 */
object NdefByteCalculator {

    data class RawRecordSpec(
        val typeLength: Int,
        val payloadLength: Int,
        val idLength: Int = 0
    )

    fun calculateRecordWireSize(spec: RawRecordSpec): Int {
        // 1 byte header flags (MB/ME/CF/SR/IL/TNF) + 1 byte TYPE_LENGTH
        var size = 2
        // Short Record (SR) uses 1-byte payload length when payload <= 255 bytes; else 4 bytes
        size += if (spec.payloadLength <= 255) 1 else 4
        // Optional ID_LENGTH byte + ID bytes
        if (spec.idLength > 0) {
            size += 1 + spec.idLength
        }
        size += spec.typeLength + spec.payloadLength
        return size
    }

    fun estimate(records: List<RawRecordSpec>): NdefByteEstimate {
        if (records.isEmpty()) return NdefByteEstimate.EMPTY
        val ndefRaw = records.sumOf { calculateRecordWireSize(it) }
        // Type 2 TLV: Tag (0x03, 1B) + Length (1B if < 255 else 3B) + Terminator (0xFE, 1B)
        val tlvOverhead = if (ndefRaw < 255) 3 else 5
        return NdefByteEstimate(
            ndefRawBytes = ndefRaw,
            type2TlvOverheadBytes = tlvOverhead,
            totalTagBytes = ndefRaw + tlvOverhead
        )
    }

    fun estimateFromNdefByteCount(ndefRawBytes: Int): NdefByteEstimate {
        if (ndefRawBytes <= 0) return NdefByteEstimate.EMPTY
        val tlvOverhead = if (ndefRawBytes < 255) 3 else 5
        return NdefByteEstimate(
            ndefRawBytes = ndefRawBytes,
            type2TlvOverheadBytes = tlvOverhead,
            totalTagBytes = ndefRawBytes + tlvOverhead
        )
    }
}
