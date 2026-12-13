package com.tagforge.app.core.smarthome

import android.content.Context
import com.tagforge.app.BuildConfig
import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.StepExecutionResult
import com.tagforge.app.core.automation.YandexDeviceCommand
import com.tagforge.app.core.security.KeystoreCryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

data class YandexSmartHomeState(
    val isConnected: Boolean = false,
    val clientId: String = "",
    val hasBuiltInClientId: Boolean = false,
    val devices: List<YandexDeviceSummary> = emptyList(),
    val scenarios: List<YandexScenarioSummary> = emptyList(),
    val lastSyncedAtEpochMs: Long = 0L,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * Manages Yandex Smart Home («Дом с Алисой») integration:
 * - Encrypts the user's OAuth token with Android Keystore AES-256-GCM (never written to NFC tags)
 * - Syncs rooms, lights, sockets, and Alice scenarios via `GET /v1.0/user/info`
 * - Executes device actions (On / Off / true Toggle / Brightness) and Alice scenarios (e.g. music + lights)
 */
class YandexSmartHomeRepository(
    context: Context,
    private val cryptoManager: KeystoreCryptoManager,
    private val json: Json
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val builtInClientId = BuildConfig.YANDEX_OAUTH_CLIENT_ID.trim()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<YandexSmartHomeState> = _state.asStateFlow()

    private fun loadInitialState(): YandexSmartHomeState {
        val savedClientId = prefs.getString(KEY_CLIENT_ID, "").orEmpty().trim()
        val effectiveClientId = savedClientId.ifBlank { builtInClientId }
        val hasToken = !prefs.getString(KEY_TOKEN_CT, null).isNullOrBlank() &&
            !prefs.getString(KEY_TOKEN_IV, null).isNullOrBlank()
        val cachedSnapshot = prefs.getString(KEY_SNAPSHOT_JSON, null)?.let { raw ->
            runCatching { json.decodeFromString<YandexHomeSnapshot>(raw) }.getOrNull()
        } ?: YandexHomeSnapshot()

        return YandexSmartHomeState(
            isConnected = hasToken,
            clientId = effectiveClientId,
            hasBuiltInClientId = builtInClientId.isNotEmpty(),
            devices = cachedSnapshot.devices,
            scenarios = cachedSnapshot.scenarios,
            lastSyncedAtEpochMs = cachedSnapshot.syncedAtEpochMs
        )
    }

    fun saveClientId(rawClientId: String) {
        val clean = rawClientId.trim()
        prefs.edit().putString(KEY_CLIENT_ID, clean).apply()
        val effective = clean.ifBlank { builtInClientId }
        _state.update { it.copy(clientId = effective, errorMessage = null) }
    }

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    suspend fun handleOAuthCallback(uriString: String): Result<YandexHomeSnapshot> {
        val oauthError = YandexOAuthHelper.extractErrorFromCallback(uriString)
        if (oauthError != null) {
            val msg = "OAuth: $oauthError"
            _state.update { it.copy(isSyncing = false, errorMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        val token = YandexOAuthHelper.extractAccessTokenFromCallback(uriString)
        if (token.isNullOrBlank()) {
            val msg = "Не удалось получить access_token из ответа сервера"
            _state.update { it.copy(isSyncing = false, errorMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        return connectWithToken(token)
    }

    suspend fun connectWithToken(rawInput: String): Result<YandexHomeSnapshot> = withContext(Dispatchers.IO) {
        val token = YandexOAuthHelper.extractTokenFromUserPaste(rawInput)
        if (token.isBlank()) {
            val msg = "Введите OAuth-токен или ссылку с access_token"
            _state.update { it.copy(errorMessage = msg, statusMessage = null) }
            return@withContext Result.failure(IllegalArgumentException(msg))
        }

        _state.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
        val fetchResult = fetchUserInfo(token)
        fetchResult.onSuccess { snapshot ->
            val encrypted = cryptoManager.encrypt(token)
            prefs.edit()
                .putString(KEY_TOKEN_CT, encrypted.ciphertextBase64)
                .putString(KEY_TOKEN_IV, encrypted.ivBase64)
                .putString(KEY_SNAPSHOT_JSON, json.encodeToString(snapshot))
                .apply()
            _state.update {
                it.copy(
                    isConnected = true,
                    devices = snapshot.devices,
                    scenarios = snapshot.scenarios,
                    lastSyncedAtEpochMs = snapshot.syncedAtEpochMs,
                    isSyncing = false,
                    errorMessage = null,
                    statusMessage = "Подключено: устройств ${snapshot.devices.size}, сценариев ${snapshot.scenarios.size}"
                )
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Ошибка подключения к API умных устройств"
            _state.update { it.copy(isSyncing = false, errorMessage = msg, statusMessage = null) }
        }
        fetchResult
    }

    suspend fun refreshHome(): Result<YandexHomeSnapshot> = withContext(Dispatchers.IO) {
        val token = readDecryptedToken()
        if (token.isNullOrBlank()) {
            val msg = "API умных устройств не подключён"
            _state.update { it.copy(isConnected = false, errorMessage = msg) }
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _state.update { it.copy(isSyncing = true, errorMessage = null, statusMessage = null) }
        val fetchResult = fetchUserInfo(token)
        fetchResult.onSuccess { snapshot ->
            prefs.edit()
                .putString(KEY_SNAPSHOT_JSON, json.encodeToString(snapshot))
                .apply()
            _state.update {
                it.copy(
                    isConnected = true,
                    devices = snapshot.devices,
                    scenarios = snapshot.scenarios,
                    lastSyncedAtEpochMs = snapshot.syncedAtEpochMs,
                    isSyncing = false,
                    statusMessage = "Обновлено: устройств ${snapshot.devices.size}, сценариев ${snapshot.scenarios.size}"
                )
            }
        }.onFailure { err ->
            val msg = err.localizedMessage ?: "Не удалось обновить список устройств"
            _state.update { it.copy(isSyncing = false, errorMessage = msg) }
        }
        fetchResult
    }

    fun disconnect() {
        prefs.edit()
            .remove(KEY_TOKEN_CT)
            .remove(KEY_TOKEN_IV)
            .remove(KEY_SNAPSHOT_JSON)
            .apply()
        _state.update {
            it.copy(
                isConnected = false,
                devices = emptyList(),
                scenarios = emptyList(),
                lastSyncedAtEpochMs = 0L,
                isSyncing = false,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    suspend fun executeDeviceAction(step: ActionStep.YandexDeviceControl): StepExecutionResult =
        withContext(Dispatchers.IO) {
            val token = readDecryptedToken()
            if (token.isNullOrBlank()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Подключите умные устройства в Настройках"
                )
            }
            val deviceId = step.deviceId.trim()
            if (deviceId.isEmpty()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Не указан ID устройства"
                )
            }

            val targetTurnOn = when (step.command) {
                YandexDeviceCommand.ON -> true
                YandexDeviceCommand.OFF -> false
                YandexDeviceCommand.TOGGLE -> {
                    val liveOn = fetchDeviceOnState(token, deviceId)
                        ?: _state.value.devices.firstOrNull { it.id == deviceId }?.isOn
                    !(liveOn ?: false)
                }
            }

            val body = YandexSmartHomeParser.buildDeviceActionPayload(
                deviceId = deviceId,
                turnOn = targetTurnOn,
                brightnessPercent = if (targetTurnOn) step.brightnessPercent else null
            )

            val response = executeHttp(
                method = "POST",
                endpoint = "${YandexOAuthHelper.API_BASE_URL}/devices/actions",
                token = token,
                jsonBody = body
            )

            val label = step.deviceName.ifBlank {
                _state.value.devices.firstOrNull { it.id == deviceId }?.name ?: deviceId.take(10)
            }
            response.fold(
                onSuccess = { (code, _) ->
                    if (code in 200..299) {
                        // Update local cached state optimistically so rapid toggles feel responsive
                        _state.update { st ->
                            st.copy(
                                devices = st.devices.map { d ->
                                    if (d.id == deviceId) {
                                        d.copy(
                                            isOn = targetTurnOn,
                                            brightness = if (targetTurnOn && step.brightnessPercent != null) {
                                                step.brightnessPercent
                                            } else d.brightness
                                        )
                                    } else d
                                }
                            )
                        }
                        val stateWord = if (targetTurnOn) {
                            val br = step.brightnessPercent?.let { " ($it%)" }.orEmpty()
                            "включено$br"
                        } else {
                            "выключено"
                        }
                        StepExecutionResult(step.displayTitle, true, "$label: $stateWord")
                    } else if (code == 401 || code == 403) {
                        StepExecutionResult(
                            step.displayTitle,
                            false,
                            "HTTP $code — токен истёк или без прав iot:control"
                        )
                    } else {
                        StepExecutionResult(step.displayTitle, false, "IoT API HTTP $code")
                    }
                },
                onFailure = { err ->
                    StepExecutionResult(
                        step.displayTitle,
                        false,
                        "Сеть недоступна: ${err.localizedMessage ?: err.javaClass.simpleName}"
                    )
                }
            )
        }

    suspend fun executeScenarioAction(step: ActionStep.YandexScenarioRun): StepExecutionResult =
        withContext(Dispatchers.IO) {
            val token = readDecryptedToken()
            if (token.isNullOrBlank()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Подключите умные устройства в Настройках"
                )
            }
            val scenarioId = step.scenarioId.trim()
            if (scenarioId.isEmpty()) {
                return@withContext StepExecutionResult(
                    stepTitle = step.displayTitle,
                    success = false,
                    detail = "Не указан ID сценария"
                )
            }

            val response = executeHttp(
                method = "POST",
                endpoint = "${YandexOAuthHelper.API_BASE_URL}/scenarios/$scenarioId/actions",
                token = token,
                jsonBody = "{}"
            )
            val label = step.scenarioName.ifBlank {
                _state.value.scenarios.firstOrNull { it.id == scenarioId }?.name ?: scenarioId.take(10)
            }
            response.fold(
                onSuccess = { (code, _) ->
                    when {
                        code in 200..299 -> StepExecutionResult(step.displayTitle, true, "Запущено: «$label»")
                        code == 401 || code == 403 -> StepExecutionResult(
                            step.displayTitle,
                            false,
                            "HTTP $code — токен истёк или без прав iot:control"
                        )
                        code == 404 -> StepExecutionResult(
                            step.displayTitle,
                            false,
                            "Сценарий «$label» не найден (возможно, удалён в приложении техники)"
                        )
                        else -> StepExecutionResult(step.displayTitle, false, "IoT API HTTP $code")
                    }
                },
                onFailure = { err ->
                    StepExecutionResult(
                        step.displayTitle,
                        false,
                        "Сеть недоступна: ${err.localizedMessage ?: err.javaClass.simpleName}"
                    )
                }
            )
        }

    private fun readDecryptedToken(): String? {
        val ct = prefs.getString(KEY_TOKEN_CT, null) ?: return null
        val iv = prefs.getString(KEY_TOKEN_IV, null) ?: return null
        return runCatching { cryptoManager.decrypt(ct, iv) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun fetchUserInfo(token: String): Result<YandexHomeSnapshot> =
        executeHttp(
            method = "GET",
            endpoint = "${YandexOAuthHelper.API_BASE_URL}/user/info",
            token = token,
            jsonBody = null
        ).mapCatching { (code, body) ->
            when {
                code in 200..299 -> YandexSmartHomeParser.parseUserInfo(body)
                code == 401 || code == 403 -> error("Неверный токен или не выданы права iot:view и iot:control (HTTP $code)")
                else -> error("Ошибка IoT API (HTTP $code)")
            }
        }

    private fun fetchDeviceOnState(token: String, deviceId: String): Boolean? =
        executeHttp(
            method = "GET",
            endpoint = "${YandexOAuthHelper.API_BASE_URL}/devices/$deviceId",
            token = token,
            jsonBody = null
        ).getOrNull()?.let { (code, body) ->
            if (code in 200..299) YandexSmartHomeParser.parseDeviceOnState(body) else null
        }

    private fun executeHttp(
        method: String,
        endpoint: String,
        token: String,
        jsonBody: String?
    ): Result<Pair<Int, String>> = runCatching {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            if (jsonBody != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (jsonBody != null) {
                connection.outputStream.use { out ->
                    out.write(jsonBody.toByteArray(Charsets.UTF_8))
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to responseBody
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val PREFS_NAME = "tagforge_yandex_iot_secure"
        private const val KEY_CLIENT_ID = "oauth_client_id"
        private const val KEY_TOKEN_CT = "oauth_token_ct"
        private const val KEY_TOKEN_IV = "oauth_token_iv"
        private const val KEY_SNAPSHOT_JSON = "cached_home_snapshot"
    }
}
