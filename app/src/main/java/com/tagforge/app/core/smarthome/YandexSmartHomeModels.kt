package com.tagforge.app.core.smarthome

import com.tagforge.app.core.settings.AppLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.roundToInt

@Serializable
data class YandexDeviceSummary(
    val id: String,
    val name: String,
    val type: String,
    val roomName: String = "",
    val supportsOnOff: Boolean = true,
    val supportsBrightness: Boolean = false,
    val isOn: Boolean? = null,
    val brightness: Int? = null
) {
    val isLight: Boolean
        get() = type.contains("light", ignoreCase = true)

    val isSocket: Boolean
        get() = type.contains("socket", ignoreCase = true) || type.contains("switch", ignoreCase = true)

    val isSpeaker: Boolean
        get() = type.contains("smart_speaker", ignoreCase = true)

    val isDirectControllable: Boolean
        get() = supportsOnOff || supportsBrightness

    fun localizedTypeLabel(lang: AppLanguage): String = when {
        isLight -> if (lang == AppLanguage.ENGLISH) "Light" else "Свет"
        isSocket -> if (lang == AppLanguage.ENGLISH) "Outlet / Switch" else "Розетка / Выключатель"
        isSpeaker -> if (lang == AppLanguage.ENGLISH) "Smart Speaker" else "Умная колонка"
        type.contains("thermostat", ignoreCase = true) -> if (lang == AppLanguage.ENGLISH) "Climate" else "Климат"
        type.contains("curtain", ignoreCase = true) -> if (lang == AppLanguage.ENGLISH) "Curtains" else "Шторы"
        else -> if (lang == AppLanguage.ENGLISH) "Smart Device" else "Умное устройство"
    }
}

@Serializable
data class YandexScenarioSummary(
    val id: String,
    val name: String,
    val isActive: Boolean = true
)

@Serializable
data class YandexHomeSnapshot(
    val devices: List<YandexDeviceSummary> = emptyList(),
    val scenarios: List<YandexScenarioSummary> = emptyList(),
    val syncedAtEpochMs: Long = 0L
)

/**
 * Pure Kotlin helpers for Yandex OAuth 2.0 implicit browser redirect (`tagforge://yandex-oauth`)
 * and smart extraction of tokens pasted by users.
 */
object YandexOAuthHelper {
    const val CALLBACK_URI = "tagforge://yandex-oauth"
    const val OAUTH_CONSOLE_URL = "https://oauth.yandex.ru/client/new"
    const val API_BASE_URL = "https://api.iot.yandex.net/v1.0"

    fun buildAuthorizeUrl(clientId: String): String {
        val encodedId = URLEncoder.encode(clientId.trim(), "UTF-8")
        val encodedRedirect = URLEncoder.encode(CALLBACK_URI, "UTF-8")
        return "https://oauth.yandex.ru/authorize?response_type=token" +
            "&client_id=$encodedId" +
            "&redirect_uri=$encodedRedirect" +
            "&force_confirm=yes"
    }

    /**
     * Browser OAuth URL using the app's default Yandex redirect (no custom redirect_uri),
     * suitable when no native Yandex app is installed on the device.
     */
    fun buildTokenBrowserUrl(clientId: String): String {
        val encodedId = URLEncoder.encode(clientId.trim(), "UTF-8")
        return "https://oauth.yandex.ru/authorize?response_type=token" +
            "&client_id=$encodedId" +
            "&force_confirm=yes"
    }

    fun extractAccessTokenFromCallback(uriString: String): String? {
        val params = parseUrlParams(uriString)
        return params["access_token"]?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun extractErrorFromCallback(uriString: String): String? {
        val params = parseUrlParams(uriString)
        return params["error_description"]?.takeIf { it.isNotBlank() }
            ?: params["error"]?.takeIf { it.isNotBlank() }
    }

    /**
     * Accepts either a raw OAuth token (`y0_AgAA...` / `AQAAA...`), a `Bearer ...` header value,
     * or a full redirect URL containing `#access_token=...`.
     */
    fun extractTokenFromUserPaste(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("access_token=", ignoreCase = true)) {
            extractAccessTokenFromCallback(trimmed)?.let { return it }
        }
        return trimmed.removePrefix("Bearer ").removePrefix("bearer ").trim()
    }

    private fun parseUrlParams(uriString: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val fragment = uriString.substringAfter('#', "")
        val beforeFragment = uriString.substringBefore('#')
        val query = beforeFragment.substringAfter('?', "")
        listOf(query, fragment).forEach { part ->
            if (part.isNotBlank()) {
                part.split('&').forEach { pair ->
                    val eq = pair.indexOf('=')
                    if (eq > 0) {
                        val key = decodePart(pair.substring(0, eq)).lowercase()
                        val value = decodePart(pair.substring(eq + 1))
                        result[key] = value
                    }
                }
            }
        }
        return result
    }

