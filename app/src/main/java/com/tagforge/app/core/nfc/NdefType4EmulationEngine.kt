package com.tagforge.app.core.nfc

/**
 * Pure Kotlin NFC Forum Type 4 Tag (Mapping Version 2.0) APDU state machine.
 *
 * Compatible with Android NFC readers (Wi-Fi WSC, vCard, URL, Text, AAR)
 * and iPhone Background Tag Reading (URL NDEF records).
 */
class NdefType4EmulationEngine {

    enum class Signal {
        NONE,
        PEER_CONNECTED,
        TRANSFER_COMPLETE
    }

    data class ApduResult(
        val responseApdu: ByteArray,
        val signal: Signal = Signal.NONE
    )

    private enum class SelectedFile {
        NONE,
        CC,
        NDEF
    }

    @Volatile
    private var selectedFile: SelectedFile = SelectedFile.NONE

    @Volatile
    private var hasCompletedCurrentSession: Boolean = false

    fun resetSession() {
        selectedFile = SelectedFile.NONE
        hasCompletedCurrentSession = false
    }

    /**
     * Processes an incoming ISO 7816-4 C-APDU against the currently active [ndefMessageBytes].
     * When [ndefMessageBytes] is null or empty (Touch Share not armed), responds with 6A 82
     * immediately so the service never interferes with payment/transit cards.
     */
    fun processCommand(commandApdu: ByteArray?, ndefMessageBytes: ByteArray?): ApduResult {
        if (commandApdu == null || commandApdu.size < 4) {
            return ApduResult(SW_WRONG_LENGTH)
        }
        if (ndefMessageBytes == null || ndefMessageBytes.isEmpty()) {
            resetSession()
            return ApduResult(SW_FILE_NOT_FOUND)
        }

        val cla = commandApdu[0].toInt() and 0xFF
        val ins = commandApdu[1].toInt() and 0xFF
        val p1 = commandApdu[2].toInt() and 0xFF
        val p2 = commandApdu[3].toInt() and 0xFF

        if (cla != 0x00) {
            return ApduResult(SW_CLA_NOT_SUPPORTED)
        }

        return when (ins) {
            0xA4 -> handleSelect(commandApdu, p1, p2)
            0xB0 -> handleReadBinary(commandApdu, p1, p2, ndefMessageBytes)
            0xD6 -> ApduResult(SW_SECURITY_STATUS_NOT_SATISFIED) // Read-only emulated tag
            else -> ApduResult(SW_INS_NOT_SUPPORTED)
        }
    }

    private fun handleSelect(apdu: ByteArray, p1: Int, p2: Int): ApduResult {
        if (apdu.size < 5) return ApduResult(SW_WRONG_LENGTH)
        val lc = apdu[4].toInt() and 0xFF
        if (apdu.size < 5 + lc) return ApduResult(SW_WRONG_LENGTH)
        val data = apdu.copyOfRange(5, 5 + lc)

        // SELECT NDEF Tag Application by AID (P1 = 0x04)
        if (p1 == 0x04 && p2 == 0x00) {
            return if (data.contentEquals(NDEF_TAG_APP_AID)) {
                selectedFile = SelectedFile.NONE
                hasCompletedCurrentSession = false
                ApduResult(SW_OK, Signal.PEER_CONNECTED)
            } else {
                selectedFile = SelectedFile.NONE
                ApduResult(SW_FILE_NOT_FOUND)
            }
        }

        // SELECT EF by File ID (P1 = 0x00, P2 = 0x0C or 0x00)
        if (p1 == 0x00 && (p2 == 0x0C || p2 == 0x00)) {
            return when {
                data.contentEquals(CC_FILE_ID) -> {
                    selectedFile = SelectedFile.CC
                    ApduResult(SW_OK)
                }
                data.contentEquals(NDEF_FILE_ID) -> {
                    selectedFile = SelectedFile.NDEF
                    ApduResult(SW_OK)
                }
                else -> {
                    selectedFile = SelectedFile.NONE
                    ApduResult(SW_FILE_NOT_FOUND)
                }
            }
        }

        return ApduResult(SW_WRONG_PARAMETERS)
    }

