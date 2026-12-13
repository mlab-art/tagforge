package com.tagforge.app

import com.tagforge.app.core.nfc.ChipInfo
import com.tagforge.app.core.nfc.NfcTagWriter
import com.tagforge.app.core.nfc.Type2ErasePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcTagEraseTest {

    @Test
    fun computesSafePageRangeForNtag213_215_216() {
        val ntag213 = ChipInfo("NTAG213", "NXP NTAG21x", emptyList(), detectedUserMemoryBytes = 144)
        val cc213 = byteArrayOf(0xE1.toByte(), 0x10, 0x12, 0x00)
        val plan213 = NfcTagWriter.computeSafeType2UserPageRange(ntag213, cc213) as Type2ErasePlan.Wipe
        assertEquals(4..39, plan213.pageRange)

        val ntag215 = ChipInfo("NTAG215", "NXP NTAG21x", emptyList(), detectedUserMemoryBytes = 504)
        val cc215 = byteArrayOf(0xE1.toByte(), 0x10, 0x3E, 0x00)
        val plan215 = NfcTagWriter.computeSafeType2UserPageRange(ntag215, cc215) as Type2ErasePlan.Wipe
        assertEquals(4..127, plan215.pageRange)

        val ntag216 = ChipInfo("NTAG216", "NXP NTAG21x", emptyList(), detectedUserMemoryBytes = 888)
        val cc216 = byteArrayOf(0xE1.toByte(), 0x10, 0x6D, 0x00)
        val plan216 = NfcTagWriter.computeSafeType2UserPageRange(ntag216, cc216) as Type2ErasePlan.Wipe
        assertEquals(4..221, plan216.pageRange)
    }

    @Test
    fun detectsReadOnlyCapabilityContainerAndRejectsWrite() {
        val ntag213 = ChipInfo("NTAG213", "NXP NTAG21x", emptyList(), detectedUserMemoryBytes = 144)
        val readOnlyCc = byteArrayOf(0xE1.toByte(), 0x10, 0x12, 0x0F)
        val plan = NfcTagWriter.computeSafeType2UserPageRange(ntag213, readOnlyCc)
        assertTrue(plan is Type2ErasePlan.ReadOnly)
    }

    @Test
    fun rejectsNonNdefMagicAndNtagI2CForRawZeroFill() {
        val unknown = ChipInfo("MIFARE Ultralight", "Type 2", emptyList(), detectedUserMemoryBytes = 48)
        val nonNdefCc = byteArrayOf(0x00, 0x00, 0x00, 0x00)
        assertTrue(NfcTagWriter.computeSafeType2UserPageRange(unknown, nonNdefCc) is Type2ErasePlan.Unsupported)

        val i2c = ChipInfo("NTAG I2C 1K", "NXP NTAG I2C", emptyList(), detectedUserMemoryBytes = 888)
        val validCc = byteArrayOf(0xE1.toByte(), 0x10, 0x6D, 0x00)
        assertTrue(NfcTagWriter.computeSafeType2UserPageRange(i2c, validCc) is Type2ErasePlan.Unsupported)
    }

    @Test
    fun detectsAllZeroPagesForSmartZeroFillSkip() {
        val block = byteArrayOf(
            0x00, 0x00, 0x00, 0x00, // page 0: all zero
            0x03, 0x00, 0xFE.toByte(), 0x00, // page 1: non-zero
            0x00, 0x00, 0x00, 0x01, // page 2: trailing non-zero byte
            0x00, 0x00, 0x00, 0x00  // page 3: all zero
        )
        assertTrue(NfcTagWriter.isPageAllZero(block, 0))
        assertTrue(!NfcTagWriter.isPageAllZero(block, 4))
        assertTrue(!NfcTagWriter.isPageAllZero(block, 8))
        assertTrue(NfcTagWriter.isPageAllZero(block, 12))
    }
}
