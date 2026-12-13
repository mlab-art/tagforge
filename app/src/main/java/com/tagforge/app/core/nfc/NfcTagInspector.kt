package com.tagforge.app.core.nfc

import android.nfc.NdefMessage
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV

/**
 * Inspects an Android NFC Tag obtained via enableReaderMode or NFC Intent.
 * Extracts UID (with Random UID analysis), exact chip model, memory stats, and parsed NDEF records.
 */
object NfcTagInspector {

    fun inspect(tag: Tag, fallbackNdefMessage: NdefMessage? = null): ScannedTagInfo {
        val rawId = tag.id ?: ByteArray(0)
        val isNfcA = NfcA.get(tag) != null
        val isNfcV = NfcV.get(tag) != null
        val isNfcF = NfcF.get(tag) != null

        val uidAnalysis = UidAnalyzer.analyze(
            uid = rawId,
            isIso14443A = isNfcA || (!isNfcV && !isNfcF),
            isIso15693 = isNfcV,
            isFeliCa = isNfcF
        )

        var ndefMessage: NdefMessage? = null
        var maxNdefBytes = 0
        var isWritable = false
        var canMakeReadOnly = false
        var isNdefFormatted = false
        var ndefType: String? = null

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            isNdefFormatted = true
            maxNdefBytes = ndef.maxSize
            isWritable = ndef.isWritable
            canMakeReadOnly = ndef.canMakeReadOnly()
            ndefType = ndef.type

            ndefMessage = try {
                ndef.connect()
                ndef.ndefMessage ?: ndef.cachedNdefMessage ?: fallbackNdefMessage
            } catch (_: Exception) {
                ndef.cachedNdefMessage ?: fallbackNdefMessage
            } finally {
                runCatching { ndef.close() }
            }
        } else {
            val formatable = NdefFormatable.get(tag)
            isWritable = formatable != null
            if (fallbackNdefMessage != null) {
                ndefMessage = fallbackNdefMessage
                isNdefFormatted = true
            }
        }

        // Identify chip (safe GET_VERSION happens AFTER Ndef close so transceive doesn't collide)
        val chipInfo = ChipIdentifier.identify(tag, ndefMaxSize = maxNdefBytes.takeIf { it > 0 })
        val usedBytes = if (NdefParser.isEffectivelyEmpty(ndefMessage)) {
            0
        } else {
            ndefMessage?.toByteArray()?.size ?: 0
        }
        val totalUserBytes = maxOf(chipInfo.detectedUserMemoryBytes, maxNdefBytes)
        val records = NdefParser.parseMessage(ndefMessage)

        val memoryInfo = NfcMemoryInfo(
            usedBytes = usedBytes,
            maxNdefBytes = maxNdefBytes,
            totalUserBytes = totalUserBytes,
            isWritable = isWritable,
            canMakeReadOnly = canMakeReadOnly,
            isNdefFormatted = isNdefFormatted,
            ndefType = ndefType
        )

        return ScannedTagInfo(
            uid = uidAnalysis,
            chip = chipInfo,
            memory = memoryInfo,
            records = records,
            scannedAtEpochMs = System.currentTimeMillis()
        )
    }
}
