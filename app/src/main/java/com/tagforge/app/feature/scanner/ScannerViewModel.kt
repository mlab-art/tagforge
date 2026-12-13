package com.tagforge.app.feature.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tagforge.app.AppContainer
import com.tagforge.app.core.automation.ScenarioExecutionResult
import com.tagforge.app.core.nfc.ChipInfo
import com.tagforge.app.core.nfc.NfcController
import com.tagforge.app.core.nfc.NfcHardwareState
import com.tagforge.app.core.nfc.NfcMemoryInfo
import com.tagforge.app.core.nfc.NfcSessionMode
import com.tagforge.app.core.nfc.ParsedNdefRecord
import com.tagforge.app.core.nfc.ScannedTagInfo
import com.tagforge.app.core.nfc.TagEraseMode
import com.tagforge.app.core.nfc.TagEraseOutcome
import com.tagforge.app.core.nfc.TagEraseRequest
import com.tagforge.app.core.nfc.TagPasswordAction
import com.tagforge.app.core.nfc.TagPasswordOutcome
import com.tagforge.app.core.nfc.TagPasswordRequest
import com.tagforge.app.core.nfc.UidAnalysis
import com.tagforge.app.core.settings.UserPreferencesRepository
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.data.db.ScanHistoryDao
import com.tagforge.app.data.db.ScanHistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class ScannerUiState(
    val hardwareState: NfcHardwareState = NfcHardwareState.AVAILABLE_ENABLED,
    val activeTag: ScannedTagInfo? = null,
    val scanHistoryEnabled: Boolean = false,
    val ntagPasswordEnabled: Boolean = false,
    val history: List<ScanHistoryEntity> = emptyList(),
    val searchQuery: String = "",
    val lastAutomationBanner: String? = null,
    val isEraseArmed: Boolean = false,
    val armedEraseMode: TagEraseMode = TagEraseMode.FAST_NDEF,
    val armedEraseTargetHint: String? = null,
    val lastEraseOutcome: TagEraseOutcome? = null,
    val isPasswordArmed: Boolean = false,
    val armedPasswordAction: TagPasswordAction = TagPasswordAction.SET_PASSWORD,
    val armedPasswordTargetHint: String? = null,
    val lastPasswordOutcome: TagPasswordOutcome? = null
)

