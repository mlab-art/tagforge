package com.tagforge.app.core.automation

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.tagforge.app.core.nfc.ScannedTagInfo
import com.tagforge.app.core.nfc.UidAnalyzer
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.tagforge.app.data.db.ScenarioDao
import com.tagforge.app.data.db.ScenarioEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/**
 * Non-root NFC Automation Engine.
 * Evaluates enabled scenarios against scanned NFC tags (UID triggers with Random-UID protection,
 * or NDEF payload triggers) and executes ordered non-root action pipelines.
 */
class AutomationEngine(
    private val context: Context,
    private val scenarioDao: ScenarioDao,
    private val json: Json,
    private val yandexSmartHome: YandexSmartHomeRepository? = null,
    private val systemRoutinesBridge: SystemRoutinesBridge? = null
) {
    fun observeScenarios(): Flow<List<AutomationScenario>> =
        scenarioDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    suspend fun saveScenario(scenario: AutomationScenario): Long = withContext(Dispatchers.IO) {
        val normalizedTrigger = if (scenario.triggerType == TriggerType.UID_MATCH) {
            ScenarioHelpers.formatTriggerUids(ScenarioHelpers.parseTriggerUids(scenario.triggerValue))
        } else {
            scenario.triggerValue.trim()
        }
        val cleanActions = ScenarioHelpers.deduplicateSteps(scenario.actions)
        val entity = ScenarioEntity(
            id = scenario.id,
            name = scenario.name.trim(),
            description = scenario.description.trim(),
            enabled = scenario.enabled,
            pinnedToWidget = scenario.pinnedToWidget,
            triggerType = scenario.triggerType.name,
            triggerValue = normalizedTrigger,
            actionsJson = json.encodeToString(cleanActions),
            runCount = scenario.runCount,
            lastRunAtEpochMs = scenario.lastRunAtEpochMs,
            createdAtEpochMs = scenario.createdAtEpochMs
        )
        scenarioDao.upsert(entity)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        scenarioDao.setEnabled(id, enabled)
    }

    suspend fun setPinnedToWidget(id: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        scenarioDao.setPinned(id, pinned)
    }

    suspend fun deleteScenario(id: Long) = withContext(Dispatchers.IO) {
        scenarioDao.deleteById(id)
    }

    suspend fun onTagScanned(tag: ScannedTagInfo): List<ScenarioExecutionResult> =
        withContext(Dispatchers.IO) {
            val enabled = scenarioDao.getEnabledScenarios().map { it.toDomain() }
            val matched = enabled.filter { scenario -> matchesTag(scenario, tag) }
            val results = matched.map { scenario -> executeScenario(scenario) }.toMutableList()

            // Also execute autonomous TagForge NDEF scenario written directly onto the NFC tag
            // (works on any number of tags and on friends' phones with TagForge installed!).
            val embedded = ScenarioTagCodec.decodeFromRecords(tag.records)
            if (embedded != null && results.none { it.scenarioName.equals(embedded.name, ignoreCase = true) }) {
                val autonomous = AutomationScenario(
                    id = 0L,
                    name = embedded.name,
                    triggerValue = tag.uid.uidHex,
                    actions = embedded.actions
                )
                results += executeScenario(autonomous)
            }
            results
        }

    suspend fun executeScenarioById(id: Long): ScenarioExecutionResult? = withContext(Dispatchers.IO) {
        val scenario = scenarioDao.getById(id)?.toDomain() ?: return@withContext null
        executeScenario(scenario)
    }

    suspend fun executeScenario(scenario: AutomationScenario): ScenarioExecutionResult {
        // Execute background prep steps first, then app/URL launches strictly in list order
        // (so the LAST app in the list remains on the foreground screen), then background media
        // playback keys (safe from Android 14/15 BAL), and finally any system toggle panels
        // (Bluetooth / Wi-Fi) so a system prompt appears cleanly ON TOP of the foreground app.
        val indexed = scenario.actions.withIndex().toList()
        val executionOrder = indexed.sortedBy { (_, step) ->
            when (step) {
                is ActionStep.SetMediaVolume,
                is ActionStep.SetRingerMode,
                is ActionStep.CopyText,
                is ActionStep.HomeAssistantWebhook,
                is ActionStep.HomeAssistantServiceCall,
                is ActionStep.YandexDeviceControl,
                is ActionStep.YandexScenarioRun,
                is ActionStep.WakeOnLan,
                is ActionStep.StartTimer -> 0
                is ActionStep.LaunchApp,
                is ActionStep.OpenUrl -> 1
                is ActionStep.MediaPlayback -> 2
                is ActionStep.BluetoothToggle,
                is ActionStep.WifiToggle -> 3
            }
        }

        val resultsByIndex = arrayOfNulls<StepExecutionResult>(scenario.actions.size)
        var launchedAppOrUrl = false
        for ((origIndex, step) in executionOrder) {
            if (step is ActionStep.MediaPlayback && launchedAppOrUrl) {
                delay(350L)
            } else if ((step is ActionStep.BluetoothToggle || step is ActionStep.WifiToggle) && launchedAppOrUrl) {
                delay(280L)
            }
            val result = executeStep(step)
            resultsByIndex[origIndex] = result
            if ((step is ActionStep.LaunchApp || step is ActionStep.OpenUrl) && result.success) {
                launchedAppOrUrl = true
            }
        }

        if (scenario.id > 0L) {
            scenarioDao.markExecuted(scenario.id, System.currentTimeMillis())
        }
        return ScenarioExecutionResult(
            scenarioId = scenario.id,
            scenarioName = scenario.name,
            stepResults = resultsByIndex.filterNotNull()
        )
    }

    internal fun matchesTag(scenario: AutomationScenario, tag: ScannedTagInfo): Boolean {
        if (!scenario.enabled || scenario.triggerValue.isBlank()) return false
        return when (scenario.triggerType) {
            TriggerType.UID_MATCH -> {
                // Never trigger UID automation on ephemeral Random UIDs
                if (tag.uid.isRandomUid) return false
                val tagUid = UidAnalyzer.normalizeUidHex(tag.uid.uidHex)
                ScenarioHelpers.parseTriggerUids(scenario.triggerValue).any { it == tagUid }
            }

            TriggerType.NDEF_URI_PREFIX -> {
                val prefix = scenario.triggerValue.trim()
                tag.records.any { rec ->
                    rec.kind == "URI" && rec.summary.startsWith(prefix, ignoreCase = true)
                }
            }

            TriggerType.NDEF_TEXT_CONTAINS -> {
                val needle = scenario.triggerValue.trim()
                tag.records.any { rec ->
                    rec.summary.contains(needle, ignoreCase = true)
                }
            }
        }
    }

    private suspend fun executeStep(step: ActionStep): StepExecutionResult = when (step) {
        is ActionStep.OpenUrl -> withContext(Dispatchers.Main) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(step.url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                StepExecutionResult(step.displayTitle, true, "Открыто: ${step.url}")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Не удалось открыть ссылку")
            }
        }

        is ActionStep.LaunchApp -> withContext(Dispatchers.Main) {
            runCatching {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(step.packageName)
                    ?: error("Приложение ${step.displaySubtitle} (${step.packageName}) не установлено")
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                StepExecutionResult(step.displayTitle, true, "Запущено: ${step.displaySubtitle}")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Ошибка запуска")
            }
        }

        is ActionStep.CopyText -> withContext(Dispatchers.Main) {
            runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("TagForge", step.text))
                StepExecutionResult(step.displayTitle, true, "Текст скопирован в буфер")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Ошибка буфера обмена")
            }
        }

        is ActionStep.SetRingerMode -> withContext(Dispatchers.Main) {
            executeSetRingerMode(step)
        }

        is ActionStep.SetMediaVolume -> withContext(Dispatchers.Main) {
            runCatching {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val clampedPct = step.percent.coerceIn(0, 100)
                val targetIndex = ((clampedPct / 100f) * max).roundToInt().coerceIn(0, max)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, AudioManager.FLAG_SHOW_UI)
                StepExecutionResult(step.displayTitle, true, "Громкость медиа: $clampedPct% ($targetIndex/$max)")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Не удалось изменить громкость")
            }
        }

        is ActionStep.MediaPlayback -> withContext(Dispatchers.Main) {
            runCatching {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val now = SystemClock.uptimeMillis()
                audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
                audio.dispatchMediaKeyEvent(KeyEvent(now, now + 20L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
                StepExecutionResult(step.displayTitle, true, "Запущено воспроизведение (Play)")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Не удалось запустить музыку")
            }
        }

        is ActionStep.BluetoothToggle -> executeBluetoothToggle(step)

        is ActionStep.WifiToggle -> executeWifiToggle(step)

        is ActionStep.StartTimer -> withContext(Dispatchers.Main) {
            runCatching {
                val seconds = step.minutes.coerceIn(1, 1440) * 60
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    if (step.label.isNotBlank()) {
                        putExtra(AlarmClock.EXTRA_MESSAGE, step.label)
                    }
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                StepExecutionResult(step.displayTitle, true, "Запущен таймер: ${step.displaySubtitle}")
            }.getOrElse { ex ->
                StepExecutionResult(step.displayTitle, false, ex.localizedMessage ?: "Не удалось запустить таймер")
            }
        }

        is ActionStep.HomeAssistantWebhook -> HomeAssistantExecutor.executeWebhook(step)
        is ActionStep.HomeAssistantServiceCall -> HomeAssistantExecutor.executeService(step)
        is ActionStep.YandexDeviceControl -> yandexSmartHome?.executeDeviceAction(step)
            ?: StepExecutionResult(step.displayTitle, false, "Модуль умных устройств не инициализирован")
        is ActionStep.YandexScenarioRun -> yandexSmartHome?.executeScenarioAction(step)
            ?: StepExecutionResult(step.displayTitle, false, "Модуль умных устройств не инициализирован")
        is ActionStep.WakeOnLan -> WakeOnLanExecutor.send(step)
    }

    private fun executeSetRingerMode(step: ActionStep.SetRingerMode): StepExecutionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        if (step.mode == RingerTarget.SILENT && nm != null && !nm.isNotificationPolicyAccessGranted) {
            runCatching {
                val policyIntent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(policyIntent)
            }
            return StepExecutionResult(
                step.displayTitle,
                false,
                "Для режима «Без звука» выдайте TagForge доступ «Не беспокоить» в открывшемся окне"
            )
        }

        return runCatching {
            val target = when (step.mode) {
                RingerTarget.NORMAL -> AudioManager.RINGER_MODE_NORMAL
                RingerTarget.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                RingerTarget.SILENT -> AudioManager.RINGER_MODE_SILENT
            }
            audio.ringerMode = target
            StepExecutionResult(step.displayTitle, true, "Профиль: ${step.mode.displayName}")
        }.getOrElse { ex ->
            StepExecutionResult(
                step.displayTitle,
                false,
                "Нужен доступ «Не беспокоить» или система ограничила смену звука: ${ex.localizedMessage.orEmpty()}"
            )
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeBluetoothToggle(step: ActionStep.BluetoothToggle): StepExecutionResult {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
            ?: return StepExecutionResult(step.displayTitle, false, "Bluetooth-модуль не обнаружен")

        val hasConnectPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

        if (step.hasTargetDevice) {
            return executeBluetoothTargetDevice(step, adapter, hasConnectPermission)
        }

        if (hasConnectPermission) {
            val currentlyEnabled = runCatching { adapter.isEnabled }.getOrNull()
            if (currentlyEnabled != null) {
                if (step.enable && currentlyEnabled) {
                    return StepExecutionResult(step.displayTitle, true, "Bluetooth уже включён")
                }
                if (!step.enable && !currentlyEnabled) {
                    return StepExecutionResult(step.displayTitle, true, "Bluetooth уже выключен")
                }
            }

            // Android 8–12 (API < 33): direct native toggle works silently out of the box without a bridge
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                val toggled = runCatching {
                    if (step.enable) adapter.enable() else adapter.disable()
                }.getOrDefault(false)
                if (toggled) {
                    return StepExecutionResult(
                        step.displayTitle,
                        true,
                        if (step.enable) "Bluetooth включён" else "Bluetooth выключен"
                    )
                }
            }
        }

        // System Routines Bridge (Samsung Modes & Routines / MacroDroid / Tasker — zero debugging, survives reboot!)
        if (systemRoutinesBridge?.triggerBluetooth(step.enable) == true) {
            return StepExecutionResult(
                step.displayTitle,
                true,
                if (step.enable) "Bluetooth включён (Мост сценариев)" else "Bluetooth выключен (Мост сценариев)"
            )
        }

        if (!hasConnectPermission) {
            withContext(Dispatchers.Main) { openBluetoothSettings() }
            return StepExecutionResult(
                step.displayTitle,
                true,
                "Открыты настройки Bluetooth (разрешите «Устройства поблизости» для автопроверки статуса)"
            )
        }

        return withContext(Dispatchers.Main) {
            if (step.enable) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    @Suppress("DEPRECATION")
                    val enabled = runCatching { adapter.enable() }.getOrDefault(false)
                    if (enabled) {
                        return@withContext StepExecutionResult(step.displayTitle, true, "Bluetooth включён")
                    }
                }
                // Android 13+: official 1-tap system enable dialog
                val requested = runCatching {
                    val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (requested) {
                    return@withContext StepExecutionResult(step.displayTitle, true, "Открыт запрос включения Bluetooth (в 1 тап)")
                }
                openBluetoothSettings()
                StepExecutionResult(step.displayTitle, true, "Открыты настройки Bluetooth для включения")
            } else {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    @Suppress("DEPRECATION")
                    val disabled = runCatching { adapter.disable() }.getOrDefault(false)
                    if (disabled) {
                        return@withContext StepExecutionResult(step.displayTitle, true, "Bluetooth выключен")
                    }
                }
                // Android 13+ blocks silent Bluetooth disable for third-party non-root apps
                openBluetoothSettings()
                StepExecutionResult(
                    step.displayTitle,
                    true,
                    "Bluetooth включён — открыта панель для отключения (ограничение Android 13+)"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun executeBluetoothTargetDevice(
        step: ActionStep.BluetoothToggle,
        adapter: BluetoothAdapter,
        hasConnectPermission: Boolean
    ): StepExecutionResult {
        val targetLabel = step.deviceName.ifBlank { step.deviceMac }
        val targetMac = step.deviceMac.trim().uppercase()

        if (!hasConnectPermission) {
            withContext(Dispatchers.Main) { openBluetoothSettings() }
            return StepExecutionResult(
                step.displayTitle,
                true,
                "Открыт список Bluetooth — выберите «$targetLabel» (разрешите «Устройства поблизости»)"
            )
        }

        var isEnabled = runCatching { adapter.isEnabled }.getOrDefault(false)
        if (!isEnabled) {
            if (systemRoutinesBridge?.triggerBluetooth(true) == true) {
                repeat(10) {
                    delay(180L)
                    if (runCatching { adapter.isEnabled }.getOrDefault(false)) {
                        isEnabled = true
                        return@repeat
                    }
                }
            }
            if (!isEnabled) {
                return withContext(Dispatchers.Main) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        @Suppress("DEPRECATION")
                        runCatching { adapter.enable() }
                    } else {
                        runCatching {
                            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }.onFailure { openBluetoothSettings() }
                    }
                    StepExecutionResult(
                        step.displayTitle,
                        true,
                        "Запрошено включение Bluetooth для «$targetLabel»"
                    )
                }
            }
        }

        // Check whether the target audio/headset device is already connected via public BluetoothProfile API
        val alreadyConnected = isBluetoothDeviceConnected(adapter, targetMac)
        if (alreadyConnected) {
            return StepExecutionResult(
                step.displayTitle,
                true,
                "Уже подключено: $targetLabel"
            )
        }

        // Android restricts silent programmatic A2DP/HFP connect() for non-system apps;
        // open Bluetooth settings so the user can tap the target device in 1 tap.
        withContext(Dispatchers.Main) { openBluetoothSettings() }
        return StepExecutionResult(
            step.displayTitle,
            true,
            "Выберите «$targetLabel» в списке Bluetooth"
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun isBluetoothDeviceConnected(adapter: BluetoothAdapter, targetMacUpper: String): Boolean {
        val profiles = listOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
        for (profile in profiles) {
            val found = withTimeoutOrNull(500L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    val listener = object : BluetoothProfile.ServiceListener {
                        override fun onServiceConnected(p: Int, proxy: BluetoothProfile) {
                            val connected = runCatching {
                                proxy.connectedDevices.any { dev ->
                                    dev.address.equals(targetMacUpper, ignoreCase = true)
                                }
                            }.getOrDefault(false)
                            runCatching { adapter.closeProfileProxy(p, proxy) }
                            if (cont.isActive) cont.resume(connected)
                        }

                        override fun onServiceDisconnected(p: Int) {
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                    val ok = runCatching { adapter.getProfileProxy(context.applicationContext, listener, profile) }
                        .getOrDefault(false)
                    if (!ok && cont.isActive) {
                        cont.resume(false)
                    }
                }
            } ?: false
            if (found) return true
        }
        return false
    }

    private fun openBluetoothSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private suspend fun executeWifiToggle(step: ActionStep.WifiToggle): StepExecutionResult {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return StepExecutionResult(step.displayTitle, false, "Wi-Fi модуль не обнаружен")

        val currentlyEnabled = runCatching { wifiManager.isWifiEnabled }.getOrNull()
        if (currentlyEnabled != null) {
            if (step.enable && currentlyEnabled) {
                return StepExecutionResult(step.displayTitle, true, "Wi-Fi уже включён")
            }
            if (!step.enable && !currentlyEnabled) {
                return StepExecutionResult(step.displayTitle, true, "Wi-Fi уже выключен")
            }
        }

        // Android 8–9 (API < 29): direct native Wi-Fi toggle works silently without a bridge
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val changed = runCatching { wifiManager.setWifiEnabled(step.enable) }.getOrDefault(false)
            if (changed) {
                return StepExecutionResult(
                    step.displayTitle,
                    true,
                    if (step.enable) "Wi-Fi включён" else "Wi-Fi выключен"
                )
            }
        }

        // System Routines Bridge (Samsung Modes & Routines / MacroDroid / Tasker — zero debugging, survives reboot!)
        if (systemRoutinesBridge?.triggerWifi(step.enable) == true) {
            return StepExecutionResult(
                step.displayTitle,
                true,
                if (step.enable) "Wi-Fi включён (Мост сценариев)" else "Wi-Fi выключен (Мост сценариев)"
            )
        }

        // Android 10+: open native floating Wi-Fi quick toggle panel (fallback to Wi-Fi settings)
        withContext(Dispatchers.Main) {
            val panelOpened = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val panelIntent = Intent(Settings.Panel.ACTION_WIFI).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(panelIntent)
                    true
                }.getOrDefault(false)
            } else false

            if (!panelOpened) {
                runCatching {
                    val settingsIntent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                }
            }
        }

        return StepExecutionResult(
            step.displayTitle,
            true,
            if (step.enable) "Открыта быстрая панель включения Wi-Fi" else "Открыта быстрая панель отключения Wi-Fi"
        )
    }

    private fun ScenarioEntity.toDomain(): AutomationScenario {
        val parsedActions = runCatching {
            json.decodeFromString<List<ActionStep>>(actionsJson)
        }.getOrDefault(emptyList())
        return AutomationScenario(
            id = id,
            name = name,
            description = description,
            enabled = enabled,
            pinnedToWidget = pinnedToWidget,
            triggerType = TriggerType.fromNameOrDefault(triggerType),
            triggerValue = triggerValue,
            actions = parsedActions,
            runCount = runCount,
            lastRunAtEpochMs = lastRunAtEpochMs,
            createdAtEpochMs = createdAtEpochMs
        )
    }
}
