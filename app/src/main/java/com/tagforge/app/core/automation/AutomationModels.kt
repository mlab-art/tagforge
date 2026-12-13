package com.tagforge.app.core.automation

import com.tagforge.app.core.nfc.UidAnalyzer
import com.tagforge.app.core.settings.AppLanguage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class TriggerType(val displayName: String, val displayNameEn: String) {
    UID_MATCH("UID-триггер метки", "Tag UID trigger"),
    NDEF_URI_PREFIX("NDEF URL начинается с", "NDEF URL starts with"),
    NDEF_TEXT_CONTAINS("NDEF текст содержит", "NDEF text contains");

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName

    companion object {
        fun fromNameOrDefault(name: String): TriggerType =
            entries.firstOrNull { it.name == name } ?: UID_MATCH
    }
}

@Serializable
enum class RingerTarget(val displayName: String, val displayNameEn: String) {
    NORMAL("Обычный звук", "Normal sound"),
    VIBRATE("Вибрация", "Vibrate"),
    SILENT("Без звука", "Silent");

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName
}

@Serializable
enum class MediaControlCommand(val displayName: String, val displayNameEn: String) {
    PLAY("Включить музыку (Play)", "Play music");

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName
}

@Serializable
enum class YandexDeviceCommand(val displayName: String, val displayNameEn: String) {
    ON("Включить", "Turn on"),
    OFF("Выключить", "Turn off"),
    TOGGLE("Переключить", "Toggle");

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName
}

@Serializable
sealed interface ActionStep {
    val displayTitle: String
    val displaySubtitle: String

    fun localizedTitle(lang: AppLanguage): String = displayTitle
    fun localizedSubtitle(lang: AppLanguage): String = displaySubtitle

    @Serializable
    @SerialName("open_url")
    data class OpenUrl(val url: String) : ActionStep {
        override val displayTitle: String get() = "Открыть URL / Deep Link"
        override val displaySubtitle: String get() = url
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Open URL / Deep Link" else displayTitle
    }

    @Serializable
    @SerialName("launch_app")
    data class LaunchApp(
        val packageName: String,
        val appLabel: String = ""
    ) : ActionStep {
        override val displayTitle: String get() = "Запустить приложение"
        override val displaySubtitle: String get() = appLabel.ifBlank { packageName }
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Launch App" else displayTitle
    }

    @Serializable
    @SerialName("copy_text")
    data class CopyText(val text: String) : ActionStep {
        override val displayTitle: String get() = "Скопировать в буфер"
        override val displaySubtitle: String get() = text.take(48)
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Copy to Clipboard" else displayTitle
    }

    @Serializable
    @SerialName("set_ringer")
    data class SetRingerMode(val mode: RingerTarget) : ActionStep {
        override val displayTitle: String get() = "Профиль звука"
        override val displaySubtitle: String get() = mode.displayName
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Sound Profile" else displayTitle
        override fun localizedSubtitle(lang: AppLanguage): String = mode.localizedName(lang)
    }

    @Serializable
    @SerialName("set_media_volume")
    data class SetMediaVolume(val percent: Int) : ActionStep {
        override val displayTitle: String get() = "Громкость медиа"
        override val displaySubtitle: String get() = "${percent.coerceIn(0, 100)}%"
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Media Volume" else displayTitle
    }

    @Serializable
    @SerialName("media_playback")
    data class MediaPlayback(val command: MediaControlCommand = MediaControlCommand.PLAY) : ActionStep {
        override val displayTitle: String get() = "Музыка"
        override val displaySubtitle: String get() = command.displayName
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Music" else displayTitle
        override fun localizedSubtitle(lang: AppLanguage): String = command.localizedName(lang)
    }

    @Serializable
    @SerialName("bluetooth_state")
    data class BluetoothToggle(
        val enable: Boolean,
        val deviceMac: String = "",
        val deviceName: String = ""
    ) : ActionStep {
        val hasTargetDevice: Boolean
            get() = enable && deviceMac.isNotBlank()

        override val displayTitle: String get() = "Bluetooth"
        override val displaySubtitle: String
            get() = when {
                hasTargetDevice -> "Подключить · ${deviceName.ifBlank { deviceMac }}"
                enable -> "Проверить / включить"
                else -> "Проверить / выключить"
            }

        override fun localizedTitle(lang: AppLanguage): String = "Bluetooth"
        override fun localizedSubtitle(lang: AppLanguage): String = when {
            hasTargetDevice -> if (lang == AppLanguage.ENGLISH) {
                "Connect · ${deviceName.ifBlank { deviceMac }}"
            } else {
                "Подключить · ${deviceName.ifBlank { deviceMac }}"
            }
            lang == AppLanguage.ENGLISH -> if (enable) "Check / turn on" else "Check / turn off"
            else -> displaySubtitle
        }
    }

