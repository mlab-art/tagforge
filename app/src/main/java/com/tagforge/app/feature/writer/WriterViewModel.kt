package com.tagforge.app.feature.writer

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tagforge.app.AppContainer
import com.tagforge.app.core.contacts.ContactFieldItem
import com.tagforge.app.core.contacts.ContactFieldOrdering
import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.ContactSummary
import com.tagforge.app.core.contacts.ContactsRepository
import com.tagforge.app.core.contacts.GoogleAccountInfo
import com.tagforge.app.core.contacts.IncomingSharePayload
import com.tagforge.app.core.contacts.ParsedContactQr
import com.tagforge.app.core.contacts.PhoneNumberFormatter
import com.tagforge.app.core.contacts.PhoneType
import com.tagforge.app.core.contacts.SocialPlatform
import com.tagforge.app.core.contacts.VCardQrParser
import com.tagforge.app.core.ndef.GeoUriFormat
import com.tagforge.app.core.ndef.NdefByteEstimate
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NdefQuickUriEncoder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.ndef.PaymentLinkCatalog
import com.tagforge.app.core.ndef.PaymentProvider
import com.tagforge.app.core.nfc.HcePayloadKind
import com.tagforge.app.core.nfc.HceSessionBus
import com.tagforge.app.core.nfc.NfcController
import com.tagforge.app.core.nfc.NfcSessionMode
import com.tagforge.app.core.nfc.NtagPasswordManager
import com.tagforge.app.core.nfc.TagWriteOutcome
import com.tagforge.app.core.nfc.TagWriteRequest
import com.tagforge.app.core.nfc.WriteOrigin
import com.tagforge.app.core.security.SecureWifiVault
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppListFilter
import com.tagforge.app.core.settings.UserPreferencesRepository
import com.tagforge.app.core.ui.components.NameDropEffectBus
import com.tagforge.app.core.ui.components.NameDropKind
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.core.wifi.CurrentWifiInfo
import com.tagforge.app.core.wifi.NearbyWifiNetwork
import com.tagforge.app.core.wifi.QrImageDecoder
import com.tagforge.app.core.wifi.SavedWifiEntry
import com.tagforge.app.core.wifi.WifiEnvironmentProvider
import com.tagforge.app.core.wifi.WifiQrData
import com.tagforge.app.core.wifi.WifiSecurityType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WriterTab(val label: String, val labelEn: String) {
    WIFI("Wi-Fi", "Wi-Fi"),
    VCARD("Визитка", "vCard"),
    URI("URL / Link", "URL / Link"),
    TEXT("Текст", "Text"),
    AAR("Приложение", "App"),
    SMS("SMS", "SMS"),
    PHONE("Звонок", "Call"),
    GEO("Геолокация", "Location");

    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else label
}

data class InstalledAppItem(
    val label: String,
    val packageName: String,
    val isSystemApp: Boolean = false
)

data class WriterUiState(
    val activeTab: WriterTab = WriterTab.WIFI,
    val selectedChip: NtagTarget = NtagTarget.NTAG215,
    val byteEstimate: NdefByteEstimate = NdefByteEstimate.EMPTY,

    // Wi-Fi WSC state
    val wifiSsid: String = "",
    val wifiPassword: String = "",
    val wifiSecurity: WifiSecurityType = WifiSecurityType.WPA2_PSK,
    val wifiHidden: Boolean = false,
    val currentWifi: CurrentWifiInfo? = null,
    val nearbyNetworks: List<NearbyWifiNetwork> = emptyList(),
    val wifiNearbyExpanded: Boolean = true,
    val savedWifiNetworks: List<SavedWifiEntry> = emptyList(),
    val isScanningWifi: Boolean = false,
    val wifiInfoMessage: String? = null,

    // vCard Gmail Contacts state
    val hasContactsPermission: Boolean = false,
    val googleAccounts: List<GoogleAccountInfo> = emptyList(),
    val selectedGoogleAccount: String? = null,
    val accountContacts: List<ContactSummary> = emptyList(),
    val contactSearchQuery: String = "",
    val selectedContactName: String? = null,
    val vcardFields: List<ContactFieldItem> = defaultManualVCardFields(),
    val originalVCardFields: List<ContactFieldItem> = emptyList(),
    val isManualVCardMode: Boolean = false,
    val isLoadingContacts: Boolean = false,

    // URL / Deep Link state
    val uriInput: String = "https://",
    val uriAppendAar: String = "",

    // SMS state
    val smsPhone: String = "",
    val smsMessage: String = "",

    // Phone Call state
    val phoneNumber: String = "",

    // Geolocation state
    val geoLatitude: String = "",
    val geoLongitude: String = "",
    val geoLabel: String = "",
    val geoFormat: GeoUriFormat = GeoUriFormat.GEO_STANDARD,
    val geoAppendAar: String = "",

    // Text state
    val textInput: String = "",
    val textLanguage: String = "ru",
    val textAppendAar: String = "",

    // AAR state
    val aarPackageInput: String = "",
    val installedApps: List<InstalledAppItem> = emptyList(),
    val appListFilter: AppListFilter = AppListFilter.ALL,
    val appSearchQuery: String = "",

    // Write session state
    val verifyAfterWrite: Boolean = true,
    val ntagPasswordEnabled: Boolean = false,
    val lockReadOnly: Boolean = false,
    val protectWithPassword: Boolean = false,
    val writePassword: String = "",
    val isWriteArmed: Boolean = false,
    val armedLabel: String = "",
    val lastWriteOutcome: TagWriteOutcome? = null,
    val statusSnackbar: String? = null
)

internal fun defaultManualVCardFields(language: AppLanguage = AppLanguage.RUSSIAN): List<ContactFieldItem> =
    buildList {
        add(ContactFieldItem("m_first", ContactFieldType.FIRST_NAME, ContactFieldType.FIRST_NAME.localizedLabel(language), "", selected = true))
        add(ContactFieldItem("m_last", ContactFieldType.LAST_NAME, ContactFieldType.LAST_NAME.localizedLabel(language), "", selected = true))
        if (language == AppLanguage.RUSSIAN) {
            add(ContactFieldItem("m_middle", ContactFieldType.MIDDLE_NAME, ContactFieldType.MIDDLE_NAME.localizedLabel(language), "", selected = false))
        }
        add(ContactFieldItem("m_org", ContactFieldType.ORGANIZATION, ContactFieldType.ORGANIZATION.localizedLabel(language), "", selected = false))
        add(ContactFieldItem("m_title", ContactFieldType.TITLE, ContactFieldType.TITLE.localizedLabel(language), "", selected = false))
        add(ContactFieldItem("m_tel", ContactFieldType.PHONE, ContactFieldType.PHONE.localizedLabel(language), "", vCardSubType = "CELL", selected = true))
        add(ContactFieldItem("m_email", ContactFieldType.EMAIL, ContactFieldType.EMAIL.localizedLabel(language), "", selected = false))
        add(ContactFieldItem("m_url", ContactFieldType.WEBSITE, ContactFieldType.WEBSITE.localizedLabel(language), "", selected = false))
        add(ContactFieldItem("m_tg", ContactFieldType.SOCIAL, "Telegram", "", vCardSubType = SocialPlatform.TELEGRAM.name, selected = false))
    }

