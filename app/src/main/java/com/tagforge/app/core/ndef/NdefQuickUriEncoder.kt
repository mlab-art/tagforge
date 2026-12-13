package com.tagforge.app.core.ndef

import java.io.ByteArrayOutputStream
import java.util.Locale

enum class GeoUriFormat {
    /** Compact Android-native `geo:lat,lon` (opens Yandex Maps, 2GIS, Google Maps). */
    GEO_STANDARD,
    /** Universal `https://maps.google.com/?q=lat,lon` link (works on both Android & iOS). */
    UNIVERSAL_MAPS_LINK
}

data class ParsedSmsUri(
    val phone: String,
    val message: String = ""
)

data class ParsedGeoUri(
    val latitude: Double,
    val longitude: Double,
    val label: String = ""
)

/**
 * Pure-Kotlin NFC Forum RTD_URI encoder/decoder for Phone Call (`tel:`), SMS (`sms:`),
 * and Geolocation (`geo:` / universal Maps link) NDEF tags.
 */
object NdefQuickUriEncoder {

    const val YANDEX_MAPS_PACKAGE = "ru.yandex.yandexmaps"
    const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    private val COORD_PAIR_REGEX = Regex("""(-?\d{1,3}(?:\.\d+)?)\s*[,;\s]\s*(-?\d{1,3}(?:\.\d+)?)""")
    private val GOOGLE_AT_REGEX = Regex("""@(-?\d{1,3}\.\d+),(-?\d{1,3}\.\d+)""")
    private val QUERY_Q_REGEX = Regex("""[?&](?:q|query|center)=(-?\d{1,3}\.\d+)(?:,|%2C)(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE)
    private val LON_LAT_PARAM_REGEX = Regex("""[?&](?:ll|pt|m)=(-?\d{1,3}\.\d+)(?:,|%2C)(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE)
    private val GEO_URI_REGEX = Regex("""^geo:\s*(-?\d{1,3}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)(?:\?.*)?$""", RegexOption.IGNORE_CASE)
    private val GEO_LABEL_REGEX = Regex("""\(([^)]+)\)""")

    fun normalizePhone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val sb = StringBuilder(trimmed.length)
        for ((index, ch) in trimmed.withIndex()) {
            when {
                ch == '+' && sb.isEmpty() -> sb.append(ch)
                ch in '0'..'9' || ch == '*' || ch == '#' -> sb.append(ch)
                ch == ' ' || ch == '-' || ch == '(' || ch == ')' || ch == '.' -> Unit
                index == 0 -> Unit
            }
        }
        val cleaned = sb.toString()
        val digitCount = cleaned.count { it in '0'..'9' }
        return cleaned.takeIf { digitCount >= 3 }
    }

    fun buildTelUri(rawPhone: String): String? {
        val phone = normalizePhone(rawPhone) ?: return null
        return "tel:$phone"
    }

    fun parseTelUri(uri: String): String? {
        if (!uri.startsWith("tel:", ignoreCase = true)) return null
        return uri.substring(4).trim().takeIf { it.isNotEmpty() }
    }

    fun buildSmsUri(rawPhone: String, message: String = ""): String? {
        val phone = normalizePhone(rawPhone) ?: return null
        val body = message.trim()
        return if (body.isEmpty()) {
            "sms:$phone"
        } else {
            "sms:$phone?body=${percentEncodeUtf8(body)}"
        }
    }

    fun parseSmsUri(uri: String): ParsedSmsUri? {
        return when {
            uri.startsWith("sms:", ignoreCase = true) -> {
                val rest = uri.substring(4)
                val qIdx = rest.indexOf('?')
                val phone = (if (qIdx >= 0) rest.substring(0, qIdx) else rest).trim()
                if (phone.isEmpty()) return null
                var body = ""
                if (qIdx >= 0) {
                    val query = rest.substring(qIdx + 1)
                    query.split('&').forEach { part ->
                        val eq = part.indexOf('=')
                        if (eq > 0 && part.substring(0, eq).equals("body", ignoreCase = true)) {
                            body = percentDecodeUtf8(part.substring(eq + 1))
                        }
                    }
                }
                ParsedSmsUri(phone = phone, message = body)
            }
            uri.startsWith("smsto:", ignoreCase = true) -> {
                val rest = uri.substring(6)
                val colon = rest.indexOf(':')
                val phone = (if (colon >= 0) rest.substring(0, colon) else rest).trim()
                if (phone.isEmpty()) return null
                val body = if (colon >= 0) rest.substring(colon + 1) else ""
                ParsedSmsUri(phone = phone, message = body)
            }
            else -> null
        }
    }

