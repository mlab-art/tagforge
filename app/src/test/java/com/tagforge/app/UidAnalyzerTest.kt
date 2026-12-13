package com.tagforge.app

import com.tagforge.app.core.nfc.ChipIdentifier
import com.tagforge.app.core.nfc.UidAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UidAnalyzerTest {

    @Test
    fun detectsIso14443RandomUidStartingWith0x08() {
        val uid = byteArrayOf(0x08, 0x3A, 0x7F, 0xC1.toByte())
        val analysis = UidAnalyzer.analyze(uid, isIso14443A = true)

        assertEquals("08:3A:7F:C1", analysis.uidHex)
        assertEquals(4, analysis.rawByteLength)
        assertTrue(analysis.isRandomUid)
        assertFalse(analysis.isStableForTriggers)
    }

    @Test
    fun identifiesStatic7ByteNxpUid() {
        val uid = byteArrayOf(0x04, 0xA2.toByte(), 0x1F, 0x9B.toByte(), 0x33, 0x80.toByte(), 0x01)
        val analysis = UidAnalyzer.analyze(uid, isIso14443A = true)

        assertEquals("04:A2:1F:9B:33:80:01", analysis.uidHex)
        assertEquals("NXP Semiconductors", analysis.manufacturer)
        assertFalse(analysis.isRandomUid)
        assertTrue(analysis.isStableForTriggers)
    }

    @Test
    fun rejectsAllZeroUid() {
        val uid = byteArrayOf(0x00, 0x00, 0x00, 0x00)
        val analysis = UidAnalyzer.analyze(uid)
        assertTrue(analysis.isRandomUid)
        assertFalse(analysis.isStableForTriggers)
    }

    @Test
    fun normalizesUidStringsConsistently() {
        assertEquals("04:A2:1F:9B", UidAnalyzer.normalizeUidHex("04a2-1f 9b"))
    }

    @Test
    fun identifiesNtag213_215_216FromNxpGetVersionResponse() {
        val ntag213 = ChipIdentifier.parseNxpVersionBytes(byteArrayOf(0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x0F, 0x03))
        val ntag215 = ChipIdentifier.parseNxpVersionBytes(byteArrayOf(0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x11, 0x03))
        val ntag216 = ChipIdentifier.parseNxpVersionBytes(byteArrayOf(0x00, 0x04, 0x04, 0x02, 0x01, 0x00, 0x13, 0x03))

        assertNotNull(ntag213)
        assertEquals("NTAG213", ntag213!!.displayName)
        assertEquals(144, ntag213.detectedUserMemoryBytes)

        assertNotNull(ntag215)
        assertEquals("NTAG215", ntag215!!.displayName)
        assertEquals(504, ntag215.detectedUserMemoryBytes)

        assertNotNull(ntag216)
        assertEquals("NTAG216", ntag216!!.displayName)
        assertEquals(888, ntag216.detectedUserMemoryBytes)
    }
}
