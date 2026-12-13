package com.tagforge.app.feature.scanner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tagforge.app.core.ndef.NdefQuickUriEncoder
import com.tagforge.app.core.nfc.NfcHardwareState
import com.tagforge.app.core.nfc.NtagPasswordManager
import com.tagforge.app.core.nfc.ParsedNdefRecord
import com.tagforge.app.core.nfc.ScannedTagInfo
import com.tagforge.app.core.nfc.TagEraseMode
import com.tagforge.app.core.nfc.TagEraseOutcome
import com.tagforge.app.core.nfc.TagPasswordAction
import com.tagforge.app.core.nfc.TagPasswordOutcome
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCapsule
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.components.NfcPulseBeacon
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.data.db.ScanHistoryEntity
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel,
    onCreateUidTrigger: (String) -> Unit,
    openEraseSignal: Long? = null,
    onConsumeOpenEraseSignal: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var showEraseSetupDialog by remember { mutableStateOf(false) }
    var eraseTargetHint by remember { mutableStateOf<String?>(null) }
    var selectedEraseMode by remember { mutableStateOf(TagEraseMode.FAST_NDEF) }
    var showPasswordSetupDialog by remember { mutableStateOf(false) }
    var passwordTargetHint by remember { mutableStateOf<String?>(null) }
    var selectedPasswordAction by remember { mutableStateOf(TagPasswordAction.SET_PASSWORD) }
    var passwordInput by remember { mutableStateOf("") }

    LaunchedEffect(openEraseSignal) {
        if (openEraseSignal != null) {
            eraseTargetHint = null
            showEraseSetupDialog = true
            onConsumeOpenEraseSignal()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TagForge",
                        style = MaterialTheme.typography.displaySmall,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = tr("NFC-сканер и инспектор меток", "NFC Scanner & Tag Inspector"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextMuted
                    )
                }

                val (statusText, statusColor) = when (state.hardwareState) {
                    NfcHardwareState.AVAILABLE_ENABLED -> tr("NFC Активен", "NFC Active") to LiquidColors.AccentEmerald
                    NfcHardwareState.AVAILABLE_DISABLED -> tr("NFC Выкл", "NFC Off") to LiquidColors.AccentAmber
                    NfcHardwareState.NOT_SUPPORTED -> tr("Нет NFC", "No NFC") to LiquidColors.AccentCrimson
                }

                LiquidGlassCapsule(
                    accentRim = statusColor,
                    onClick = if (state.hardwareState == NfcHardwareState.AVAILABLE_DISABLED) {
                        {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                            }
                        }
                    } else null
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(percent = 50))
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            color = LiquidColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Automation feedback toast card
        item {
            AnimatedVisibility(visible = state.lastAutomationBanner != null) {
                LiquidGlassCard(
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    accentRim = LiquidColors.AccentViolet,
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LiquidColors.AccentViolet,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = state.lastAutomationBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = viewModel::dismissAutomationBanner,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Закрыть",
                                tint = LiquidColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Reader Mode Beacon Card (Hero centered radar when no tag & history hidden; compact otherwise)
        item {
            val isHeroRadar = state.activeTag == null && !state.scanHistoryEnabled
            val beaconAccent = when (state.hardwareState) {
                NfcHardwareState.AVAILABLE_ENABLED -> LiquidColors.AccentCyan
                NfcHardwareState.AVAILABLE_DISABLED -> LiquidColors.AccentAmber
                NfcHardwareState.NOT_SUPPORTED -> LiquidColors.AccentCrimson
            }
            val radarTitle = when (state.hardwareState) {
                NfcHardwareState.AVAILABLE_ENABLED -> tr("Поднесите NFC-метку", "Hold an NFC tag near")
                NfcHardwareState.AVAILABLE_DISABLED -> tr("Включите NFC в настройках", "Enable NFC in Settings")
                NfcHardwareState.NOT_SUPPORTED -> tr("NFC-модуль не обнаружен", "No NFC hardware detected")
            }
            val hasActiveResult = state.activeTag != null || state.lastAutomationBanner != null

            if (isHeroRadar) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(8.dp))
                        NfcPulseBeacon(
                            active = state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED,
                            accentColor = beaconAccent,
                            size = 212.dp
                        )
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = radarTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = LiquidColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = when (state.hardwareState) {
                                NfcHardwareState.AVAILABLE_ENABLED -> tr(
                                    "Приложите метку или карту к задней панели смартфона — данные появятся здесь мгновенно.",
                                    "Hold any NFC tag or card against the back of your phone — details appear here instantly."
                                )
                                NfcHardwareState.AVAILABLE_DISABLED -> tr(
                                    "Нажмите кнопку ниже, чтобы открыть системные настройки NFC.",
                                    "Tap below to open system NFC settings."
                                )
                                NfcHardwareState.NOT_SUPPORTED -> tr(
                                    "На этом устройстве нет NFC-чипа, но вы можете тестировать конструктор и сценарии.",
                                    "This device has no NFC chip, but you can compose drafts and explore scenarios."
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidColors.TextMuted,
                            textAlign = TextAlign.Center
                        )
                        if (state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED) {
                            Spacer(Modifier.height(16.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("NTAG213 / 215 / 216", "Ultralight", "ISO-DEP", "Classic / ISO 15693").forEach { std ->
                                    LiquidGlassBadge(std, LiquidColors.TextSecondary)
                                }
                            }
                        }
                        if (state.hardwareState == NfcHardwareState.AVAILABLE_DISABLED) {
                            Spacer(Modifier.height(22.dp))
                            LiquidGlassSecondaryButton(
                                text = tr("Открыть настройки NFC", "Open NFC Settings"),
                                icon = Icons.Rounded.Settings,
                                accentColor = LiquidColors.AccentAmber,
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED || hasActiveResult) {
                            Spacer(Modifier.height(26.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (state.ntagPasswordEnabled) {
                                            LiquidGlassSecondaryButton(
                                                text = tr("Пароль", "Password"),
                                                icon = Icons.Rounded.Lock,
                                                accentColor = LiquidColors.AccentAmber,
                                                onClick = {
                                                    passwordTargetHint = null
                                                    showPasswordSetupDialog = true
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        LiquidGlassSecondaryButton(
                                            text = tr("Стереть метку", "Erase Tag"),
                                            icon = Icons.Rounded.CleaningServices,
                                            accentColor = LiquidColors.AccentCrimson,
                                            onClick = {
                                                eraseTargetHint = null
                                                showEraseSetupDialog = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!state.ntagPasswordEnabled && hasActiveResult) {
                                            LiquidGlassSecondaryButton(
                                                text = tr("Очистить экран", "Clear Screen"),
                                                icon = Icons.Rounded.Refresh,
                                                accentColor = LiquidColors.AccentCyan,
                                                onClick = viewModel::clearActiveScan,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                if (hasActiveResult && (state.ntagPasswordEnabled || state.hardwareState != NfcHardwareState.AVAILABLE_ENABLED)) {
                                    LiquidGlassSecondaryButton(
                                        text = tr("Очистить экран", "Clear Screen"),
                                        icon = Icons.Rounded.Refresh,
                                        accentColor = LiquidColors.AccentCyan,
                                        onClick = viewModel::clearActiveScan,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        NfcPulseBeacon(
                            active = state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED,
                            accentColor = beaconAccent,
                            size = 104.dp
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = radarTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = LiquidColors.TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when (state.hardwareState) {
                                    NfcHardwareState.AVAILABLE_ENABLED -> tr(
                                        "Читает NTAG213/215/216, Ultralight, Classic, ISO-DEP, FeliCa и ISO 15693.",
                                        "Reads NTAG213/215/216, Ultralight, Classic, ISO-DEP, FeliCa & ISO 15693."
                                    )
                                    NfcHardwareState.AVAILABLE_DISABLED -> tr(
                                        "Нажмите кнопку ниже, чтобы открыть системные настройки NFC.",
                                        "Tap below to open system NFC settings."
                                    )
                                    NfcHardwareState.NOT_SUPPORTED -> tr(
                                        "На этом устройстве нет NFC-чипа, но вы можете просматривать историю и тестировать конструктор.",
                                        "This device has no NFC chip, but you can browse scan history and compose drafts."
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = LiquidColors.TextMuted
                            )
                            if (state.hardwareState == NfcHardwareState.AVAILABLE_DISABLED) {
                                Spacer(Modifier.height(10.dp))
                                LiquidGlassSecondaryButton(
                                    text = tr("Открыть настройки NFC", "Open NFC Settings"),
                                    icon = Icons.Rounded.Settings,
                                    accentColor = LiquidColors.AccentAmber,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                        }
                                    }
                                )
                            }
                        }
                    }

                    if (state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED || hasActiveResult) {
                        Spacer(Modifier.height(14.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (state.ntagPasswordEnabled) {
                                        LiquidGlassSecondaryButton(
                                            text = tr("Пароль", "Password"),
                                            icon = Icons.Rounded.Lock,
                                            accentColor = LiquidColors.AccentAmber,
                                            onClick = {
                                                passwordTargetHint = null
                                                showPasswordSetupDialog = true
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    LiquidGlassSecondaryButton(
                                        text = tr("Стереть метку", "Erase Tag"),
                                        icon = Icons.Rounded.CleaningServices,
                                        accentColor = LiquidColors.AccentCrimson,
                                        onClick = {
                                            eraseTargetHint = null
                                            showEraseSetupDialog = true
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!state.ntagPasswordEnabled && hasActiveResult) {
                                        LiquidGlassSecondaryButton(
                                            text = tr("Очистить экран", "Clear Screen"),
                                            icon = Icons.Rounded.Refresh,
                                            accentColor = LiquidColors.AccentCyan,
                                            onClick = viewModel::clearActiveScan,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            if (hasActiveResult && (state.ntagPasswordEnabled || state.hardwareState != NfcHardwareState.AVAILABLE_ENABLED)) {
                                LiquidGlassSecondaryButton(
                                    text = tr("Очистить экран", "Clear Screen"),
                                    icon = Icons.Rounded.Refresh,
                                    accentColor = LiquidColors.AccentCyan,
                                    onClick = viewModel::clearActiveScan,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detailed Tag Inspector Card
        if (state.activeTag != null) {
            item {
                val activeTag = state.activeTag!!
                val copiedPrefix = tr("UID скопирован: ", "UID copied: ")
                TagInspectorCard(
                    tag = activeTag,
                    nfcEnabled = state.hardwareState == NfcHardwareState.AVAILABLE_ENABLED,
                    ntagPasswordEnabled = state.ntagPasswordEnabled,
                    onCopyUid = { uid ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("NFC UID", uid))
                        Toast.makeText(context, "$copiedPrefix$uid", Toast.LENGTH_SHORT).show()
                    },
                    onCreateUidTrigger = onCreateUidTrigger,
                    onEraseThisTag = {
                        eraseTargetHint = "${activeTag.chip.displayName} • ${activeTag.uid.uidHex}"
                        showEraseSetupDialog = true
                    },
                    onPasswordThisTag = {
                        passwordTargetHint = "${activeTag.chip.displayName} • ${activeTag.uid.uidHex}"
                        showPasswordSetupDialog = true
                    },
                    onClearInspected = viewModel::clearActiveScan
                )
            }
        }

        // Scan History section (Room) — hidden by default, enabled in Settings
        if (state.scanHistoryEnabled) {
            item {
                Spacer(Modifier.height(4.dp))
                LiquidGlassSectionHeader(
                    title = tr("История сканирований", "Scan History"),
                    subtitle = tr("Сохранённых меток: ${state.history.size}", "Saved scans: ${state.history.size}"),
                    trailing = if (state.history.isNotEmpty()) {
                        {
                            LiquidGlassCapsule(
                                onClick = viewModel::clearHistory,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = tr("Очистить", "Clear"),
                                    color = LiquidColors.AccentCrimson,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else null
                )
            }

            if (state.history.isNotEmpty() || state.searchQuery.isNotBlank()) {
                item {
                    LiquidGlassTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        label = tr("Поиск по UID, чипу или NDEF", "Search by UID, chip or NDEF"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = LiquidColors.TextMuted
                            )
                        },
                        trailingIcon = if (state.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("Очистить", "Clear"),
                                        tint = LiquidColors.TextMuted
                                    )
                                }
                            }
                        } else null
                    )
                }
            }

            if (state.history.isEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = LiquidColors.TextMuted,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = tr("История пока пуста", "No scans yet"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LiquidColors.TextPrimary
                                )
                                Text(
                                    text = tr(
                                        "Приложите любую NFC-метку или карту к задней панели смартфона — данные появятся здесь автоматически.",
                                        "Hold any NFC tag or card against the back of your phone — details will appear here automatically."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LiquidColors.TextMuted
                                )
                            }
                        }
                    }
                }
            } else {
                items(state.history, key = { it.id }) { item ->
                    HistoryRowCard(
                        entry = item,
                        selected = state.activeTag?.historyId == item.id,
                        onSelect = { viewModel.inspectHistoryItem(item) },
                        onDelete = { viewModel.deleteHistoryItem(item.id) }
                    )
                }
            }
        }
    }

    // 1. Erase Mode Setup & Confirmation Dialog
    if (showEraseSetupDialog) {
        EraseSetupDialog(
            selectedMode = selectedEraseMode,
            targetHint = eraseTargetHint,
            onSelectMode = { selectedEraseMode = it },
            onConfirm = {
                showEraseSetupDialog = false
                viewModel.armErase(selectedEraseMode, eraseTargetHint)
            },
            onDismiss = { showEraseSetupDialog = false }
        )
    }

    // 2. Armed NFC Erase Waiting Dialog (red pulse beacon — clearly distinguishes from Read mode)
    if (state.isEraseArmed) {
        Dialog(
            onDismissRequest = viewModel::cancelErase,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                cornerRadius = 30.dp,
                accentRim = LiquidColors.AccentCrimson,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NfcPulseBeacon(
                        active = true,
                        accentColor = LiquidColors.AccentCrimson,
                        size = 136.dp
                    )
                    Text(
                        text = tr("Приложите метку для стирания", "Hold tag to erase"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = buildString {
                            append(tr("Режим: ", "Mode: ") + state.armedEraseMode.localizedTitle(lang))
                            state.armedEraseTargetHint?.let { append("\n$it") }
                            append(
                                tr(
                                    "\nПриложите плотнее к центру задней панели до вибрации.\nЕсли метка уже у телефона — уберите на 1 сек и приложите снова.",
                                    "\nHold steadily against the center of the back until vibration.\nIf already touching, lift for 1 sec and tap again."
                                )
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Отмена", "Cancel"),
                        accentColor = LiquidColors.AccentCrimson,
                        onClick = viewModel::cancelErase,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // 3. Erase Outcome Dialog
    state.lastEraseOutcome?.let { outcome ->
        val isSuccess = outcome is TagEraseOutcome.Success
        val byteUnit = tr("Б", "B")
        Dialog(onDismissRequest = viewModel::dismissEraseOutcome) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                accentRim = if (isSuccess) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (isSuccess) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(34.dp)
                    )
                    Text(
                        text = if (isSuccess) tr("Метка очищена!", "Tag Erased!") else tr("Не удалось стереть", "Erase Failed"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    val description = when (outcome) {
                        is TagEraseOutcome.Success -> buildString {
                            append(tr("Чип: ", "Chip: ") + "${outcome.chipName}\nUID: ${outcome.uidHex}")
                            if (outcome.modeUsed == TagEraseMode.ZERO_FILL) {
                                append(
                                    tr(
                                        "\nОбнулено: ${outcome.wipedPages} стр. (${outcome.wipedBytes} $byteUnit)\n✓ Память затёрта нулями, NDEF готов к записи",
                                        "\nZeroed: ${outcome.wipedPages} pages (${outcome.wipedBytes} $byteUnit)\n✓ User memory zero-filled, NDEF ready"
                                    )
                                )
                            } else {
                                if (outcome.fellBackToFastNdef) {
                                    append(
                                        tr(
                                            "\nЧип не поддерживает побайтовое обнуление Type 2 — выполнена быстрая очистка NDEF",
                                            "\nChip does not support raw Type 2 zero-fill — fast NDEF clear completed"
                                        )
                                    )
                                } else {
                                    append(tr("\n✓ Быстрая очистка NDEF выполнена", "\n✓ Fast NDEF clear completed"))
                                    if (outcome.wipedBytes > 0) {
                                        append(tr(" (освобождено ${outcome.wipedBytes} Б)", " (freed ${outcome.wipedBytes} B)"))
                                    }
                                }
                            }
                        }

                        is TagEraseOutcome.TagReadOnly -> tr(
                            "Метка ${outcome.chipName} защищена от записи (Read-Only) — стереть невозможно.",
                            "${outcome.chipName} is locked Read-Only and cannot be erased."
                        )

                        is TagEraseOutcome.UnsupportedTag -> outcome.reason
                        is TagEraseOutcome.Error -> outcome.message
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    if (outcome is TagEraseOutcome.Error) {
                        LiquidGlassPrimaryButton(
                            text = tr("Попробовать снова", "Try Again"),
                            icon = Icons.Rounded.CleaningServices,
                            accentStart = LiquidColors.AccentCrimson,
                            accentEnd = Color(0xFFB91C1C),
                            onClick = { viewModel.armErase(selectedEraseMode, eraseTargetHint) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LiquidGlassSecondaryButton(
                            text = tr("Закрыть", "Close"),
                            accentColor = LiquidColors.TextSecondary,
                            onClick = viewModel::dismissEraseOutcome,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LiquidGlassPrimaryButton(
                            text = tr("Готово", "Done"),
                            accentStart = if (isSuccess) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                            accentEnd = LiquidColors.OrbSapphire,
                            onClick = viewModel::dismissEraseOutcome,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // 4. NTAG Reversible Password Setup Dialog
    if (showPasswordSetupDialog) {
        PasswordSetupDialog(
            selectedAction = selectedPasswordAction,
            password = passwordInput,
            targetHint = passwordTargetHint,
            onSelectAction = { selectedPasswordAction = it },
            onPasswordChange = { raw ->
                passwordInput = raw.filter { it.code in 0x21..0x7E }.take(NtagPasswordManager.PASSWORD_LENGTH)
            },
            onConfirm = {
                showPasswordSetupDialog = false
                viewModel.armPassword(selectedPasswordAction, passwordInput, passwordTargetHint)
            },
            onDismiss = { showPasswordSetupDialog = false }
        )
    }

    // 5. Armed NFC Password Waiting Dialog
    if (state.isPasswordArmed) {
        val isSetting = state.armedPasswordAction == TagPasswordAction.SET_PASSWORD
        val accent = if (isSetting) LiquidColors.AccentAmber else LiquidColors.AccentEmerald
        Dialog(
            onDismissRequest = viewModel::cancelPassword,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                cornerRadius = 30.dp,
                accentRim = accent,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NfcPulseBeacon(
                        active = true,
                        accentColor = accent,
                        size = 136.dp
                    )
                    Text(
                        text = if (isSetting) {
                            tr("Приложите метку для защиты", "Hold tag to set password")
                        } else {
                            tr("Приложите метку для снятия пароля", "Hold tag to remove password")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = buildString {
                            append(
                                if (isSetting) {
                                    tr("Установка обратимого пароля NTAG (только запись)", "Setting reversible NTAG write password")
                                } else {
                                    tr("Снятие пароля NTAG через PWD_AUTH", "Removing NTAG password via PWD_AUTH")
                                }
                            )
                            state.armedPasswordTargetHint?.let { append("\n$it") }
                            append(
                                tr(
                                    "\nПриложите плотнее к центру задней панели до вибрации.\nЕсли метка уже у телефона — уберите на 1 сек и приложите снова.",
                                    "\nHold steadily against the center of the back until vibration.\nIf already touching, lift for 1 sec and tap again."
                                )
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Отмена", "Cancel"),
                        accentColor = accent,
                        onClick = viewModel::cancelPassword,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // 6. NTAG Password Outcome Dialog
    state.lastPasswordOutcome?.let { outcome ->
        val isSuccess = outcome is TagPasswordOutcome.Success
        val isWarning = outcome is TagPasswordOutcome.AlreadyProtected ||
            outcome is TagPasswordOutcome.NotProtected ||
            outcome is TagPasswordOutcome.UnsupportedTag
        val accent = when {
            isSuccess -> LiquidColors.AccentEmerald
            isWarning -> LiquidColors.AccentAmber
            else -> LiquidColors.AccentCrimson
        }
        val title = when (outcome) {
            is TagPasswordOutcome.Success -> if (outcome.action == TagPasswordAction.SET_PASSWORD) {
                tr("Пароль установлен!", "Password Set!")
            } else {
                tr("Пароль снят!", "Password Removed!")
            }
            is TagPasswordOutcome.WrongPassword -> tr("Неверный пароль", "Wrong Password")
            is TagPasswordOutcome.AlreadyProtected -> tr("Метка уже защищена", "Already Protected")
            is TagPasswordOutcome.NotProtected -> tr("Пароль не установлен", "No Password Set")
            is TagPasswordOutcome.TagReadOnly -> tr("Метка Read-Only", "Read-Only Tag")
            is TagPasswordOutcome.UnsupportedTag -> tr("Чип не поддерживается", "Unsupported Chip")
            is TagPasswordOutcome.Error -> tr("Ошибка операции", "Operation Failed")
        }
        val description = when (outcome) {
            is TagPasswordOutcome.Success -> if (outcome.action == TagPasswordAction.SET_PASSWORD) {
                tr(
                    "Чип: ${outcome.chipName}\nUID: ${outcome.uidHex}\n✓ Запись защищена паролем (чтение остаётся открытым на Android и iOS).",
                    "Chip: ${outcome.chipName}\nUID: ${outcome.uidHex}\n✓ Write protected with password (reading stays open on Android & iOS)."
                )
            } else {
                tr(
                    "Чип: ${outcome.chipName}\nUID: ${outcome.uidHex}\n✓ Защита снята — метку снова можно свободно перезаписывать и стирать.",
                    "Chip: ${outcome.chipName}\nUID: ${outcome.uidHex}\n✓ Protection removed — tag can be freely written and erased again."
                )
            }
            is TagPasswordOutcome.WrongPassword -> tr(
                "Чип ${outcome.chipName} отклонил введённый пароль. Проверьте 4 символа (регистр имеет значение) и попробуйте снова.",
                "${outcome.chipName} rejected the password. Check all 4 characters (case-sensitive) and try again."
            )
            is TagPasswordOutcome.AlreadyProtected -> tr(
                "На ${outcome.chipName} уже стоит аппаратный пароль. Чтобы изменить его или очистить метку, сначала снимите текущий пароль.",
                "${outcome.chipName} is already password-protected. Remove the existing password first."
            )
            is TagPasswordOutcome.NotProtected -> tr(
                "На ${outcome.chipName} защита паролем не активна — снимать нечего.",
                "${outcome.chipName} does not have password protection enabled."
            )
            is TagPasswordOutcome.TagReadOnly -> tr(
                "Чип ${outcome.chipName} заблокирован необратимо (Read-Only) — изменить пароль нельзя.",
                "${outcome.chipName} is permanently locked Read-Only — password cannot be changed."
            )
            is TagPasswordOutcome.UnsupportedTag -> outcome.reason
            is TagPasswordOutcome.Error -> outcome.message
        }

        Dialog(onDismissRequest = viewModel::dismissPasswordOutcome) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                accentRim = accent,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isSuccess -> Icons.Rounded.CheckCircle
                            isWarning -> Icons.Rounded.WarningAmber
                            else -> Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(34.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    when (outcome) {
                        is TagPasswordOutcome.WrongPassword -> {
                            LiquidGlassPrimaryButton(
                                text = tr("Ввести другой пароль", "Enter Another Password"),
                                icon = Icons.Rounded.LockOpen,
                                accentStart = LiquidColors.AccentAmber,
                                accentEnd = LiquidColors.OrbSapphire,
                                onClick = {
                                    viewModel.dismissPasswordOutcome()
                                    selectedPasswordAction = TagPasswordAction.REMOVE_PASSWORD
                                    showPasswordSetupDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            LiquidGlassSecondaryButton(
                                text = tr("Закрыть", "Close"),
                                accentColor = LiquidColors.TextSecondary,
                                onClick = viewModel::dismissPasswordOutcome,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is TagPasswordOutcome.AlreadyProtected -> {
                            LiquidGlassPrimaryButton(
                                text = tr("Перейти к снятию пароля", "Switch to Remove Password"),
                                icon = Icons.Rounded.LockOpen,
                                accentStart = LiquidColors.AccentEmerald,
                                accentEnd = LiquidColors.OrbSapphire,
                                onClick = {
                                    viewModel.dismissPasswordOutcome()
                                    selectedPasswordAction = TagPasswordAction.REMOVE_PASSWORD
                                    showPasswordSetupDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            LiquidGlassSecondaryButton(
                                text = tr("Закрыть", "Close"),
                                accentColor = LiquidColors.TextSecondary,
                                onClick = viewModel::dismissPasswordOutcome,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is TagPasswordOutcome.Error -> {
                            LiquidGlassPrimaryButton(
                                text = tr("Попробовать снова", "Try Again"),
                                icon = Icons.Rounded.Lock,
                                accentStart = LiquidColors.AccentAmber,
                                accentEnd = LiquidColors.OrbSapphire,
                                onClick = {
                                    if (NtagPasswordManager.isValidPassword(passwordInput)) {
                                        viewModel.armPassword(selectedPasswordAction, passwordInput, passwordTargetHint)
                                    } else {
                                        viewModel.dismissPasswordOutcome()
                                        showPasswordSetupDialog = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            LiquidGlassSecondaryButton(
                                text = tr("Закрыть", "Close"),
                                accentColor = LiquidColors.TextSecondary,
                                onClick = viewModel::dismissPasswordOutcome,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        else -> {
                            LiquidGlassPrimaryButton(
                                text = tr("Готово", "Done"),
                                accentStart = accent,
                                accentEnd = LiquidColors.OrbSapphire,
                                onClick = viewModel::dismissPasswordOutcome,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordSetupDialog(
    selectedAction: TagPasswordAction,
    password: String,
    targetHint: String?,
    onSelectAction: (TagPasswordAction) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    val isSetting = selectedAction == TagPasswordAction.SET_PASSWORD
    val accent = if (isSetting) LiquidColors.AccentAmber else LiquidColors.AccentEmerald
    val isValid = NtagPasswordManager.isValidPassword(password)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            cornerRadius = 28.dp,
            accentRim = accent.copy(alpha = 0.72f),
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isSetting) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tr("Пароль метки NTAG", "NTAG Tag Password"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                }
            }

            if (!targetHint.isNullOrBlank()) {
                Text(
                    text = targetHint,
                    style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.TextSecondary)
                )
            }

            Spacer(Modifier.height(10.dp))

            // 2-segment mode toggle: Set Password / Remove Password
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(TagPasswordAction.SET_PASSWORD, tr("Поставить", "Set"), LiquidColors.AccentAmber),
                    Triple(TagPasswordAction.REMOVE_PASSWORD, tr("Снять", "Remove"), LiquidColors.AccentEmerald)
                ).forEach { (action, label, segAccent) ->
                    val selected = selectedAction == action
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) segAccent.copy(alpha = 0.16f) else LiquidColors.SurfaceSubtle
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) segAccent.copy(alpha = 0.80f) else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectAction(action) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (action == TagPasswordAction.SET_PASSWORD) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (selected) segAccent else LiquidColors.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isSetting) {
                    tr(
                        "Защищает чипы NTAG213 / 215 / 216 от перезаписи. Чтение остаётся открытым на Android и iOS — защиту всегда можно снять.",
                        "Write-protects NTAG213 / 215 / 216 chips. Reading stays open on Android & iOS, and protection is 100% reversible."
                    )
                } else {
                    tr(
                        "Авторизует NTAG-чип через PWD_AUTH и полностью снимает защиту от записи.",
                        "Authenticates the NTAG chip via PWD_AUTH and restores full write access."
                    )
                },
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.TextSecondary
            )

            Spacer(Modifier.height(12.dp))

            LiquidGlassTextField(
                value = password,
                onValueChange = onPasswordChange,
                label = tr(
                    "Пароль — 4 символа (${password.length}/4)",
                    "Password — 4 chars (${password.length}/4)"
                ),
                placeholder = "1234",
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = LiquidColors.TextSecondary
                        )
                    }
                },
                supportingText = if (isSetting) {
                    tr(
                        "Цифры или латиница без пробелов. Запомните пароль: восстановить забытый пароль из чипа невозможно.",
                        "Digits or Latin characters, no spaces. Remember it: a forgotten chip password cannot be recovered."
                    )
                } else {
                    tr(
                        "Введите текущий 4-символьный пароль этой метки (регистр учитывается).",
                        "Enter the tag's current 4-character password (case-sensitive)."
                    )
                }
            )

            Spacer(Modifier.height(14.dp))

            LiquidGlassPrimaryButton(
                text = if (isSetting) tr("Поставить пароль", "Set Password") else tr("Снять пароль", "Remove Password"),
                icon = if (isSetting) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                enabled = isValid,
                accentStart = accent,
                accentEnd = LiquidColors.OrbSapphire,
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EraseSetupDialog(
    selectedMode: TagEraseMode,
    targetHint: String?,
    onSelectMode: (TagEraseMode) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            cornerRadius = 28.dp,
            accentRim = LiquidColors.AccentCrimson.copy(alpha = 0.72f),
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = LiquidColors.AccentCrimson,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = tr("Стереть NFC-метку", "Erase NFC Tag"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                }
            }

            if (!targetHint.isNullOrBlank()) {
                Text(
                    text = targetHint,
                    style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.TextSecondary)
                )
            }

            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TagEraseMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    val borderColor = if (isSelected) {
                        LiquidColors.AccentCrimson.copy(alpha = 0.80f)
                    } else {
                        LiquidColors.BorderSubtle
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (isSelected) LiquidColors.AccentCrimson.copy(alpha = 0.14f)
                                else LiquidColors.SurfaceSubtle
                            )
                            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                            .clickable { onSelectMode(mode) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.6.dp,
                                    color = if (isSelected) LiquidColors.AccentCrimson else LiquidColors.TextMuted,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(LiquidColors.AccentCrimson)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.localizedTitle(lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = LiquidColors.TextPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = mode.localizedSubtitle(lang),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            LiquidGlassPrimaryButton(
                text = tr("Начать стирание", "Start Erase"),
                icon = Icons.Rounded.CleaningServices,
                accentStart = LiquidColors.AccentCrimson,
                accentEnd = Color(0xFFB91C1C),
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagInspectorCard(
    tag: ScannedTagInfo,
    nfcEnabled: Boolean,
    ntagPasswordEnabled: Boolean,
    onCopyUid: (String) -> Unit,
    onCreateUidTrigger: (String) -> Unit,
    onEraseThisTag: () -> Unit,
    onPasswordThisTag: () -> Unit,
    onClearInspected: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevated = true,
        accentRim = if (tag.uid.isRandomUid) LiquidColors.AccentAmber else LiquidColors.AccentCyan
    ) {
        // Chip title, writability badge & quick clear/reset button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    tint = LiquidColors.AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = tag.chip.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = tag.chip.family,
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextMuted
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LiquidGlassBadge(
                    text = if (tag.memory.isWritable) tr("Перезаписываемая", "Writable") else tr("Только чтение", "Read-Only"),
                    color = if (tag.memory.isWritable) LiquidColors.AccentEmerald else LiquidColors.AccentAmber
                )
                IconButton(
                    onClick = onClearInspected,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Сбросить данные метки", "Clear tag details"),
                        tint = LiquidColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // UID Block with Random UID Detector
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(LiquidColors.SurfaceSubtle)
                .border(
                    width = 1.dp,
                    color = if (tag.uid.isRandomUid) LiquidColors.AccentAmber.copy(alpha = 0.55f)
                    else LiquidColors.BorderSubtle,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "UID (${tag.uid.rawByteLength} байт) • ${tag.uid.manufacturer}",
                                "UID (${tag.uid.rawByteLength} bytes) • ${tag.uid.manufacturer}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tag.uid.uidHex,
                            style = MonoCodeStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(onClick = { onCopyUid(tag.uid.uidHex) }) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = tr("Копировать UID", "Copy UID"),
                            tint = LiquidColors.AccentCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Random UID Detector Status Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (tag.uid.isRandomUid) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (tag.uid.isRandomUid) LiquidColors.AccentAmber else LiquidColors.AccentEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (tag.uid.isRandomUid) {
                            tr("Random UID обнаружен!", "Random UID detected!")
                        } else {
                            tr("Статический UID", "Static UID")
                        },
                        color = if (tag.uid.isRandomUid) LiquidColors.AccentAmber else LiquidColors.AccentEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = tag.uid.explanation,
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Memory bar
        val byteUnit = tr("Б", "B")
        val denom = maxOf(tag.memory.maxNdefBytes, tag.memory.totalUserBytes, 1)
        val fill = (tag.memory.usedBytes.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("Память NDEF", "NDEF Memory"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )
                Text(
                    text = if (tag.memory.maxNdefBytes > 0) {
                        tr(
                            "${tag.memory.usedBytes} / ${tag.memory.maxNdefBytes} $byteUnit (всего ${tag.memory.totalUserBytes} $byteUnit)",
                            "${tag.memory.usedBytes} / ${tag.memory.maxNdefBytes} $byteUnit (total ${tag.memory.totalUserBytes} $byteUnit)"
                        )
                    } else {
                        tr(
                            "${tag.memory.usedBytes} $byteUnit • Польз. память: ${tag.memory.totalUserBytes} $byteUnit",
                            "${tag.memory.usedBytes} $byteUnit • User memory: ${tag.memory.totalUserBytes} $byteUnit"
                        )
                    },
                    style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.TextPrimary)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(LiquidColors.SurfaceSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fill)
                        .height(7.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(LiquidColors.AccentCyan, LiquidColors.AccentViolet)
                            )
                        )
                )
            }
        }

        // Technologies / ATQA / SAK chips
        if (tag.chip.technologies.isNotEmpty() || tag.chip.atqaHex != null) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tag.chip.atqaHex?.let {
                    LiquidGlassBadge("ATQA 0x$it", LiquidColors.AccentBlue)
                }
                tag.chip.sakHex?.let {
                    LiquidGlassBadge("SAK $it", LiquidColors.AccentBlue)
                }
                tag.chip.technologies.forEach { tech ->
                    LiquidGlassBadge(tech, LiquidColors.TextSecondary)
                }
            }
        }

        // NDEF Records
        Spacer(Modifier.height(14.dp))
        Text(
            text = tr("Содержимое NDEF (${tag.records.size})", "NDEF Records (${tag.records.size})"),
            style = MaterialTheme.typography.titleSmall,
            color = LiquidColors.TextPrimary
        )
        Spacer(Modifier.height(8.dp))

        if (tag.records.isEmpty()) {
            Text(
                text = if (tag.memory.isNdefFormatted) {
                    tr("NDEF-область пуста — готова к записи.", "NDEF area is empty — ready to write.")
                } else {
                    tr("NDEF не обнаружен (чистая или нестандартная метка).", "No NDEF found (blank or non-NDEF tag).")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LiquidColors.TextMuted
            )
        } else {
            val associatedAarPackage = remember(tag.records) {
                tag.records.firstOrNull { it.kind == "AAR" }?.summary?.trim()?.takeIf { it.isNotEmpty() }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tag.records.forEach { rec ->
                    NdefRecordCard(record = rec, associatedAarPackage = associatedAarPackage)
                }
            }
        }

        // Actions: Create UID trigger + Erase this tag
        Spacer(Modifier.height(14.dp))
        LiquidGlassSecondaryButton(
            text = if (tag.uid.isRandomUid) {
                tr("UID-триггер недоступен для Random UID", "UID trigger unavailable for Random UID")
            } else {
                tr("Создать UID-триггер для этой метки", "Create UID Trigger for This Tag")
            },
            icon = Icons.Rounded.AutoAwesome,
            accentColor = LiquidColors.AccentViolet,
            enabled = !tag.uid.isRandomUid && tag.uid.uidHex != "N/A",
            onClick = { onCreateUidTrigger(tag.uid.uidHex) },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        if (tag.memory.isWritable) {
            if (ntagPasswordEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassSecondaryButton(
                        text = tr("Пароль NTAG", "NTAG Password"),
                        icon = Icons.Rounded.Lock,
                        accentColor = LiquidColors.AccentAmber,
                        enabled = nfcEnabled,
                        onClick = onPasswordThisTag,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Стереть метку", "Erase Tag"),
                        icon = Icons.Rounded.CleaningServices,
                        accentColor = LiquidColors.AccentCrimson,
                        enabled = nfcEnabled,
                        onClick = onEraseThisTag,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                LiquidGlassSecondaryButton(
                    text = tr("Стереть эту метку", "Erase This Tag"),
                    icon = Icons.Rounded.CleaningServices,
                    accentColor = LiquidColors.AccentCrimson,
                    enabled = nfcEnabled,
                    onClick = onEraseThisTag,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            LiquidGlassSecondaryButton(
                text = if (ntagPasswordEnabled) {
                    tr("Метка Read-Only — защита и стирание недоступны", "Read-Only Tag — Protected")
                } else {
                    tr("Метка Read-Only — стереть нельзя", "Read-Only Tag — Cannot Erase")
                },
                icon = Icons.Rounded.CleaningServices,
                accentColor = LiquidColors.AccentCrimson,
                enabled = false,
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun NdefRecordCard(
    record: ParsedNdefRecord,
    associatedAarPackage: String? = null
) {
    val context = LocalContext.current
    var revealSecret by remember(record) { mutableStateOf(false) }
    var copiedFeedback by remember(record) { mutableStateOf(false) }
    val copiedToast = tr("Текст скопирован", "Text copied")

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1_800L)
            copiedFeedback = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LiquidColors.SurfaceSubtle)
            .border(1.dp, LiquidColors.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${record.index + 1} ${record.title}",
                style = MaterialTheme.typography.labelLarge,
                color = LiquidColors.AccentCyan
            )
            if (record.sizeBytes > 0) {
                Text(
                    text = "${record.sizeBytes} ${tr("Б", "B")}",
                    style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted)
                )
            }
        }
        Text(
            text = record.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = LiquidColors.TextPrimary
        )
        record.details.forEach { (k, v) ->
            if (!k.startsWith("_") && v != record.summary) {
                Text(
                    text = "$k: $v",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )
            }
        }
        if (record.kind == "TEXT") {
            val textToCopy = (record.details["Текст"] ?: record.summary).trim()
            if (textToCopy.isNotEmpty()) {
                val shareTextTitle = tr("Поделиться текстом", "Share text")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassSecondaryButton(
                        text = if (copiedFeedback) tr("Скопировано!", "Copied!") else tr("Скопировать", "Copy"),
                        icon = if (copiedFeedback) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                        accentColor = if (copiedFeedback) LiquidColors.AccentEmerald else LiquidColors.AccentCyan,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("NFC Text", textToCopy))
                            copiedFeedback = true
                            Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Поделиться", "Share"),
                        icon = Icons.Rounded.Share,
                        accentColor = LiquidColors.AccentViolet,
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, textToCopy)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, shareTextTitle))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (record.kind == "GEO") {
            val lat = record.details["Широта"].orEmpty()
            val lon = record.details["Долгота"].orEmpty()
            val label = record.details["Метка"].orEmpty()
            val rawUri = record.details["_uri"]
                ?: NdefQuickUriEncoder.buildGeoUri(lat, lon, label)
            val shareGeoText = NdefQuickUriEncoder.buildShareableGeoText(
                latitudeRaw = lat,
                longitudeRaw = lon,
                label = label,
                preferredAppPackage = associatedAarPackage
            ) ?: rawUri.orEmpty()
            if (!rawUri.isNullOrBlank()) {
                val shareGeoTitle = tr("Поделиться геолокацией", "Share location")
                val noMapsToast = tr("Приложение карт не найдено", "No maps app found")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassSecondaryButton(
                        text = tr("На карте", "Open Map"),
                        icon = Icons.Rounded.LocationOn,
                        accentColor = LiquidColors.AccentCyan,
                        onClick = {
                            val parsedUri = Uri.parse(rawUri)
                            val openedTargeted = if (!associatedAarPackage.isNullOrBlank()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, parsedUri).setPackage(associatedAarPackage)
                                    )
                                    true
                                }.getOrDefault(false)
                            } else false
                            if (!openedTargeted) {
                                val openedGeneric = runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, parsedUri))
                                    true
                                }.getOrDefault(false)
                                if (!openedGeneric) {
                                    Toast.makeText(context, noMapsToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Поделиться", "Share"),
                        icon = Icons.Rounded.Share,
                        accentColor = LiquidColors.AccentViolet,
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareGeoText)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, shareGeoTitle))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (record.secretValue != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${tr("Пароль: ", "Password: ")}${if (revealSecret) record.secretValue else "••••••••"}",
                    style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.AccentAmber)
                )
                IconButton(
                    onClick = { revealSecret = !revealSecret },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        imageVector = if (revealSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Показать пароль",
                        tint = LiquidColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRowCard(
    entry: ScanHistoryEntity,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val timeText = remember(entry.scannedAtEpochMs) {
        formatter.format(Date(entry.scannedAtEpochMs))
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        accentRim = if (selected) LiquidColors.AccentCyan else null,
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (entry.isRandomUid) LiquidColors.AccentAmber.copy(alpha = 0.18f)
                        else LiquidColors.AccentCyan.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Nfc,
                    contentDescription = null,
                    tint = if (entry.isRandomUid) LiquidColors.AccentAmber else LiquidColors.AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.chipName,
                        style = MaterialTheme.typography.titleSmall,
                        color = LiquidColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.isRandomUid) {
                        LiquidGlassBadge("Random", LiquidColors.AccentAmber)
                    }
                }
                Text(
                    text = "${entry.uidHex} • ${entry.usedBytes}/${entry.maxNdefBytes} ${tr("Б", "B")}",
                    style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.ndefSummary} • $timeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = LiquidColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    tint = LiquidColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
