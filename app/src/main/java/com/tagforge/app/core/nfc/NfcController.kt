package com.tagforge.app.core.nfc

import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.tagforge.app.core.automation.AutomationEngine
import com.tagforge.app.core.automation.ScenarioExecutionResult
import com.tagforge.app.core.settings.UserPreferencesRepository
import com.tagforge.app.core.ui.components.NameDropEffectBus
import com.tagforge.app.core.ui.components.NameDropKind
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.data.db.ScanHistoryDao
import com.tagforge.app.data.db.ScanHistoryEntity
import com.tagforge.app.widget.TagForgeGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class BackgroundTagDispatchResult(
    val scannedTag: ScannedTagInfo,
    val executionResults: List<ScenarioExecutionResult>
)

/**
 * Central NFC session coordinator bridging MainActivity's enableReaderMode / Intents,
 * Scanner inspection, NDEF writing/erasing, Room scan persistence, and non-root AutomationEngine.
 */
class NfcController(
    private val context: Context,
    private val scanHistoryDao: ScanHistoryDao,
    private val automationEngine: AutomationEngine,
    private val userPreferences: UserPreferencesRepository,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nfcIoMutex = Mutex()

    @Volatile
    private var lastLiveTag: Tag? = null

    @Volatile
    private var lastLiveTagAtMs: Long = 0L

    @Volatile
    private var scenarioCaptureMode: Boolean = false

    private val _hardwareState = MutableStateFlow(readHardwareState())
    val hardwareState: StateFlow<NfcHardwareState> = _hardwareState.asStateFlow()

    private val _sessionMode = MutableStateFlow<NfcSessionMode>(NfcSessionMode.Inspect)
    val sessionMode: StateFlow<NfcSessionMode> = _sessionMode.asStateFlow()

    private val _lastScannedTag = MutableStateFlow<ScannedTagInfo?>(null)
    val lastScannedTag: StateFlow<ScannedTagInfo?> = _lastScannedTag.asStateFlow()

    private val _liveTagScanned = MutableSharedFlow<ScannedTagInfo>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val liveTagScanned: SharedFlow<ScannedTagInfo> = _liveTagScanned.asSharedFlow()

    private val _writeOutcome = MutableSharedFlow<TagWriteOutcome>(extraBufferCapacity = 4)
    val writeOutcome: SharedFlow<TagWriteOutcome> = _writeOutcome.asSharedFlow()

    private val _writeResultEvents = MutableSharedFlow<Pair<WriteOrigin, TagWriteOutcome>>(extraBufferCapacity = 4)
    val writeResultEvents: SharedFlow<Pair<WriteOrigin, TagWriteOutcome>> = _writeResultEvents.asSharedFlow()

    private val _eraseOutcome = MutableSharedFlow<TagEraseOutcome>(extraBufferCapacity = 4)
    val eraseOutcome: SharedFlow<TagEraseOutcome> = _eraseOutcome.asSharedFlow()

    private val _passwordOutcome = MutableSharedFlow<TagPasswordOutcome>(extraBufferCapacity = 4)
    val passwordOutcome: SharedFlow<TagPasswordOutcome> = _passwordOutcome.asSharedFlow()

    private val _automationFeedback = MutableSharedFlow<ScenarioExecutionResult>(extraBufferCapacity = 4)
    val automationFeedback: SharedFlow<ScenarioExecutionResult> = _automationFeedback.asSharedFlow()

    fun refreshHardwareState() {
        _hardwareState.value = readHardwareState()
    }

    fun armWrite(request: TagWriteRequest) {
        _sessionMode.value = NfcSessionMode.Write(request)
    }

    fun cancelWrite() {
        _sessionMode.value = NfcSessionMode.Inspect
    }

    fun armErase(request: TagEraseRequest) {
        _sessionMode.value = NfcSessionMode.Erase(request)

        // If user clicked "Стереть эту метку" while that exact tag is STILL held against the back of the phone,
        // try erasing that live tag immediately so they don't have to lift and re-tap it!
        val candidate = lastLiveTag
        val ageMs = System.currentTimeMillis() - lastLiveTagAtMs
        val candidateUid = candidate?.id?.let { UidAnalyzer.formatUidHex(it) }
        if (request.targetHint != null &&
            candidate != null &&
            candidateUid != null &&
            request.targetHint.contains(candidateUid) &&
            ageMs in 0..15_000L
        ) {
            scope.launch {
                nfcIoMutex.withLock {
                    val activeMode = _sessionMode.value as? NfcSessionMode.Erase ?: return@withLock
                    if (activeMode.request != request) return@withLock
                    val immediateOutcome = NfcTagWriter.erase(candidate, request)
                    if (immediateOutcome !is TagEraseOutcome.Error) {
                        handleEraseCompletion(candidate, immediateOutcome)
                    }
                    // If it returned Error (tag already lifted away), keep Erase armed for the next tap!
                }
            }
        }
    }

    fun cancelErase() {
        _sessionMode.value = NfcSessionMode.Inspect
    }

    fun armPassword(request: TagPasswordRequest) {
        _sessionMode.value = NfcSessionMode.Password(request)

        val candidate = lastLiveTag
        val ageMs = System.currentTimeMillis() - lastLiveTagAtMs
        val candidateUid = candidate?.id?.let { UidAnalyzer.formatUidHex(it) }
        if (request.targetHint != null &&
            candidate != null &&
            candidateUid != null &&
            request.targetHint.contains(candidateUid) &&
            ageMs in 0..15_000L
        ) {
            scope.launch {
                nfcIoMutex.withLock {
                    val activeMode = _sessionMode.value as? NfcSessionMode.Password ?: return@withLock
                    if (activeMode.request != request) return@withLock
                    val immediateOutcome = NtagPasswordManager.execute(candidate, request)
                    if (immediateOutcome !is TagPasswordOutcome.Error) {
                        handlePasswordCompletion(immediateOutcome)
                    }
                }
            }
        }
    }

    fun cancelPassword() {
        _sessionMode.value = NfcSessionMode.Inspect
    }

    /**
     * Enables live UID/NDEF capture mode while the "Create Scenario" dialog is open so
     * tapping a tag auto-fills its UID without accidentally firing existing scenarios.
     */
    fun setScenarioCaptureMode(active: Boolean) {
        scenarioCaptureMode = active
    }

    fun selectHistoryAsInspected(tagInfo: ScannedTagInfo) {
        _lastScannedTag.value = tagInfo
    }

    fun clearInspectedTag() {
        _lastScannedTag.value = null
        lastLiveTag = null
        lastLiveTagAtMs = 0L
        _sessionMode.value = NfcSessionMode.Inspect
    }

    fun onTagDiscovered(tag: Tag, fallbackNdefMessage: NdefMessage? = null) {
        lastLiveTag = tag
        lastLiveTagAtMs = System.currentTimeMillis()

        scope.launch {
            nfcIoMutex.withLock {
                when (val mode = _sessionMode.value) {
                    is NfcSessionMode.Write -> {
                        val outcome = NfcTagWriter.write(tag, mode.request)
                        _writeOutcome.emit(outcome)
                        _writeResultEvents.emit(mode.request.origin to outcome)
                        if (outcome is TagWriteOutcome.Success) {
                            val lang = userPreferences.preferences.value.language
                            val unit = tr(lang, "Б", "B")
                            NameDropEffectBus.emit(
                                title = tr(lang, "Записано на NFC!", "Written to NFC!"),
                                subtitle = "${outcome.chipName} · ${outcome.writtenBytes} $unit",
                                kind = NameDropKind.WRITE_DONE
                            )
                            _sessionMode.value = NfcSessionMode.Inspect
                            // Also refresh inspected state after write so user immediately sees written data
                            runCatching { NfcTagInspector.inspect(tag) }.getOrNull()?.let { inspected ->
                                val id = persistScan(inspected)
                                _lastScannedTag.value = inspected.copy(historyId = id)
                            }
                        } else {
                            vibrateFeedback(success = false)
                        }
                    }

                    is NfcSessionMode.Erase -> {
                        val outcome = NfcTagWriter.erase(tag, mode.request)
                        handleEraseCompletion(tag, outcome)
                    }

                    is NfcSessionMode.Password -> {
                        val outcome = NtagPasswordManager.execute(tag, mode.request)
                        handlePasswordCompletion(outcome)
                    }

                    is NfcSessionMode.Inspect -> {
                        val inspected = NfcTagInspector.inspect(tag, fallbackNdefMessage)
                        val isCapturingScenario = scenarioCaptureMode
                        if (isCapturingScenario) {
                            val lang = userPreferences.preferences.value.language
                            NameDropEffectBus.emit(
                                title = tr(lang, "UID захвачен!", "UID Captured!"),
                                subtitle = "${inspected.chip.displayName} · ${inspected.uid.uidHex}",
                                kind = NameDropKind.NFC_TAG
                            )
                        } else {
                            emitScanArrivalWave(inspected)
                        }
                        val id = persistScan(inspected)
                        val saved = inspected.copy(historyId = id)
                        _lastScannedTag.value = saved
                        _liveTagScanned.emit(saved)

                        // Skip running existing scenarios while user is tapping a tag to capture its trigger
                        if (!isCapturingScenario) {
                            val results = automationEngine.onTagScanned(saved)
                            results.forEach { _automationFeedback.emit(it) }
                        }
                    }
                }
            }
        }
    }

    /**
     * Processes a background NFC tag received by [com.tagforge.app.SilentNfcDispatchActivity]
     * without opening the main TagForge window. Returns matching scenario execution results so
     * the transparent trampoline can confirm silently or hand off unknown tags to Scanner.
     */
    suspend fun processBackgroundTag(
        tag: Tag,
        fallbackNdefMessage: NdefMessage? = null
    ): BackgroundTagDispatchResult = withContext(Dispatchers.IO) {
        lastLiveTag = tag
        lastLiveTagAtMs = System.currentTimeMillis()
        nfcIoMutex.withLock {
            val inspected = NfcTagInspector.inspect(tag, fallbackNdefMessage)
            val id = persistScan(inspected)
            val saved = inspected.copy(historyId = id)
            _lastScannedTag.value = saved
            _liveTagScanned.emit(saved)

            val results = automationEngine.onTagScanned(saved)
            if (results.isNotEmpty()) {
                vibrateFeedback(success = results.all { it.allSucceeded })
                results.forEach { _automationFeedback.emit(it) }
            }
            BackgroundTagDispatchResult(scannedTag = saved, executionResults = results)
        }
    }

    fun vibrateResult(success: Boolean) {
        vibrateFeedback(success)
    }

    private suspend fun handleEraseCompletion(tag: Tag, outcome: TagEraseOutcome) {
        vibrateFeedback(success = outcome is TagEraseOutcome.Success)
        // Always disarm after single erase attempt so next tap cannot accidentally erase another tag
        _sessionMode.value = NfcSessionMode.Inspect
        _eraseOutcome.emit(outcome)
        if (outcome is TagEraseOutcome.Success) {
            // Re-read tag immediately so Scanner inspector reflects the newly wiped empty tag
            val refreshed = runCatching { NfcTagInspector.inspect(tag) }.getOrNull()
            if (refreshed != null) {
                val id = persistScan(refreshed)
                _lastScannedTag.value = refreshed.copy(historyId = id)
            } else {
                // If tag was lifted right as vibration fired, still clear stale records for matching UID
                val current = _lastScannedTag.value
                if (current != null && current.uid.uidHex == outcome.uidHex) {
                    _lastScannedTag.value = current.copy(
                        memory = current.memory.copy(usedBytes = 0, isNdefFormatted = true),
                        records = emptyList(),
                        scannedAtEpochMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    private suspend fun handlePasswordCompletion(outcome: TagPasswordOutcome) {
        vibrateFeedback(success = outcome is TagPasswordOutcome.Success)
        _sessionMode.value = NfcSessionMode.Inspect
        _passwordOutcome.emit(outcome)
        if (outcome is TagPasswordOutcome.Success) {
            val lang = userPreferences.preferences.value.language
            val title = if (outcome.action == TagPasswordAction.SET_PASSWORD) {
                tr(lang, "Пароль установлен!", "Password Set!")
            } else {
                tr(lang, "Пароль снят!", "Password Removed!")
            }
            NameDropEffectBus.emit(
                title = title,
                subtitle = "${outcome.chipName} · ${outcome.uidHex}",
                kind = NameDropKind.WRITE_DONE
            )
        }
    }

    private suspend fun persistScan(tagInfo: ScannedTagInfo): Long {
        if (!userPreferences.preferences.value.scanHistoryEnabled) {
            return 0L
        }
        val entity = ScanHistoryEntity(
            uidHex = tagInfo.uid.uidHex,
            uidByteLength = tagInfo.uid.rawByteLength,
            isRandomUid = tagInfo.uid.isRandomUid,
            uidNote = tagInfo.uid.explanation,
            manufacturer = tagInfo.uid.manufacturer,
            chipName = tagInfo.chip.displayName,
            chipFamily = tagInfo.chip.family,
            techListCsv = tagInfo.chip.technologies.joinToString(","),
            usedBytes = tagInfo.memory.usedBytes,
            maxNdefBytes = tagInfo.memory.maxNdefBytes,
            totalUserBytes = tagInfo.memory.totalUserBytes,
            isWritable = tagInfo.memory.isWritable,
            isNdefFormatted = tagInfo.memory.isNdefFormatted,
            ndefSummary = tagInfo.ndefSummary,
            recordsJson = json.encodeToString(tagInfo.records),
            scannedAtEpochMs = tagInfo.scannedAtEpochMs,
            customLabel = tagInfo.customLabel
        )
        val insertedId = scanHistoryDao.insert(entity)
        TagForgeGlanceWidget.requestUpdate(context)
        return insertedId
    }

    private fun emitScanArrivalWave(tag: ScannedTagInfo) {
        val lang = userPreferences.preferences.value.language
        val firstRecord = tag.records.firstOrNull()
        val (kind, title, subtitle) = when (firstRecord?.kind) {
            "WIFI" -> Triple(
                NameDropKind.WIFI,
                tr(lang, "Wi-Fi прочитан с NFC!", "Wi-Fi Read from NFC!"),
                firstRecord.summary
            )
            "VCARD" -> Triple(
                NameDropKind.VCARD,
                tr(lang, "Визитка прочитана!", "vCard Read!"),
                firstRecord.summary
            )
            "BLUETOOTH" -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "Bluetooth-метка прочитана!", "Bluetooth Tag Read!"),
                firstRecord.summary
            )
            "PHONE" -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "Номер звонка прочитан!", "Phone Number Read!"),
                firstRecord.summary
            )
            "SMS" -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "SMS-метка прочитана!", "SMS Tag Read!"),
                firstRecord.summary
            )
            "GEO" -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "Геолокация прочитана!", "Location Tag Read!"),
                firstRecord.summary
            )
            "TAGFORGE_SCENARIO" -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "Сценарий TagForge!", "TagForge Scenario!"),
                firstRecord.summary
            )
            "URI" -> Triple(
                NameDropKind.URL,
                tr(lang, "Ссылка прочитана!", "Link Read!"),
                firstRecord.summary
            )
            else -> Triple(
                NameDropKind.NFC_TAG,
                tr(lang, "NFC-метка прочитана", "NFC Tag Scanned"),
                "${tag.chip.displayName} · ${tag.uid.uidHex}"
            )
        }
        NameDropEffectBus.emit(title = title, subtitle = subtitle, kind = kind)
    }

    private fun readHardwareState(): NfcHardwareState {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        return when {
            adapter == null -> NfcHardwareState.NOT_SUPPORTED
            adapter.isEnabled -> NfcHardwareState.AVAILABLE_ENABLED
            else -> NfcHardwareState.AVAILABLE_DISABLED
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateFeedback(success: Boolean) {
        if (!userPreferences.preferences.value.hapticEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (success) {
                vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 70, 90), -1))
            }
        }
    }
}
