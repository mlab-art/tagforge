package com.tagforge.app.feature.writer

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tagforge.app.core.nfc.NtagPasswordManager
import com.tagforge.app.core.nfc.TagWriteOutcome
import com.tagforge.app.core.ui.components.ByteCapacityMeter
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSwitchRow
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.components.NfcPulseBeacon
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.tr
import kotlinx.coroutines.launch

@Composable
fun WriterScreen(
    viewModel: WriterViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = LocalAppLanguage.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshContactsSilentlyIfPermitted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val byteUnit = tr("Б", "B")
    val vcardHostState = rememberVCardWriterHostState()
    val writerListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val tabsRowState = rememberLazyListState()
    LaunchedEffect(state.activeTab) {
        val targetIndex = WriterTab.entries.indexOf(state.activeTab)
        if (targetIndex >= 0) {
            tabsRowState.animateScrollToItem(targetIndex)
        }
    }
    val vcardCameraPermToast = tr(
        "Нужно разрешение камеры для сканирования QR визитки",
        "Camera permission is required to scan a contact QR"
    )

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    val vcardCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vcardHostState.showContactQrCamera = true
        } else {
            Toast.makeText(context, vcardCameraPermToast, Toast.LENGTH_SHORT).show()
        }
    }

    val vcardQrScreenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importContactQrFromScreenshot(uri)
        }
    }

    LaunchedEffect(state.statusSnackbar) {
        state.statusSnackbar?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeSnackbar()
        }
    }

    LazyColumn(
        state = writerListState,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title
        item(key = "writer_header") {
            Column {
                Text(
                    text = tr("Запись NDEF", "Write NDEF"),
                    style = MaterialTheme.typography.displaySmall,
                    color = LiquidColors.TextPrimary
                )
                Text(
                    text = tr(
                        "Счётчик байтов для NTAG213 / 215 / 216",
                        "Live byte counter for NTAG213 / 215 / 216"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidColors.TextMuted
                )
            }
        }

        // Horizontal swipeable mode chip strip (original order + new formats appended at the end)
        item(key = "writer_tabs") {
            LazyRow(
                state = tabsRowState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(WriterTab.entries, key = { it.name }) { tab ->
                    val icon = when (tab) {
                        WriterTab.WIFI -> Icons.Rounded.Wifi
                        WriterTab.VCARD -> Icons.Rounded.ContactPage
                        WriterTab.URI -> Icons.Rounded.Link
                        WriterTab.TEXT -> Icons.AutoMirrored.Rounded.Notes
                        WriterTab.AAR -> Icons.Rounded.Apps
                        WriterTab.SMS -> Icons.Rounded.Sms
                        WriterTab.PHONE -> Icons.Rounded.Call
                        WriterTab.GEO -> Icons.Rounded.LocationOn
                    }
                    LiquidGlassChip(
                        label = tab.localizedLabel(lang),
                        icon = icon,
                        selected = state.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) }
                    )
                }
            }
        }

        // Live NDEF Byte Capacity Meter
        item(key = "writer_meter") {
            ByteCapacityMeter(
                usedBytes = state.byteEstimate.totalTagBytes,
                ndefRawBytes = state.byteEstimate.ndefRawBytes,
                selectedChip = state.selectedChip,
                onSelectChip = viewModel::selectTargetChip
            )
        }

        // Active NDEF composer section
        when (state.activeTab) {
            WriterTab.VCARD -> vcardWriterItems(
                state = state,
                viewModel = viewModel,
                hostState = vcardHostState,
                onRequestContactsPermission = {
                    if (!viewModel.reconnectGoogleContactsIfPermitted()) {
                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                },
                onSwitchToManual = {
                    viewModel.switchToManualVCard()
                    scope.launch {
                        writerListState.animateScrollToItem(index = 5)
                    }
                },
                onRequestQrScreenshot = {
                    vcardQrScreenshotLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRequestQrCamera = {
                    vcardCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            )
            WriterTab.WIFI -> item(key = "writer_wifi") { WifiWriterSection(state = state, viewModel = viewModel) }
            WriterTab.URI -> item(key = "writer_uri") { UriWriterSection(state = state, viewModel = viewModel) }
            WriterTab.TEXT -> item(key = "writer_text") { TextWriterSection(state = state, viewModel = viewModel) }
            WriterTab.AAR -> item(key = "writer_aar") { AarWriterSection(state = state, viewModel = viewModel) }
            WriterTab.SMS -> item(key = "writer_sms") { SmsWriterSection(state = state, viewModel = viewModel) }
            WriterTab.PHONE -> item(key = "writer_phone") { PhoneWriterSection(state = state, viewModel = viewModel) }
            WriterTab.GEO -> item(key = "writer_geo") { GeoWriterSection(state = state, viewModel = viewModel) }
        }

        // Write safety options + Primary Write button
        item(key = "writer_actions") {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                LiquidGlassSwitchRow(
                    title = tr("Проверить после записи", "Verify after write"),
                    subtitle = tr(
                        "Сравнить прочитанный NDEF с записанным",
                        "Read back and compare written NDEF"
                    ),
                    checked = state.verifyAfterWrite,
                    onCheckedChange = viewModel::onVerifyAfterWriteChange
                )
                if (state.ntagPasswordEnabled) {
                    LiquidGlassSwitchRow(
                        title = tr("Защитить паролем (NTAG)", "Protect with Password (NTAG)"),
                        subtitle = tr(
                            "Обратимая защита от перезаписи на NTAG213/215/216 (чтение остаётся открытым)",
                            "Reversible write-protection on NTAG213/215/216 (reading stays open)"
                        ),
                        checked = state.protectWithPassword,
                        onCheckedChange = viewModel::onProtectWithPasswordChange
                    )
                    AnimatedVisibility(visible = state.protectWithPassword) {
                        Column(modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)) {
                            LiquidGlassTextField(
                                value = state.writePassword,
                                onValueChange = viewModel::onWritePasswordChange,
                                label = tr("Пароль (4 символа: цифры / латиница)", "Password (4 ASCII chars / digits)"),
                                placeholder = "1234",
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = LiquidColors.AccentCyan
                                    )
                                },
                                supportingText = tr(
                                    "Запомните пароль: он хранится в чипе, снять защиту можно в «Сканере»",
                                    "Remember it: stored in the chip; remove protection anytime in Scanner"
                                )
                            )
                        }
                    }
                }
                LiquidGlassSwitchRow(
                    title = tr("Заблокировать только для чтения", "Lock Read-Only"),
                    subtitle = tr(
                        "Внимание: необратимо запретит перезапись метки!",
                        "Warning: permanently prevents overwriting this tag!"
                    ),
                    checked = state.lockReadOnly,
                    onCheckedChange = viewModel::onLockReadOnlyChange
                )
                Spacer(Modifier.height(12.dp))
                val passwordReady = !state.ntagPasswordEnabled ||
                    !state.protectWithPassword ||
                    NtagPasswordManager.isValidPassword(state.writePassword)
                val canWrite = state.byteEstimate.totalTagBytes > 0 && passwordReady
                val isWifiTab = state.activeTab == WriterTab.WIFI && state.wifiSsid.isNotBlank()
                val wifiMissingPassword = isWifiTab && state.wifiSecurity.requiresPassword && state.wifiPassword.isBlank()
                val wifiReadyWithPassword = isWifiTab && (!state.wifiSecurity.requiresPassword || state.wifiPassword.isNotBlank())

                if (wifiMissingPassword || wifiReadyWithPassword) {
                    val statusAccent = if (wifiMissingPassword) LiquidColors.AccentAmber else LiquidColors.AccentEmerald
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(statusAccent.copy(alpha = 0.13f))
                            .border(1.dp, statusAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (wifiMissingPassword) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = statusAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (wifiMissingPassword) {
                                tr(
                                    "Пароль Wi-Fi не задан — импортируйте через QR или раскройте «Ввести вручную»",
                                    "Wi-Fi password not set — import via QR or expand \"Enter Manually\""
                                )
                            } else if (state.wifiSecurity.requiresPassword) {
                                tr(
                                    "Wi-Fi «${state.wifiSsid.trim()}» готов с паролем",
                                    "Wi-Fi \"${state.wifiSsid.trim()}\" ready with password"
                                )
                            } else {
                                tr(
                                    "Открытая сеть «${state.wifiSsid.trim()}» готова к передаче",
                                    "Open network \"${state.wifiSsid.trim()}\" ready to share"
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusAccent,
                            lineHeight = 15.sp
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                LiquidGlassPrimaryButton(
                    text = if (state.byteEstimate.fits(state.selectedChip)) {
                        tr(
                            "Записать на NFC-метку (${state.byteEstimate.totalTagBytes} $byteUnit)",
                            "Write to NFC Tag (${state.byteEstimate.totalTagBytes} $byteUnit)"
                        )
                    } else {
                        tr(
                            "Записать (больше ${state.selectedChip.displayName})",
                            "Write (exceeds ${state.selectedChip.displayName})"
                        )
                    },
                    icon = Icons.Rounded.Nfc,
                    enabled = canWrite,
                    accentStart = if (state.byteEstimate.fits(state.selectedChip)) LiquidColors.AccentCyan else LiquidColors.AccentAmber,
                    accentEnd = LiquidColors.OrbSapphire,
                    onClick = viewModel::armWriteToTag,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                LiquidGlassSecondaryButton(
                    text = if (wifiMissingPassword) {
                        tr("Передать касанием (без пароля!)", "Touch Share (No Password!)")
                    } else {
                        tr("Передать касанием (без метки)", "Touch Share (No Tag Needed)")
                    },
                    icon = if (wifiMissingPassword) Icons.Rounded.WarningAmber else Icons.Rounded.Sensors,
                    accentColor = if (wifiMissingPassword) LiquidColors.AccentAmber else LiquidColors.AccentViolet,
                    enabled = canWrite,
                    onClick = viewModel::startTouchShare,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // vCard picker / QR camera / Add & Edit field dialogs
    VCardWriterDialogsHost(
        state = state,
        viewModel = viewModel,
        hostState = vcardHostState
    )

    // Armed NFC Write Dialog
    if (state.isWriteArmed) {
        Dialog(
            onDismissRequest = viewModel::cancelWrite,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                cornerRadius = 30.dp,
                accentRim = LiquidColors.AccentCyan,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NfcPulseBeacon(
                        active = true,
                        accentColor = LiquidColors.AccentCyan,
                        size = 136.dp
                    )
                    Text(
                        text = tr("Приложите NFC-метку", "Hold NFC Tag Near"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = tr(
                            "${state.armedLabel}\nРазмер: ${state.byteEstimate.totalTagBytes} $byteUnit (удерживайте ~1 сек)",
                            "${state.armedLabel}\nSize: ${state.byteEstimate.totalTagBytes} $byteUnit (hold ~1 sec)"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (state.lockReadOnly) {
                        Text(
                            text = tr(
                                "⚠ Включена необратимая блокировка только для чтения",
                                "⚠ Permanent Read-Only lock is enabled"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.AccentCrimson,
                            textAlign = TextAlign.Center
                        )
                    } else if (state.ntagPasswordEnabled && state.protectWithPassword) {
                        Text(
                            text = tr(
                                "🔒 После записи установится обратимый пароль NTAG",
                                "🔒 Reversible NTAG write password will be set after writing"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.AccentCyan,
                            textAlign = TextAlign.Center
                        )
                    }
                    LiquidGlassSecondaryButton(
                        text = tr("Отмена", "Cancel"),
                        accentColor = LiquidColors.AccentCrimson,
                        onClick = viewModel::cancelWrite,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Write Outcome Dialog
    state.lastWriteOutcome?.let { outcome ->
        val isSuccess = outcome is TagWriteOutcome.Success
        Dialog(onDismissRequest = viewModel::dismissWriteOutcome) {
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
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = if (isSuccess) tr("Запись выполнена!", "Write Complete!") else tr("Не удалось записать", "Write Failed"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary
                    )
                    val description = when (outcome) {
                        is TagWriteOutcome.Success -> buildString {
                            append(
                                tr(
                                    "Чип: ${outcome.chipName}\nUID: ${outcome.uidHex}\nЗаписано: ${outcome.writtenBytes} $byteUnit",
                                    "Chip: ${outcome.chipName}\nUID: ${outcome.uidHex}\nWritten: ${outcome.writtenBytes} $byteUnit"
                                )
                            )
                            if (outcome.verified) append(tr("\n✓ Проверка чтения пройдена", "\n✓ Read-back verified"))
                            if (outcome.lockedReadOnly) append(tr("\n🔒 Заблокирована только для чтения", "\n🔒 Locked Read-Only"))
                            if (outcome.passwordProtected) append(tr("\n🔒 Защищена обратимым паролем NTAG", "\n🔒 Protected with reversible NTAG password"))
                            if (!outcome.passwordNote.isNullOrBlank()) append("\n⚠ ${outcome.passwordNote}")
                        }
                        is TagWriteOutcome.TagTooSmall -> tr(
                            "Недостаточно памяти на ${outcome.chipName}: нужно ${outcome.requiredBytes} $byteUnit, доступно ${outcome.availableBytes} $byteUnit.",
                            "Not enough memory on ${outcome.chipName}: needs ${outcome.requiredBytes} $byteUnit, available ${outcome.availableBytes} $byteUnit."
                        )
                        is TagWriteOutcome.TagReadOnly -> tr(
                            "Метка ${outcome.chipName} защищена от записи (Read-Only).",
                            "${outcome.chipName} is locked Read-Only."
                        )
                        is TagWriteOutcome.UnsupportedTag -> outcome.reason
                        is TagWriteOutcome.Error -> outcome.message
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    LiquidGlassPrimaryButton(
                        text = tr("Готово", "Done"),
                        accentStart = if (isSuccess) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                        accentEnd = LiquidColors.OrbSapphire,
                        onClick = viewModel::dismissWriteOutcome,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
