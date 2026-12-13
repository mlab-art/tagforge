package com.tagforge.app

import com.tagforge.app.core.ndef.BluetoothOobEncoder
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.nfc.NtagChipLayout
import com.tagforge.app.core.nfc.NtagPasswordManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothAndNtagPasswordTest {

    @Test
    fun bluetoothMacNormalizationHandlesFormatsAndRejectsInvalid() {
        assertEquals("AA:BB:CC:DD:EE:FF", BluetoothOobEncoder.normalizeMac("aa:bb:cc:dd:ee:ff"))
        assertEquals("01:23:45:67:89:AB", BluetoothOobEncoder.normalizeMac("01-23-45-67-89-ab"))
        assertEquals("DE:AD:BE:EF:10:20", BluetoothOobEncoder.normalizeMac("deadbeef1020"))
        assertEquals("DE:AD:BE:EF:10:20", BluetoothOobEncoder.normalizeMac(" DE AD BE EF 10 20 "))

        assertNull(BluetoothOobEncoder.normalizeMac("AA:BB:CC"))
        assertNull(BluetoothOobEncoder.normalizeMac("GG:BB:CC:DD:EE:FF"))
        assertFalse(BluetoothOobEncoder.isValidMac(""))
        assertTrue(BluetoothOobEncoder.isValidMac("12:34:56:78:9A:BC"))
    }

    @Test
    fun bluetoothOobEncodesLittleEndianLengthAndReversedMacWithoutName() {
        val encoded = BluetoothOobEncoder.encode("AA:BB:CC:DD:EE:FF", "")
        assertNotNull(encoded)
        encoded!!

        // Total length = 8 bytes (LE: 0x08, 0x00) + reversed BD_ADDR (FF EE DD CC BB AA)
        assertArrayEquals(
            byteArrayOf(
                0x08.toByte(), 0x00.toByte(),
                0xFF.toByte(), 0xEE.toByte(), 0xDD.toByte(), 0xCC.toByte(), 0xBB.toByte(), 0xAA.toByte()
            ),
            encoded
        )

        val decoded = BluetoothOobEncoder.decode(encoded)
        assertNotNull(decoded)
        assertEquals("AA:BB:CC:DD:EE:FF", decoded!!.macAddress)
        assertEquals("", decoded.deviceName)
    }

    @Test
    fun bluetoothOobRoundTripPreservesLatinAndCyrillicNamesAndTruncatesSafely() {
        val encoded = BluetoothOobEncoder.encode("01:23:45:67:89:AB", "Колонка JBL")
        assertNotNull(encoded)
        encoded!!

        // Byte 9 must be AD Type 0x09 (Complete Local Name)
        assertEquals(0x09.toByte(), encoded[9])
        val decoded = BluetoothOobEncoder.decode(encoded)
        assertNotNull(decoded)
        assertEquals("01:23:45:67:89:AB", decoded!!.macAddress)
        assertEquals("Колонка JBL", decoded.deviceName)

        // Very long Cyrillic name must truncate on UTF-8 codepoint boundaries (<= 48 UTF-8 bytes)
        val longName = "Я".repeat(40) // 80 UTF-8 bytes
        val longEncoded = BluetoothOobEncoder.encode("11:22:33:44:55:66", longName)!!
        val longDecoded = BluetoothOobEncoder.decode(longEncoded)!!
        assertEquals("11:22:33:44:55:66", longDecoded.macAddress)
        assertTrue(longDecoded.deviceName.toByteArray(Charsets.UTF_8).size <= 48)
        assertEquals("Я".repeat(24), longDecoded.deviceName)
    }

    @Test
    fun bluetoothNdefByteEstimateFitsNtag213AndRejectsInvalidMac() {
        val invalid = NdefPayloadBuilder.estimateBytes(
            NdefDraft.BluetoothPairing(macAddress = "not-a-mac", deviceName = "Speaker")
        )
        assertEquals(0, invalid.totalTagBytes)

        val valid = NdefPayloadBuilder.estimateBytes(
            NdefDraft.BluetoothPairing(macAddress = "AA:BB:CC:DD:EE:FF", deviceName = "JBL Flip 6")
        )
        assertTrue("Bluetooth OOB record should have non-zero bytes", valid.totalTagBytes > 0)
        assertTrue("Bluetooth OOB record should fit NTAG213 (137 B)", valid.fits(NtagTarget.NTAG213))
    }

    @Test
    fun ntagPasswordValidationAcceptsExactFourPrintableAsciiOnly() {
        assertTrue(NtagPasswordManager.isValidPassword("1234"))
        assertTrue(NtagPasswordManager.isValidPassword("Ab9!"))
        assertArrayEquals(
            byteArrayOf('T'.code.toByte(), 'F'.code.toByte(), '9'.code.toByte(), '9'.code.toByte()),
            NtagPasswordManager.encodePasswordBytes("TF99")
        )

        assertFalse(NtagPasswordManager.isValidPassword(""))
        assertFalse(NtagPasswordManager.isValidPassword("123"))
        assertFalse(NtagPasswordManager.isValidPassword("12345"))
        assertFalse(NtagPasswordManager.isValidPassword("12 4"))
        assertFalse(NtagPasswordManager.isValidPassword("паро"))
        assertNull(NtagPasswordManager.encodePasswordBytes("тест"))
    }

    @Test
    fun ntagLayoutResolutionMapsAllChipsAndDatasheetPagesAccurately() {
        assertEquals(NtagChipLayout.NTAG213, NtagPasswordManager.resolveLayout(ccByte2 = 0x12))
        assertEquals(NtagChipLayout.NTAG215, NtagPasswordManager.resolveLayout(ccByte2 = 0x3E))
        assertEquals(NtagChipLayout.NTAG216, NtagPasswordManager.resolveLayout(ccByte2 = 0x6D))

        assertEquals(NtagChipLayout.NTAG213, NtagPasswordManager.resolveLayout(versionStorageByte = 0x0F))
        assertEquals(NtagChipLayout.NTAG215, NtagPasswordManager.resolveLayout(versionStorageByte = 0x11))
        assertEquals(NtagChipLayout.NTAG216, NtagPasswordManager.resolveLayout(versionStorageByte = 0x13))

        assertEquals(NtagChipLayout.NTAG213, NtagPasswordManager.resolveLayout(ndefMaxSize = 137))
        assertEquals(NtagChipLayout.NTAG215, NtagPasswordManager.resolveLayout(ndefMaxSize = 492))
        assertEquals(NtagChipLayout.NTAG216, NtagPasswordManager.resolveLayout(ndefMaxSize = 868))

        assertNull(NtagPasswordManager.resolveLayout(ccByte2 = 0x06, ndefMaxSize = 48))

        // Datasheet page addresses for NXP NTAG213 / 215 / 216
        assertEquals(41, NtagChipLayout.NTAG213.cfg0Page)
        assertEquals(44, NtagChipLayout.NTAG213.packPage)
        assertEquals(131, NtagChipLayout.NTAG215.cfg0Page)
        assertEquals(134, NtagChipLayout.NTAG215.packPage)
        assertEquals(227, NtagChipLayout.NTAG216.cfg0Page)
        assertEquals(230, NtagChipLayout.NTAG216.packPage)
    }

    @Test
    fun ntagRegisterBuildersEnforceReversibleWriteOnlyProtection() {
        val factoryCfg0 = byteArrayOf(0x04, 0x00, 0x00, 0xFF.toByte())
        assertFalse(NtagPasswordManager.isWriteProtected(factoryCfg0))

        val lockedCfg0 = NtagPasswordManager.buildWriteProtectCfg0(factoryCfg0)
        assertTrue(NtagPasswordManager.isWriteProtected(lockedCfg0))
        assertEquals(0x04.toByte(), lockedCfg0[3])
        // Mirror bytes 0..2 preserved untouched
        assertEquals(0x04.toByte(), lockedCfg0[0])

        val unlockedCfg0 = NtagPasswordManager.buildUnlockCfg0(lockedCfg0)
        assertFalse(NtagPasswordManager.isWriteProtected(unlockedCfg0))
        assertEquals(0xFF.toByte(), unlockedCfg0[3])

        // Existing CFG1 with PROT=1 (0x80), CFGLCK=1 (0x40), NFC_CNT_EN+PROT (0x18), AUTHLIM=5 (0x05)
        val dangerousCfg1 = byteArrayOf(0xDF.toByte(), 0x00, 0x00, 0x00)
        val safeCfg1 = NtagPasswordManager.buildSafeAccessCfg1(dangerousCfg1)
        val accessByte = safeCfg1[0].toInt() and 0xFF
        assertEquals("PROT bit must be 0 (write-only)", 0, accessByte and 0x80)
        assertEquals("CFGLCK bit must be 0 (reversible)", 0, accessByte and 0x40)
        assertEquals("AUTHLIM bits must be 0 (unlimited attempts)", 0, accessByte and 0x07)
        assertEquals("Counter bits 5..3 should be preserved", 0x18, accessByte and 0x38)
    }
}
