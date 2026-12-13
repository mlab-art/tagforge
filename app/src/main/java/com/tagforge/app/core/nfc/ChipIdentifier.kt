package com.tagforge.app.core.nfc

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV

/**
 * Identifies NFC chip model, family, ATQA/SAK, and user memory capacity.
 * Uses NXP GET_VERSION (0x60) when safe on Type 2 NfcA tags to accurately distinguish
 * NTAG213 (144 B), NTAG215 (504 B), NTAG216 (888 B), and Ultralight EV1.
 */
object ChipIdentifier {

    fun identify(tag: Tag, ndefMaxSize: Int? = null): ChipInfo {
        val techs = tag.techList.map { it.substringAfterLast('.') }
        val nfcA = NfcA.get(tag)
        val atqaHex = nfcA?.atqa?.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        val sakInt = nfcA?.sak?.toInt()?.and(0xFF)
        val sakHex = sakInt?.let { "0x%02X".format(it) }

        // 1. Try NXP GET_VERSION on Type 2 tags (SAK == 0x00 and MifareUltralight/NfcA)
        if (nfcA != null && sakInt == 0x00) {
            val nxpVersion = tryReadNxpGetVersion(nfcA)
            if (nxpVersion != null) {
                return nxpVersion.copy(
                    technologies = techs,
                    atqaHex = atqaHex,
                    sakHex = sakHex
                )
            }
        }

        // 2. MIFARE Classic
        val mifareClassic = MifareClassic.get(tag)
        if (mifareClassic != null) {
            val (name, mem) = when (mifareClassic.size) {
                MifareClassic.SIZE_MINI -> "MIFARE Classic Mini" to 320
                MifareClassic.SIZE_1K -> "MIFARE Classic 1K" to 716
                MifareClassic.SIZE_2K -> "MIFARE Classic 2K" to 1432
                MifareClassic.SIZE_4K -> "MIFARE Classic 4K" to 3356
                else -> "MIFARE Classic" to mifareClassic.size
            }
            return ChipInfo(
                displayName = name,
                family = "MIFARE Classic",
                technologies = techs,
                atqaHex = atqaHex,
                sakHex = sakHex,
                detectedUserMemoryBytes = mem
            )
        }

        // 3. MIFARE Ultralight / NTAG fallback via NDEF maxSize or Ultralight type
        val ultralight = MifareUltralight.get(tag)
        if (ultralight != null) {
            val resolved = inferNtagFromCapacity(ndefMaxSize, ultralight.type)
            return ChipInfo(
                displayName = resolved.first,
                family = "NFC Forum Type 2 (NTAG / Ultralight)",
                technologies = techs,
                atqaHex = atqaHex,
                sakHex = sakHex,
                detectedUserMemoryBytes = resolved.second
            )
        }

        // 4. ISO-DEP (DESFire / NTAG 424 DNA / JavaCard / Android HCE)
        if (IsoDep.get(tag) != null) {
            val name = when {
                sakInt == 0x20 && tag.id.size == 4 && (tag.id[0].toInt() and 0xFF) == 0x08 ->
                    "ISO-DEP / HCE (Эмуляция)"
                sakInt == 0x20 -> "MIFARE DESFire / NTAG 424 / ISO-DEP"
                else -> "ISO 14443-4 (ISO-DEP)"
            }
            return ChipInfo(
                displayName = name,
                family = "NFC Forum Type 4 (ISO-DEP)",
                technologies = techs,
                atqaHex = atqaHex,
                sakHex = sakHex,
                detectedUserMemoryBytes = ndefMaxSize ?: 0
            )
        }

        // 5. FeliCa (NfcF)
        if (NfcF.get(tag) != null) {
            return ChipInfo(
                displayName = "Sony FeliCa (JIS X 6319-4)",
                family = "NFC Forum Type 3 (FeliCa)",
                technologies = techs,
                detectedUserMemoryBytes = ndefMaxSize ?: 0
            )
        }

        // 6. ISO 15693 (NfcV / ICODE SLIX)
        if (NfcV.get(tag) != null) {
            return ChipInfo(
                displayName = "ISO 15693 / ICODE SLIX",
                family = "NFC Forum Type 5 (ISO 15693)",
                technologies = techs,
                detectedUserMemoryBytes = ndefMaxSize ?: 0
            )
        }

        // 7. ISO 14443-B
        if (NfcB.get(tag) != null) {
            return ChipInfo(
                displayName = "ISO 14443-3B",
                family = "NFC-B",
                technologies = techs,
                detectedUserMemoryBytes = ndefMaxSize ?: 0
            )
        }

        // 8. Generic NDEF / NfcA
        val ndef = Ndef.get(tag)
        return ChipInfo(
            displayName = if (nfcA != null) "ISO 14443-3A (NFC-A)" else "NFC-метка",
            family = ndef?.type ?: techs.firstOrNull() ?: "Unknown",
            technologies = techs,
            atqaHex = atqaHex,
            sakHex = sakHex,
            detectedUserMemoryBytes = ndefMaxSize ?: 0
        )
    }

