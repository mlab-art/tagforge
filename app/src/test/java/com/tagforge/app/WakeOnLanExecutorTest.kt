package com.tagforge.app

import com.tagforge.app.core.automation.WakeOnLanExecutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WakeOnLanExecutorTest {

    @Test
    fun buildsValid102ByteMagicPacket() {
        val packet = WakeOnLanExecutor.buildMagicPacket("AA:BB:CC:DD:EE:FF")
        assertNotNull(packet)
        assertEquals(102, packet!!.size)

        // First 6 bytes must be 0xFF
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }

        // Next 16 repetitions of MAC
        val expectedMac = byteArrayOf(
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(),
            0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte()
        )
        for (rep in 0 until 16) {
            val offset = 6 + rep * 6
            for (b in 0 until 6) {
                assertEquals(expectedMac[b], packet[offset + b])
            }
        }
    }

    @Test
    fun acceptsDashAndPlainMacAndRejectsInvalidMac() {
        assertNotNull(WakeOnLanExecutor.buildMagicPacket("11-22-33-44-55-66"))
        assertNotNull(WakeOnLanExecutor.buildMagicPacket("112233445566"))
        assertNull(WakeOnLanExecutor.buildMagicPacket("ZZ:11:22:33:44:55"))
        assertNull(WakeOnLanExecutor.buildMagicPacket("11:22:33"))
    }
}