    private fun decodePart(raw: String): String =
        runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
}

/**
 * Pure Kotlin parser & request builder for official Yandex Smart Home REST API (`api.iot.yandex.net/v1.0`).
 */
object YandexSmartHomeParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parseUserInfo(jsonBody: String, nowEpochMs: Long = System.currentTimeMillis()): YandexHomeSnapshot {
        val root = json.parseToJsonElement(jsonBody).jsonObject

        val roomsById = mutableMapOf<String, String>()
        (root["rooms"] as? JsonArray)?.forEach { item ->
            val obj = item as? JsonObject ?: return@forEach
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (id.isNotEmpty() && name.isNotEmpty()) {
                roomsById[id] = name
            }
        }

        val devices = mutableListOf<YandexDeviceSummary>()
        (root["devices"] as? JsonArray)?.forEach { item ->
            val obj = item as? JsonObject ?: return@forEach
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (id.isEmpty() || name.isEmpty()) return@forEach

            val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val roomId = obj["room"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val roomName = roomsById[roomId].orEmpty()

            var supportsOnOff = false
            var supportsBrightness = false
            var isOn: Boolean? = null
            var brightness: Int? = null

            (obj["capabilities"] as? JsonArray)?.forEach { capEl ->
                val cap = capEl as? JsonObject ?: return@forEach
                val capType = cap["type"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val stateObj = cap["state"] as? JsonObject
                val paramsObj = cap["parameters"] as? JsonObject

                when (capType) {
                    "devices.capabilities.on_off" -> {
                        supportsOnOff = true
                        isOn = (stateObj?.get("value") as? JsonPrimitive)?.booleanOrNull
                    }

                    "devices.capabilities.range" -> {
                        val instance = paramsObj?.get("instance")?.jsonPrimitive?.contentOrNull
                            ?: stateObj?.get("instance")?.jsonPrimitive?.contentOrNull
                        if (instance == "brightness") {
                            supportsBrightness = true
                            val rawVal = stateObj?.get("value") as? JsonPrimitive
                            brightness = rawVal?.intOrNull ?: rawVal?.doubleOrNull?.roundToInt()
                        }
                    }
                }
            }

            devices += YandexDeviceSummary(
                id = id,
                name = name,
                type = type,
                roomName = roomName,
                supportsOnOff = supportsOnOff,
                supportsBrightness = supportsBrightness,
                isOn = isOn,
                brightness = brightness
            )
        }

        val scenarios = mutableListOf<YandexScenarioSummary>()
        (root["scenarios"] as? JsonArray)?.forEach { item ->
            val obj = item as? JsonObject ?: return@forEach
            val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val active = (obj["is_active"] as? JsonPrimitive)?.booleanOrNull ?: true
            if (id.isNotEmpty() && name.isNotEmpty() && active) {
                scenarios += YandexScenarioSummary(id = id, name = name, isActive = active)
            }
        }

        return YandexHomeSnapshot(
            devices = devices.sortedWith(
                compareBy<YandexDeviceSummary>(
                    { !it.isDirectControllable },
                    { !it.isLight },
                    { it.roomName },
                    { it.name.lowercase() }
                )
            ),
            scenarios = scenarios.sortedBy { it.name.lowercase() },
            syncedAtEpochMs = nowEpochMs
        )
    }

    fun parseDeviceOnState(jsonBody: String): Boolean? = runCatching {
        val root = json.parseToJsonElement(jsonBody).jsonObject
        val caps = root["capabilities"]?.jsonArray ?: return@runCatching null
        for (el in caps) {
            val cap = el.jsonObject
            if (cap["type"]?.jsonPrimitive?.contentOrNull == "devices.capabilities.on_off") {
                val stateObj = cap["state"] as? JsonObject
                return@runCatching (stateObj?.get("value") as? JsonPrimitive)?.booleanOrNull
            }
        }
        null
    }.getOrNull()

    fun buildDeviceActionPayload(
        deviceId: String,
        turnOn: Boolean,
        brightnessPercent: Int? = null
    ): String {
        val root = buildJsonObject {
            put("devices", buildJsonArray {
                add(buildJsonObject {
                    put("id", deviceId.trim())
                    put("actions", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "devices.capabilities.on_off")
                            put("state", buildJsonObject {
                                put("instance", "on")
                                put("value", turnOn)
                            })
                        })
                        if (turnOn && brightnessPercent != null) {
                            add(buildJsonObject {
                                put("type", "devices.capabilities.range")
                                put("state", buildJsonObject {
                                    put("instance", "brightness")
                                    put("value", brightnessPercent.coerceIn(1, 100))
                                })
                            })
                        }
                    })
                })
            })
        }
        return root.toString()
    }
}
