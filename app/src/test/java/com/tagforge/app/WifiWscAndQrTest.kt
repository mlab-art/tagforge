package com.tagforge.app

import com.tagforge.app.core.ndef.WifiWscEncoder
import com.tagforge.app.core.wifi.WifiQrParser
import com.tagforge.app.core.wifi.WifiSecurityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiWscAndQrTest {

    @Test
    fun wscEncodeDecodeRoundTripPreservesSsidPasswordAndSecurity() {
        val encoded = WifiWscEncoder.encode(
            ssid = "Дом_5GHz",
            password = "SuperSecret!2026",
            security = WifiSecurityType.WPA2_PSK
        )
        // Verify WSC Version 1.0 TLV (0x104A, len=1, val=0x10) followed by Credential TLV (0x100E)
        assertEquals(0x10.toByte(), encoded[0])
        assertEquals(0x4A.toByte(), encoded[1])
        assertEquals(0x00.toByte(), encoded[2])
        assertEquals(0x01.toByte(), encoded[3])
        assertEquals(0x10.toByte(), encoded[4])
        assertEquals(0x10.toByte(), encoded[5])
        assertEquals(0x0E.toByte(), encoded[6])

        val decoded = WifiWscEncoder.decode(encoded)

        assertNotNull(decoded)
        assertEquals("Дом_5GHz", decoded!!.ssid)
        assertEquals("SuperSecret!2026", decoded.password)
        assertEquals(WifiSecurityType.WPA2_PSK, decoded.security)
        assertEquals("AES (CCMP)", decoded.encryptionLabel)
    }

    @Test
    fun wscOpenNetworkOmitsPassword() {
        val encoded = WifiWscEncoder.encode(
            ssid = "CoffeeGuest",
            password = "should_be_ignored",
            security = WifiSecurityType.OPEN
        )
        val decoded = WifiWscEncoder.decode(encoded)

        assertNotNull(decoded)
        assertEquals("CoffeeGuest", decoded!!.ssid)
        assertEquals("", decoded.password)
        assertEquals(WifiSecurityType.OPEN, decoded.security)
    }

    @Test
    fun parsesAndroidShareWifiQrWithEscapedSpecialCharacters() {
        val qr = """WIFI:T:WPA;S:Artur\;Home\:5G;P:p@ss\\word\;123;H:true;;"""
        val parsed = WifiQrParser.parse(qr)

        assertNotNull(parsed)
        assertEquals("Artur;Home:5G", parsed!!.ssid)
        assertEquals("p@ss\\word;123", parsed.password)
        assertEquals(WifiSecurityType.WPA2_PSK, parsed.security)
        assertTrue(parsed.isHidden)
    }

    @Test
    fun parsesWpa3SaeAndOpenWifiQr() {
        val wpa3 = WifiQrParser.parse("WIFI:T:SAE;S:Mesh6E;P:ultra_key;H:false;;")
        assertNotNull(wpa3)
        assertEquals(WifiSecurityType.WPA2_WPA3_PSK, wpa3!!.security)
        assertFalse(wpa3.isHidden)

        val open = WifiQrParser.parse("WIFI:T:nopass;S:AirportFree;;")
        assertNotNull(open)
        assertEquals(WifiSecurityType.OPEN, open!!.security)
        assertEquals("", open.password)
    }

    @Test
    fun rejectsNonWifiQrString() {
        assertNull(WifiQrParser.parse("https://example.com"))
    }
}