    fun parseCoordinate(raw: String, min: Double, max: Double): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val value = normalized.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite() || value < min || value > max) return null
        return value
    }

    fun formatCoord(value: Double): String {
        val fixed = String.format(Locale.US, "%.6f", value)
        return fixed.trimEnd('0').trimEnd('.')
    }

    fun buildGeoUri(
        latitudeRaw: String,
        longitudeRaw: String,
        label: String = "",
        format: GeoUriFormat = GeoUriFormat.GEO_STANDARD,
        preferredAppPackage: String? = null
    ): String? {
        val lat = parseCoordinate(latitudeRaw, -90.0, 90.0) ?: return null
        val lon = parseCoordinate(longitudeRaw, -180.0, 180.0) ?: return null
        val latStr = formatCoord(lat)
        val lonStr = formatCoord(lon)

        return when (format) {
            GeoUriFormat.UNIVERSAL_MAPS_LINK -> {
                if (preferredAppPackage?.trim() == YANDEX_MAPS_PACKAGE) {
                    "https://yandex.ru/maps/?pt=$lonStr,$latStr&z=16"
                } else {
                    "https://maps.google.com/?q=$latStr,$lonStr"
                }
            }
            GeoUriFormat.GEO_STANDARD -> {
                val cleanLabel = label.trim().replace("(", "").replace(")", "").take(40)
                if (cleanLabel.isEmpty()) {
                    "geo:$latStr,$lonStr"
                } else {
                    "geo:$latStr,$lonStr?q=$latStr,$lonStr(${percentEncodeUtf8(cleanLabel)})"
                }
            }
        }
    }

    fun parseGeoUri(uri: String): ParsedGeoUri? {
        val match = GEO_URI_REGEX.matchEntire(uri.trim()) ?: return null
        val lat = parseCoordinate(match.groupValues[1], -90.0, 90.0) ?: return null
        val lon = parseCoordinate(match.groupValues[2], -180.0, 180.0) ?: return null
        val rawLabel = GEO_LABEL_REGEX.find(uri)?.groupValues?.getOrNull(1).orEmpty()
        val label = if (rawLabel.isNotEmpty()) percentDecodeUtf8(rawLabel).trim() else ""
        return ParsedGeoUri(latitude = lat, longitude = lon, label = label)
    }

    fun parseGeoOrMapUri(uri: String): ParsedGeoUri? {
        parseGeoUri(uri)?.let { return it }
        val lower = uri.trim().lowercase(Locale.US)
        val isMapHost = lower.startsWith("https://maps.google.com/") ||
            lower.startsWith("http://maps.google.com/") ||
            lower.startsWith("https://www.google.com/maps") ||
            lower.startsWith("https://yandex.ru/maps") ||
            lower.startsWith("https://yandex.com/maps") ||
            lower.startsWith("https://2gis.")
        if (!isMapHost) return null
        val coords = extractCoordinatesFromText(uri) ?: return null
        val lat = parseCoordinate(coords.first, -90.0, 90.0) ?: return null
        val lon = parseCoordinate(coords.second, -180.0, 180.0) ?: return null
        return ParsedGeoUri(latitude = lat, longitude = lon)
    }

    fun buildShareableGeoText(
        latitudeRaw: String,
        longitudeRaw: String,
        label: String = "",
        preferredAppPackage: String? = null
    ): String? {
        val lat = parseCoordinate(latitudeRaw, -90.0, 90.0) ?: return null
        val lon = parseCoordinate(longitudeRaw, -180.0, 180.0) ?: return null
        val latStr = formatCoord(lat)
        val lonStr = formatCoord(lon)
        val link = buildGeoUri(
            latitudeRaw = latStr,
            longitudeRaw = lonStr,
            format = GeoUriFormat.UNIVERSAL_MAPS_LINK,
            preferredAppPackage = preferredAppPackage
        ) ?: return null
        val cleanLabel = label.trim()
        return buildString {
            if (cleanLabel.isNotEmpty()) {
                append(cleanLabel)
                append('\n')
            }
            append("$latStr, $lonStr\n")
            append(link)
        }
    }

    /**
     * Extracts `(latitude, longitude)` from plain coordinate text or copied Yandex Maps / 2GIS / Google Maps links.
     */
    fun extractCoordinatesFromText(raw: String): Pair<String, String>? {
        val text = raw.trim()
        if (text.isEmpty()) return null

        // 1. Direct geo: URI
        parseGeoUri(text)?.let {
            return formatCoord(it.latitude) to formatCoord(it.longitude)
        }

        // 2. Yandex Maps / 2GIS URLs carry `ll=lon,lat`, `pt=lon,lat`, `m=lon,lat`
        LON_LAT_PARAM_REGEX.find(text)?.let { m ->
            val lon = parseCoordinate(m.groupValues[1], -180.0, 180.0)
            val lat = parseCoordinate(m.groupValues[2], -90.0, 90.0)
            if (lat != null && lon != null) {
                return formatCoord(lat) to formatCoord(lon)
            }
        }

        // 3. Google Maps `?q=lat,lon` or `@lat,lon`
        (QUERY_Q_REGEX.find(text) ?: GOOGLE_AT_REGEX.find(text))?.let { m ->
            val lat = parseCoordinate(m.groupValues[1], -90.0, 90.0)
            val lon = parseCoordinate(m.groupValues[2], -180.0, 180.0)
            if (lat != null && lon != null) {
                return formatCoord(lat) to formatCoord(lon)
            }
        }

        // 4. Plain coordinate pair like "55.755826, 37.617300"
        COORD_PAIR_REGEX.find(text)?.let { m ->
            val lat = parseCoordinate(m.groupValues[1], -90.0, 90.0)
            val lon = parseCoordinate(m.groupValues[2], -180.0, 180.0)
            if (lat != null && lon != null) {
                return formatCoord(lat) to formatCoord(lon)
            }
        }

        return null
    }

    fun percentEncodeUtf8(value: String): String {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            val isUnreserved = (code in 'A'.code..'Z'.code) ||
                (code in 'a'.code..'z'.code) ||
                (code in '0'.code..'9'.code) ||
                code == '-'.code || code == '_'.code || code == '.'.code || code == '~'.code
            if (isUnreserved) {
                sb.append(code.toChar())
            } else {
                sb.append('%')
                sb.append(HEX_DIGITS[code ushr 4])
                sb.append(HEX_DIGITS[code and 0x0F])
            }
        }
        return sb.toString()
    }

    fun percentDecodeUtf8(value: String): String {
        val out = ByteArrayOutputStream(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hi = Character.digit(value[i + 1], 16)
                val lo = Character.digit(value[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            out.write(ch.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private const val HEX_DIGITS = "0123456789ABCDEF"
}