class ScannerViewModel(
    private val nfcController: NfcController,
    private val scanHistoryDao: ScanHistoryDao,
    private val userPreferences: UserPreferencesRepository,
    private val json: Json
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val automationBanner = MutableStateFlow<String?>(null)
    private val lastEraseOutcome = MutableStateFlow<TagEraseOutcome?>(null)
    private val lastPasswordOutcome = MutableStateFlow<TagPasswordOutcome?>(null)

    private val scanBaseFlow = combine(
        nfcController.hardwareState,
        nfcController.lastScannedTag,
        scanHistoryDao.observeRecent(100),
        searchQuery,
        automationBanner
    ) { hw, activeTag, history, query, banner ->
        val filtered = if (query.isBlank()) {
            history
        } else {
            val q = query.trim().lowercase()
            history.filter {
                it.uidHex.lowercase().contains(q) ||
                    it.chipName.lowercase().contains(q) ||
                    it.ndefSummary.lowercase().contains(q) ||
                    (it.customLabel?.lowercase()?.contains(q) == true)
            }
        }
        ScannerUiState(
            hardwareState = hw,
            activeTag = activeTag,
            history = filtered,
            searchQuery = query,
            lastAutomationBanner = banner
        )
    }

    val uiState: StateFlow<ScannerUiState> = combine(
        scanBaseFlow,
        nfcController.sessionMode,
        lastEraseOutcome,
        lastPasswordOutcome,
        userPreferences.preferences
    ) { base, sessionMode, eraseOutcome, passwordOutcome, prefs ->
        val eraseSession = sessionMode as? NfcSessionMode.Erase
        val passwordSession = sessionMode as? NfcSessionMode.Password
        base.copy(
            scanHistoryEnabled = prefs.scanHistoryEnabled,
            ntagPasswordEnabled = prefs.ntagPasswordEnabled,
            isEraseArmed = eraseSession != null,
            armedEraseMode = eraseSession?.request?.mode ?: TagEraseMode.FAST_NDEF,
            armedEraseTargetHint = eraseSession?.request?.targetHint,
            lastEraseOutcome = eraseOutcome,
            isPasswordArmed = passwordSession != null,
            armedPasswordAction = passwordSession?.request?.action ?: TagPasswordAction.SET_PASSWORD,
            armedPasswordTargetHint = passwordSession?.request?.targetHint,
            lastPasswordOutcome = passwordOutcome
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScannerUiState(
            scanHistoryEnabled = userPreferences.preferences.value.scanHistoryEnabled,
            ntagPasswordEnabled = userPreferences.preferences.value.ntagPasswordEnabled
        )
    )

    init {
        viewModelScope.launch {
            nfcController.automationFeedback.collect { result: ScenarioExecutionResult ->
                val lang = userPreferences.preferences.value.language
                val prefix = if (result.allSucceeded) {
                    tr(lang, "Выполнен сценарий", "Scenario executed")
                } else {
                    tr(lang, "Сценарий с ошибкой", "Scenario failed")
                }
                val stepsLabel = tr(lang, "шагов", "steps")
                automationBanner.value = "$prefix «${result.scenarioName}» (${result.stepResults.size} $stepsLabel)"
            }
        }
        viewModelScope.launch {
            nfcController.eraseOutcome.collect { outcome ->
                lastEraseOutcome.value = outcome
            }
        }
        viewModelScope.launch {
            nfcController.passwordOutcome.collect { outcome ->
                lastPasswordOutcome.value = outcome
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun dismissAutomationBanner() {
        automationBanner.value = null
    }

    fun clearActiveScan() {
        nfcController.clearInspectedTag()
        automationBanner.value = null
        lastEraseOutcome.value = null
        lastPasswordOutcome.value = null
    }

    fun armErase(mode: TagEraseMode, targetHint: String? = null) {
        lastEraseOutcome.value = null
        nfcController.armErase(TagEraseRequest(mode = mode, targetHint = targetHint))
    }

    fun cancelErase() {
        nfcController.cancelErase()
    }

    fun dismissEraseOutcome() {
        lastEraseOutcome.value = null
    }

    fun armPassword(action: TagPasswordAction, password: String, targetHint: String? = null) {
        lastPasswordOutcome.value = null
        nfcController.armPassword(
            TagPasswordRequest(
                action = action,
                password = password,
                targetHint = targetHint
            )
        )
    }

    fun cancelPassword() {
        nfcController.cancelPassword()
    }

    fun dismissPasswordOutcome() {
        lastPasswordOutcome.value = null
    }

    fun inspectHistoryItem(entity: ScanHistoryEntity) {
        val records = runCatching {
            json.decodeFromString<List<ParsedNdefRecord>>(entity.recordsJson)
        }.getOrDefault(emptyList())

        val tagInfo = ScannedTagInfo(
            historyId = entity.id,
            uid = UidAnalysis(
                uidHex = entity.uidHex,
                rawByteLength = entity.uidByteLength,
                isRandomUid = entity.isRandomUid,
                isStableForTriggers = !entity.isRandomUid,
                manufacturer = entity.manufacturer,
                explanation = entity.uidNote
            ),
            chip = ChipInfo(
                displayName = entity.chipName,
                family = entity.chipFamily,
                technologies = entity.techListCsv.split(",").filter { it.isNotBlank() },
                detectedUserMemoryBytes = entity.totalUserBytes
            ),
            memory = NfcMemoryInfo(
                usedBytes = entity.usedBytes,
                maxNdefBytes = entity.maxNdefBytes,
                totalUserBytes = entity.totalUserBytes,
                isWritable = entity.isWritable,
                canMakeReadOnly = false,
                isNdefFormatted = entity.isNdefFormatted
            ),
            records = records,
            scannedAtEpochMs = entity.scannedAtEpochMs,
            customLabel = entity.customLabel
        )
        nfcController.selectHistoryAsInspected(tagInfo)
    }

    fun deleteHistoryItem(id: Long) {
        if (nfcController.lastScannedTag.value?.historyId == id) {
            nfcController.clearInspectedTag()
        }
        viewModelScope.launch {
            scanHistoryDao.deleteById(id)
        }
    }

    fun clearHistory() {
        clearActiveScan()
        viewModelScope.launch {
            scanHistoryDao.clearAll()
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ScannerViewModel(
                        nfcController = container.nfcController,
                        scanHistoryDao = container.database.scanHistoryDao(),
                        userPreferences = container.userPreferences,
                        json = container.json
                    ) as T
            }
    }
}
