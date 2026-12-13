package com.tagforge.app.core.wifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Reads currently connected Wi-Fi network (SSID + security type) using API 31+ NetworkCallback
 * with FLAG_INCLUDE_LOCATION_INFO (and WifiManager fallback on API 26-30), plus scans nearby networks.
 */
class WifiEnvironmentProvider(private val context: Context) {

    private val wifiManager: WifiManager?
        get() = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val connectivityManager: ConnectivityManager?
        get() = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun hasWifiDiscoveryPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val nearbyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
            return fineGranted || nearbyGranted
        }
        return fineGranted
    }

    suspend fun getCurrentConnectedWifi(): CurrentWifiInfo = withContext(Dispatchers.IO) {
        if (!hasWifiDiscoveryPermission()) {
            return@withContext CurrentWifiInfo(
                ssid = null,
                security = WifiSecurityType.WPA2_PSK,
                isConnected = false,
                statusMessage = "Нужно разрешение на геолокацию / Wi-Fi рядом, чтобы определить SSID текущей сети"
            )
        }

        val wifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fetchWifiInfoViaNetworkCallback() ?: readLegacyWifiInfo()
        } else {
            readLegacyWifiInfo()
        }

        if (wifiInfo == null || wifiInfo.networkId == -1 && cleanSsid(wifiInfo.ssid) == null) {
            return@withContext CurrentWifiInfo(
                ssid = null,
                security = WifiSecurityType.WPA2_PSK,
                isConnected = false,
                statusMessage = "Нет активного Wi-Fi подключения или отключена системная геолокация"
            )
        }

        val ssid = cleanSsid(wifiInfo.ssid)
        val nearby = runCatching { readNearbyNetworksInternal(triggerScan = false) }.getOrDefault(emptyList())
        val security = resolveCurrentSecurity(wifiInfo, ssid, nearby)

        CurrentWifiInfo(
            ssid = ssid,
            security = security,
            frequencyMhz = wifiInfo.frequency,
            rssiDbm = wifiInfo.rssi,
            isConnected = ssid != null,
            statusMessage = if (ssid == null) {
                "Android скрыл SSID (<unknown ssid>). Включите «Геолокацию» в шторке системы и обновите."
            } else null
        )
    }

    suspend fun scanNearbyNetworks(triggerFreshScan: Boolean = true): List<NearbyWifiNetwork> =
        withContext(Dispatchers.IO) {
            if (!hasWifiDiscoveryPermission()) return@withContext emptyList()
            runCatching { readNearbyNetworksInternal(triggerScan = triggerFreshScan) }.getOrDefault(emptyList())
        }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun readNearbyNetworksInternal(triggerScan: Boolean): List<NearbyWifiNetwork> {
        val manager = wifiManager ?: return emptyList()
        if (triggerScan) {
            runCatching { manager.startScan() }
        }
        val rawResults = manager.scanResults ?: return emptyList()
        return rawResults
            .mapNotNull { sr ->
                val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sr.wifiSsid?.toString()?.trim()?.removeSurrounding("\"")
                } else {
                    sr.SSID?.trim()
                }
                if (ssid.isNullOrBlank()) return@mapNotNull null
                NearbyWifiNetwork(
                    ssid = ssid,
                    bssid = sr.BSSID.orEmpty(),
                    security = WifiSecurityType.fromScanCapabilities(sr.capabilities.orEmpty()),
                    rssiDbm = sr.level,
                    frequencyMhz = sr.frequency
                )
            }
            .groupBy { it.ssid }
            .mapNotNull { (_, group) -> group.maxByOrNull { it.rssiDbm } }
            .sortedByDescending { it.rssiDbm }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchWifiInfoViaNetworkCallback(): WifiInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val cm = connectivityManager ?: return null
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        return withTimeoutOrNull(1200L) {
            suspendCancellableCoroutine { cont ->
                val callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        val info = caps.transportInfo as? WifiInfo
                        if (cont.isActive) {
                            runCatching { cm.unregisterNetworkCallback(this) }
                            cont.resume(info)
                        }
                    }

                    override fun onUnavailable() {
                        if (cont.isActive) {
                            runCatching { cm.unregisterNetworkCallback(this) }
                            cont.resume(null)
                        }
                    }
                }

                runCatching {
                    cm.registerNetworkCallback(request, callback)
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }

                cont.invokeOnCancellation {
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun readLegacyWifiInfo(): WifiInfo? = runCatching { wifiManager?.connectionInfo }.getOrNull()

    private fun resolveCurrentSecurity(
        info: WifiInfo,
        ssid: String?,
        nearby: List<NearbyWifiNetwork>
    ): WifiSecurityType {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (info.currentSecurityType) {
                WifiInfo.SECURITY_TYPE_OPEN,
                WifiInfo.SECURITY_TYPE_OWE -> return WifiSecurityType.OPEN
                WifiInfo.SECURITY_TYPE_WEP -> return WifiSecurityType.WEP
                WifiInfo.SECURITY_TYPE_SAE,
                WifiInfo.SECURITY_TYPE_PSK -> {
                    // Cross-check nearby scan to see if WPA3 SAE or WPA2 PSK
                    val match = ssid?.let { s -> nearby.firstOrNull { it.ssid == s } }
                    if (match != null) return match.security
                    return if (info.currentSecurityType == WifiInfo.SECURITY_TYPE_SAE) {
                        WifiSecurityType.WPA2_WPA3_PSK
                    } else {
                        WifiSecurityType.WPA2_PSK
                    }
                }
            }
        }
        val match = ssid?.let { s -> nearby.firstOrNull { it.ssid == s } }
        return match?.security ?: WifiSecurityType.WPA2_PSK
    }

    private fun cleanSsid(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().removeSurrounding("\"")
        if (cleaned.equals("<unknown ssid>", ignoreCase = true) || cleaned == "0x") return null
        return cleaned
    }
}
