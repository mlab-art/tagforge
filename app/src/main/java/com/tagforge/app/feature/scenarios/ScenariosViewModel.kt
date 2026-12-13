package com.tagforge.app.feature.scenarios

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tagforge.app.AppContainer
import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.AutomationEngine
import com.tagforge.app.core.automation.AutomationScenario
import com.tagforge.app.core.automation.RingerTarget
import com.tagforge.app.core.automation.ScenarioExecutionResult
import com.tagforge.app.core.automation.ScenarioHelpers
import com.tagforge.app.core.automation.TriggerType
import com.tagforge.app.core.ndef.BluetoothOobEncoder
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.PairedBluetoothDevice
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.tagforge.app.core.smarthome.YandexSmartHomeState
import com.tagforge.app.core.nfc.NfcController
import com.tagforge.app.core.nfc.NfcSessionMode
import com.tagforge.app.core.nfc.ScannedTagInfo
import com.tagforge.app.core.nfc.TagWriteOutcome
import com.tagforge.app.core.nfc.TagWriteRequest
import com.tagforge.app.core.nfc.WriteOrigin
import com.tagforge.app.feature.writer.InstalledAppItem
import com.tagforge.app.widget.TagForgeGlanceWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScenariosUiState(
    val scenarios: List<AutomationScenario> = emptyList(),
    val lastResult: ScenarioExecutionResult? = null,
    val prefilledUid: String? = null,
    val installedApps: List<InstalledAppItem> = emptyList(),
    val pairedBluetoothDevices: List<PairedBluetoothDevice> = emptyList(),
    val hasBluetoothPermission: Boolean = false,
    val isWriteArmed: Boolean = false,
    val armedScenarioLabel: String = "",
    val armedScenarioBytes: Int = 0,
    val lastWriteOutcome: TagWriteOutcome? = null
)

