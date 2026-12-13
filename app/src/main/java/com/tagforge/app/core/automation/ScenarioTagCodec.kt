package com.tagforge.app.core.automation

import com.tagforge.app.core.nfc.ParsedNdefRecord

data class DecodedTagScenario(
    val name: String,
    val actions: List<ActionStep>
)

/**
 * Ultra-compact UTF-8 codec for storing autonomous TagForge automation scenarios inside
 * physical NFC tags (`application/vnd.tagforge.scenario`).
 *
 * Designed so typical multi-step presets (e.g. Car Mode: Bluetooth + 85% volume + Navigator + Music)
 * fit comfortably even on a 137-byte NTAG213 sticker and run on any phone with TagForge installed.
 */
object ScenarioTagCodec {

    const val MIME_TYPE = "application/vnd.tagforge.scenario"
    const val HEADER = "TF1"
    const val DETAIL_RAW_KEY = "_raw_payload"

    fun encode(name: String, actions: List<ActionStep>): ByteArray {
        val sb = StringBuilder()
        sb.append(HEADER).append('\n')
        sb.append(escapeField(name.trim().ifBlank { "TagForge" }))
        actions.forEach { step ->
            encodeStep(step)?.let { line ->
                sb.append('\n').append(line)
            }
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(payload: ByteArray): DecodedTagScenario? {
        if (payload.isEmpty()) return null
        return decodeString(String(payload, Charsets.UTF_8))
    }

    fun decodeString(raw: String): DecodedTagScenario? {
        val lines = raw.replace("\r\n", "\n").replace("\r", "\n").split('\n')
        if (lines.size < 3 || lines.first().trim() != HEADER) return null
        val name = unescapeField(lines[1]).ifBlank { "Сценарий" }
        val actions = lines.drop(2).mapNotNull { decodeStep(it) }
        if (actions.isEmpty()) return null
        return DecodedTagScenario(name = name, actions = actions)
    }

    fun decodeFromRecords(records: List<ParsedNdefRecord>): DecodedTagScenario? {
        val rec = records.firstOrNull { it.kind == "TAGFORGE_SCENARIO" } ?: return null
        val raw = rec.details[DETAIL_RAW_KEY] ?: return null
        return decodeString(raw)
    }

    private fun encodeStep(step: ActionStep): String? = when (step) {
        is ActionStep.BluetoothToggle -> if (step.hasTargetDevice) {
            val mac = escapeField(step.deviceMac.trim())
            val devName = escapeField(step.deviceName.trim())
            if (devName.isEmpty()) "bt:1|$mac" else "bt:1|$mac|$devName"
        } else {
            "bt:${if (step.enable) 1 else 0}"
        }
        is ActionStep.WifiToggle -> "wf:${if (step.enable) 1 else 0}"
        is ActionStep.SetMediaVolume -> "vol:${step.percent.coerceIn(0, 100)}"
        is ActionStep.MediaPlayback -> "med:P"
        is ActionStep.SetRingerMode -> when (step.mode) {
            RingerTarget.NORMAL -> "snd:N"
            RingerTarget.VIBRATE -> "snd:V"
            RingerTarget.SILENT -> "snd:S"
        }
        is ActionStep.LaunchApp -> {
            val pkg = step.packageName.trim()
            if (pkg.isEmpty()) null else "app:${escapeField(pkg)}"
        }
        is ActionStep.StartTimer -> {
            val mins = step.minutes.coerceIn(1, 1440)
            val lbl = escapeField(step.label.trim())
            if (lbl.isEmpty()) "tmr:$mins" else "tmr:$mins|$lbl"
        }
        is ActionStep.OpenUrl -> {
            val u = step.url.trim()
            if (u.isEmpty()) null else "url:${escapeField(u)}"
        }
        is ActionStep.CopyText -> {
            val t = step.text.trim()
            if (t.isEmpty()) null else "txt:${escapeField(t)}"
        }
        is ActionStep.WakeOnLan -> {
            val mac = step.macAddress.trim()
            if (mac.isEmpty()) null else "wol:${escapeField(mac)}|${escapeField(step.broadcastIp.trim())}|${step.port}"
        }
        is ActionStep.HomeAssistantWebhook -> {
            val url = step.baseUrl.trim()
            val id = step.webhookId.trim()
            if (url.isEmpty() || id.isEmpty()) null else "ha:${escapeField(url)}|${escapeField(id)}"
        }
        is ActionStep.HomeAssistantServiceCall -> {
            val url = step.baseUrl.trim()
            if (url.isEmpty() || step.domain.isBlank() || step.service.isBlank()) null
            else "has:${escapeField(url)}|${escapeField(step.domain)}|${escapeField(step.service)}|${escapeField(step.entityId)}"
        }
        is ActionStep.YandexDeviceControl -> {
            val id = step.deviceId.trim()
            if (id.isEmpty()) null else {
                val cmd = when (step.command) {
                    YandexDeviceCommand.ON -> "1"
                    YandexDeviceCommand.OFF -> "0"
                    YandexDeviceCommand.TOGGLE -> "T"
                }
                val br = if (step.command == YandexDeviceCommand.ON && step.brightnessPercent != null) {
                    "|${step.brightnessPercent.coerceIn(1, 100)}"
                } else ""
                "ydev:${escapeField(id)}|$cmd$br"
            }
        }
        is ActionStep.YandexScenarioRun -> {
            val id = step.scenarioId.trim()
            if (id.isEmpty()) null else "yscn:${escapeField(id)}"
        }
    }

    private fun decodeStep(line: String): ActionStep? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val colon = trimmed.indexOf(':')
        if (colon <= 0) return null
        val key = trimmed.substring(0, colon)
        val body = trimmed.substring(colon + 1)
        return when (key) {
            "bt" -> {
                val parts = splitEscaped(body, '|')
                val enable = parts.getOrNull(0) != "0"
                val mac = if (enable) parts.getOrNull(1)?.let(::unescapeField).orEmpty() else ""
                val devName = if (enable && mac.isNotEmpty()) parts.getOrNull(2)?.let(::unescapeField).orEmpty() else ""
                ActionStep.BluetoothToggle(enable = enable, deviceMac = mac, deviceName = devName)
            }
            "wf" -> ActionStep.WifiToggle(enable = body != "0")
            "vol" -> body.toIntOrNull()?.let { ActionStep.SetMediaVolume(it.coerceIn(0, 100)) }
            "med" -> when (body.uppercase()) {
                "P", "T" -> ActionStep.MediaPlayback(MediaControlCommand.PLAY)
                else -> null
            }
            "snd" -> when (body.uppercase()) {
                "N" -> ActionStep.SetRingerMode(RingerTarget.NORMAL)
                "V" -> ActionStep.SetRingerMode(RingerTarget.VIBRATE)
                "S" -> ActionStep.SetRingerMode(RingerTarget.SILENT)
                else -> null
            }
            "app" -> unescapeField(body).takeIf { it.isNotBlank() }?.let { ActionStep.LaunchApp(packageName = it) }
            "tmr" -> {
                val parts = splitEscaped(body, '|')
                val mins = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, 1440) ?: return null
                val lbl = parts.getOrNull(1)?.let(::unescapeField).orEmpty()
                ActionStep.StartTimer(minutes = mins, label = lbl)
            }
            "url" -> unescapeField(body).takeIf { it.isNotBlank() }?.let { ActionStep.OpenUrl(it) }
            "txt" -> unescapeField(body).takeIf { it.isNotBlank() }?.let { ActionStep.CopyText(it) }
            "wol" -> {
                val parts = splitEscaped(body, '|')
                val mac = parts.getOrNull(0)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val ip = parts.getOrNull(1)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: "255.255.255.255"
                val port = parts.getOrNull(2)?.toIntOrNull() ?: 9
                ActionStep.WakeOnLan(macAddress = mac, broadcastIp = ip, port = port)
            }
            "ha" -> {
                val parts = splitEscaped(body, '|')
                val url = parts.getOrNull(0)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val id = parts.getOrNull(1)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                ActionStep.HomeAssistantWebhook(baseUrl = url, webhookId = id)
            }
            "has" -> {
                val parts = splitEscaped(body, '|')
                val url = parts.getOrNull(0)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val domain = parts.getOrNull(1)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val service = parts.getOrNull(2)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val entity = parts.getOrNull(3)?.let(::unescapeField).orEmpty()
                ActionStep.HomeAssistantServiceCall(baseUrl = url, domain = domain, service = service, entityId = entity)
            }
            "ydev" -> {
                val parts = splitEscaped(body, '|')
                val id = parts.getOrNull(0)?.let(::unescapeField)?.takeIf { it.isNotBlank() } ?: return null
                val cmd = when (parts.getOrNull(1)?.uppercase()) {
                    "1" -> YandexDeviceCommand.ON
                    "0" -> YandexDeviceCommand.OFF
                    "T" -> YandexDeviceCommand.TOGGLE
                    else -> YandexDeviceCommand.TOGGLE
                }
                val br = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 100)
                ActionStep.YandexDeviceControl(deviceId = id, command = cmd, brightnessPercent = br)
            }
            "yscn" -> unescapeField(body).takeIf { it.isNotBlank() }?.let {
                ActionStep.YandexScenarioRun(scenarioId = it)
            }
            else -> null
        }
    }

    private fun escapeField(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace("|", "\\|")

    private fun unescapeField(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            if (raw[i] == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    'n' -> sb.append('\n')
                    '|' -> sb.append('|')
                    '\\' -> sb.append('\\')
                    else -> sb.append(raw[i + 1])
                }
                i += 2
            } else {
                sb.append(raw[i])
                i++
            }
        }
        return sb.toString()
    }

    private fun splitEscaped(raw: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val cur = StringBuilder()
        var escaped = false
        for (ch in raw) {
            if (escaped) {
                cur.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                parts += cur.toString()
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        if (escaped) cur.append('\\')
        parts += cur.toString()
        return parts
    }
}
