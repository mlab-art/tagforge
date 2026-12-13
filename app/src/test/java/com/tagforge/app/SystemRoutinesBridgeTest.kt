package com.tagforge.app

import com.tagforge.app.core.automation.SystemBridgeSignal
import com.tagforge.app.core.automation.SystemRoutinesBridgeCapability
import com.tagforge.app.core.automation.SystemRoutinesBridgeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemRoutinesBridgeTest {

    @Test
    fun mapsAllowlistedWifiAndBluetoothSignalsWithUniqueIds() {
        assertEquals(SystemBridgeSignal.WIFI_ON, SystemRoutinesBridgeSpec.signalFor("wifi", true))
        assertEquals(SystemBridgeSignal.WIFI_OFF, SystemRoutinesBridgeSpec.signalFor("WIFI", false))
        assertEquals(SystemBridgeSignal.BT_ON, SystemRoutinesBridgeSpec.signalFor("bluetooth", true))
        assertEquals(SystemBridgeSignal.BT_OFF, SystemRoutinesBridgeSpec.signalFor("Bluetooth", false))

        // Strict allowlist rejects unknown kinds
        assertNull(SystemRoutinesBridgeSpec.signalFor("", true))
        assertNull(SystemRoutinesBridgeSpec.signalFor("airplane", false))
        assertNull(SystemRoutinesBridgeSpec.signalFor("rm -rf /", true))

        val ids = SystemBridgeSignal.entries.map { it.notificationId }.toSet()
        val codes = SystemBridgeSignal.entries.map { it.code }.toSet()
        val assets = SystemBridgeSignal.entries.map { it.samsungAssetFileName }.toSet()
        assertEquals(4, ids.size)
        assertEquals(4, codes.size)
        assertEquals(4, assets.size)
        assertTrue(codes.all { it.startsWith("TF:") })
        assertTrue(assets.all { it.endsWith(".rtn") })
    }

    @Test
    fun resolvesBridgeCapabilityAcrossAndroidAndOneUiGenerations() {
        // Android 8 & 9 (API 26–28): direct OS Wi-Fi & Bluetooth toggles work without bridge
        assertEquals(
            SystemRoutinesBridgeCapability.DIRECT_OS_SUPPORTED,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 26, hasSamsungRoutines = true, canImportRtnFile = false)
        )
        assertEquals(
            SystemRoutinesBridgeCapability.DIRECT_OS_SUPPORTED,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 28, hasSamsungRoutines = false, canImportRtnFile = false)
        )

        // Samsung One UI 7 / 8 (Android 15 / 16) with native `.rtn` import
        assertEquals(
            SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 35, hasSamsungRoutines = true, canImportRtnFile = true)
        )
        assertEquals(
            SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 36, hasSamsungRoutines = true, canImportRtnFile = true)
        )

        // Older Samsung One UI 2 – 6.1 (Android 10 – 14) without `.rtn` import: fallback to manual TF:* codes
        assertEquals(
            SystemRoutinesBridgeCapability.SAMSUNG_MANUAL_CODES,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 29, hasSamsungRoutines = true, canImportRtnFile = false)
        )
        assertEquals(
            SystemRoutinesBridgeCapability.SAMSUNG_MANUAL_CODES,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 34, hasSamsungRoutines = true, canImportRtnFile = false)
        )

        // Non-Samsung Android 10+: MacroDroid / Tasker manual TF:* codes
        assertEquals(
            SystemRoutinesBridgeCapability.THIRD_PARTY_MANUAL_CODES,
            SystemRoutinesBridgeSpec.resolveCapability(sdkInt = 34, hasSamsungRoutines = false, canImportRtnFile = false)
        )
    }
}
