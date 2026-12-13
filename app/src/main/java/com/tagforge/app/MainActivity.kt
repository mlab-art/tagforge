package com.tagforge.app

import android.content.ComponentName
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tagforge.app.core.contacts.IncomingSharePayload
import com.tagforge.app.core.contacts.SharedContactImporter
import com.tagforge.app.core.nfc.HceSessionBus
import com.tagforge.app.core.nfc.HceTransferEvent
import com.tagforge.app.core.nfc.TagForgeHceService
import com.tagforge.app.core.wifi.DecodedSharedQr
import com.tagforge.app.core.wifi.QrImageDecoder
import com.tagforge.app.core.ui.components.FloatingGlassNavBar
import com.tagforge.app.core.ui.components.LiquidGlassBackground
import com.tagforge.app.core.ui.components.NameDropEffectBus
import com.tagforge.app.core.ui.components.NameDropKind
import com.tagforge.app.core.ui.components.NameDropWaveOverlay
import com.tagforge.app.core.ui.components.TagForgeTab
import com.tagforge.app.core.ui.effects.NameDropHaptics
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalHazeState
import com.tagforge.app.core.ui.theme.TagForgeTheme
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.feature.scanner.ScannerScreen
import com.tagforge.app.feature.scanner.ScannerViewModel
import com.tagforge.app.feature.scenarios.ScenariosScreen
import com.tagforge.app.feature.scenarios.ScenariosViewModel
import com.tagforge.app.feature.settings.SettingsScreen
import com.tagforge.app.feature.writer.TouchShareBeamOverlay
import com.tagforge.app.feature.writer.WriterScreen
import com.tagforge.app.feature.writer.WriterTab
import com.tagforge.app.feature.writer.WriterViewModel
import com.tagforge.app.widget.TagForgeGlanceWidget
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Main TagForge Activity extending FragmentActivity (required for BiometricPrompt).
 * Manages foreground NFC Reader Mode (`enableReaderMode`), incoming NFC/Widget deep-link Intents,
 * and hosts the Apple Liquid Glass Compose hierarchy.
 */
class MainActivity : FragmentActivity() {

    private val appContainer: AppContainer
        get() = (application as TagForgeApp).container

    private var nfcAdapter: NfcAdapter? = null
    private var isActivityResumed: Boolean = false
    private var requestedTab by mutableStateOf<TagForgeTab?>(null)
    private var pendingWriterTab by mutableStateOf<WriterTab?>(null)
    private var pendingOpenEraseSignal by mutableStateOf<Long?>(null)
    private var pendingScenarioRunId by mutableStateOf<Long?>(null)
    private var pendingSharePayload by mutableStateOf<IncomingSharePayload?>(null)

