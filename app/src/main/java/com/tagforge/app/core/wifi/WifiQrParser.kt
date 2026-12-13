package com.tagforge.app.core.wifi

/**
 * Parses Android "Поделиться Wi-Fi" / ZXing Wi-Fi QR strings:
 * Example: `WIFI:T:WPA;S:MyHome_5G;P:My\;Secret\:Pass;H:false;;`
 * Handles escaped characters (\;, \:, \\, \", \,), WPA/WPA2/SAE(WPA3)/WEP/nopass, and arbitrary key order.
 */
object WifiQrParser {

    fun parse(rawQr: String): WifiQrData? {
        val trimmed = rawQr.trim()
        if (!trimmed.startsWith("WIFI:", ignoreCase = true)) return null

        val body = trimmed.substring(5)
        val tokens = splitUnescaped(body, ';')

        var ssid: String? = null
        var password = ""
        var typeToken: String? = null
        var hidden = false

        for (token in tokens) {
            if (token.isEmpty()) continue
            val colonIdx = findUnescapedColon(token)
            if (colonIdx <= 0) continue

            val key = token.substring(0, colonIdx).uppercase()
            val rawVal = token.substring(colonIdx + 1)
            val value = unescape(rawVal)

            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> typeToken = value.uppercase()
                "H" -> hidden = value.equals("true", ignoreCase = true)
            }
        }

        val validSsid = ssid?.takeIf { it.isNotBlank() } ?: return null
        val security = when (typeToken) {
            "SAE", "WPA3", "WPA2/WPA3" -> WifiSecurityType.WPA2_WPA3_PSK
            "WPA2" -> WifiSecurityType.WPA2_PSK
            "WPA", "WPA/WPA2" -> WifiSecurityType.WPA2_PSK
            "WEP" -> WifiSecurityType.WEP
            "NOPASS", "", null -> if (password.isBlank()) WifiSecurityType.OPEN else WifiSecurityType.WPA2_PSK
            else -> if (password.isBlank()) WifiSecurityType.OPEN else WifiSecurityType.WPA2_PSK
        }

        return WifiQrData(
            ssid = validSsid,
            password = if (security == WifiSecurityType.OPEN) "" else password,
            security = security,
            isHidden = hidden
        )
    }

    private fun splitUnescaped(input: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false

        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                parts += current.toString()
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        if (current.isNotEmpty()) parts += current.toString()
        return parts
    }

    private fun findUnescapedColon(token: String): Int {
        var escaped = false
        for (i in token.indices) {
            val ch = token[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == ':') {
                return i
            }
        }
        return -1
    }

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            if (value[i] == '\\' && i + 1 < value.length) {
                out.append(value[i + 1])
                i += 2
            } else {
                out.append(value[i])
                i++
            }
        }
        return out.toString()
    }
}