    private fun handleReadBinary(
        apdu: ByteArray,
        p1: Int,
        p2: Int,
        ndefMessageBytes: ByteArray
    ): ApduResult {
        val fileBytes = when (selectedFile) {
            SelectedFile.CC -> CAPABILITY_CONTAINER
            SelectedFile.NDEF -> buildNdefFile(ndefMessageBytes)
            SelectedFile.NONE -> return ApduResult(SW_CONDITIONS_NOT_SATISFIED)
        }

        val offset = (p1 shl 8) or p2
        val expectedLength = parseReadBinaryLe(apdu) ?: return ApduResult(SW_WRONG_LENGTH)

        if (offset < 0 || offset > fileBytes.size) {
            return ApduResult(SW_WRONG_PARAMETERS)
        }

        val available = fileBytes.size - offset
        val lengthToRead = minOf(expectedLength, available).coerceAtLeast(0)
        val response = ByteArray(lengthToRead + 2)
        if (lengthToRead > 0) {
            System.arraycopy(fileBytes, offset, response, 0, lengthToRead)
        }
        response[lengthToRead] = 0x90.toByte()
        response[lengthToRead + 1] = 0x00.toByte()

        val signal = if (
            selectedFile == SelectedFile.NDEF &&
            !hasCompletedCurrentSession &&
            fileBytes.size > 2 &&
            offset + lengthToRead >= fileBytes.size
        ) {
            hasCompletedCurrentSession = true
            Signal.TRANSFER_COMPLETE
        } else {
            Signal.NONE
        }

        return ApduResult(response, signal)
    }

    private fun parseReadBinaryLe(apdu: ByteArray): Int? = when (apdu.size) {
        // Short Le (1 byte): 0x00 encodes 256
        5 -> {
            val raw = apdu[4].toInt() and 0xFF
            if (raw == 0) 256 else raw
        }
        // Extended Le (3 bytes: 0x00, LeHi, LeLo): 0x0000 encodes 65536
        7 -> {
            if (apdu[4].toInt() != 0) null
            else {
                val raw = ((apdu[5].toInt() and 0xFF) shl 8) or (apdu[6].toInt() and 0xFF)
                if (raw == 0) 65536 else raw
            }
        }
        else -> null
    }

    companion object {
        /** Standard NFC Forum Type 4 Tag NDEF Application AID (v2.0). */
        val NDEF_TAG_APP_AID = byteArrayOf(
            0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01
        )

        val CC_FILE_ID = byteArrayOf(0xE1.toByte(), 0x03)
        val NDEF_FILE_ID = byteArrayOf(0xE1.toByte(), 0x04)

        /** 15-byte Capability Container (Mapping v2.0, MLe=246, Max NDEF=32767, Read-Only). */
        val CAPABILITY_CONTAINER = byteArrayOf(
            0x00, 0x0F,             // CCLEN = 15
            0x20,                   // Mapping Version 2.0
            0x00, 0xF6.toByte(),    // MLe = 246 bytes
            0x00, 0xF6.toByte(),    // MLc = 246 bytes
            0x04,                   // NDEF File Control TLV
            0x06,                   // TLV Length = 6
            0xE1.toByte(), 0x04,    // NDEF File ID = E104
            0x7F, 0xFF.toByte(),    // Max NDEF file size = 32767 bytes
            0x00,                   // Read access: open
            0xFF.toByte()           // Write access: denied (read-only)
        )

        val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        val SW_WRONG_LENGTH = byteArrayOf(0x67, 0x00)
        val SW_SECURITY_STATUS_NOT_SATISFIED = byteArrayOf(0x69, 0x82.toByte())
        val SW_CONDITIONS_NOT_SATISFIED = byteArrayOf(0x69, 0x85.toByte())
        val SW_FILE_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        val SW_WRONG_PARAMETERS = byteArrayOf(0x6A, 0x86.toByte())
        val SW_INS_NOT_SUPPORTED = byteArrayOf(0x6D, 0x00)
        val SW_CLA_NOT_SUPPORTED = byteArrayOf(0x6E, 0x00)

        fun buildNdefFile(ndefMessageBytes: ByteArray): ByteArray {
            val len = ndefMessageBytes.size
            val file = ByteArray(len + 2)
            file[0] = ((len ushr 8) and 0xFF).toByte()
            file[1] = (len and 0xFF).toByte()
            System.arraycopy(ndefMessageBytes, 0, file, 2, len)
            return file
        }
    }
}
