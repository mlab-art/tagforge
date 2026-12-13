package com.tagforge.app.core.wifi

enum class WifiSecurityType(
    val displayName: String,
    val qrToken: String
) {
    OPEN("Открытая (без пароля)", "nopass"),
    WEP("WEP", "WEP"),
    WPA_PSK("WPA Personal", "WPA"),
    WPA2_PSK("WPA2 Personal", "WPA"),
    WPA2_WPA3_PSK("WPA2 / WPA3 Personal", "SAE");

    val requiresPassword: Boolean
        get() = this != OPEN

    companion object {
        fun fromNameOrDefault(name: String): WifiSecurityType =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: WPA2_PSK

        fun fromScanCapabilities(capabilities: String): WifiSecurityType {
            val caps = capabilities.uppercase()
            return when {
                "SAE" in caps || "WPA3" in caps -> WPA2_WPA3_PSK
                "WPA2" in caps || "RSN" in caps -> WPA2_PSK
                "WPA" in caps -> WPA_PSK
                "WEP" in caps -> WEP
                else -> OPEN
            }
        }
    }
}

data class CurrentWifiInfo(
    val ssid: String?,
    val security: WifiSecurityType,
    val frequencyMhz: Int = 0,
    val rssiDbm: Int = 0,
    val isConnected: Boolean = false,
    val statusMessage: String? = null
)

data class NearbyWifiNetwork(
    val ssid: String,
    val bssid: String,
    val security: WifiSecurityType,
    val rssiDbm: Int,
    val frequencyMhz: Int
) {
    val bandLabel: String
        get() = when {
            frequencyMhz >= 5925 -> "6 ГГц"
            frequencyMhz >= 4900 -> "5 ГГц"
            frequencyMhz > 0 -> "2.4 ГГц"
            else -> ""
        }

    val signalStrengthLevel: Int
        get() = when {
            rssiDbm >= -55 -> 4
            rssiDbm >= -67 -> 3
            rssiDbm >= -78 -> 2
            else -> 1
        }
}

data class WifiQrData(
    val ssid: String,
    val password: String,
    val security: WifiSecurityType,
    val isHidden: Boolean = false
)

data class SavedWifiEntry(
    val id: Long,
    val ssid: String,
    val security: WifiSecurityType,
    val isHidden: Boolean,
    val requiresBiometricReveal: Boolean,
    val updatedAtEpochMs: Long
)