class ScenariosViewModel(
    private val appContext: Context,
    private val automationEngine: AutomationEngine,
    private val nfcController: NfcController,
    val yandexSmartHome: YandexSmartHomeRepository
) : ViewModel() {

    val yandexHomeState: StateFlow<YandexSmartHomeState>
        get() = yandexSmartHome.state

    val liveScannedTags: SharedFlow<ScannedTagInfo>
        get() = nfcController.liveTagScanned

    fun setScenarioCaptureMode(active: Boolean) {
        nfcController.setScenarioCaptureMode(active)
    }

    private val lastResult = MutableStateFlow<ScenarioExecutionResult?>(null)
    private val prefilledUid = MutableStateFlow<String?>(null)
    private val installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    private val pairedBluetoothState = MutableStateFlow<Pair<Boolean, List<PairedBluetoothDevice>>>(false to emptyList())
    private val writeBanner = MutableStateFlow(Triple(false, "", 0))
    private val lastWriteOutcome = MutableStateFlow<TagWriteOutcome?>(null)

    val uiState: StateFlow<ScenariosUiState> = combine(
        automationEngine.observeScenarios(),
        lastResult,
        prefilledUid,
        combine(installedApps, pairedBluetoothState) { apps, bt -> apps to bt },
        combine(writeBanner, lastWriteOutcome) { banner, outcome -> banner to outcome }
    ) { list, result, uid, (apps, bt), (banner, outcome) ->
        ScenariosUiState(
            scenarios = list,
            lastResult = result,
            prefilledUid = uid,
            installedApps = apps,
            hasBluetoothPermission = bt.first,
            pairedBluetoothDevices = bt.second,
            isWriteArmed = banner.first,
            armedScenarioLabel = banner.second,
            armedScenarioBytes = banner.third,
            lastWriteOutcome = outcome
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScenariosUiState()
    )

    init {
        loadInstalledApps()
        refreshPairedBluetoothDevices()
        viewModelScope.launch {
            nfcController.sessionMode.collect { mode ->
                val scenarioWrite = (mode as? NfcSessionMode.Write)
                    ?.takeIf { it.request.origin == WriteOrigin.SCENARIO }
                writeBanner.value = Triple(
                    scenarioWrite != null,
                    scenarioWrite?.request?.label.orEmpty(),
                    scenarioWrite?.request?.estimatedTotalBytes ?: 0
                )
            }
        }
        viewModelScope.launch {
            nfcController.writeResultEvents.collect { (origin, outcome) ->
                if (origin == WriteOrigin.SCENARIO) {
                    lastWriteOutcome.value = outcome
                }
            }
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                runCatching {
                    val pm = appContext.packageManager
                    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    pm.queryIntentActivities(launcherIntent, 0)
                        .map { resolveInfo ->
                            val appInfo = resolveInfo.activityInfo.applicationInfo
                            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                            InstalledAppItem(
                                label = resolveInfo.loadLabel(pm).toString(),
                                packageName = resolveInfo.activityInfo.packageName,
                                isSystemApp = isSystem
                            )
                        }
                        .distinctBy { it.packageName }
                        .sortedBy { it.label.lowercase() }
                }.getOrDefault(emptyList())
            }
            installedApps.value = apps
        }
    }

    fun setPrefilledUid(uidHex: String?) {
        prefilledUid.value = uidHex
    }

    fun consumePrefilledUid() {
        prefilledUid.value = null
    }

    /**
     * Creates a new scenario or updates an existing one.
     * Note: [triggerValue] is optional — a scenario can be saved without a bound tag,
     * tested or pinned to the home widget, and written to any number of physical NFC tags later.
     */
    fun saveScenario(
        existing: AutomationScenario?,
        name: String,
        description: String,
        triggerType: TriggerType,
        triggerValue: String,
        actions: List<ActionStep>,
        pinnedToWidget: Boolean
    ) {
        if (name.isBlank() || actions.isEmpty()) return
        viewModelScope.launch {
            val cleanActions = ScenarioHelpers.deduplicateSteps(actions)
            val scenario = if (existing != null) {
                existing.copy(
                    name = name.trim(),
                    description = description.trim(),
                    triggerType = triggerType,
                    triggerValue = triggerValue.trim(),
                    actions = cleanActions,
                    pinnedToWidget = pinnedToWidget
                )
            } else {
                AutomationScenario(
                    name = name.trim(),
                    description = description.trim(),
                    enabled = true,
                    pinnedToWidget = pinnedToWidget,
                    triggerType = triggerType,
                    triggerValue = triggerValue.trim(),
                    actions = cleanActions
                )
            }
            automationEngine.saveScenario(scenario)
            refreshGlanceWidgets()
        }
    }

    fun updateScenarioVolume(
        scenario: AutomationScenario,
        percent: Int,
        lang: AppLanguage
    ) {
        val updatedActions = ScenarioHelpers.updateMediaVolume(scenario.actions, percent)
        if (updatedActions == scenario.actions) return
        viewModelScope.launch {
            automationEngine.saveScenario(
                scenario.copy(
                    actions = updatedActions,
                    description = ScenarioHelpers.summarizeActions(updatedActions, lang)
                )
            )
            refreshGlanceWidgets()
        }
    }

    fun updateScenarioRingerMode(
        scenario: AutomationScenario,
        mode: RingerTarget,
        lang: AppLanguage
    ) {
        val updatedActions = ScenarioHelpers.updateRingerMode(scenario.actions, mode)
        if (updatedActions == scenario.actions) return
        viewModelScope.launch {
            automationEngine.saveScenario(
                scenario.copy(
                    actions = updatedActions,
                    description = ScenarioHelpers.summarizeActions(updatedActions, lang)
                )
            )
            refreshGlanceWidgets()
        }
    }

    fun updateScenarioWifi(
        scenario: AutomationScenario,
        enable: Boolean,
        lang: AppLanguage
    ) {
        val updatedActions = ScenarioHelpers.updateWifiToggle(scenario.actions, enable)
        if (updatedActions == scenario.actions) return
        viewModelScope.launch {
            automationEngine.saveScenario(
                scenario.copy(
                    actions = updatedActions,
                    description = ScenarioHelpers.summarizeActions(updatedActions, lang)
                )
            )
            refreshGlanceWidgets()
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedBluetoothDevices() {
        val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasPerm) {
            pairedBluetoothState.value = false to emptyList()
            return
        }
        viewModelScope.launch {
            val paired = withContext(Dispatchers.IO) {
                runCatching {
                    val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    val adapter = manager?.adapter
                    adapter?.bondedDevices
                        ?.mapNotNull { dev ->
                            val mac = BluetoothOobEncoder.normalizeMac(dev.address ?: return@mapNotNull null)
                                ?: return@mapNotNull null
                            PairedBluetoothDevice(
                                name = dev.name?.takeIf { it.isNotBlank() } ?: mac,
                                macAddress = mac
                            )
                        }
                        ?.sortedBy { it.name.lowercase() }
                        .orEmpty()
                }.getOrDefault(emptyList())
            }
            pairedBluetoothState.value = true to paired
        }
    }

    fun onBluetoothPermissionResult(granted: Boolean) {
        if (granted) {
            refreshPairedBluetoothDevices()
        } else {
            pairedBluetoothState.value = false to emptyList()
        }
    }

    fun updateScenarioBluetooth(
        scenario: AutomationScenario,
        enable: Boolean,
        deviceMac: String = "",
        deviceName: String = "",
        lang: AppLanguage
    ) {
        val updatedActions = ScenarioHelpers.updateBluetoothToggle(
            steps = scenario.actions,
            enable = enable,
            deviceMac = deviceMac,
            deviceName = deviceName
        )
        if (updatedActions == scenario.actions) return
        viewModelScope.launch {
            automationEngine.saveScenario(
                scenario.copy(
                    actions = updatedActions,
                    description = ScenarioHelpers.summarizeActions(updatedActions, lang)
                )
            )
            refreshGlanceWidgets()
        }
    }

    fun updateScenarioStepAt(
        scenario: AutomationScenario,
        stepIndex: Int,
        newStep: ActionStep,
        lang: AppLanguage
    ) {
        val updatedActions = ScenarioHelpers.replaceStepAt(scenario.actions, stepIndex, newStep)
        if (updatedActions == scenario.actions) return
        viewModelScope.launch {
            automationEngine.saveScenario(
                scenario.copy(
                    actions = updatedActions,
                    description = ScenarioHelpers.summarizeActions(updatedActions, lang)
                )
            )
            refreshGlanceWidgets()
        }
    }

    /**
     * Arms NFC writing for an autonomous TagForge NDEF scenario (`application/vnd.tagforge.scenario`)
     * or native Bluetooth OOB pairing record when the scenario contains only a paired Bluetooth device step.
     */
    fun armWriteScenarioToTag(
        name: String,
        actions: List<ActionStep>
    ) {
        if (actions.isEmpty()) return
        val draft = NdefPayloadBuilder.draftForScenario(name = name, actions = actions)
        val message = NdefPayloadBuilder.buildMessage(draft) ?: return
        val estimate = NdefPayloadBuilder.estimateBytes(draft)
        nfcController.armWrite(
            TagWriteRequest(
                label = name.trim().ifBlank { "Сценарий" },
                ndefMessage = message,
                estimatedTotalBytes = estimate.totalTagBytes,
                lockReadOnly = false,
                verifyAfterWrite = true,
                origin = WriteOrigin.SCENARIO
            )
        )
    }

    fun cancelTagWrite() {
        nfcController.cancelWrite()
    }

    fun dismissTagWriteOutcome() {
        lastWriteOutcome.value = null
    }

    fun toggleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            automationEngine.setEnabled(id, enabled)
            refreshGlanceWidgets()
        }
    }

    fun togglePinnedToWidget(id: Long, pinned: Boolean) {
        viewModelScope.launch {
            automationEngine.setPinnedToWidget(id, pinned)
            refreshGlanceWidgets()
        }
    }

    fun deleteScenario(id: Long) {
        viewModelScope.launch {
            automationEngine.deleteScenario(id)
            refreshGlanceWidgets()
        }
    }

    fun runScenarioNow(id: Long) {
        viewModelScope.launch {
            lastResult.value = automationEngine.executeScenarioById(id)
        }
    }

    fun clearLastResult() {
        lastResult.value = null
    }

    fun refreshYandexHome() {
        viewModelScope.launch {
            yandexSmartHome.refreshHome()
        }
    }

    private suspend fun refreshGlanceWidgets() {
        TagForgeGlanceWidget.requestUpdate(appContext)
    }

    companion object {
        fun factory(context: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ScenariosViewModel(
                        appContext = context.applicationContext,
                        automationEngine = container.automationEngine,
                        nfcController = container.nfcController,
                        yandexSmartHome = container.yandexSmartHome
                    ) as T
            }
    }
}
