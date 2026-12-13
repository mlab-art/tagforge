package com.tagforge.app

import com.tagforge.app.core.nfc.NdefType4EmulationEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream

class NdefType4EmulationEngineTest {

    private fun selectNdefAidApdu(): ByteArray = byteArrayOf(
        0x00, 0xA4.toByte(), 0x04, 0x00, 0x07,
        0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01,
        0x00
    )

    private fun selectFileApdu(fileId: ByteArray): ByteArray = byteArrayOf(
        0x00, 0xA4.toByte(), 0x00, 0x0C, 0x02,
        fileId[0], fileId[1]
    )

    private fun readBinaryShort(offset: Int, le: Int): ByteArray = byteArrayOf(
        0x00, 0xB0.toByte(),
        ((offset ushr 8) and 0xFF).toByte(),
        (offset and 0xFF).toByte(),
        (le and 0xFF).toByte()
    )

    private fun readBinaryExtended(offset: Int, le: Int): ByteArray = byteArrayOf(
        0x00, 0xB0.toByte(),
        ((offset ushr 8) and 0xFF).toByte(),
        (offset and 0xFF).toByte(),
        0x00,
        ((le ushr 8) and 0xFF).toByte(),
        (le and 0xFF).toByte()
    )

    @Test
    fun inactiveSessionReturnsFileNotFoundAndNeverInterferes() {
        val engine = NdefType4EmulationEngine()
        val result = engine.processCommand(selectNdefAidApdu(), ndefMessageBytes = null)
        assertArrayEquals(NdefType4EmulationEngine.SW_FILE_NOT_FOUND, result.responseApdu)
        assertEquals(NdefType4EmulationEngine.Signal.NONE, result.signal)
    }

    @Test
    fun fullType4HandshakeReadsCapabilityContainerAndChunkedNdefMessage() {
        val engine = NdefType4EmulationEngine()
        // Large 420-byte synthetic NDEF message requiring multi-chunk READ BINARY
        val payload = ByteArray(420) { i -> ((i * 31 + 7) and 0xFF).toByte() }

        // 1. SELECT NDEF Tag Application
        val selectAid = engine.processCommand(selectNdefAidApdu(), payload)
        assertArrayEquals(NdefType4EmulationEngine.SW_OK, selectAid.responseApdu)
        assertEquals(NdefType4EmulationEngine.Signal.PEER_CONNECTED, selectAid.signal)

        // 2. SELECT CC + READ BINARY CC (15 bytes)
        val selectCc = engine.processCommand(selectFileApdu(NdefType4EmulationEngine.CC_FILE_ID), payload)
        assertArrayEquals(NdefType4EmulationEngine.SW_OK, selectCc.responseApdu)

        val readCc = engine.processCommand(readBinaryShort(0, 15), payload)
        val ccData = readCc.responseApdu.copyOfRange(0, readCc.responseApdu.size - 2)
        val ccSw = readCc.responseApdu.copyOfRange(readCc.responseApdu.size - 2, readCc.responseApdu.size)
        assertArrayEquals(NdefType4EmulationEngine.SW_OK, ccSw)
        assertArrayEquals(NdefType4EmulationEngine.CAPABILITY_CONTAINER, ccData)
        assertEquals(NdefType4EmulationEngine.Signal.NONE, readCc.signal)

        // 3. SELECT NDEF File (E104)
        val selectNdef = engine.processCommand(selectFileApdu(NdefType4EmulationEngine.NDEF_FILE_ID), payload)
        assertArrayEquals(NdefType4EmulationEngine.SW_OK, selectNdef.responseApdu)

        // 4. Read 2-byte NLEN header
        val readNlen = engine.processCommand(readBinaryShort(0, 2), payload)
        assertEquals(4, readNlen.responseApdu.size)
        val nlen = ((readNlen.responseApdu[0].toInt() and 0xFF) shl 8) or (readNlen.responseApdu[1].toInt() and 0xFF)
        assertEquals(payload.size, nlen)
        assertEquals(NdefType4EmulationEngine.Signal.NONE, readNlen.signal)

        // 5. Read body in 180-byte chunks until completion
        val received = ByteArrayOutputStream()
        var offset = 2
        var completedSignals = 0
        while (offset < 2 + nlen) {
            val chunkLen = minOf(180, 2 + nlen - offset)
            val res = engine.processCommand(readBinaryShort(offset, chunkLen), payload)
            val dataLen = res.responseApdu.size - 2
            val sw = res.responseApdu.copyOfRange(dataLen, res.responseApdu.size)
            assertArrayEquals(NdefType4EmulationEngine.SW_OK, sw)
            received.write(res.responseApdu, 0, dataLen)
            if (res.signal == NdefType4EmulationEngine.Signal.TRANSFER_COMPLETE) {
                completedSignals++
            }
            offset += dataLen
        }

        assertArrayEquals(payload, received.toByteArray())
        assertEquals("TRANSFER_COMPLETE should fire exactly once when full payload is read", 1, completedSignals)
    }

    @Test
    fun supportsExtendedReadBinaryAndRejectsWriteCommands() {
        val engine = NdefType4EmulationEngine()
        val payload = "https://tagforge.app/hello".toByteArray(Charsets.UTF_8)

        engine.processCommand(selectNdefAidApdu(), payload)
        engine.processCommand(selectFileApdu(NdefType4EmulationEngine.NDEF_FILE_ID), payload)

        // Extended APDU reading entire NDEF file (2 + payload.size) in one shot
        val res = engine.processCommand(readBinaryExtended(0, payload.size + 2), payload)
        assertEquals(NdefType4EmulationEngine.Signal.TRANSFER_COMPLETE, res.signal)
        val body = res.responseApdu.copyOfRange(2, res.responseApdu.size - 2)
        assertArrayEquals(payload, body)

        // UPDATE BINARY (00 D6 ...) must be denied (Read-Only)
        val updateApdu = byteArrayOf(0x00, 0xD6.toByte(), 0x00, 0x00, 0x02, 0x00, 0x00)
        val writeRes = engine.processCommand(updateApdu, payload)
        assertArrayEquals(NdefType4EmulationEngine.SW_SECURITY_STATUS_NOT_SATISFIED, writeRes.responseApdu)
    }
}