    private val readerCallback = NfcAdapter.ReaderCallback { tag ->
        appContainer.nfcController.onTagDiscovered(tag)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        // Automatically toggle between NFC Reader Mode and HCE Touch Share mode
        lifecycleScope.launch {
            HceSessionBus.activeSession.collect {
                if (isActivityResumed) {
                    applyForegroundNfcMode()
                }
            }
        }

        setContent {
            val userPrefs by appContainer.userPreferences.preferences.collectAsStateWithLifecycle()
            LaunchedEffect(userPrefs.themeMode) {
                val barStyle = if (userPrefs.themeMode.isLight) {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            LaunchedEffect(userPrefs.themeMode, userPrefs.language, userPrefs.silentBackgroundScenarios) {
                withContext(Dispatchers.IO) {
                    TagForgeGlanceWidget.requestUpdate(this@MainActivity)
                }
            }
            TagForgeTheme(
                themeMode = userPrefs.themeMode,
                language = userPrefs.language
            ) {
                TagForgeRootApp(
                    container = appContainer,
                    externalRequestedTab = requestedTab,
                    onConsumeRequestedTab = { requestedTab = null },
                    pendingWriterTab = pendingWriterTab,
                    onConsumeWriterTab = { pendingWriterTab = null },
                    pendingOpenEraseSignal = pendingOpenEraseSignal,
                    onConsumeOpenEraseSignal = { pendingOpenEraseSignal = null },
                    pendingScenarioRunId = pendingScenarioRunId,
                    onConsumeScenarioRunId = { pendingScenarioRunId = null },
                    pendingSharePayload = pendingSharePayload,
                    onConsumeSharePayload = { pendingSharePayload = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        appContainer.nfcController.refreshHardwareState()
        applyForegroundNfcMode()
        lifecycleScope.launch(Dispatchers.IO) {
            TagForgeGlanceWidget.requestUpdate(this@MainActivity)
        }
    }

    override fun onPause() {
        isActivityResumed = false
        unsetPreferredHceService()
        disableNfcReaderMode()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * Switches NFC controller cleanly between:
     * - Host Card Emulation (Touch Share active): disables Reader Mode and promotes TagForgeHceService
     * - Reader Mode (default): unsets preferred HCE service and enables active tag discovery
     */
    private fun applyForegroundNfcMode() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return
        if (HceSessionBus.activeSession.value != null) {
            disableNfcReaderMode()
            runCatching {
                val cardEmulation = CardEmulation.getInstance(adapter)
                cardEmulation.setPreferredService(
                    this,
                    ComponentName(this, TagForgeHceService::class.java)
                )
            }
        } else {
            unsetPreferredHceService()
            enableNfcReaderMode()
        }
    }

    private fun unsetPreferredHceService() {
        val adapter = nfcAdapter ?: return
        runCatching {
            CardEmulation.getInstance(adapter).unsetPreferredService(this)
        }
    }

    private fun enableNfcReaderMode() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        val extras = Bundle().apply {
            putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 500)
        }
        runCatching {
            adapter.enableReaderMode(this, readerCallback, flags, extras)
        }
    }

    private fun disableNfcReaderMode() {
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return

        // 0. Android Share target (contacts .vcf / text AND QR images from Samsung Wi-Fi / Contacts)
        if (SharedContactImporter.isShareIntent(intent)) {
            requestedTab = TagForgeTab.WRITER
            val safeIntent = Intent(intent)
            lifecycleScope.launch(Dispatchers.IO) {
                if (SharedContactImporter.isImageShareIntent(safeIntent)) {
                    val imageUri = SharedContactImporter.extractFirstStreamUri(safeIntent)
                    if (imageUri != null) {
                        val decoded = QrImageDecoder.decodeAnyQrFromUri(this@MainActivity, imageUri)
                        withContext(Dispatchers.Main) {
                            decoded.onSuccess { qr ->
                                pendingSharePayload = when (qr) {
                                    is DecodedSharedQr.Wifi -> IncomingSharePayload.WifiQr(wifiData = qr.data)
                                    is DecodedSharedQr.Contact -> IncomingSharePayload.ContactQr(parsed = qr.parsed)
                                    is DecodedSharedQr.Url -> IncomingSharePayload.UrlQr(url = qr.url)
                                    is DecodedSharedQr.RawText -> IncomingSharePayload.RawTextQr(text = qr.text)
                                }
                            }.onFailure { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    err.localizedMessage ?: "На изображении не найден QR-код",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        return@launch
                    }
                }

                val payload = SharedContactImporter.extractFromIntent(contentResolver, safeIntent)
                withContext(Dispatchers.Main) {
                    if (payload != null) {
                        pendingSharePayload = payload
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "Не удалось прочитать отправленные данные",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            return
        }

        // 1. Deep links from Glance Home Screen Widget & Yandex Smart Home OAuth callback
        val dataUri = intent.data
        if (dataUri != null && dataUri.scheme == "tagforge" && dataUri.host == "yandex-oauth") {
            val callbackUri = dataUri.toString()
            lifecycleScope.launch {
                val result = appContainer.yandexSmartHome.handleOAuthCallback(callbackUri)
                val lang = appContainer.userPreferences.preferences.value.language
                result.onSuccess { snapshot ->
                    NameDropEffectBus.emit(
                        title = tr(lang, "Умные устройства подключены!", "Smart Devices Connected!"),
                        subtitle = tr(
                            lang,
                            "Устройств: ${snapshot.devices.size} · Сценариев: ${snapshot.scenarios.size}",
                            "Devices: ${snapshot.devices.size} · Scenarios: ${snapshot.scenarios.size}"
                        ),
                        kind = NameDropKind.NFC_TAG
                    )
                    Toast.makeText(
                        this@MainActivity,
                        tr(
                            lang,
                            "Умные устройства подключены (${snapshot.devices.size} устр., ${snapshot.scenarios.size} сцен.)",
                            "Smart Devices connected (${snapshot.devices.size} devices, ${snapshot.scenarios.size} scenarios)"
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        this@MainActivity,
                        err.localizedMessage ?: tr(lang, "Не удалось подключить умные устройства", "Failed to connect Smart Devices"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            return
        }
        if (dataUri != null && dataUri.scheme == "tagforge") {
            when (dataUri.getQueryParameter("tab")?.lowercase()) {
                "scanner" -> requestedTab = TagForgeTab.SCANNER
                "writer" -> requestedTab = TagForgeTab.WRITER
                "scenarios" -> requestedTab = TagForgeTab.SCENARIOS
                "settings" -> requestedTab = TagForgeTab.SETTINGS
            }
            when (dataUri.getQueryParameter("writerTab")?.lowercase()) {
                "wifi" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.WIFI
                }
                "vcard" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.VCARD
                }
                "uri" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.URI
                }
                "sms" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.SMS
                }
                "phone", "call" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.PHONE
                }
                "geo", "location" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.GEO
                }
                "text" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.TEXT
                }
                "aar" -> {
                    requestedTab = TagForgeTab.WRITER
                    pendingWriterTab = WriterTab.AAR
                }
            }
            if (dataUri.getQueryParameter("action")?.equals("erase", ignoreCase = true) == true) {
                requestedTab = TagForgeTab.SCANNER
                pendingOpenEraseSignal = System.nanoTime()
            }
            dataUri.getQueryParameter("runId")?.toLongOrNull()?.let { runId ->
                pendingScenarioRunId = runId
                requestedTab = TagForgeTab.SCENARIOS
            }
        }

        if (intent.getBooleanExtra(EXTRA_OPEN_INSPECTED_SCANNER, false)) {
            requestedTab = TagForgeTab.SCANNER
            return
        }

        // 2. Cold-start / background NFC tag discovery Intent (forwarded when silent launch is off)
        val action = intent.action
        if (action == NfcAdapter.ACTION_NDEF_DISCOVERED ||
            action == NfcAdapter.ACTION_TECH_DISCOVERED ||
            action == NfcAdapter.ACTION_TAG_DISCOVERED
        ) {
            val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            }
            val rawNdef = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
            }
            val fallbackNdef = rawNdef?.firstOrNull() as? NdefMessage
            if (tag != null) {
                appContainer.nfcController.onTagDiscovered(tag, fallbackNdef)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_INSPECTED_SCANNER = "extra_open_inspected_scanner"
    }
}

@Composable
private fun TagForgeRootApp(
    container: AppContainer,
    externalRequestedTab: TagForgeTab?,
    onConsumeRequestedTab: () -> Unit,
    pendingWriterTab: WriterTab?,
    onConsumeWriterTab: () -> Unit,
    pendingOpenEraseSignal: Long?,
    onConsumeOpenEraseSignal: () -> Unit,
    pendingScenarioRunId: Long?,
    onConsumeScenarioRunId: () -> Unit,
    pendingSharePayload: IncomingSharePayload?,
    onConsumeSharePayload: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lang = LocalAppLanguage.current
    val userPrefs by container.userPreferences.preferences.collectAsStateWithLifecycle()
    val hceSession by HceSessionBus.activeSession.collectAsStateWithLifecycle()
    val mainTabs = remember {
        listOf(TagForgeTab.SCANNER, TagForgeTab.WRITER, TagForgeTab.SCENARIOS)
    }
    val pagerState = rememberPagerState(initialPage = 0) { mainTabs.size }
    var showSettings by remember { mutableStateOf(false) }
    val selectedTab = if (showSettings) TagForgeTab.SETTINGS else mainTabs[pagerState.currentPage]
    val scope = rememberCoroutineScope()

    // Connect live HCE Touch Share peer events to NameDrop haptics & wave overlay
    LaunchedEffect(lang, userPrefs.hapticEnabled) {
        HceSessionBus.events.collect { event ->
            when (event) {
                is HceTransferEvent.PeerConnected -> {
                    NameDropHaptics.playPeerContactPulse(context, userPrefs.hapticEnabled)
                }
                is HceTransferEvent.Transferred -> {
                    NameDropEffectBus.emit(
                        title = tr(lang, "Передано касанием!", "Sent by Touch!"),
                        subtitle = event.label,
                        kind = NameDropKind.TOUCH_SHARE_SENT
                    )
                }
            }
        }
    }

    val backgroundHazeState = rememberHazeState()

    val scannerViewModel: ScannerViewModel = viewModel(factory = ScannerViewModel.factory(container))
    val writerViewModel: WriterViewModel = viewModel(factory = WriterViewModel.factory(context, container))
    val scenariosViewModel: ScenariosViewModel = viewModel(factory = ScenariosViewModel.factory(context, container))

    BackHandler(enabled = showSettings) {
        showSettings = false
    }

    BackHandler(enabled = !showSettings && hceSession == null && pagerState.currentPage != 0) {
        scope.launch {
            pagerState.animateScrollToPage(
                page = 0,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    LaunchedEffect(externalRequestedTab) {
        if (externalRequestedTab != null) {
            if (externalRequestedTab == TagForgeTab.SETTINGS) {
                showSettings = true
            } else {
                val targetIndex = mainTabs.indexOf(externalRequestedTab).coerceAtLeast(0)
                showSettings = false
                pagerState.scrollToPage(targetIndex)
            }
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(pendingWriterTab) {
        if (pendingWriterTab != null) {
            showSettings = false
            pagerState.scrollToPage(mainTabs.indexOf(TagForgeTab.WRITER))
            writerViewModel.selectTab(pendingWriterTab)
            onConsumeWriterTab()
        }
    }

    LaunchedEffect(pendingOpenEraseSignal) {
        if (pendingOpenEraseSignal != null) {
            showSettings = false
            pagerState.scrollToPage(mainTabs.indexOf(TagForgeTab.SCANNER))
        }
    }

    LaunchedEffect(pendingScenarioRunId) {
        if (pendingScenarioRunId != null) {
            showSettings = false
            pagerState.scrollToPage(mainTabs.indexOf(TagForgeTab.SCENARIOS))
            scenariosViewModel.runScenarioNow(pendingScenarioRunId)
            onConsumeScenarioRunId()
        }
    }

    LaunchedEffect(pendingSharePayload?.id) {
        if (pendingSharePayload != null) {
            showSettings = false
            pagerState.scrollToPage(mainTabs.indexOf(TagForgeTab.WRITER))
            writerViewModel.importSharedContent(pendingSharePayload)
            onConsumeSharePayload()
        }
    }

    CompositionLocalProvider(LocalHazeState provides backgroundHazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Layer 1: Animated Liquid Aurora / AMOLED background marked as source for all glass cards
            LiquidGlassBackground(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(backgroundHazeState)
            )

            // Layer 2: Two-zone layout with real imePadding() so focused bottom fields automatically
            // scroll cleanly above the soft keyboard, while hiding the docked nav bar during typing.
            val density = LocalDensity.current
            val isImeOpen = WindowInsets.ime.getBottom(density) > WindowInsets.navigationBars.getBottom(density)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    Crossfade(targetState = showSettings, label = "settings_crossfade") { inSettings ->
                        if (inSettings) {
                            SettingsScreen(
                                preferencesRepository = container.userPreferences,
                                yandexSmartHome = container.yandexSmartHome,
                                systemRoutinesBridge = container.systemRoutinesBridge
                            )
                        } else {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                key = { mainTabs[it] },
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                when (mainTabs[page]) {
                                    TagForgeTab.SCANNER -> ScannerScreen(
                                        viewModel = scannerViewModel,
                                        onCreateUidTrigger = { uidHex ->
                                            scenariosViewModel.setPrefilledUid(uidHex)
                                            scope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = mainTabs.indexOf(TagForgeTab.SCENARIOS),
                                                    animationSpec = spring(
                                                        dampingRatio = 0.88f,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        },
                                        openEraseSignal = pendingOpenEraseSignal,
                                        onConsumeOpenEraseSignal = onConsumeOpenEraseSignal
                                    )

                                    TagForgeTab.WRITER -> WriterScreen(viewModel = writerViewModel)

                                    TagForgeTab.SCENARIOS -> ScenariosScreen(viewModel = scenariosViewModel)

                                    TagForgeTab.SETTINGS -> Unit
                                }
                            }
                        }
                    }
                }

                // Docked Liquid Glass Bottom Navigation Bar (hidden while keyboard is open to maximize typing space)
                if (!isImeOpen) {
                    val smoothPagerPosition = pagerState.currentPage + pagerState.currentPageOffsetFraction
                    FloatingGlassNavBar(
                        selectedTab = selectedTab,
                        pagerPosition = smoothPagerPosition,
                        onSelectTab = { targetTab ->
                            if (targetTab == TagForgeTab.SETTINGS) {
                                showSettings = !showSettings
                            } else {
                                val targetIndex = mainTabs.indexOf(targetTab).coerceAtLeast(0)
                                val wasInSettings = showSettings
                                showSettings = false
                                scope.launch {
                                    if (wasInSettings) {
                                        pagerState.scrollToPage(targetIndex)
                                    } else {
                                        pagerState.animateScrollToPage(
                                            page = targetIndex,
                                            animationSpec = spring(
                                                dampingRatio = 0.88f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        hazeState = backgroundHazeState
                    )
                }
            }

            // Full-screen Touch Share (HCE Type 4 NDEF) overlay
            TouchShareBeamOverlay(
                session = hceSession,
                onClose = HceSessionBus::stopSession,
                modifier = Modifier.zIndex(10f)
            )

            // Top-most NameDrop-style liquid light wave & arrival pill (non-blocking)
            NameDropWaveOverlay(
                hapticEnabled = userPrefs.hapticEnabled,
                modifier = Modifier.zIndex(20f)
            )
        }
    }
}