    /**
     * Sends NXP GET_VERSION (0x60) command to distinguish exact NTAG21x / Ultralight EV1 chips.
     * Byte layout (8 bytes):
     * [0]=0x00 fixed, [1]=vendor(0x04 NXP), [2]=productType(0x04 NTAG, 0x03 UL EV1),
     * [3]=productSubtype, [4]=majorVer, [5]=minorVer, [6]=storageSize, [7]=protocolType
     */
    private fun tryReadNxpGetVersion(nfcA: NfcA): ChipInfo? {
        return try {
            nfcA.connect()
            val response = nfcA.transceive(byteArrayOf(0x60))
            if (response.size == 8 && response[1] == 0x04.toByte()) {
                parseNxpVersionBytes(response)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { nfcA.close() }
        }
    }

    internal fun parseNxpVersionBytes(version: ByteArray): ChipInfo? {
        if (version.size < 8) return null
        val vendor = version[1].toInt() and 0xFF
        val productType = version[2].toInt() and 0xFF
        val storageSize = version[6].toInt() and 0xFF

        if (vendor != 0x04) return null

        return when (productType) {
            0x04 -> when (storageSize) {
                0x0F -> ChipInfo("NTAG213", "NXP NTAG21x (Type 2)", emptyList(), detectedUserMemoryBytes = 144)
                0x11 -> ChipInfo("NTAG215", "NXP NTAG21x (Type 2)", emptyList(), detectedUserMemoryBytes = 504)
                0x13 -> ChipInfo("NTAG216", "NXP NTAG21x (Type 2)", emptyList(), detectedUserMemoryBytes = 888)
                0x0B -> ChipInfo("NTAG210", "NXP NTAG21x (Type 2)", emptyList(), detectedUserMemoryBytes = 48)
                0x0E -> ChipInfo("NTAG212", "NXP NTAG21x (Type 2)", emptyList(), detectedUserMemoryBytes = 128)
                0x15 -> ChipInfo("NTAG I2C 1K", "NXP NTAG I2C", emptyList(), detectedUserMemoryBytes = 888)
                0x17 -> ChipInfo("NTAG I2C 2K", "NXP NTAG I2C", emptyList(), detectedUserMemoryBytes = 1904)
                else -> ChipInfo("NXP NTAG (0x%02X)".format(storageSize), "NXP NTAG", emptyList(), detectedUserMemoryBytes = 0)
            }
            0x03 -> when (storageSize) {
                0x0B -> ChipInfo("MIFARE Ultralight EV1 (MF0UL11)", "MIFARE Ultralight", emptyList(), detectedUserMemoryBytes = 48)
                0x0E -> ChipInfo("MIFARE Ultralight EV1 (MF0UL21)", "MIFARE Ultralight", emptyList(), detectedUserMemoryBytes = 128)
                else -> ChipInfo("MIFARE Ultralight EV1", "MIFARE Ultralight", emptyList(), detectedUserMemoryBytes = 128)
            }
            else -> null
        }
    }

    private fun inferNtagFromCapacity(ndefMaxSize: Int?, ultralightType: Int): Pair<String, Int> {
        if (ndefMaxSize != null && ndefMaxSize > 0) {
            return when {
                ndefMaxSize in 130..150 -> "NTAG213" to 144
                ndefMaxSize in 480..512 -> "NTAG215" to 504
                ndefMaxSize in 850..900 -> "NTAG216" to 888
                ndefMaxSize in 40..64 -> "MIFARE Ultralight" to 48
                ndefMaxSize in 135..192 && ultralightType == MifareUltralight.TYPE_ULTRALIGHT_C ->
                    "MIFARE Ultralight C" to 144
                else -> "MIFARE Ultralight / NTAG" to ndefMaxSize
            }
        }
        return when (ultralightType) {
            MifareUltralight.TYPE_ULTRALIGHT_C -> "MIFARE Ultralight C" to 144
            MifareUltralight.TYPE_ULTRALIGHT -> "MIFARE Ultralight / NTAG" to 48
            else -> "NFC Forum Type 2" to 0
        }
    }
}