class WriterViewModel(
    private val appContext: Context,
    private val nfcController: NfcController,
    private val wifiEnvironment: WifiEnvironmentProvider,
    private val wifiVault: SecureWifiVault,
    private val contactsRepository: ContactsRepository,
    private val userPreferences: UserPreferencesRepository
) : ViewModel() {

    private val initialPrefs = userPreferences.preferences.value
    private val currentLanguage: AppLanguage
        get() = userPreferences.preferences.value.language

    private val _uiState = MutableStateFlow(
        WriterUiState(
            hasContactsPermission = !initialPrefs.contactsDisconnected && contactsRepository.hasContactsPermission(),
            selectedChip = initialPrefs.defaultNtagTarget,
            appListFilter = initialPrefs.appListFilter,
            verifyAfterWrite = initialPrefs.verifyAfterWrite,
            ntagPasswordEnabled = initialPrefs.ntagPasswordEnabled,
            wifiNearbyExpanded = initialPrefs.wifiNearbyExpanded,
            vcardFields = defaultManualVCardFields(initialPrefs.language),
            textLanguage = initialPrefs.language.code
        )
    )
    val uiState: StateFlow<WriterUiState> = _uiState.asStateFlow()

    private var contactsLoadJob: Job? = null
    private var contactsDebounceJob: Job? = null
    private var contactsObserver: ContentObserver? = null
    private var isSelectedContactFromGoogle: Boolean = false

    private fun hasActiveContactsAccess(): Boolean =
        !userPreferences.preferences.value.contactsDisconnected && contactsRepository.hasContactsPermission()

    init {
        viewModelScope.launch {
            var lastLanguage = initialPrefs.language
            userPreferences.preferences.collect { prefs ->
                val languageChanged = prefs.language != lastLanguage
                lastLanguage = prefs.language
                _uiState.update { state ->
                    val adaptedFields = if (languageChanged && (state.selectedContactName == null || state.isManualVCardMode)) {
                        if (state.vcardFields.all { it.value.isBlank() }) {
                            defaultManualVCardFields(prefs.language)
                        } else {
                            adaptManualVCardFieldsForLanguage(state.vcardFields, prefs.language)
                        }
                    } else {
                        state.vcardFields
                    }
                    val adaptedTextLang = if (languageChanged && state.textInput.isBlank()) {
                        prefs.language.code
                    } else {
                        state.textLanguage
                    }
                    state.copy(
                        selectedChip = prefs.defaultNtagTarget,
                        appListFilter = prefs.appListFilter,
                        verifyAfterWrite = prefs.verifyAfterWrite,
                        ntagPasswordEnabled = prefs.ntagPasswordEnabled,
                        protectWithPassword = if (prefs.ntagPasswordEnabled) state.protectWithPassword else false,
                        wifiNearbyExpanded = prefs.wifiNearbyExpanded,
                        vcardFields = adaptedFields,
                        textLanguage = adaptedTextLang
                    )
                }
                if (languageChanged) {
                    recomputeEstimate()
                }
            }
        }
        viewModelScope.launch {
            wifiVault.observeSavedNetworks().collect { saved ->
                _uiState.update { it.copy(savedWifiNetworks = saved) }
            }
        }
        viewModelScope.launch {
            nfcController.sessionMode.collect { mode ->
                val writerMode = (mode as? NfcSessionMode.Write)?.takeIf { it.request.origin == WriteOrigin.WRITER }
                _uiState.update {
                    it.copy(
                        isWriteArmed = writerMode != null,
                        armedLabel = writerMode?.request?.label.orEmpty()
                    )
                }
            }
        }
        viewModelScope.launch {
            nfcController.writeResultEvents.collect { (origin, outcome) ->
                if (origin == WriteOrigin.WRITER) {
                    _uiState.update { it.copy(lastWriteOutcome = outcome) }
                }
            }
        }

        // Initial load of installed apps & permitted providers
        loadInstalledApps()
        if (wifiEnvironment.hasWifiDiscoveryPermission()) {
            refreshWifiEnvironment(autoFillIfBlank = false)
        }
        if (hasActiveContactsAccess()) {
            registerContactsObserverIfPermitted()
            loadGoogleAccounts()
        }
        recomputeEstimate()
    }

    fun selectTab(tab: WriterTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == WriterTab.VCARD) {
            refreshContactsSilentlyIfPermitted()
        }
        recomputeEstimate()
    }

    fun selectTargetChip(chip: NtagTarget) {
        userPreferences.setDefaultNtagTarget(chip)
        _uiState.update { it.copy(selectedChip = chip) }
    }

    fun toggleWifiNearbyExpanded() {
        val next = !_uiState.value.wifiNearbyExpanded
        userPreferences.setWifiNearbyExpanded(next)
        _uiState.update { it.copy(wifiNearbyExpanded = next) }
    }

    fun setWifiNearbyExpanded(expanded: Boolean) {
        userPreferences.setWifiNearbyExpanded(expanded)
        _uiState.update { it.copy(wifiNearbyExpanded = expanded) }
    }

    // ---- Wi-Fi WSC Actions ----

    fun onWifiSsidChange(value: String) {
        _uiState.update { it.copy(wifiSsid = value) }
        recomputeEstimate()
    }

    fun onWifiPasswordChange(value: String) {
        _uiState.update { it.copy(wifiPassword = value) }
        recomputeEstimate()
    }

    fun onWifiSecurityChange(security: WifiSecurityType) {
        _uiState.update { it.copy(wifiSecurity = security) }
        recomputeEstimate()
    }

    fun onWifiHiddenChange(hidden: Boolean) {
        _uiState.update { it.copy(wifiHidden = hidden) }
    }

    fun refreshWifiEnvironment(autoFillIfBlank: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningWifi = true) }
            val current = wifiEnvironment.getCurrentConnectedWifi()
            val nearby = wifiEnvironment.scanNearbyNetworks(triggerFreshScan = true)
            _uiState.update { state ->
                val shouldFill = autoFillIfBlank && state.wifiSsid.isBlank() && !current.ssid.isNullOrBlank()
                state.copy(
                    currentWifi = current,
                    nearbyNetworks = nearby,
                    isScanningWifi = false,
                    wifiSsid = if (shouldFill) current.ssid.orEmpty() else state.wifiSsid,
                    wifiSecurity = if (shouldFill) current.security else state.wifiSecurity,
                    wifiInfoMessage = current.statusMessage
                )
            }
            recomputeEstimate()
        }
    }

    fun applyCurrentWifi() {
        val lang = currentLanguage
        val current = _uiState.value.currentWifi ?: return
        val ssid = current.ssid ?: return
        _uiState.update {
            it.copy(
                wifiSsid = ssid,
                wifiSecurity = current.security,
                statusSnackbar = tr(
                    lang,
                    "Подставлена сеть «$ssid» (${current.security.displayName})",
                    "Filled network \"$ssid\" (${current.security.displayName})"
                )
            )
        }
        recomputeEstimate()
    }

    fun selectNearbyNetwork(network: NearbyWifiNetwork) {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                wifiSsid = network.ssid,
                wifiSecurity = network.security,
                statusSnackbar = tr(lang, "Выбрана сеть «${network.ssid}»", "Selected network \"${network.ssid}\"")
            )
        }
        recomputeEstimate()
    }

    fun clearWifiSelection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                wifiSsid = "",
                wifiPassword = "",
                wifiSecurity = WifiSecurityType.WPA2_PSK,
                wifiHidden = false,
                statusSnackbar = tr(lang, "Выбор Wi-Fi сброшен", "Wi-Fi selection cleared")
            )
        }
        recomputeEstimate()
    }

    fun applyWifiQr(qrData: WifiQrData) {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                wifiSsid = qrData.ssid,
                wifiPassword = qrData.password,
                wifiSecurity = qrData.security,
                wifiHidden = qrData.isHidden,
                statusSnackbar = tr(
                    lang,
                    "Импортировано из Wi-Fi QR: «${qrData.ssid}»",
                    "Imported from Wi-Fi QR: \"${qrData.ssid}\""
                )
            )
        }
        NameDropEffectBus.emit(
            title = tr(lang, "Wi-Fi получен!", "Wi-Fi Received!"),
            subtitle = "«${qrData.ssid}» · ${qrData.security.displayName}",
            kind = NameDropKind.WIFI
        )
        recomputeEstimate()
    }

    fun importWifiQrFromScreenshot(uri: Uri) {
        val lang = currentLanguage
        viewModelScope.launch {
            val result = QrImageDecoder.decodeWifiQrFromUri(appContext, uri)
            result.onSuccess { qrData ->
                applyWifiQr(qrData)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusSnackbar = err.localizedMessage
                            ?: tr(lang, "QR-код Wi-Fi не распознан", "Could not recognize Wi-Fi QR code")
                    )
                }
            }
        }
    }

    fun saveCurrentWifiToVault() {
        val lang = currentLanguage
        val state = _uiState.value
        if (state.wifiSsid.isBlank()) {
            _uiState.update {
                it.copy(
                    statusSnackbar = tr(
                        lang,
                        "Введите SSID сети перед сохранением",
                        "Enter network SSID before saving"
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            runCatching {
                wifiVault.saveNetwork(
                    ssid = state.wifiSsid,
                    password = state.wifiPassword,
                    security = state.wifiSecurity,
                    isHidden = state.wifiHidden
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        statusSnackbar = tr(
                            lang,
                            "Сеть «${state.wifiSsid.trim()}» сохранена в сейф",
                            "Saved \"${state.wifiSsid.trim()}\" to vault"
                        )
                    )
                }
            }.onFailure { ex ->
                _uiState.update {
                    it.copy(
                        statusSnackbar = tr(
                            lang,
                            "Ошибка шифрования Keystore: ${ex.localizedMessage.orEmpty()}",
                            "Keystore encryption error: ${ex.localizedMessage.orEmpty()}"
                        )
                    )
                }
            }
        }
    }

    fun fillFromSavedVault(id: Long) {
        val lang = currentLanguage
        viewModelScope.launch {
            val decrypted = wifiVault.decryptNetwork(id)
            if (decrypted != null) {
                _uiState.update {
                    it.copy(
                        wifiSsid = decrypted.ssid,
                        wifiPassword = decrypted.password,
                        wifiSecurity = decrypted.security,
                        wifiHidden = decrypted.isHidden,
                        statusSnackbar = tr(
                            lang,
                            "Загружено из сейфа: «${decrypted.ssid}»",
                            "Loaded from vault: \"${decrypted.ssid}\""
                        )
                    )
                }
                recomputeEstimate()
            } else {
                _uiState.update {
                    it.copy(
                        statusSnackbar = tr(
                            lang,
                            "Не удалось расшифровать запись из сейфа",
                            "Failed to decrypt vault entry"
                        )
                    )
                }
            }
        }
    }

    fun deleteSavedWifi(id: Long) {
        viewModelScope.launch {
            wifiVault.deleteNetwork(id)
        }
    }

    // ---- vCard Gmail Contacts Actions ----

    fun onContactsPermissionResult(granted: Boolean) {
        if (granted) {
            userPreferences.setContactsDisconnected(false)
            _uiState.update { it.copy(hasContactsPermission = true) }
            registerContactsObserverIfPermitted()
            loadGoogleAccounts(silent = false)
        } else {
            _uiState.update { it.copy(hasContactsPermission = false) }
        }
    }

    fun reconnectGoogleContactsIfPermitted(): Boolean {
        userPreferences.setContactsDisconnected(false)
        return if (contactsRepository.hasContactsPermission()) {
            _uiState.update { it.copy(hasContactsPermission = true) }
            registerContactsObserverIfPermitted()
            loadGoogleAccounts(silent = false)
            true
        } else {
            false
        }
    }

    fun disconnectGoogleContacts(
        revokePermission: Boolean = true,
        showToast: Boolean = true
    ) {
        val lang = currentLanguage
        userPreferences.setContactsDisconnected(true)
        contactsLoadJob?.cancel()
        contactsLoadJob = null
        unregisterContactsObserver()

        val scheduledSystemRevoke = if (revokePermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                appContext.revokeSelfPermissionOnKill(Manifest.permission.READ_CONTACTS)
                true
            }.getOrDefault(false)
        } else {
            false
        }

        val shouldResetSelectedContact = isSelectedContactFromGoogle
        isSelectedContactFromGoogle = false

        _uiState.update { state ->
            state.copy(
                hasContactsPermission = false,
                googleAccounts = emptyList(),
                selectedGoogleAccount = null,
                accountContacts = emptyList(),
                contactSearchQuery = "",
                isLoadingContacts = false,
                selectedContactName = if (shouldResetSelectedContact) null else state.selectedContactName,
                vcardFields = if (shouldResetSelectedContact) defaultManualVCardFields(lang) else state.vcardFields,
                originalVCardFields = if (shouldResetSelectedContact) emptyList() else state.originalVCardFields,
                statusSnackbar = if (showToast) {
                    if (scheduledSystemRevoke) {
                        tr(
                            lang,
                            "Контакты Gmail отключены. Разрешение будет отозвано при закрытии приложения",
                            "Gmail contacts disconnected. Permission will be revoked when the app closes"
                        )
                    } else {
                        tr(
                            lang,
                            "Контакты Gmail отключены и скрыты",
                            "Gmail contacts disconnected and hidden"
                        )
                    }
                } else state.statusSnackbar
            )
        }
        if (shouldResetSelectedContact) {
            recomputeEstimate()
        }
    }

    fun refreshContactsSilentlyIfPermitted() {
        val granted = hasActiveContactsAccess()
        if (granted) {
            registerContactsObserverIfPermitted()
            loadGoogleAccounts(silent = true)
        } else if (_uiState.value.hasContactsPermission) {
            unregisterContactsObserver()
            _uiState.update {
                it.copy(
                    hasContactsPermission = false,
                    googleAccounts = emptyList(),
                    selectedGoogleAccount = null,
                    accountContacts = emptyList(),
                    isLoadingContacts = false
                )
            }
        }
    }

    fun loadGoogleAccounts(silent: Boolean = false) {
        contactsLoadJob?.cancel()
        contactsLoadJob = viewModelScope.launch {
            val hasPerm = hasActiveContactsAccess()
            if (!silent) {
                _uiState.update { it.copy(isLoadingContacts = true, hasContactsPermission = hasPerm) }
            }
            if (!hasPerm) {
                _uiState.update {
                    it.copy(
                        hasContactsPermission = false,
                        googleAccounts = emptyList(),
                        selectedGoogleAccount = null,
                        accountContacts = emptyList(),
                        isLoadingContacts = false
                    )
                }
                return@launch
            }
            val accounts = contactsRepository.getGoogleAccounts()
            val selected = _uiState.value.selectedGoogleAccount?.takeIf { cur ->
                accounts.any { it.accountName == cur }
            } ?: accounts.firstOrNull()?.accountName

            val contacts = if (selected != null) {
                contactsRepository.getContactsForGoogleAccount(selected)
            } else {
                emptyList()
            }

            _uiState.update { current ->
                if (silent &&
                    current.hasContactsPermission &&
                    current.googleAccounts == accounts &&
                    current.selectedGoogleAccount == selected &&
                    current.accountContacts == contacts
                ) {
                    current
                } else {
                    current.copy(
                        hasContactsPermission = true,
                        googleAccounts = accounts,
                        selectedGoogleAccount = selected,
                        accountContacts = contacts,
                        isLoadingContacts = false
                    )
                }
            }
        }
    }

    fun selectGoogleAccount(accountName: String) {
        contactsLoadJob?.cancel()
        contactsLoadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedGoogleAccount = accountName,
                    isLoadingContacts = true,
                    contactSearchQuery = ""
                )
            }
            val contacts = contactsRepository.getContactsForGoogleAccount(accountName)
            _uiState.update {
                it.copy(accountContacts = contacts, isLoadingContacts = false)
            }
        }
    }

    private fun registerContactsObserverIfPermitted() {
        if (contactsObserver != null || !hasActiveContactsAccess()) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scheduleDebouncedContactsRefresh()
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                scheduleDebouncedContactsRefresh()
            }
        }
        val registered = runCatching {
            val resolver = appContext.contentResolver
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer)
            resolver.registerContentObserver(ContactsContract.RawContacts.CONTENT_URI, true, observer)
        }.isSuccess
        if (registered) {
            contactsObserver = observer
        }
    }

    private fun scheduleDebouncedContactsRefresh() {
        contactsDebounceJob?.cancel()
        contactsDebounceJob = viewModelScope.launch {
            delay(400L)
            loadGoogleAccounts(silent = true)
        }
    }

    private fun unregisterContactsObserver() {
        contactsDebounceJob?.cancel()
        contactsDebounceJob = null
        contactsObserver?.let { obs ->
            runCatching { appContext.contentResolver.unregisterContentObserver(obs) }
        }
        contactsObserver = null
    }

    override fun onCleared() {
        unregisterContactsObserver()
        contactsLoadJob?.cancel()
        super.onCleared()
    }

    fun onContactSearchChange(query: String) {
        _uiState.update { it.copy(contactSearchQuery = query) }
    }

    fun selectContact(summary: ContactSummary) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingContacts = true) }
            val detail = contactsRepository.loadContactDetail(summary)
            isSelectedContactFromGoogle = true
            _uiState.update {
                it.copy(
                    selectedContactName = detail.displayName,
                    vcardFields = detail.fields,
                    originalVCardFields = detail.fields,
                    isManualVCardMode = false,
                    isLoadingContacts = false
                )
            }
            recomputeEstimate()
        }
    }

    fun clearSelectedContact() {
        val lang = currentLanguage
        isSelectedContactFromGoogle = false
        _uiState.update {
            it.copy(
                selectedContactName = null,
                isManualVCardMode = false,
                vcardFields = defaultManualVCardFields(lang),
                originalVCardFields = emptyList(),
                contactSearchQuery = "",
                statusSnackbar = tr(lang, "Контакт сброшен", "Contact cleared")
            )
        }
        recomputeEstimate()
    }

    fun clearManualVCardValues() {
        val lang = currentLanguage
        _uiState.update { state ->
            val cleared = if (state.vcardFields.isEmpty()) {
                defaultManualVCardFields(lang)
            } else {
                state.vcardFields.map { field ->
                    field.copy(value = "", selected = false, originalValue = null)
                }
            }
            state.copy(
                vcardFields = cleared,
                statusSnackbar = tr(lang, "Поля визитки очищены", "vCard fields cleared")
            )
        }
        recomputeEstimate()
    }

    fun switchToManualVCard() {
        val lang = currentLanguage
        isSelectedContactFromGoogle = false
        _uiState.update { state ->
            val fields = if (state.selectedContactName != null || state.vcardFields.isEmpty()) {
                defaultManualVCardFields(lang)
            } else {
                state.vcardFields
            }
            state.copy(
                isManualVCardMode = true,
                selectedContactName = null,
                vcardFields = fields,
                originalVCardFields = emptyList()
            )
        }
        recomputeEstimate()
    }

    fun toggleVCardField(fieldId: String) {
        _uiState.update { state ->
            state.copy(
                vcardFields = state.vcardFields.map { field ->
                    if (field.id == fieldId) field.copy(selected = !field.selected) else field
                }
            )
        }
        recomputeEstimate()
    }

    fun updateVCardFieldValue(fieldId: String, newValue: String) {
        _uiState.update { state ->
            state.copy(
                vcardFields = state.vcardFields.map { field ->
                    if (field.id == fieldId) {
                        val isSelected = if (field.type == ContactFieldType.PHONE) {
                            PhoneNumberFormatter.splitMainAndExtension(newValue).hasMainDigits
                        } else {
                            newValue.isNotBlank()
                        }
                        field.copy(value = newValue, selected = isSelected)
                    } else field
                }
            )
        }
        recomputeEstimate()
    }

    fun addVCardField(
        type: ContactFieldType,
        value: String,
        socialPlatform: SocialPlatform? = null,
        phoneType: PhoneType? = null,
        allowEmpty: Boolean = false
    ) {
        val clean = value.trim()
        val hasUsableValue = if (type == ContactFieldType.PHONE) {
            PhoneNumberFormatter.splitMainAndExtension(clean).hasMainDigits
        } else {
            clean.isNotEmpty()
        }
        if (!allowEmpty && !hasUsableValue) return

        val lang = currentLanguage
        val (label, subType) = when (type) {
            ContactFieldType.SOCIAL -> {
                val platform = socialPlatform ?: SocialPlatform.TELEGRAM
                platform.displayName to platform.name
            }
            ContactFieldType.PHONE -> {
                val resolvedPhoneType = phoneType ?: PhoneType.MOBILE
                resolvedPhoneType.localizedLabel(lang) to resolvedPhoneType.vCardType
            }
            else -> type.localizedLabel(lang) to null
        }

        val newField = ContactFieldItem(
            id = "custom_${System.currentTimeMillis()}_${_uiState.value.vcardFields.size}",
            type = type,
            label = label,
            value = clean,
            vCardSubType = subType,
            selected = hasUsableValue,
            isCustom = true
        )

        _uiState.update { state ->
            state.copy(
                vcardFields = ContactFieldOrdering.insertGrouped(state.vcardFields, newField),
                statusSnackbar = tr(lang, "Добавлено поле «$label»", "Added field \"$label\"")
            )
        }
        recomputeEstimate()
    }

    fun moveVCardFieldUp(fieldId: String) {
        _uiState.update { state ->
            state.copy(
                vcardFields = ContactFieldOrdering.moveUpWithinType(state.vcardFields, fieldId)
            )
        }
        recomputeEstimate()
    }

    fun removeVCardField(fieldId: String) {
        _uiState.update { state ->
            state.copy(vcardFields = state.vcardFields.filterNot { it.id == fieldId })
        }
        recomputeEstimate()
    }

    fun revertVCardField(fieldId: String) {
        val lang = currentLanguage
        val target = _uiState.value.vcardFields.firstOrNull { it.id == fieldId } ?: return
        val original = target.originalValue ?: return
        _uiState.update { state ->
            state.copy(
                vcardFields = state.vcardFields.map { field ->
                    if (field.id == fieldId) {
                        field.copy(value = original, selected = original.isNotBlank())
                    } else field
                },
                statusSnackbar = tr(
                    lang,
                    "Отменены изменения поля «${target.localizedDisplayLabel(lang)}»",
                    "Reverted changes to \"${target.localizedDisplayLabel(lang)}\""
                )
            )
        }
        recomputeEstimate()
    }

    fun restoreOriginalContactFields() {
        val lang = currentLanguage
        val original = _uiState.value.originalVCardFields
        if (original.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                vcardFields = original,
                statusSnackbar = tr(
                    lang,
                    "Контакт возвращён к исходным полям (${original.size})",
                    "Restored original contact fields (${original.size})"
                )
            )
        }
        recomputeEstimate()
    }

    fun restoreDefaultManualVCardFields() {
        val lang = currentLanguage
        val defaults = defaultManualVCardFields(lang)
        _uiState.update { state ->
            val restored = ContactFieldOrdering.restoreMissingDefaults(state.vcardFields, defaults)
            val addedCount = restored.size - state.vcardFields.size
            state.copy(
                vcardFields = restored,
                statusSnackbar = if (addedCount > 0) {
                    tr(
                        lang,
                        "Возвращены стандартные поля ($addedCount)",
                        "Restored standard fields ($addedCount)"
                    )
                } else {
                    tr(lang, "Стандартные поля уже на месте", "Standard fields are already present")
                }
            )
        }
        recomputeEstimate()
    }

    fun applyContactQr(parsed: ParsedContactQr) {
        val lang = currentLanguage
        when (parsed) {
            is ParsedContactQr.FullCard -> {
                isSelectedContactFromGoogle = false
                _uiState.update { state ->
                    state.copy(
                        selectedContactName = "QR: ${parsed.displayName}",
                        vcardFields = parsed.fields,
                        originalVCardFields = parsed.fields,
                        isManualVCardMode = false,
                        statusSnackbar = tr(
                            lang,
                            "Визитка загружена из QR: ${parsed.displayName} (${parsed.fields.size} полей)",
                            "vCard loaded from QR: ${parsed.displayName} (${parsed.fields.size} fields)"
                        )
                    )
                }
                NameDropEffectBus.emit(
                    title = tr(lang, "Визитка получена!", "vCard Received!"),
                    subtitle = parsed.displayName,
                    kind = NameDropKind.VCARD
                )
            }

            is ParsedContactQr.SingleField -> {
                _uiState.update { state ->
                    val existing = state.vcardFields.filterNot { it.value.isBlank() && !state.isManualVCardMode }
                    val updatedName = state.selectedContactName
                        ?: if (!state.isManualVCardMode) tr(lang, "Визитка из QR", "vCard from QR") else null
                    state.copy(
                        selectedContactName = updatedName,
                        vcardFields = ContactFieldOrdering.insertGrouped(existing, parsed.field),
                        statusSnackbar = tr(
                            lang,
                            "Добавлено из QR: ${parsed.field.localizedDisplayLabel(lang)}",
                            "Added from QR: ${parsed.field.localizedDisplayLabel(lang)}"
                        )
                    )
                }
                NameDropEffectBus.emit(
                    title = tr(lang, "Поле визитки получено!", "Contact Field Received!"),
                    subtitle = "${parsed.field.localizedDisplayLabel(lang)}: ${parsed.field.value}",
                    kind = NameDropKind.VCARD
                )
            }
        }
        recomputeEstimate()
    }

    fun importContactQrFromScreenshot(uri: Uri) {
        val lang = currentLanguage
        viewModelScope.launch {
            val result = QrImageDecoder.decodeContactQrFromUri(appContext, uri)
            result.onSuccess { parsed ->
                applyContactQr(parsed)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusSnackbar = err.localizedMessage
                            ?: tr(lang, "QR-код визитки не распознан", "Could not recognize contact QR code")
                    )
                }
            }
        }
    }

    fun importSharedContent(payload: IncomingSharePayload) {
        val lang = currentLanguage
        when (payload) {
            is IncomingSharePayload.WifiQr -> {
                val qr = payload.wifiData
                userPreferences.setWifiNearbyExpanded(false)
                _uiState.update { state ->
                    state.copy(
                        activeTab = WriterTab.WIFI,
                        wifiSsid = qr.ssid,
                        wifiPassword = qr.password,
                        wifiSecurity = qr.security,
                        wifiHidden = qr.isHidden,
                        wifiNearbyExpanded = false,
                        statusSnackbar = tr(
                            lang,
                            "Wi-Fi загружен из QR: «${qr.ssid}»",
                            "Wi-Fi loaded from QR: \"${qr.ssid}\""
                        )
                    )
                }
                NameDropEffectBus.emit(
                    title = tr(lang, "Wi-Fi получен!", "Wi-Fi Received!"),
                    subtitle = "«${qr.ssid}» · ${qr.security.displayName}",
                    kind = NameDropKind.WIFI
                )
                recomputeEstimate()
            }

            is IncomingSharePayload.ContactQr -> {
                _uiState.update { it.copy(activeTab = WriterTab.VCARD) }
                applyContactQr(payload.parsed)
            }

            is IncomingSharePayload.UrlQr -> {
                applyUrlQr(payload.url, switchToUriTab = true)
            }

            is IncomingSharePayload.RawTextQr -> {
                _uiState.update { state ->
                    state.copy(
                        activeTab = WriterTab.TEXT,
                        textInput = payload.text,
                        statusSnackbar = tr(
                            lang,
                            "Текст получен из QR для записи на NFC",
                            "Text imported from QR for NFC writing"
                        )
                    )
                }
                recomputeEstimate()
            }

            is IncomingSharePayload.TextOrVCard -> importSharedTextOrVCard(payload)
        }
    }

    private fun importSharedTextOrVCard(payload: IncomingSharePayload.TextOrVCard) {
        val lang = currentLanguage
        val parsed = VCardQrParser.parseSharedContact(payload.rawText, payload.subjectHint)
        when (parsed) {
            is ParsedContactQr.FullCard -> {
                val extraSuffix = if (payload.extraContactsSkipped > 0) {
                    tr(
                        lang,
                        " · загружен 1-й из ${payload.extraContactsSkipped + 1}",
                        " · loaded 1st of ${payload.extraContactsSkipped + 1}"
                    )
                } else ""
                _uiState.update { state ->
                    state.copy(
                        activeTab = WriterTab.VCARD,
                        selectedContactName = parsed.displayName,
                        vcardFields = parsed.fields,
                        originalVCardFields = parsed.fields,
                        isManualVCardMode = false,
                        statusSnackbar = tr(
                            lang,
                            "Контакт получен: ${parsed.displayName} (${parsed.fields.size} полей)$extraSuffix",
                            "Contact received: ${parsed.displayName} (${parsed.fields.size} fields)$extraSuffix"
                        )
                    )
                }
                NameDropEffectBus.emit(
                    title = tr(lang, "Контакт получен!", "Contact Received!"),
                    subtitle = parsed.displayName,
                    kind = NameDropKind.VCARD
                )
            }

            is ParsedContactQr.SingleField -> {
                if (!payload.isVCardSource && parsed.field.type == ContactFieldType.WEBSITE) {
                    _uiState.update { state ->
                        state.copy(
                            activeTab = WriterTab.URI,
                            uriInput = parsed.field.value,
                            statusSnackbar = tr(
                                lang,
                                "Ссылка получена для записи на NFC",
                                "URL received for NFC writing"
                            )
                        )
                    }
                } else {
                    _uiState.update { state ->
                        val existing = state.vcardFields.filterNot { it.value.isBlank() && !state.isManualVCardMode }
                        val updatedName = state.selectedContactName
                            ?: if (!state.isManualVCardMode) tr(lang, "Полученный контакт", "Shared contact") else null
                        state.copy(
                            activeTab = WriterTab.VCARD,
                            selectedContactName = updatedName,
                            vcardFields = existing + parsed.field,
                            statusSnackbar = tr(
                                lang,
                                "Добавлено в визитку: ${parsed.field.localizedDisplayLabel(lang)}",
                                "Added to vCard: ${parsed.field.localizedDisplayLabel(lang)}"
                            )
                        )
                    }
                }
            }

            null -> {
                if (payload.isVCardSource) {
                    _uiState.update { state ->
                        state.copy(
                            activeTab = WriterTab.VCARD,
                            statusSnackbar = tr(
                                lang,
                                "Не удалось распознать поля контакта",
                                "Could not recognize contact fields"
                            )
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            activeTab = WriterTab.TEXT,
                            textInput = payload.rawText,
                            statusSnackbar = tr(
                                lang,
                                "Текст получен для записи на NFC",
                                "Text received for NFC writing"
                            )
                        )
                    }
                }
            }
        }
        recomputeEstimate()
    }

    // ---- URL / Text / AAR Actions ----

    fun onUriChange(value: String) {
        _uiState.update { it.copy(uriInput = value) }
        recomputeEstimate()
    }

    fun applyUriSchemePreset(scheme: String) {
        val current = _uiState.value.uriInput.trim()
        val stripped = current.replace(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://?"), "")
        _uiState.update { it.copy(uriInput = scheme + stripped) }
        recomputeEstimate()
    }

    fun applyPaymentPreset(provider: PaymentProvider) {
        _uiState.update { it.copy(uriInput = provider.urlPrefix) }
        recomputeEstimate()
    }

    fun applyUrlQr(url: String, switchToUriTab: Boolean = false) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        val lang = currentLanguage
        val payment = PaymentLinkCatalog.detect(clean)
        _uiState.update { state ->
            state.copy(
                activeTab = if (switchToUriTab) WriterTab.URI else state.activeTab,
                uriInput = clean,
                statusSnackbar = if (payment != null) {
                    tr(
                        lang,
                        "Платёжная ссылка распознана: ${payment.provider.localizedTitle(lang)}",
                        "Payment link detected: ${payment.provider.localizedTitle(lang)}"
                    )
                } else {
                    tr(
                        lang,
                        "Ссылка загружена из QR для записи на NFC",
                        "URL loaded from QR for NFC writing"
                    )
                }
            )
        }
        NameDropEffectBus.emit(
            title = if (payment != null) {
                tr(
                    lang,
                    "Оплата · ${payment.provider.localizedTitle(lang)}",
                    "Pay · ${payment.provider.localizedTitle(lang)}"
                )
            } else {
                tr(lang, "Ссылка получена!", "Link Received!")
            },
            subtitle = clean.removePrefix("https://").removePrefix("http://").take(46),
            kind = NameDropKind.URL
        )
        recomputeEstimate()
    }

    fun importUrlQrFromScreenshot(uri: Uri) {
        val lang = currentLanguage
        viewModelScope.launch {
            val result = QrImageDecoder.decodeUrlQrFromUri(appContext, uri)
            result.onSuccess { parsedUrl ->
                applyUrlQr(parsedUrl)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusSnackbar = err.localizedMessage
                            ?: tr(
                                lang,
                                "На скриншоте не найден QR платёжной ссылки или URL",
                                "No payment or URL QR code found in image"
                            )
                    )
                }
            }
        }
    }

    fun onUriAppendAarChange(pkg: String) {
        _uiState.update { it.copy(uriAppendAar = pkg) }
        recomputeEstimate()
    }

    fun clearUriSection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                uriInput = "https://",
                uriAppendAar = "",
                statusSnackbar = tr(lang, "Поля ссылки очищены", "URL fields cleared")
            )
        }
        recomputeEstimate()
    }

    fun onTextChange(value: String) {
        _uiState.update { it.copy(textInput = value) }
        recomputeEstimate()
    }

    fun onTextLanguageChange(lang: String) {
        _uiState.update { it.copy(textLanguage = lang) }
        recomputeEstimate()
    }

    fun onTextAppendAarChange(pkg: String) {
        _uiState.update { it.copy(textAppendAar = pkg) }
        recomputeEstimate()
    }

    fun clearTextSection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                textInput = "",
                textAppendAar = "",
                statusSnackbar = tr(lang, "Текст очищен", "Text cleared")
            )
        }
        recomputeEstimate()
    }

    fun onAarPackageChange(pkg: String) {
        _uiState.update { it.copy(aarPackageInput = pkg) }
        recomputeEstimate()
    }

    fun onAppSearchChange(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun selectAppListFilter(filter: AppListFilter) {
        userPreferences.setAppListFilter(filter)
        _uiState.update { it.copy(appListFilter = filter) }
    }

    // ---- Write Options & Arming ----

    fun onVerifyAfterWriteChange(enabled: Boolean) {
        userPreferences.setVerifyAfterWrite(enabled)
        _uiState.update { it.copy(verifyAfterWrite = enabled) }
    }

    fun onLockReadOnlyChange(enabled: Boolean) {
        _uiState.update {
            it.copy(
                lockReadOnly = enabled,
                protectWithPassword = if (enabled) false else it.protectWithPassword
            )
        }
    }

    fun onProtectWithPasswordChange(enabled: Boolean) {
        _uiState.update {
            it.copy(
                protectWithPassword = enabled,
                lockReadOnly = if (enabled) false else it.lockReadOnly
            )
        }
    }

    fun onWritePasswordChange(raw: String) {
        val filtered = raw.filter { it.code in 0x21..0x7E }.take(NtagPasswordManager.PASSWORD_LENGTH)
        _uiState.update { it.copy(writePassword = filtered) }
    }

    // ---- SMS / Phone / Geolocation Actions ----

    fun onSmsPhoneChange(value: String) {
        _uiState.update { it.copy(smsPhone = value.take(28)) }
        recomputeEstimate()
    }

    fun onSmsMessageChange(value: String) {
        _uiState.update { it.copy(smsMessage = value.take(240)) }
        recomputeEstimate()
    }

    fun clearSmsSection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                smsPhone = "",
                smsMessage = "",
                statusSnackbar = tr(lang, "Поля SMS очищены", "SMS fields cleared")
            )
        }
        recomputeEstimate()
    }

    fun onPhoneNumberChange(value: String) {
        _uiState.update { it.copy(phoneNumber = value.take(28)) }
        recomputeEstimate()
    }

    fun clearPhoneSection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                phoneNumber = "",
                statusSnackbar = tr(lang, "Номер очищен", "Phone number cleared")
            )
        }
        recomputeEstimate()
    }

    fun onGeoLatitudeChange(value: String) {
        val cleaned = value.filter { it in '0'..'9' || it == '.' || it == ',' || it == '-' }.take(16)
        _uiState.update { it.copy(geoLatitude = cleaned) }
        recomputeEstimate()
    }

    fun onGeoLongitudeChange(value: String) {
        val cleaned = value.filter { it in '0'..'9' || it == '.' || it == ',' || it == '-' }.take(16)
        _uiState.update { it.copy(geoLongitude = cleaned) }
        recomputeEstimate()
    }

    fun onGeoLabelChange(value: String) {
        _uiState.update { it.copy(geoLabel = value.take(40)) }
        recomputeEstimate()
    }

    fun onGeoFormatChange(format: GeoUriFormat) {
        _uiState.update { it.copy(geoFormat = format) }
        recomputeEstimate()
    }

    fun onGeoAppendAarChange(pkg: String) {
        _uiState.update { it.copy(geoAppendAar = pkg.trim().take(120)) }
        recomputeEstimate()
    }

    fun clearGeoSection() {
        val lang = currentLanguage
        _uiState.update {
            it.copy(
                geoLatitude = "",
                geoLongitude = "",
                geoLabel = "",
                geoAppendAar = "",
                statusSnackbar = tr(lang, "Геолокация очищена", "Location cleared")
            )
        }
        recomputeEstimate()
    }

    fun pasteGeoFromClipboard(rawText: String) {
        val lang = currentLanguage
        val coords = NdefQuickUriEncoder.extractCoordinatesFromText(rawText)
        if (coords != null) {
            _uiState.update {
                it.copy(
                    geoLatitude = coords.first,
                    geoLongitude = coords.second,
                    statusSnackbar = tr(
                        lang,
                        "Координаты подставлены: ${coords.first}, ${coords.second}",
                        "Coordinates pasted: ${coords.first}, ${coords.second}"
                    )
                )
            }
            recomputeEstimate()
        } else {
            _uiState.update {
                it.copy(
                    statusSnackbar = tr(
                        lang,
                        "Не удалось распознать координаты в буфере обмена",
                        "Could not parse coordinates from clipboard"
                    )
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun fillCurrentDeviceLocation() {
        val lang = currentLanguage
        val hasFine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return

        viewModelScope.launch {
            val best: Location? = withContext(Dispatchers.IO) {
                runCatching {
                    val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                        ?: return@runCatching null
                    val providers = lm.getProviders(true).ifEmpty {
                        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                    }
                    providers.mapNotNull { provider ->
                        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                    }.maxByOrNull { it.time }
                }.getOrNull()
            }
            if (best != null) {
                val latStr = NdefQuickUriEncoder.formatCoord(best.latitude)
                val lonStr = NdefQuickUriEncoder.formatCoord(best.longitude)
                _uiState.update {
                    it.copy(
                        geoLatitude = latStr,
                        geoLongitude = lonStr,
                        statusSnackbar = tr(
                            lang,
                            "Подставлены текущие координаты: $latStr, $lonStr",
                            "Current location filled: $latStr, $lonStr"
                        )
                    )
                }
                recomputeEstimate()
            } else {
                _uiState.update {
                    it.copy(
                        statusSnackbar = tr(
                            lang,
                            "Геолокация пока недоступна — включите GPS или вставьте координаты из карт",
                            "Location unavailable — turn on GPS or paste coordinates from Maps"
                        )
                    )
                }
            }
        }
    }

    fun armWriteToTag() {
        val lang = currentLanguage
        val state = _uiState.value
        val usePassword = state.ntagPasswordEnabled && state.protectWithPassword && !state.lockReadOnly
        if (usePassword && !NtagPasswordManager.isValidPassword(state.writePassword)) {
            _uiState.update {
                it.copy(
                    statusSnackbar = tr(
                        lang,
                        "Введите пароль ровно из 4 цифр или латинских символов",
                        "Enter a password of exactly 4 digits or Latin characters"
                    )
                )
            }
            return
        }
        val draft = buildCurrentDraft(state)
        val message = NdefPayloadBuilder.buildMessage(draft)
        if (message == null) {
            _uiState.update {
                it.copy(
                    statusSnackbar = tr(
                        lang,
                        "Заполните данные перед записью на NFC-метку",
                        "Fill in data before writing to an NFC tag"
                    )
                )
            }
            return
        }
        val label = when (state.activeTab) {
            WriterTab.WIFI -> "Wi-Fi: ${state.wifiSsid.trim()}"
            WriterTab.VCARD -> tr(
                lang,
                "Визитка: ${state.selectedContactName ?: "vCard"}",
                "vCard: ${state.selectedContactName ?: "vCard"}"
            )
            WriterTab.URI -> {
                val payment = PaymentLinkCatalog.detect(state.uriInput)
                if (payment != null) {
                    tr(
                        lang,
                        "Оплата: ${payment.provider.localizedTitle(lang)}",
                        "Pay: ${payment.provider.localizedTitle(lang)}"
                    )
                } else {
                    "URL: ${state.uriInput.trim().take(36)}"
                }
            }
            WriterTab.TEXT -> tr(lang, "Текст (${state.textLanguage})", "Text (${state.textLanguage})")
            WriterTab.AAR -> "AAR: ${state.aarPackageInput.trim()}"
            WriterTab.SMS -> "SMS: ${NdefQuickUriEncoder.normalizePhone(state.smsPhone) ?: state.smsPhone.trim()}"
            WriterTab.PHONE -> tr(lang, "Звонок: ", "Call: ") + (NdefQuickUriEncoder.normalizePhone(state.phoneNumber) ?: state.phoneNumber.trim())
            WriterTab.GEO -> {
                val place = state.geoLabel.trim()
                if (place.isNotEmpty()) "Geo: $place" else "Geo: ${state.geoLatitude.trim()}, ${state.geoLongitude.trim()}"
            }
        }
        _uiState.update { it.copy(lastWriteOutcome = null) }
        nfcController.armWrite(
            TagWriteRequest(
                label = label,
                ndefMessage = message,
                estimatedTotalBytes = state.byteEstimate.totalTagBytes,
                lockReadOnly = state.lockReadOnly,
                protectPassword = if (usePassword) state.writePassword else null,
                verifyAfterWrite = state.verifyAfterWrite
            )
        )
    }

    fun startTouchShare() {
        val lang = currentLanguage
        val state = _uiState.value
        val draft = buildCurrentDraft(state)
        val message = NdefPayloadBuilder.buildMessage(draft)
        if (message == null) {
            _uiState.update {
                it.copy(
                    statusSnackbar = tr(
                        lang,
                        "Заполните данные перед передачей касанием",
                        "Fill in data before starting Touch Share"
                    )
                )
            }
            return
        }
        val wifiRequiresPass = state.activeTab == WriterTab.WIFI && state.wifiSecurity.requiresPassword
        val wifiHasPass = state.activeTab == WriterTab.WIFI && state.wifiPassword.isNotEmpty()
        val wifiMissingPass = wifiRequiresPass && !wifiHasPass

        val (kind, label, subtitle) = when (state.activeTab) {
            WriterTab.WIFI -> {
                val passStatus = when {
                    wifiHasPass -> tr(lang, "с паролем", "with password")
                    !wifiRequiresPass -> tr(lang, "открытая сеть", "open network")
                    else -> tr(lang, "пароль не задан", "password not set")
                }
                Triple(
                    HcePayloadKind.WIFI,
                    "Wi-Fi: ${state.wifiSsid.trim()}",
                    "${state.wifiSecurity.displayName} · $passStatus"
                )
            }
            WriterTab.VCARD -> {
                val activeCount = state.vcardFields.count { it.selected && it.value.isNotBlank() }
                val cardName = state.selectedContactName ?: state.vcardFields
                    .filter { it.selected && (it.type == ContactFieldType.FIRST_NAME || it.type == ContactFieldType.LAST_NAME) }
                    .joinToString(" ") { it.value.trim() }
                    .ifBlank { "vCard" }
                Triple(
                    HcePayloadKind.VCARD,
                    cardName,
                    tr(lang, "Визитка vCard · $activeCount полей", "vCard · $activeCount fields")
                )
            }
            WriterTab.URI -> {
                val payment = PaymentLinkCatalog.detect(state.uriInput)
                if (payment != null) {
                    Triple(
                        HcePayloadKind.URL,
                        tr(
                            lang,
                            "Оплата · ${payment.provider.localizedTitle(lang)}",
                            "Pay · ${payment.provider.localizedTitle(lang)}"
                        ),
                        payment.url.removePrefix("https://").removePrefix("http://").take(46)
                    )
                } else {
                    Triple(
                        HcePayloadKind.URL,
                        state.uriInput.trim().take(48),
                        tr(lang, "Ссылка NDEF URL", "NDEF URL link")
                    )
                }
            }
            WriterTab.TEXT -> Triple(
                HcePayloadKind.TEXT,
                state.textInput.trim().take(48),
                tr(lang, "Текст (${state.textLanguage})", "Text (${state.textLanguage})")
            )
            WriterTab.AAR -> Triple(
                HcePayloadKind.AAR,
                state.aarPackageInput.trim(),
                tr(lang, "Запуск приложения (AAR)", "App launch (AAR)")
            )
            WriterTab.SMS -> {
                val num = NdefQuickUriEncoder.normalizePhone(state.smsPhone) ?: state.smsPhone.trim()
                Triple(
                    HcePayloadKind.SMS,
                    "SMS: $num",
                    state.smsMessage.trim().take(44).ifBlank { tr(lang, "Быстрая отправка SMS", "Quick SMS") }
                )
            }
            WriterTab.PHONE -> {
                val num = NdefQuickUriEncoder.normalizePhone(state.phoneNumber) ?: state.phoneNumber.trim()
                Triple(
                    HcePayloadKind.PHONE,
                    num,
                    tr(lang, "Быстрый звонок (tel:)", "Quick call (tel:)")
                )
            }
            WriterTab.GEO -> {
                val coords = "${state.geoLatitude.trim()}, ${state.geoLongitude.trim()}"
                Triple(
                    HcePayloadKind.GEO,
                    state.geoLabel.trim().ifBlank { coords },
                    if (state.geoLabel.isNotBlank()) coords else tr(lang, "Точка на карте", "Map location")
                )
            }
        }
        HceSessionBus.startSession(
            label = label,
            subtitle = subtitle,
            kind = kind,
            ndefBytes = message.toByteArray(),
            wifiHasPassword = wifiHasPass,
            wifiMissingPassword = wifiMissingPass
        )
    }

    fun cancelWrite() {
        nfcController.cancelWrite()
    }

    fun dismissWriteOutcome() {
        _uiState.update { it.copy(lastWriteOutcome = null) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(statusSnackbar = null) }
    }

    private fun buildCurrentDraft(state: WriterUiState): NdefDraft = when (state.activeTab) {
        WriterTab.WIFI -> NdefDraft.Wifi(
            ssid = state.wifiSsid,
            password = state.wifiPassword,
            security = state.wifiSecurity
        )
        WriterTab.VCARD -> NdefDraft.VCard(fields = state.vcardFields)
        WriterTab.URI -> NdefDraft.Uri(
            uri = state.uriInput,
            appendAarPackage = state.uriAppendAar.takeIf { it.isNotBlank() }
        )
        WriterTab.TEXT -> NdefDraft.Text(
            text = state.textInput,
            languageCode = state.textLanguage,
            appendAarPackage = state.textAppendAar.takeIf { it.isNotBlank() }
        )
        WriterTab.AAR -> NdefDraft.AppLaunch(packageName = state.aarPackageInput)
        WriterTab.SMS -> NdefDraft.SmsMessage(
            phoneNumber = state.smsPhone,
            message = state.smsMessage
        )
        WriterTab.PHONE -> NdefDraft.PhoneCall(phoneNumber = state.phoneNumber)
        WriterTab.GEO -> NdefDraft.GeoLocation(
            latitude = state.geoLatitude,
            longitude = state.geoLongitude,
            label = state.geoLabel,
            format = state.geoFormat,
            appendAarPackage = state.geoAppendAar.takeIf { it.isNotBlank() }
        )
    }

    private fun recomputeEstimate() {
        val state = _uiState.value
        val draft = buildCurrentDraft(state)
        val estimate = NdefPayloadBuilder.estimateBytes(draft)
        _uiState.update { it.copy(byteEstimate = estimate) }
    }

    private fun adaptManualVCardFieldsForLanguage(
        fields: List<ContactFieldItem>,
        language: AppLanguage
    ): List<ContactFieldItem> {
        val relabeled = fields.map { field ->
            field.copy(label = field.localizedDisplayLabel(language))
        }.toMutableList()

        if (language == AppLanguage.ENGLISH) {
            // Remove empty Middle Name field in English mode while preserving non-empty user data
            relabeled.removeAll { it.type == ContactFieldType.MIDDLE_NAME && it.value.isBlank() }
        } else if (relabeled.none { it.type == ContactFieldType.MIDDLE_NAME }) {
            // Add Middle Name right after Last Name (or First Name) when switching back to Russian
            val insertAfter = relabeled.indexOfFirst { it.type == ContactFieldType.LAST_NAME }
                .takeIf { it >= 0 }
                ?: relabeled.indexOfFirst { it.type == ContactFieldType.FIRST_NAME }
            val middleField = ContactFieldItem(
                id = "m_middle",
                type = ContactFieldType.MIDDLE_NAME,
                label = ContactFieldType.MIDDLE_NAME.localizedLabel(language),
                value = "",
                selected = false
            )
            if (insertAfter >= 0) {
                relabeled.add(insertAfter + 1, middleField)
            } else {
                relabeled.add(middleField)
            }
        }
        return relabeled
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
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    companion object {
        fun factory(context: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    WriterViewModel(
                        appContext = context.applicationContext,
                        nfcController = container.nfcController,
                        wifiEnvironment = container.wifiEnvironment,
                        wifiVault = container.wifiVault,
                        contactsRepository = container.contactsRepository,
                        userPreferences = container.userPreferences
                    ) as T
            }
    }
}