    @Serializable
    @SerialName("wifi_state")
    data class WifiToggle(val enable: Boolean) : ActionStep {
        override val displayTitle: String get() = "Wi-Fi"
        override val displaySubtitle: String get() = if (enable) "Проверить / включить" else "Проверить / выключить"
        override fun localizedTitle(lang: AppLanguage): String = "Wi-Fi"
        override fun localizedSubtitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
            if (enable) "Check / turn on" else "Check / turn off"
        } else displaySubtitle
    }

    @Serializable
    @SerialName("start_timer")
    data class StartTimer(
        val minutes: Int,
        val label: String = ""
    ) : ActionStep {
        override val displayTitle: String get() = "Таймер"
        override val displaySubtitle: String get() = if (label.isNotBlank()) "$minutes мин · $label" else "$minutes мин"
        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Timer" else displayTitle
        override fun localizedSubtitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
            if (label.isNotBlank()) "$minutes min · $label" else "$minutes min"
        } else displaySubtitle
    }

    @Serializable
    @SerialName("home_assistant_webhook")
    data class HomeAssistantWebhook(
        val baseUrl: String,
        val webhookId: String,
        val payloadJson: String = "{}"
    ) : ActionStep {
        override val displayTitle: String get() = "Home Assistant Webhook"
        override val displaySubtitle: String get() = "$baseUrl/api/webhook/$webhookId"
    }

    @Serializable
    @SerialName("home_assistant_service")
    data class HomeAssistantServiceCall(
        val baseUrl: String,
        val domain: String,
        val service: String,
        val entityId: String,
        val bearerToken: String = ""
    ) : ActionStep {
        override val displayTitle: String get() = "Home Assistant Service"
        override val displaySubtitle: String get() = "$domain.$service → $entityId"
    }

    @Serializable
    @SerialName("wake_on_lan")
    data class WakeOnLan(
        val macAddress: String,
        val broadcastIp: String = "255.255.255.255",
        val port: Int = 9
    ) : ActionStep {
        override val displayTitle: String get() = "Wake-on-LAN (Magic Packet)"
        override val displaySubtitle: String get() = "$macAddress @ $broadcastIp:$port"
    }

    @Serializable
    @SerialName("yandex_device")
    data class YandexDeviceControl(
        val deviceId: String,
        val deviceName: String = "",
        val command: YandexDeviceCommand = YandexDeviceCommand.TOGGLE,
        val brightnessPercent: Int? = null
    ) : ActionStep {
        override val displayTitle: String get() = "Умное устройство"
        override val displaySubtitle: String
            get() {
                val target = deviceName.ifBlank { deviceId.take(12) }
                val br = if (command == YandexDeviceCommand.ON && brightnessPercent != null) " ($brightnessPercent%)" else ""
                return "$target · ${command.displayName}$br"
            }

        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Smart Device" else displayTitle

        override fun localizedSubtitle(lang: AppLanguage): String {
            val target = deviceName.ifBlank { deviceId.take(12) }
            val br = if (command == YandexDeviceCommand.ON && brightnessPercent != null) " ($brightnessPercent%)" else ""
            return "$target · ${command.localizedName(lang)}$br"
        }
    }

    @Serializable
    @SerialName("yandex_scenario")
    data class YandexScenarioRun(
        val scenarioId: String,
        val scenarioName: String = ""
    ) : ActionStep {
        override val displayTitle: String get() = "Умные устройства · Сценарий"
        override val displaySubtitle: String get() = scenarioName.ifBlank { scenarioId.take(12) }

        override fun localizedTitle(lang: AppLanguage): String =
            if (lang == AppLanguage.ENGLISH) "Smart Devices · Scenario" else displayTitle
    }
}

