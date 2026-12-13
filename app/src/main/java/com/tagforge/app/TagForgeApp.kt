package com.tagforge.app

import android.app.Application
import android.content.Context
import com.tagforge.app.core.automation.AutomationEngine
import com.tagforge.app.core.automation.SystemRoutinesBridge
import com.tagforge.app.core.contacts.ContactsRepository
import com.tagforge.app.core.nfc.NfcController
import com.tagforge.app.core.security.KeystoreCryptoManager
import com.tagforge.app.core.security.SecureWifiVault
import com.tagforge.app.core.settings.UserPreferencesRepository
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.tagforge.app.core.wifi.WifiEnvironmentProvider
import com.tagforge.app.data.db.TagForgeDatabase
import kotlinx.serialization.json.Json

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    val userPreferences: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val database: TagForgeDatabase = TagForgeDatabase.create(appContext)
    val cryptoManager: KeystoreCryptoManager = KeystoreCryptoManager()
    val wifiVault: SecureWifiVault = SecureWifiVault(database.savedWifiDao(), cryptoManager)
    val wifiEnvironment: WifiEnvironmentProvider = WifiEnvironmentProvider(appContext)
    val contactsRepository: ContactsRepository = ContactsRepository(appContext)
    val yandexSmartHome: YandexSmartHomeRepository = YandexSmartHomeRepository(
        context = appContext,
        cryptoManager = cryptoManager,
        json = json
    )
    val systemRoutinesBridge: SystemRoutinesBridge = SystemRoutinesBridge(
        context = appContext,
        preferencesRepository = userPreferences
    )
    val automationEngine: AutomationEngine = AutomationEngine(
        context = appContext,
        scenarioDao = database.scenarioDao(),
        json = json,
        yandexSmartHome = yandexSmartHome,
        systemRoutinesBridge = systemRoutinesBridge
    )
    val nfcController: NfcController = NfcController(
        context = appContext,
        scanHistoryDao = database.scanHistoryDao(),
        automationEngine = automationEngine,
        userPreferences = userPreferences,
        json = json
    )
}

class TagForgeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