data class AutomationScenario(
    val id: Long = 0L,
    val name: String,
    val description: String = "",
    val enabled: Boolean = true,
    val pinnedToWidget: Boolean = false,
    val triggerType: TriggerType = TriggerType.UID_MATCH,
    val triggerValue: String,
    val actions: List<ActionStep>,
    val runCount: Int = 0,
    val lastRunAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

data class StepExecutionResult(
    val stepTitle: String,
    val success: Boolean,
    val detail: String
)

data class ScenarioExecutionResult(
    val scenarioId: Long,
    val scenarioName: String,
    val stepResults: List<StepExecutionResult>
) {
    val allSucceeded: Boolean
        get() = stepResults.isNotEmpty() && stepResults.all { it.success }
}

object ScenarioHelpers {

    fun parseTriggerUids(raw: String): List<String> =
        raw.split(',', '\n', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { UidAnalyzer.normalizeUidHex(it) }
            .filter { it.isNotEmpty() }
            .distinct()

    fun formatTriggerUids(uids: List<String>): String =
        uids.map { UidAnalyzer.normalizeUidHex(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(", ")

    fun summarizeActions(actions: List<ActionStep>, lang: AppLanguage): String =
        actions.joinToString(" · ") { step ->
            when (step) {
                is ActionStep.BluetoothToggle -> when {
                    step.hasTargetDevice -> "BT → ${step.deviceName.ifBlank { step.deviceMac }}"
                    step.enable -> if (lang == AppLanguage.ENGLISH) "BT on" else "BT вкл"
                    else -> if (lang == AppLanguage.ENGLISH) "BT off" else "BT выкл"
                }
                is ActionStep.WifiToggle ->
                    if (step.enable) (if (lang == AppLanguage.ENGLISH) "Wi-Fi on" else "Wi-Fi вкл")
                    else (if (lang == AppLanguage.ENGLISH) "Wi-Fi off" else "Wi-Fi выкл")
                is ActionStep.SetMediaVolume -> "${step.percent.coerceIn(0, 100)}%"
                is ActionStep.MediaPlayback -> "Play"
                is ActionStep.SetRingerMode -> step.mode.localizedName(lang)
                is ActionStep.LaunchApp -> step.appLabel.ifBlank { step.packageName.substringAfterLast('.') }
                is ActionStep.StartTimer -> step.localizedSubtitle(lang)
                is ActionStep.OpenUrl -> step.url.removePrefix("https://").removePrefix("http://").take(26)
                is ActionStep.CopyText -> step.localizedTitle(lang)
                is ActionStep.WakeOnLan -> "WoL"
                is ActionStep.HomeAssistantWebhook -> "HA: ${step.webhookId}"
                is ActionStep.HomeAssistantServiceCall -> "HA: ${step.entityId}"
                is ActionStep.YandexDeviceControl -> {
                    val label = step.deviceName.ifBlank { if (lang == AppLanguage.ENGLISH) "Device" else "Устройство" }
                    val actionShort = when (step.command) {
                        YandexDeviceCommand.ON -> {
                            val br = step.brightnessPercent?.let { " $it%" }.orEmpty()
                            (if (lang == AppLanguage.ENGLISH) "on" else "вкл") + br
                        }
                        YandexDeviceCommand.OFF -> if (lang == AppLanguage.ENGLISH) "off" else "выкл"
                        YandexDeviceCommand.TOGGLE -> if (lang == AppLanguage.ENGLISH) "toggle" else "перекл."
                    }
                    "$label ($actionShort)"
                }
                is ActionStep.YandexScenarioRun -> {
                    val prefix = if (lang == AppLanguage.ENGLISH) "Scenario" else "Сценарий"
                    "$prefix: ${step.scenarioName.ifBlank { step.scenarioId.take(8) }}"
                }
            }
        }

    fun uniqueScenarioName(baseName: String, existingNames: Collection<String>): String {
        val clean = baseName.trim()
        if (clean.isEmpty()) return ""
        val lowerExisting = existingNames.map { it.trim().lowercase() }.toSet()
        if (clean.lowercase() !in lowerExisting) return clean
        var idx = 2
        while ("$clean ($idx)".lowercase() in lowerExisting) {
            idx++
        }
        return "$clean ($idx)"
    }

    fun moveStep(steps: List<ActionStep>, fromIndex: Int, toIndex: Int): List<ActionStep> {
        if (fromIndex !in steps.indices || toIndex !in steps.indices || fromIndex == toIndex) {
            return steps
        }
        val mutable = steps.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        return mutable
    }

    fun isVisualLaunchStep(step: ActionStep): Boolean =
        step is ActionStep.LaunchApp || step is ActionStep.OpenUrl

    /**
     * When a scenario launches 2+ apps/URLs, Android brings the LAST launched activity to the
     * foreground screen while earlier ones stay in background tasks. Returns that foreground
     * step index (or null when fewer than 2 visual launch steps are present).
     */
    fun foregroundAppStepIndex(steps: List<ActionStep>): Int? {
        var count = 0
        var lastIdx = -1
        steps.forEachIndexed { idx, step ->
            if (isVisualLaunchStep(step)) {
                count++
                lastIdx = idx
            }
        }
        return if (count >= 2) lastIdx else null
    }

    /**
     * Singleton device-state actions: a scenario must have at most ONE step of each of these types
     * (e.g. never two different Media Volume levels in the same scenario).
     */
    fun isSingletonStep(step: ActionStep): Boolean = when (step) {
        is ActionStep.SetMediaVolume,
        is ActionStep.SetRingerMode,
        is ActionStep.BluetoothToggle,
        is ActionStep.WifiToggle,
        is ActionStep.MediaPlayback,
        is ActionStep.StartTimer -> true
        else -> false
    }

    /**
     * Adds [newStep] to [steps], or replaces the existing step in place if it is a singleton
     * device-state action (like [ActionStep.SetMediaVolume]) so duplicates can never accumulate.
     */
    fun addOrReplaceStep(steps: List<ActionStep>, newStep: ActionStep): List<ActionStep> {
        if (!isSingletonStep(newStep)) return steps + newStep
        val existingIndex = steps.indexOfFirst { it::class == newStep::class }
        if (existingIndex < 0) return steps + newStep
        val mutable = steps.toMutableList()
        mutable[existingIndex] = newStep
        return mutable
    }

    /**
     * Cleans up any legacy duplicate singleton steps, keeping the latest value at the first slot.
     */
    fun deduplicateSteps(steps: List<ActionStep>): List<ActionStep> {
        var acc = emptyList<ActionStep>()
        for (step in steps) {
            acc = addOrReplaceStep(acc, step)
        }
        return acc
    }

    fun updateMediaVolume(steps: List<ActionStep>, percent: Int): List<ActionStep> {
        val clamped = percent.coerceIn(0, 100)
        return steps.map { step ->
            if (step is ActionStep.SetMediaVolume) ActionStep.SetMediaVolume(clamped) else step
        }
    }

    fun updateRingerMode(steps: List<ActionStep>, mode: RingerTarget): List<ActionStep> =
        steps.map { step ->
            if (step is ActionStep.SetRingerMode) ActionStep.SetRingerMode(mode) else step
        }

    fun updateWifiToggle(steps: List<ActionStep>, enable: Boolean): List<ActionStep> =
        steps.map { step ->
            if (step is ActionStep.WifiToggle) ActionStep.WifiToggle(enable) else step
        }

    fun updateBluetoothToggle(
        steps: List<ActionStep>,
        enable: Boolean,
        deviceMac: String = "",
        deviceName: String = ""
    ): List<ActionStep> {
        val cleanMac = if (enable) deviceMac.trim() else ""
        val cleanName = if (enable && cleanMac.isNotEmpty()) deviceName.trim() else ""
        return steps.map { step ->
            if (step is ActionStep.BluetoothToggle) {
                ActionStep.BluetoothToggle(
                    enable = enable,
                    deviceMac = cleanMac,
                    deviceName = cleanName
                )
            } else step
        }
    }

    fun updateTimer(steps: List<ActionStep>, minutes: Int, label: String): List<ActionStep> {
        val clamped = minutes.coerceIn(1, 1440)
        val cleanLabel = label.trim()
        return steps.map { step ->
            if (step is ActionStep.StartTimer) ActionStep.StartTimer(clamped, cleanLabel) else step
        }
    }

    fun replaceStepAt(steps: List<ActionStep>, index: Int, newStep: ActionStep): List<ActionStep> {
        if (index !in steps.indices) return steps
        val mutable = steps.toMutableList()
        mutable[index] = newStep
        return mutable
    }
}
