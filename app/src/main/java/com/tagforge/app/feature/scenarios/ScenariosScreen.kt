package com.tagforge.app.feature.scenarios

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.AutomationScenario
import com.tagforge.app.core.automation.MediaControlCommand
import com.tagforge.app.core.automation.RingerTarget
import com.tagforge.app.core.automation.ScenarioHelpers
import com.tagforge.app.core.automation.ScenarioPreset
import com.tagforge.app.core.automation.ScenarioPresetKind
import com.tagforge.app.core.automation.ScenarioPresetsCatalog
import com.tagforge.app.core.automation.TriggerType
import com.tagforge.app.core.automation.YandexDeviceCommand
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.tagforge.app.core.smarthome.YandexSmartHomeState
import com.tagforge.app.feature.settings.YandexSmartHomeConnectDialog
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.ndef.PairedBluetoothDevice
import com.tagforge.app.core.nfc.ScannedTagInfo
import com.tagforge.app.core.nfc.TagWriteOutcome
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppListFilter
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassSwitchRow
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.components.NfcPulseBeacon
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.feature.writer.FullAppsPickerDialog
import com.tagforge.app.feature.writer.InstalledAppItem
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScenariosScreen(
    viewModel: ScenariosViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val byteUnit = tr("Б", "B")

    var showEditorDialog by remember { mutableStateOf(false) }
    var showCardYandexConnectDialog by remember { mutableStateOf(false) }
    var activePreset by remember { mutableStateOf<ScenarioPreset?>(null) }
    var editingScenario by remember { mutableStateOf<AutomationScenario?>(null) }
    var lastWrittenPayload by remember { mutableStateOf<Pair<String, List<ActionStep>>?>(null) }

    val installedPackageSet = remember(state.installedApps) {
        state.installedApps.map { it.packageName }.toSet()
    }
    val yandexHomeState by viewModel.yandexHomeState.collectAsStateWithLifecycle()
    val presets = remember(installedPackageSet, lang, yandexHomeState.scenarios, yandexHomeState.devices) {
        ScenarioPresetsCatalog.buildPresets(
            installedPackages = installedPackageSet,
            lang = lang,
            yandexScenarios = yandexHomeState.scenarios,
            yandexDevices = yandexHomeState.devices
        )
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onBluetoothPermissionResult(granted)
    }

    fun ensureBluetoothPermissionIfNeeded(actions: List<ActionStep>) {
        if (actions.any { it is ActionStep.BluetoothToggle }) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    viewModel.refreshPairedBluetoothDevices()
                }
            } else {
                viewModel.refreshPairedBluetoothDevices()
            }
        }
    }

    LaunchedEffect(state.prefilledUid) {
        if (!state.prefilledUid.isNullOrBlank()) {
            activePreset = null
            editingScenario = null
            showEditorDialog = true
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Сценарии", "Scenarios"),
                        style = MaterialTheme.typography.displaySmall,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = tr(
                            "Шаблоны, запись на любые NFC-метки и UID-триггеры",
                            "Reusable templates, write to any NFC tags & UID triggers"
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextMuted
                    )
                }
                LiquidGlassSecondaryButton(
                    text = tr("Создать", "Create"),
                    icon = Icons.Rounded.Add,
                    accentColor = LiquidColors.AccentViolet,
                    onClick = {
                        activePreset = null
                        editingScenario = null
                        showEditorDialog = true
                    }
                )
            }
        }

        // Execution feedback banner
        item {
            AnimatedVisibility(visible = state.lastResult != null) {
                state.lastResult?.let { result ->
                    LiquidGlassCard(
                        cornerRadius = 18.dp,
                        accentRim = if (result.allSucceeded) LiquidColors.AccentEmerald else LiquidColors.AccentAmber,
                        elevated = true
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (result.allSucceeded) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (result.allSucceeded) LiquidColors.AccentEmerald else LiquidColors.AccentAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr("Результат: ${result.scenarioName}", "Result: ${result.scenarioName}"),
                                style = MaterialTheme.typography.titleSmall,
                                color = LiquidColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = viewModel::clearLastResult,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = tr("Закрыть", "Close"),
                                    tint = LiquidColors.TextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        result.stepResults.forEach { step ->
                            Text(
                                text = "${if (step.success) "✓" else "✕"} ${step.stepTitle}: ${step.detail}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (step.success) LiquidColors.TextSecondary else LiquidColors.AccentCrimson
                            )
                        }
                    }
                }
            }
        }

        // Ready-made Scenario Presets: 2 featured full-width cards + compact pill row for the rest
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = true
            ) {
                LiquidGlassSectionHeader(
                    title = tr("Готовые пресеты", "Quick Presets"),
                    subtitle = tr(
                        "Выберите шаблон, настройте под себя и запишите на любые метки",
                        "Pick a preset, customize it, and write to any NFC tags"
                    )
                )
                Spacer(Modifier.height(12.dp))

                val featuredPresets = presets.take(2)
                val secondaryPresets = presets.drop(2)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    featuredPresets.forEach { preset ->
                        ScenarioPresetTile(
                            preset = preset,
                            lang = lang,
                            onClick = {
                                ensureBluetoothPermissionIfNeeded(preset.defaultSteps)
                                editingScenario = null
                                activePreset = preset
                                showEditorDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (secondaryPresets.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        secondaryPresets.forEach { preset ->
                            CompactPresetChip(
                                preset = preset,
                                lang = lang,
                                onClick = {
                                    ensureBluetoothPermissionIfNeeded(preset.defaultSteps)
                                    editingScenario = null
                                    activePreset = preset
                                    showEditorDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }

        if (state.scenarios.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = LiquidColors.AccentViolet,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = tr("Нет сохранённых сценариев", "No saved scenarios"),
                                style = MaterialTheme.typography.titleMedium,
                                color = LiquidColors.TextPrimary
                            )
                        }
                        Text(
                            text = tr(
                                "Сценарий можно сохранить без привязки к метке, проверять вручную, закрепить в виджете или записывать прямо на любые NFC-метки (свои и друзей).",
                                "You can save a scenario without a tag, run it manually, pin it to the widget, or write it onto any number of NFC tags."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidColors.TextSecondary
                        )
                        LiquidGlassPrimaryButton(
                            text = tr("Создать свой сценарий", "Create Custom Scenario"),
                            icon = Icons.Rounded.Add,
                            accentStart = LiquidColors.AccentViolet,
                            accentEnd = LiquidColors.OrbSapphire,
                            onClick = {
                                activePreset = null
                                editingScenario = null
                                showEditorDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            items(state.scenarios, key = { it.id }) { scenario ->
                ScenarioCard(
                    scenario = scenario,
                    installedApps = state.installedApps,
                    yandexState = yandexHomeState,
                    onRefreshYandexHome = viewModel::refreshYandexHome,
                    onOpenYandexConnect = { showCardYandexConnectDialog = true },
                    onToggleEnabled = { viewModel.toggleEnabled(scenario.id, it) },
                    onTogglePin = { viewModel.togglePinnedToWidget(scenario.id, !scenario.pinnedToWidget) },
                    onUpdateVolume = { pct -> viewModel.updateScenarioVolume(scenario, pct, lang) },
                    onUpdateRingerMode = { mode -> viewModel.updateScenarioRingerMode(scenario, mode, lang) },
                    onUpdateWifi = { en -> viewModel.updateScenarioWifi(scenario, en, lang) },
                    pairedBluetoothDevices = state.pairedBluetoothDevices,
                    hasBluetoothPermission = state.hasBluetoothPermission,
                    onRequestBluetoothPermission = {
                        ensureBluetoothPermissionIfNeeded(listOf(ActionStep.BluetoothToggle(true)))
                    },
                    onRefreshBluetoothDevices = viewModel::refreshPairedBluetoothDevices,
                    onUpdateBluetooth = { en, mac, devName ->
                        viewModel.updateScenarioBluetooth(scenario, en, mac, devName, lang)
                    },
                    onUpdateStepAt = { idx, step -> viewModel.updateScenarioStepAt(scenario, idx, step, lang) },
                    onWriteToTag = {
                        lastWrittenPayload = scenario.name to scenario.actions
                        viewModel.armWriteScenarioToTag(scenario.name, scenario.actions)
                    },
                    onEdit = {
                        activePreset = null
                        editingScenario = scenario
                        showEditorDialog = true
                    },
                    onRunTest = {
                        ensureBluetoothPermissionIfNeeded(scenario.actions)
                        viewModel.runScenarioNow(scenario.id)
                    },
                    onDelete = { viewModel.deleteScenario(scenario.id) }
                )
            }
        }
    }

    if (showCardYandexConnectDialog) {
        YandexSmartHomeConnectDialog(
            repository = viewModel.yandexSmartHome,
            onDismiss = { showCardYandexConnectDialog = false }
        )
    }

    if (showEditorDialog) {
        ScenarioEditorDialog(
            editingScenario = editingScenario,
            existingScenarioNames = state.scenarios.filter { it.id != editingScenario?.id }.map { it.name },
            initialUid = state.prefilledUid,
            initialPreset = activePreset,
            presets = presets,
            installedApps = state.installedApps,
            pairedBluetoothDevices = state.pairedBluetoothDevices,
            hasBluetoothPermission = state.hasBluetoothPermission,
            onRefreshBluetoothDevices = viewModel::refreshPairedBluetoothDevices,
            yandexSmartHome = viewModel.yandexSmartHome,
            onRefreshYandexHome = viewModel::refreshYandexHome,
            liveScannedTags = viewModel.liveScannedTags,
            onSetLiveCapture = viewModel::setScenarioCaptureMode,
            onRequestBluetoothPermission = {
                ensureBluetoothPermissionIfNeeded(listOf(ActionStep.BluetoothToggle(true)))
            },
            onWriteDraftToTag = { draftName, draftActions ->
                lastWrittenPayload = draftName to draftActions
                viewModel.armWriteScenarioToTag(draftName, draftActions)
            },
            onDismiss = {
                showEditorDialog = false
                activePreset = null
                editingScenario = null
                viewModel.consumePrefilledUid()
            },
            onSave = { name, desc, triggerType, triggerVal, actions, pin ->
                ensureBluetoothPermissionIfNeeded(actions)
                viewModel.saveScenario(
                    existing = editingScenario,
                    name = name,
                    description = desc,
                    triggerType = triggerType,
                    triggerValue = triggerVal,
                    actions = actions,
                    pinnedToWidget = pin
                )
                showEditorDialog = false
                activePreset = null
                editingScenario = null
                viewModel.consumePrefilledUid()
            }
        )
    }

    // Armed NFC Scenario Write Dialog
    if (state.isWriteArmed) {
        val fitsNtag213 = state.armedScenarioBytes <= NtagTarget.NTAG213.usableNdefBytes
        val chipHint = if (fitsNtag213) "NTAG213 / 215 / 216" else "NTAG215 / 216"
        Dialog(
            onDismissRequest = viewModel::cancelTagWrite,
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
                        size = 132.dp
                    )
                    Text(
                        text = tr("Запись сценария на метку", "Write Scenario to Tag"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = tr(
                            "«${state.armedScenarioLabel}»\nРазмер: ${state.armedScenarioBytes} $byteUnit ($chipHint)\nПриложите любую перезаписываемую NFC-метку — сценарий сработает на любом телефоне с TagForge.",
                            "\"${state.armedScenarioLabel}\"\nSize: ${state.armedScenarioBytes} $byteUnit ($chipHint)\nHold any writable NFC tag — works on any phone with TagForge installed."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Отмена", "Cancel"),
                        accentColor = LiquidColors.AccentCrimson,
                        onClick = viewModel::cancelTagWrite,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    // Scenario Write Outcome Dialog (with instant "Write to another tag" button!)
    state.lastWriteOutcome?.let { outcome ->
        val isSuccess = outcome is TagWriteOutcome.Success
        Dialog(onDismissRequest = viewModel::dismissTagWriteOutcome) {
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
                            .size(32.dp)
                    )
                    Text(
                        text = if (isSuccess) tr("Сценарий записан!", "Scenario Written!") else tr("Не удалось записать", "Write Failed"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary,
                        textAlign = TextAlign.Center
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
                        }
                        is TagWriteOutcome.TagTooSmall -> tr(
                            "Недостаточно памяти на ${outcome.chipName}: нужно ${outcome.requiredBytes} $byteUnit, доступно ${outcome.availableBytes} $byteUnit.",
                            "Not enough memory on ${outcome.chipName}: needs ${outcome.requiredBytes} $byteUnit, available ${outcome.availableBytes} $byteUnit."
                        )
                        is TagWriteOutcome.TagReadOnly -> tr(
                            "Метка ${outcome.chipName} защищена от записи (Read-Only). Для таких меток используйте привязку по UID.",
                            "${outcome.chipName} is Read-Only. Use UID trigger binding for Read-Only tags."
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
                    lastWrittenPayload?.let { (payloadName, payloadActions) ->
                        LiquidGlassSecondaryButton(
                            text = if (isSuccess) tr("Записать ещё на одну метку", "Write to Another Tag")
                            else tr("Попробовать снова", "Try Again"),
                            icon = Icons.Rounded.Nfc,
                            accentColor = LiquidColors.AccentCyan,
                            onClick = {
                                viewModel.dismissTagWriteOutcome()
                                viewModel.armWriteScenarioToTag(payloadName, payloadActions)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    LiquidGlassPrimaryButton(
                        text = tr("Готово", "Done"),
                        accentStart = if (isSuccess) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                        accentEnd = LiquidColors.OrbSapphire,
                        onClick = viewModel::dismissTagWriteOutcome,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ScenarioPresetTile(
    preset: ScenarioPreset,
    lang: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTagForgePalette.current
    val shape = RoundedCornerShape((16f * palette.cardCornerScale).dp)
    val (icon, accent) = presetVisual(preset.kind)

    Column(
        modifier = modifier
            .clip(shape)
            .background(LiquidColors.SurfaceSubtle)
            .border(1.dp, accent.copy(alpha = if (palette.isLight) 0.42f else 0.48f), shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (palette.isLight) 0.14f else 0.20f))
                    .border(1.dp, accent.copy(alpha = 0.50f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            LiquidGlassBadge(
                text = "${preset.defaultSteps.size} " + tr("шаг.", "steps"),
                color = accent
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = preset.localizedTitle(lang),
                style = MaterialTheme.typography.titleSmall,
                color = LiquidColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.localizedSubtitle(lang),
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted,
                fontSize = 11.sp,
                maxLines = 2,
                lineHeight = 14.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactPresetChip(
    preset: ScenarioPreset,
    lang: AppLanguage,
    onClick: () -> Unit
) {
    val palette = LocalTagForgePalette.current
    val shape = if (palette.cardCornerScale < 0.8f) {
        RoundedCornerShape(10.dp)
    } else {
        RoundedCornerShape(percent = 50)
    }
    val (icon, accent) = presetVisual(preset.kind)

    Row(
        modifier = Modifier
            .clip(shape)
            .background(LiquidColors.SurfaceSubtle)
            .border(1.dp, LiquidColors.BorderSubtle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = preset.localizedTitle(lang),
            color = LiquidColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun presetVisual(kind: ScenarioPresetKind): Pair<ImageVector, Color> = when (kind) {
    ScenarioPresetKind.CAR_MODE -> Icons.Rounded.DirectionsCar to LiquidColors.AccentCyan
    ScenarioPresetKind.HOME_MODE -> Icons.Rounded.Home to LiquidColors.AccentEmerald
    ScenarioPresetKind.YANDEX_HOME -> Icons.Rounded.Lightbulb to LiquidColors.AccentViolet
    ScenarioPresetKind.DESK_PC -> Icons.Rounded.Computer to LiquidColors.AccentViolet
    ScenarioPresetKind.NIGHT_SLEEP -> Icons.Rounded.Bedtime to LiquidColors.AccentBlue
    ScenarioPresetKind.LAUNDRY_TIMER -> Icons.Rounded.Timer to LiquidColors.AccentAmber
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ScenarioCard(
    scenario: AutomationScenario,
    installedApps: List<InstalledAppItem>,
    yandexState: YandexSmartHomeState,
    onRefreshYandexHome: () -> Unit,
    onOpenYandexConnect: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePin: () -> Unit,
    onUpdateVolume: (Int) -> Unit,
    onUpdateRingerMode: (RingerTarget) -> Unit,
    onUpdateWifi: (Boolean) -> Unit,
    pairedBluetoothDevices: List<PairedBluetoothDevice>,
    hasBluetoothPermission: Boolean,
    onRequestBluetoothPermission: () -> Unit,
    onRefreshBluetoothDevices: () -> Unit,
    onUpdateBluetooth: (Boolean, String, String) -> Unit,
    onUpdateStepAt: (Int, ActionStep) -> Unit,
    onWriteToTag: () -> Unit,
    onEdit: () -> Unit,
    onRunTest: () -> Unit,
    onDelete: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val haptic = LocalHapticFeedback.current
    val boundUids = remember(scenario.triggerType, scenario.triggerValue) {
        if (scenario.triggerType == TriggerType.UID_MATCH) {
            ScenarioHelpers.parseTriggerUids(scenario.triggerValue)
        } else emptyList()
    }
    val persistedVolume = remember(scenario.actions) {
        scenario.actions.filterIsInstance<ActionStep.SetMediaVolume>().firstOrNull()?.percent
    }
    var volumeSliderExpanded by remember(scenario.id) { mutableStateOf(false) }
    var volumeBeforeEdit by remember(scenario.id, persistedVolume) {
        mutableStateOf(persistedVolume ?: 85)
    }
    var draftVolume by remember(scenario.id, persistedVolume) {
        mutableFloatStateOf((persistedVolume ?: 85).toFloat())
    }
    val persistedRinger = remember(scenario.actions) {
        scenario.actions.filterIsInstance<ActionStep.SetRingerMode>().firstOrNull()?.mode
    }
    var ringerPickerExpanded by remember(scenario.id) { mutableStateOf(false) }
    var ringerBeforeEdit by remember(scenario.id, persistedRinger) {
        mutableStateOf(persistedRinger ?: RingerTarget.NORMAL)
    }
    var draftRingerMode by remember(scenario.id, persistedRinger) {
        mutableStateOf(persistedRinger ?: RingerTarget.NORMAL)
    }
    val persistedWifi = remember(scenario.actions) {
        scenario.actions.filterIsInstance<ActionStep.WifiToggle>().firstOrNull()?.enable
    }
    var wifiPickerExpanded by remember(scenario.id) { mutableStateOf(false) }
    var wifiBeforeEdit by remember(scenario.id, persistedWifi) {
        mutableStateOf(persistedWifi ?: true)
    }
    var draftWifiEnable by remember(scenario.id, persistedWifi) {
        mutableStateOf(persistedWifi ?: true)
    }
    val persistedBt = remember(scenario.actions) {
        scenario.actions.filterIsInstance<ActionStep.BluetoothToggle>().firstOrNull()
    }
    var btPickerExpanded by remember(scenario.id) { mutableStateOf(false) }
    var btBeforeEdit by remember(scenario.id, persistedBt) {
        mutableStateOf(persistedBt ?: ActionStep.BluetoothToggle(true))
    }
    var draftBt by remember(scenario.id, persistedBt) {
        mutableStateOf(persistedBt ?: ActionStep.BluetoothToggle(true))
    }
    var draftBtPairedMode by remember(scenario.id, persistedBt) {
        mutableStateOf(persistedBt?.hasTargetDevice == true)
    }
    var expandedYandexIndex by remember(scenario.id) { mutableStateOf<Int?>(null) }
    var yandexBeforeEdit by remember(scenario.id) { mutableStateOf<ActionStep?>(null) }
    var draftYandexStep by remember(scenario.id) { mutableStateOf<ActionStep?>(null) }
    var expandedAppIndex by remember(scenario.id) { mutableStateOf<Int?>(null) }
    var appBeforeEdit by remember(scenario.id) { mutableStateOf<ActionStep.LaunchApp?>(null) }
    var draftAppStep by remember(scenario.id) { mutableStateOf<ActionStep.LaunchApp?>(null) }
    var timerPickerExpanded by remember(scenario.id) { mutableStateOf(false) }
    var timerBeforeEdit by remember(scenario.id) { mutableStateOf(ActionStep.StartTimer(45, "")) }
    var draftTimerMinutes by remember(scenario.id) { mutableStateOf("45") }
    var draftTimerLabel by remember(scenario.id) { mutableStateOf("") }
    var showCardAppsPicker by remember(scenario.id) { mutableStateOf(false) }
    var cardAppPickerFilter by remember(scenario.id) { mutableStateOf(AppListFilter.ALL) }
    var cardAppPickerQuery by remember(scenario.id) { mutableStateOf("") }

    val cardInstalledPackageMap = remember(installedApps) {
        installedApps.associateBy { it.packageName }
    }
    val cardUserAppsCount = remember(installedApps) { installedApps.count { !it.isSystemApp } }
    val cardSystemAppsCount = remember(installedApps) { installedApps.count { it.isSystemApp } }
    val cardFilteredApps = remember(installedApps, cardAppPickerFilter, cardAppPickerQuery) {
        val byFilter = when (cardAppPickerFilter) {
            AppListFilter.ALL -> installedApps
            AppListFilter.USER -> installedApps.filter { !it.isSystemApp }
            AppListFilter.SYSTEM -> installedApps.filter { it.isSystemApp }
        }
        val q = cardAppPickerQuery.trim().lowercase()
        if (q.isEmpty()) byFilter
        else byFilter.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        accentRim = if (scenario.enabled) LiquidColors.AccentViolet else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scenario.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = LiquidColors.TextPrimary
                )
                if (scenario.description.isNotBlank()) {
                    Text(
                        text = scenario.description,
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onTogglePin, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = tr("Закрепить в виджете Glance", "Pin to Glance widget"),
                    tint = if (scenario.pinnedToWidget) LiquidColors.AccentCyan else LiquidColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Switch(
                checked = scenario.enabled,
                onCheckedChange = onToggleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = LiquidColors.OnAccent,
                    checkedTrackColor = LiquidColors.AccentViolet,
                    uncheckedThumbColor = LiquidColors.TextMuted,
                    uncheckedTrackColor = LiquidColors.SurfaceSubtle,
                    uncheckedBorderColor = LiquidColors.BorderStrong
                )
            )
        }

        Spacer(Modifier.height(8.dp))

        // Trigger / tag status badge
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            when {
                scenario.triggerValue.isBlank() -> {
                    LiquidGlassBadge(
                        text = tr("Шаблон · для любых меток / виджета", "Template · write to any tag / widget"),
                        color = LiquidColors.TextSecondary
                    )
                }
                scenario.triggerType == TriggerType.UID_MATCH -> {
                    val label = if (boundUids.size > 1) {
                        tr("UID-метки (${boundUids.size})", "UID Tags (${boundUids.size})")
                    } else {
                        scenario.triggerType.localizedName(lang)
                    }
                    LiquidGlassBadge(label, LiquidColors.AccentCyan)
                    boundUids.take(2).forEach { uid ->
                        Text(
                            text = uid,
                            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextPrimary)
                        )
                    }
                    if (boundUids.size > 2) {
                        Text(
                            text = "+${boundUids.size - 2}",
                            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.AccentCyan)
                        )
                    }
                }
                else -> {
                    LiquidGlassBadge(scenario.triggerType.localizedName(lang), LiquidColors.AccentCyan)
                    Text(
                        text = scenario.triggerValue,
                        style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.TextPrimary)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Steps preview
        val cardForegroundIdx = remember(scenario.actions) {
            ScenarioHelpers.foregroundAppStepIndex(scenario.actions)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            scenario.actions.forEachIndexed { idx, step ->
                val isForegroundApp = cardForegroundIdx == idx
                val isBackgroundApp = cardForegroundIdx != null &&
                    idx != cardForegroundIdx &&
                    ScenarioHelpers.isVisualLaunchStep(step)
                if (step is ActionStep.SetMediaVolume) {
                    val displayedPct = if (volumeSliderExpanded) draftVolume.roundToInt() else step.percent
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                0.8.dp,
                                if (volumeSliderExpanded) LiquidColors.AccentCyan.copy(alpha = 0.55f)
                                else LiquidColors.BorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !volumeSliderExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    volumeBeforeEdit = step.percent
                                    draftVolume = step.percent.toFloat()
                                    volumeSliderExpanded = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!volumeSliderExpanded) {
                                    Text(
                                        text = tr("Удерживайте для быстрой настройки", "Hold to adjust volume"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "$displayedPct%",
                                style = MonoCodeStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LiquidColors.AccentCyan
                                )
                            )
                        }
                        AnimatedVisibility(visible = volumeSliderExpanded) {
                            InlineVolumeSliderPanel(
                                volumePercent = displayedPct,
                                onVolumeChange = { pct -> draftVolume = pct.toFloat() },
                                onCancel = {
                                    draftVolume = volumeBeforeEdit.toFloat()
                                    volumeSliderExpanded = false
                                },
                                onDone = {
                                    onUpdateVolume(draftVolume.roundToInt())
                                    volumeSliderExpanded = false
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.SetRingerMode) {
                    val displayedMode = if (ringerPickerExpanded) draftRingerMode else step.mode
                    val modeAccent = ringerAccentColor(displayedMode)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (ringerPickerExpanded) 1.2.dp else 0.8.dp,
                                color = if (ringerPickerExpanded) modeAccent.copy(alpha = 0.65f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !ringerPickerExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ringerBeforeEdit = step.mode
                                    draftRingerMode = step.mode
                                    ringerPickerExpanded = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!ringerPickerExpanded) {
                                    Text(
                                        text = tr("Удерживайте для смены профиля", "Hold to change profile"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = displayedMode.localizedName(lang),
                                color = modeAccent
                            )
                        }
                        AnimatedVisibility(visible = ringerPickerExpanded) {
                            InlineRingerModePanel(
                                selectedMode = displayedMode,
                                onSelectMode = { mode -> draftRingerMode = mode },
                                onCancel = {
                                    draftRingerMode = ringerBeforeEdit
                                    ringerPickerExpanded = false
                                },
                                onDone = {
                                    onUpdateRingerMode(draftRingerMode)
                                    ringerPickerExpanded = false
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.WifiToggle) {
                    val displayedEnable = if (wifiPickerExpanded) draftWifiEnable else step.enable
                    val wifiAccent = if (displayedEnable) LiquidColors.AccentEmerald else LiquidColors.AccentAmber
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (wifiPickerExpanded) 1.2.dp else 0.8.dp,
                                color = if (wifiPickerExpanded) wifiAccent.copy(alpha = 0.65f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !wifiPickerExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    wifiBeforeEdit = step.enable
                                    draftWifiEnable = step.enable
                                    wifiPickerExpanded = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!wifiPickerExpanded) {
                                    Text(
                                        text = tr("Удерживайте для смены Wi-Fi", "Hold to change Wi-Fi"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = if (displayedEnable) tr("Включить", "Turn on") else tr("Выключить", "Turn off"),
                                color = wifiAccent
                            )
                        }
                        AnimatedVisibility(visible = wifiPickerExpanded) {
                            InlineToggleModePanel(
                                selectedEnable = displayedEnable,
                                icon = Icons.Rounded.Wifi,
                                onAccent = LiquidColors.AccentEmerald,
                                onSelect = { en -> draftWifiEnable = en },
                                onCancel = {
                                    draftWifiEnable = wifiBeforeEdit
                                    wifiPickerExpanded = false
                                },
                                onDone = {
                                    onUpdateWifi(draftWifiEnable)
                                    wifiPickerExpanded = false
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.BluetoothToggle) {
                    val displayedBt = if (btPickerExpanded) draftBt else step
                    val btAccent = when {
                        displayedBt.hasTargetDevice -> LiquidColors.AccentViolet
                        displayedBt.enable -> LiquidColors.AccentCyan
                        else -> LiquidColors.AccentAmber
                    }
                    val btBadgeText = when {
                        displayedBt.hasTargetDevice -> displayedBt.deviceName.ifBlank { displayedBt.deviceMac }
                        displayedBt.enable -> tr("Включить", "Turn on")
                        else -> tr("Выключить", "Turn off")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (btPickerExpanded) 1.2.dp else 0.8.dp,
                                color = if (btPickerExpanded) btAccent.copy(alpha = 0.65f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !btPickerExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    btBeforeEdit = step
                                    draftBt = step
                                    draftBtPairedMode = step.hasTargetDevice
                                    if (step.hasTargetDevice) {
                                        onRefreshBluetoothDevices()
                                    }
                                    btPickerExpanded = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!btPickerExpanded) {
                                    Text(
                                        text = tr("Удерживайте для смены Bluetooth", "Hold to change Bluetooth"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = btBadgeText,
                                color = btAccent
                            )
                        }
                        AnimatedVisibility(visible = btPickerExpanded) {
                            InlineBluetoothModePanel(
                                selectedEnable = displayedBt.enable,
                                selectedDeviceMac = displayedBt.deviceMac,
                                selectedDeviceName = displayedBt.deviceName,
                                pairedModeActive = draftBtPairedMode,
                                pairedDevices = pairedBluetoothDevices,
                                hasBluetoothPermission = hasBluetoothPermission,
                                onRequestPermission = onRequestBluetoothPermission,
                                onRefreshDevices = onRefreshBluetoothDevices,
                                onSelectToggle = { en ->
                                    draftBtPairedMode = false
                                    draftBt = ActionStep.BluetoothToggle(enable = en)
                                },
                                onOpenPairedMode = {
                                    draftBtPairedMode = true
                                    if (!hasBluetoothPermission) {
                                        onRequestBluetoothPermission()
                                    } else {
                                        onRefreshBluetoothDevices()
                                    }
                                },
                                onSelectPairedDevice = { dev ->
                                    draftBtPairedMode = true
                                    draftBt = ActionStep.BluetoothToggle(
                                        enable = true,
                                        deviceMac = dev.macAddress,
                                        deviceName = dev.name
                                    )
                                },
                                onCancel = {
                                    draftBt = btBeforeEdit
                                    draftBtPairedMode = btBeforeEdit.hasTargetDevice
                                    btPickerExpanded = false
                                },
                                onDone = {
                                    onUpdateBluetooth(draftBt.enable, draftBt.deviceMac, draftBt.deviceName)
                                    btPickerExpanded = false
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.YandexScenarioRun || step is ActionStep.YandexDeviceControl) {
                    val isYandexExpanded = expandedYandexIndex == idx
                    val displayedYandex = if (isYandexExpanded && draftYandexStep != null) draftYandexStep!! else step
                    val yandexAccent = if (displayedYandex is ActionStep.YandexScenarioRun) {
                        LiquidColors.AccentViolet
                    } else {
                        LiquidColors.AccentCyan
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (isYandexExpanded) 1.2.dp else 0.8.dp,
                                color = if (isYandexExpanded) yandexAccent.copy(alpha = 0.65f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !isYandexExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    yandexBeforeEdit = step
                                    draftYandexStep = step
                                    expandedYandexIndex = idx
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${displayedYandex.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!isYandexExpanded) {
                                    Text(
                                        text = tr("Удерживайте для настройки устройства", "Hold to edit device"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = displayedYandex.localizedSubtitle(lang),
                                color = yandexAccent
                            )
                        }
                        AnimatedVisibility(visible = isYandexExpanded) {
                            InlineYandexStepPanel(
                                draftStep = displayedYandex,
                                yandexState = yandexState,
                                onRefreshYandexHome = onRefreshYandexHome,
                                onOpenConnect = onOpenYandexConnect,
                                onChangeStep = { updated -> draftYandexStep = updated },
                                onCancel = {
                                    draftYandexStep = yandexBeforeEdit
                                    expandedYandexIndex = null
                                },
                                onDone = {
                                    val committed = draftYandexStep ?: step
                                    onUpdateStepAt(idx, committed)
                                    expandedYandexIndex = null
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.LaunchApp) {
                    val isAppExpanded = expandedAppIndex == idx
                    val displayedApp = if (isAppExpanded && draftAppStep != null) draftAppStep!! else step
                    val appAccent = if (isForegroundApp) LiquidColors.AccentEmerald else LiquidColors.AccentCyan
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (isAppExpanded) 1.2.dp else 0.8.dp,
                                color = if (isAppExpanded) appAccent.copy(alpha = 0.65f)
                                else if (isForegroundApp) LiquidColors.AccentEmerald.copy(alpha = 0.45f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !isAppExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    appBeforeEdit = step
                                    draftAppStep = step
                                    expandedAppIndex = idx
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LiquidColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isForegroundApp || isBackgroundApp) {
                                        LiquidGlassBadge(
                                            text = if (isForegroundApp) tr("На экране", "On screen") else tr("Фон", "Bg"),
                                            color = if (isForegroundApp) LiquidColors.AccentEmerald else LiquidColors.TextMuted
                                        )
                                    }
                                }
                                if (!isAppExpanded) {
                                    Text(
                                        text = tr("Удерживайте для выбора приложения", "Hold to choose app"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = displayedApp.localizedSubtitle(lang),
                                color = appAccent
                            )
                        }
                        AnimatedVisibility(visible = isAppExpanded) {
                            InlineLaunchAppPanel(
                                selectedPackage = displayedApp.packageName,
                                suggestedApps = ScenarioPresetsCatalog.generalSuggestedApps,
                                installedAppsCount = installedApps.size,
                                installedPackageMap = cardInstalledPackageMap,
                                onSelectApp = { pkg, label ->
                                    draftAppStep = ActionStep.LaunchApp(packageName = pkg, appLabel = label)
                                },
                                onOpenFullList = { showCardAppsPicker = true },
                                onCancel = {
                                    draftAppStep = appBeforeEdit
                                    expandedAppIndex = null
                                },
                                onDone = {
                                    val committed = draftAppStep ?: step
                                    onUpdateStepAt(idx, committed)
                                    expandedAppIndex = null
                                }
                            )
                        }
                    }
                } else if (step is ActionStep.StartTimer) {
                    val displayedTimer = if (timerPickerExpanded) {
                        val parsed = draftTimerMinutes.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440) ?: step.minutes
                        ActionStep.StartTimer(parsed, draftTimerLabel.trim())
                    } else step
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                width = if (timerPickerExpanded) 1.2.dp else 0.8.dp,
                                color = if (timerPickerExpanded) LiquidColors.AccentAmber.copy(alpha = 0.65f)
                                else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                enabled = !timerPickerExpanded,
                                onClick = {},
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    timerBeforeEdit = step
                                    draftTimerMinutes = step.minutes.toString()
                                    draftTimerLabel = step.label
                                    timerPickerExpanded = true
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!timerPickerExpanded) {
                                    Text(
                                        text = tr("Удерживайте для настройки таймера", "Hold to edit timer"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted.copy(alpha = 0.78f),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            LiquidGlassBadge(
                                text = displayedTimer.localizedSubtitle(lang),
                                color = LiquidColors.AccentAmber
                            )
                        }
                        AnimatedVisibility(visible = timerPickerExpanded) {
                            InlineTimerPanel(
                                minutesText = draftTimerMinutes,
                                labelText = draftTimerLabel,
                                onMinutesChange = { draftTimerMinutes = it },
                                onLabelChange = { draftTimerLabel = it },
                                onCancel = {
                                    draftTimerMinutes = timerBeforeEdit.minutes.toString()
                                    draftTimerLabel = timerBeforeEdit.label
                                    timerPickerExpanded = false
                                },
                                onDone = {
                                    val parsed = draftTimerMinutes.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440)
                                    if (parsed != null) {
                                        onUpdateStepAt(idx, ActionStep.StartTimer(parsed, draftTimerLabel.trim()))
                                        timerPickerExpanded = false
                                    }
                                }
                            )
                        }
                    }
                } else if (isForegroundApp || isBackgroundApp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(
                                0.8.dp,
                                if (isForegroundApp) LiquidColors.AccentEmerald.copy(alpha = 0.45f)
                                else LiquidColors.BorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. ${step.localizedTitle(lang)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(6.dp))
                            LiquidGlassBadge(
                                text = if (isForegroundApp) tr("На экране", "On screen") else tr("Фон", "Bg"),
                                color = if (isForegroundApp) LiquidColors.AccentEmerald else LiquidColors.TextMuted
                            )
                        }
                        Text(
                            text = step.localizedSubtitle(lang),
                            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}. ${step.localizedTitle(lang)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = step.localizedSubtitle(lang),
                            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Primary reusable actions: Write to any NFC tag + Run test
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("На метку", "Write Tag"),
                icon = Icons.Rounded.Nfc,
                accentColor = LiquidColors.AccentCyan,
                onClick = onWriteToTag,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Тест", "Run"),
                icon = Icons.Rounded.PlayArrow,
                accentColor = LiquidColors.AccentEmerald,
                onClick = onRunTest,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr("Запусков: ${scenario.runCount}", "Runs: ${scenario.runCount}") +
                    if (scenario.pinnedToWidget) tr(" • В виджете", " • Widget") else "",
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = tr("Изменить", "Edit"),
                        tint = LiquidColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = tr("Удалить", "Delete"),
                        tint = LiquidColors.AccentCrimson,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }

    if (showCardAppsPicker) {
        FullAppsPickerDialog(
            allCount = installedApps.size,
            userCount = cardUserAppsCount,
            systemCount = cardSystemAppsCount,
            activeFilter = cardAppPickerFilter,
            onSelectFilter = { cardAppPickerFilter = it },
            apps = cardFilteredApps,
            selectedPackage = draftAppStep?.packageName.orEmpty(),
            searchQuery = cardAppPickerQuery,
            onSearchChange = { cardAppPickerQuery = it },
            onSelect = { pkg ->
                val resolvedLabel = cardInstalledPackageMap[pkg]?.label.orEmpty()
                draftAppStep = ActionStep.LaunchApp(packageName = pkg, appLabel = resolvedLabel)
                showCardAppsPicker = false
            },
            onDismiss = { showCardAppsPicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineVolumeSliderPanel(
    volumePercent: Int,
    onVolumeChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Slider(
            value = volumePercent.toFloat(),
            onValueChange = { onVolumeChange(it.roundToInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(
                thumbColor = LiquidColors.AccentCyan,
                activeTrackColor = LiquidColors.AccentCyan,
                inactiveTrackColor = LiquidColors.BorderSubtle
            )
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(25, 50, 75, 85, 100).forEach { presetPct ->
                LiquidGlassChip(
                    label = "$presetPct%",
                    selected = volumePercent == presetPct,
                    accentColor = LiquidColors.AccentCyan,
                    onClick = { onVolumeChange(presetPct) }
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Отмена", "Cancel"),
                icon = Icons.Rounded.Close,
                accentColor = LiquidColors.AccentCrimson,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineTimerPanel(
    minutesText: String,
    labelText: String,
    onMinutesChange: (String) -> Unit,
    onLabelChange: (String) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val parsedMinutes = minutesText.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(10, 15, 25, 45, 60).forEach { mins ->
                LiquidGlassChip(
                    label = "$mins " + tr("мин", "min"),
                    selected = minutesText == mins.toString(),
                    accentColor = LiquidColors.AccentAmber,
                    onClick = { onMinutesChange(mins.toString()) }
                )
            }
        }
        LiquidGlassTextField(
            value = minutesText,
            onValueChange = { raw -> onMinutesChange(raw.filter { it.isDigit() }.take(4)) },
            label = tr("Длительность (минуты)", "Duration (minutes)"),
            placeholder = "45",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        LiquidGlassTextField(
            value = labelText,
            onValueChange = onLabelChange,
            label = tr("Подпись таймера", "Timer Label"),
            placeholder = tr("Например: Стирка / Духовка", "e.g. Laundry / Focus")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                enabled = parsedMinutes != null,
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Отмена", "Cancel"),
                icon = Icons.Rounded.Close,
                accentColor = LiquidColors.AccentCrimson,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AlreadyInScenarioHint(
    text: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LiquidColors.CardBase)
            .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = LiquidColors.AccentEmerald,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = LiquidColors.TextSecondary
        )
    }
}

@Composable
private fun ringerAccentColor(mode: RingerTarget): Color = when (mode) {
    RingerTarget.NORMAL -> LiquidColors.AccentEmerald
    RingerTarget.VIBRATE -> LiquidColors.AccentCyan
    RingerTarget.SILENT -> LiquidColors.AccentAmber
}

@Composable
private fun RingerModeTilesRow(
    selectedMode: RingerTarget,
    onSelect: (RingerTarget) -> Unit
) {
    val lang = LocalAppLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RingerTarget.entries.forEach { target ->
            val isSelected = selectedMode == target
            val (icon, shortLabel, accent) = when (target) {
                RingerTarget.NORMAL -> Triple(
                    Icons.Rounded.NotificationsActive,
                    tr("Обычный", "Normal"),
                    LiquidColors.AccentEmerald
                )
                RingerTarget.VIBRATE -> Triple(
                    Icons.Rounded.Vibration,
                    tr("Вибрация", "Vibrate"),
                    LiquidColors.AccentCyan
                )
                RingerTarget.SILENT -> Triple(
                    Icons.Rounded.NotificationsOff,
                    tr("Без звука", "Silent"),
                    LiquidColors.AccentAmber
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isSelected) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                        else LiquidColors.CardBase
                    )
                    .border(
                        width = if (isSelected) 1.4.dp else 0.9.dp,
                        color = if (isSelected) accent else LiquidColors.BorderSubtle,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(target) }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = target.localizedName(lang),
                    tint = if (isSelected) accent else LiquidColors.TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InlineRingerModePanel(
    selectedMode: RingerTarget,
    onSelectMode: (RingerTarget) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RingerModeTilesRow(
            selectedMode = selectedMode,
            onSelect = onSelectMode
        )
        if (selectedMode == RingerTarget.SILENT) {
            Text(
                text = tr(
                    "Для режима «Без звука» Android запросит стандартный доступ «Не беспокоить».",
                    "Silent mode requires standard Do Not Disturb access on Android."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Отмена", "Cancel"),
                icon = Icons.Rounded.Close,
                accentColor = LiquidColors.AccentCrimson,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ToggleModeTilesRow(
    selectedEnable: Boolean,
    icon: ImageVector,
    onAccent: Color,
    onSelect: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            Triple(true, tr("Включить", "Turn on"), onAccent),
            Triple(false, tr("Выключить", "Turn off"), LiquidColors.AccentAmber)
        ).forEach { (targetEnable, label, accent) ->
            val isSelected = selectedEnable == targetEnable
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (isSelected) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                        else LiquidColors.CardBase
                    )
                    .border(
                        width = if (isSelected) 1.4.dp else 0.9.dp,
                        color = if (isSelected) accent else LiquidColors.BorderSubtle,
                        shape = RoundedCornerShape(13.dp)
                    )
                    .clickable { onSelect(targetEnable) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) accent else LiquidColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun InlineToggleModePanel(
    selectedEnable: Boolean,
    icon: ImageVector,
    onAccent: Color,
    onSelect: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ToggleModeTilesRow(
            selectedEnable = selectedEnable,
            icon = icon,
            onAccent = onAccent,
            onSelect = onSelect
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Отмена", "Cancel"),
                icon = Icons.Rounded.Close,
                accentColor = LiquidColors.AccentCrimson,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineYandexStepPanel(
    draftStep: ActionStep,
    yandexState: YandexSmartHomeState,
    onRefreshYandexHome: () -> Unit,
    onOpenConnect: () -> Unit,
    onChangeStep: (ActionStep) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val controllableDevices = remember(yandexState.devices) {
        yandexState.devices.filter { it.isDirectControllable }
    }
    val scenarioOnlyDevices = remember(yandexState.devices) {
        yandexState.devices.filterNot { it.isDirectControllable }
    }
    var modeIsScenario by remember(draftStep is ActionStep.YandexScenarioRun) {
        mutableStateOf(draftStep is ActionStep.YandexScenarioRun)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!yandexState.isConnected) {
            Text(
                text = tr(
                    "Подключите умные устройства, чтобы выбирать ваши сценарии и технику.",
                    "Connect smart devices to pick your scenarios and devices."
                ),
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextSecondary
            )
            LiquidGlassSecondaryButton(
                text = tr("Подключить умные устройства", "Connect Smart Devices"),
                icon = Icons.Rounded.Lightbulb,
                accentColor = LiquidColors.AccentViolet,
                onClick = onOpenConnect,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple(
                        true,
                        tr("Сценарий (${yandexState.scenarios.size})", "Scenario (${yandexState.scenarios.size})"),
                        LiquidColors.AccentViolet
                    ),
                    Triple(
                        false,
                        tr("Устройства (${yandexState.devices.size})", "Devices (${yandexState.devices.size})"),
                        LiquidColors.AccentCyan
                    )
                ).forEach { (isScn, title, accent) ->
                    val selected = modeIsScenario == isScn
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                if (selected) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                                else LiquidColors.CardBase
                            )
                            .border(
                                width = if (selected) 1.3.dp else 0.9.dp,
                                color = if (selected) accent else LiquidColors.BorderSubtle,
                                shape = RoundedCornerShape(11.dp)
                            )
                            .clickable {
                                modeIsScenario = isScn
                                if (isScn) {
                                    if (draftStep !is ActionStep.YandexScenarioRun) {
                                        yandexState.scenarios.firstOrNull()?.let { scn ->
                                            onChangeStep(ActionStep.YandexScenarioRun(scn.id, scn.name))
                                        }
                                    }
                                } else {
                                    if (draftStep !is ActionStep.YandexDeviceControl) {
                                        controllableDevices.firstOrNull()?.let { dev ->
                                            onChangeStep(
                                                ActionStep.YandexDeviceControl(
                                                    deviceId = dev.id,
                                                    deviceName = dev.name,
                                                    command = YandexDeviceCommand.TOGGLE
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshYandexHome,
                    enabled = !yandexState.isSyncing,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = tr("Обновить дом", "Refresh home"),
                        tint = LiquidColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (modeIsScenario) {
                if (yandexState.scenarios.isEmpty()) {
                    Text(
                        text = tr(
                            "Сценариев не найдено. Создайте сценарий в вашем приложении для техники и нажмите ↻.",
                            "No scenarios found. Create one in your device app and tap ↻."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.TextMuted
                    )
                } else {
                    val selectedScnId = (draftStep as? ActionStep.YandexScenarioRun)?.scenarioId
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        yandexState.scenarios.forEach { scn ->
                            LiquidGlassChip(
                                label = scn.name,
                                selected = selectedScnId == scn.id,
                                accentColor = LiquidColors.AccentViolet,
                                onClick = {
                                    onChangeStep(
                                        ActionStep.YandexScenarioRun(
                                            scenarioId = scn.id,
                                            scenarioName = scn.name
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            } else {
                if (controllableDevices.isEmpty()) {
                    if (scenarioOnlyDevices.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            scenarioOnlyDevices.forEach { dev ->
                                val base = if (dev.roomName.isNotBlank()) "${dev.name} · ${dev.roomName}" else dev.name
                                LiquidGlassChip(
                                    label = "$base · ${tr(lang, "через сценарий", "via scenario")}",
                                    selected = false,
                                    accentColor = LiquidColors.AccentViolet,
                                    onClick = {
                                        modeIsScenario = true
                                        if (draftStep !is ActionStep.YandexScenarioRun) {
                                            yandexState.scenarios.firstOrNull()?.let { scn ->
                                                onChangeStep(ActionStep.YandexScenarioRun(scn.id, scn.name))
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        Text(
                            text = tr(
                                "Колонки управляются через «Сценарий» — тапните на чип или переключите вкладку.",
                                "Speakers run via Scenario — tap the chip or switch tab."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    } else {
                        Text(
                            text = tr(
                                "Устройств не найдено. Проверьте ваше приложение для техники и нажмите ↻.",
                                "No devices found. Check your device app and tap ↻."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    }
                } else {
                    val currentDevStep = draftStep as? ActionStep.YandexDeviceControl
                    val activeDevId = currentDevStep?.deviceId ?: controllableDevices.first().id
                    val activeCmd = currentDevStep?.command ?: YandexDeviceCommand.TOGGLE
                    val activeBrightness = currentDevStep?.brightnessPercent

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        controllableDevices.forEach { dev ->
                            val label = if (dev.roomName.isNotBlank()) "${dev.name} · ${dev.roomName}" else dev.name
                            LiquidGlassChip(
                                label = label,
                                selected = activeDevId == dev.id,
                                accentColor = LiquidColors.AccentCyan,
                                onClick = {
                                    onChangeStep(
                                        ActionStep.YandexDeviceControl(
                                            deviceId = dev.id,
                                            deviceName = dev.name,
                                            command = activeCmd,
                                            brightnessPercent = if (activeCmd == YandexDeviceCommand.ON && dev.supportsBrightness) {
                                                activeBrightness
                                            } else null
                                        )
                                    )
                                }
                            )
                        }
                    }

                    val chosenDevice = controllableDevices.firstOrNull { it.id == activeDevId }
                    if (chosenDevice != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple(YandexDeviceCommand.TOGGLE, LiquidColors.AccentCyan, tr("Переключить", "Toggle")),
                                Triple(YandexDeviceCommand.ON, LiquidColors.AccentEmerald, tr("Включить", "Turn on")),
                                Triple(YandexDeviceCommand.OFF, LiquidColors.AccentAmber, tr("Выключить", "Turn off"))
                            ).forEach { (cmd, accent, label) ->
                                val sel = activeCmd == cmd
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(
                                            if (sel) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                                            else LiquidColors.CardBase
                                        )
                                        .border(
                                            width = if (sel) 1.3.dp else 0.9.dp,
                                            color = if (sel) accent else LiquidColors.BorderSubtle,
                                            shape = RoundedCornerShape(11.dp)
                                        )
                                        .clickable {
                                            onChangeStep(
                                                ActionStep.YandexDeviceControl(
                                                    deviceId = chosenDevice.id,
                                                    deviceName = chosenDevice.name,
                                                    command = cmd,
                                                    brightnessPercent = if (cmd == YandexDeviceCommand.ON && chosenDevice.supportsBrightness) {
                                                        activeBrightness
                                                    } else null
                                                )
                                            )
                                        }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (sel) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (chosenDevice.supportsBrightness && activeCmd == YandexDeviceCommand.ON) {
                            LiquidGlassSwitchRow(
                                title = tr("Задать яркость", "Set brightness"),
                                subtitle = activeBrightness?.let { "$it%" }
                                    ?: tr("Текущая яркость", "Keep brightness"),
                                checked = activeBrightness != null,
                                onCheckedChange = { enabled ->
                                    onChangeStep(
                                        ActionStep.YandexDeviceControl(
                                            deviceId = chosenDevice.id,
                                            deviceName = chosenDevice.name,
                                            command = YandexDeviceCommand.ON,
                                            brightnessPercent = if (enabled) (activeBrightness ?: 80) else null
                                        )
                                    )
                                }
                            )
                            if (activeBrightness != null) {
                                Slider(
                                    value = activeBrightness.toFloat(),
                                    onValueChange = { value ->
                                        onChangeStep(
                                            ActionStep.YandexDeviceControl(
                                                deviceId = chosenDevice.id,
                                                deviceName = chosenDevice.name,
                                                command = YandexDeviceCommand.ON,
                                                brightnessPercent = value.roundToInt().coerceIn(5, 100)
                                            )
                                        )
                                    },
                                    valueRange = 5f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = LiquidColors.AccentAmber,
                                        activeTrackColor = LiquidColors.AccentAmber,
                                        inactiveTrackColor = LiquidColors.BorderSubtle
                                    )
                                )
                            }
                        }
                    }

                    if (scenarioOnlyDevices.isNotEmpty()) {
                        Text(
                            text = tr(
                                "Через сценарии: ${scenarioOnlyDevices.joinToString(", ") { it.name }}",
                                "Via scenarios: ${scenarioOnlyDevices.joinToString(", ") { it.name }}"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Отмена", "Cancel"),
                icon = Icons.Rounded.Close,
                accentColor = LiquidColors.AccentCrimson,
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private enum class ActionTemplate(val labelRu: String, val labelEn: String) {
    SOUND_PROFILE("Профиль звука", "Sound Profile"),
    MEDIA_VOLUME("Громкость медиа", "Media Volume"),
    MEDIA_PLAYBACK("Музыка: Play", "Music: Play"),
    BLUETOOTH("Bluetooth", "Bluetooth"),
    WIFI("Wi-Fi", "Wi-Fi"),
    LAUNCH_APP("Приложение", "Launch App"),
    TIMER("Таймер", "Timer"),
    YANDEX_HOME("Умные устройства", "Smart Devices"),
    HOME_ASSISTANT("Home Assistant", "Home Assistant"),
    WAKE_ON_LAN("Wake-on-LAN", "Wake-on-LAN"),
    OPEN_URL("Открыть URL", "Open URL");

    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else labelRu
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ScenarioEditorDialog(
    editingScenario: AutomationScenario?,
    existingScenarioNames: List<String>,
    initialUid: String?,
    initialPreset: ScenarioPreset?,
    presets: List<ScenarioPreset>,
    installedApps: List<InstalledAppItem>,
    pairedBluetoothDevices: List<PairedBluetoothDevice>,
    hasBluetoothPermission: Boolean,
    onRefreshBluetoothDevices: () -> Unit,
    yandexSmartHome: YandexSmartHomeRepository,
    onRefreshYandexHome: () -> Unit,
    liveScannedTags: SharedFlow<ScannedTagInfo>,
    onSetLiveCapture: (Boolean) -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onWriteDraftToTag: (String, List<ActionStep>) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, TriggerType, String, List<ActionStep>, Boolean) -> Unit
) {
    val lang = LocalAppLanguage.current
    val haptic = LocalHapticFeedback.current
    val byteUnit = tr("Б", "B")
    val isEditing = editingScenario != null

    var currentPreset by remember { mutableStateOf(initialPreset) }
    var name by remember {
        mutableStateOf(
            when {
                editingScenario != null -> editingScenario.name
                initialPreset != null -> ScenarioHelpers.uniqueScenarioName(
                    initialPreset.localizedTitle(lang),
                    existingScenarioNames
                )
                initialUid != null -> ScenarioHelpers.uniqueScenarioName(
                    tr(lang, "Метка ${initialUid.take(8)}", "Tag ${initialUid.take(8)}"),
                    existingScenarioNames
                )
                else -> ""
            }
        )
    }
    var triggerType by remember {
        mutableStateOf(editingScenario?.triggerType ?: TriggerType.UID_MATCH)
    }
    val boundUids = remember {
        mutableStateListOf<String>().apply {
            val src = when {
                editingScenario != null && editingScenario.triggerType == TriggerType.UID_MATCH ->
                    ScenarioHelpers.parseTriggerUids(editingScenario.triggerValue)
                !initialUid.isNullOrBlank() -> ScenarioHelpers.parseTriggerUids(initialUid)
                else -> emptyList()
            }
            addAll(src)
        }
    }
    var triggerValueInput by remember {
        mutableStateOf(
            when {
                editingScenario != null && editingScenario.triggerType != TriggerType.UID_MATCH ->
                    editingScenario.triggerValue
                else -> ""
            }
        )
    }
    var showTriggerSection by remember {
        mutableStateOf(!initialUid.isNullOrBlank() || !editingScenario?.triggerValue.isNullOrBlank())
    }
    var pinToWidget by remember { mutableStateOf(editingScenario?.pinnedToWidget ?: false) }
    var capturedTag by remember { mutableStateOf<ScannedTagInfo?>(null) }
    var captureStatusNote by remember { mutableStateOf<String?>(null) }

    val addedSteps = remember {
        mutableStateListOf<ActionStep>().apply {
            val initial = when {
                editingScenario != null -> editingScenario.actions
                initialPreset != null -> initialPreset.defaultSteps
                else -> emptyList()
            }
            addAll(ScenarioHelpers.deduplicateSteps(initial))
        }
    }
    var volumeSliderExpanded by remember { mutableStateOf(false) }
    var inlineVolumeBeforeEdit by remember { mutableStateOf(85) }
    var inlineDraftVolume by remember { mutableFloatStateOf(85f) }
    var ringerPickerExpanded by remember { mutableStateOf(false) }
    var inlineRingerBeforeEdit by remember { mutableStateOf(RingerTarget.NORMAL) }
    var inlineDraftRinger by remember { mutableStateOf(RingerTarget.NORMAL) }
    var wifiPickerExpanded by remember { mutableStateOf(false) }
    var inlineWifiBeforeEdit by remember { mutableStateOf(true) }
    var inlineDraftWifi by remember { mutableStateOf(true) }
    var btPickerExpanded by remember { mutableStateOf(false) }
    var inlineBtBeforeEdit by remember { mutableStateOf(ActionStep.BluetoothToggle(true)) }
    var inlineDraftBt by remember { mutableStateOf(ActionStep.BluetoothToggle(true)) }
    var inlineBtPairedMode by remember { mutableStateOf(false) }
    var timerPickerExpanded by remember { mutableStateOf(false) }
    var inlineTimerBeforeEdit by remember { mutableStateOf(ActionStep.StartTimer(45, "")) }
    var inlineDraftTimerMinutes by remember { mutableStateOf("45") }
    var inlineDraftTimerLabel by remember { mutableStateOf("") }
    var expandedYandexIndex by remember { mutableStateOf<Int?>(null) }
    var inlineYandexBeforeEdit by remember { mutableStateOf<ActionStep?>(null) }
    var inlineDraftYandexStep by remember { mutableStateOf<ActionStep?>(null) }
    var expandedAppIndex by remember { mutableStateOf<Int?>(null) }
    var inlineAppBeforeEdit by remember { mutableStateOf<ActionStep.LaunchApp?>(null) }
    var inlineDraftApp by remember { mutableStateOf<ActionStep.LaunchApp?>(null) }
    var appsPickerForInlineStep by remember { mutableStateOf(false) }
    var draggingStepIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val stepHeightsPx = remember { mutableStateMapOf<Int, Int>() }

    val isPresetModified = currentPreset != null && addedSteps.toList() != currentPreset!!.defaultSteps
    val autoDescription = remember(addedSteps.toList(), lang) {
        ScenarioHelpers.summarizeActions(addedSteps.toList(), lang)
    }
    val draftTagEstimate = remember(name, addedSteps.toList()) {
        if (addedSteps.isEmpty()) null
        else NdefPayloadBuilder.estimateBytes(
            NdefPayloadBuilder.draftForScenario(name = name, actions = addedSteps.toList())
        )
    }

    var selectedTemplate by remember {
        mutableStateOf(
            when (initialPreset?.kind) {
                ScenarioPresetKind.CAR_MODE -> ActionTemplate.LAUNCH_APP
                ScenarioPresetKind.HOME_MODE -> ActionTemplate.YANDEX_HOME
                ScenarioPresetKind.YANDEX_HOME -> ActionTemplate.YANDEX_HOME
                ScenarioPresetKind.DESK_PC -> ActionTemplate.WAKE_ON_LAN
                ScenarioPresetKind.NIGHT_SLEEP -> ActionTemplate.WIFI
                ScenarioPresetKind.LAUNDRY_TIMER -> ActionTemplate.SOUND_PROFILE
                null -> ActionTemplate.SOUND_PROFILE
            }
        )
    }
    val templateRowState = rememberLazyListState()
    LaunchedEffect(selectedTemplate) {
        val targetIdx = ActionTemplate.entries.indexOf(selectedTemplate)
        if (targetIdx >= 0) {
            templateRowState.animateScrollToItem(targetIdx)
        }
    }

    // Action editor inputs
    var ringerTarget by remember {
        mutableStateOf(
            addedSteps.filterIsInstance<ActionStep.SetRingerMode>().firstOrNull()?.mode ?: RingerTarget.NORMAL
        )
    }
    var mediaVolumePercent by remember {
        mutableFloatStateOf(
            addedSteps.filterIsInstance<ActionStep.SetMediaVolume>().firstOrNull()?.percent?.toFloat() ?: 85f
        )
    }
    val initialBtStep = addedSteps.filterIsInstance<ActionStep.BluetoothToggle>().firstOrNull()
    var bluetoothEnable by remember { mutableStateOf(initialBtStep?.enable ?: true) }
    var bluetoothDeviceMac by remember { mutableStateOf(initialBtStep?.deviceMac.orEmpty()) }
    var bluetoothDeviceName by remember { mutableStateOf(initialBtStep?.deviceName.orEmpty()) }
    var bluetoothPairedMode by remember { mutableStateOf(initialBtStep?.hasTargetDevice == true) }
    var wifiEnable by remember {
        mutableStateOf(
            addedSteps.filterIsInstance<ActionStep.WifiToggle>().firstOrNull()?.enable ?: true
        )
    }
    var timerMinutes by remember {
        mutableStateOf(
            addedSteps.filterIsInstance<ActionStep.StartTimer>().firstOrNull()?.minutes?.toString() ?: "45"
        )
    }
    var timerLabel by remember {
        mutableStateOf(
            addedSteps.filterIsInstance<ActionStep.StartTimer>().firstOrNull()?.label ?: tr(lang, "Стирка", "Laundry")
        )
    }
    var haUrl by remember { mutableStateOf("http://homeassistant.local:8123") }
    var haWebhook by remember { mutableStateOf("tagforge_desk_toggle") }
    var wolMac by remember { mutableStateOf("AA:BB:CC:DD:EE:FF") }
    var wolBroadcast by remember { mutableStateOf("255.255.255.255") }
    var urlInput by remember { mutableStateOf("https://") }

    // Yandex Smart Home («Дом с Алисой») action editor state
    val yandexState by yandexSmartHome.state.collectAsStateWithLifecycle()
    var showYandexConnectDialog by remember { mutableStateOf(false) }
    var yandexSubModeIsScenario by remember { mutableStateOf(true) }
    var selectedYandexScenarioId by remember { mutableStateOf("") }
    var selectedYandexDeviceId by remember { mutableStateOf("") }
    var yandexDeviceCommand by remember { mutableStateOf(YandexDeviceCommand.TOGGLE) }
    var yandexSetBrightness by remember { mutableStateOf(false) }
    var yandexBrightnessPercent by remember { mutableFloatStateOf(80f) }

    val controllableYandexDevices = remember(yandexState.devices) {
        yandexState.devices.filter { it.isDirectControllable }
    }
    val scenarioOnlyYandexDevices = remember(yandexState.devices) {
        yandexState.devices.filterNot { it.isDirectControllable }
    }

    LaunchedEffect(yandexState.scenarios, controllableYandexDevices) {
        if (selectedYandexScenarioId.isBlank() || yandexState.scenarios.none { it.id == selectedYandexScenarioId }) {
            selectedYandexScenarioId = yandexState.scenarios.firstOrNull()?.id.orEmpty()
        }
        if (selectedYandexDeviceId.isBlank() || controllableYandexDevices.none { it.id == selectedYandexDeviceId }) {
            selectedYandexDeviceId = controllableYandexDevices.firstOrNull()?.id.orEmpty()
        }
    }

    // Installed apps picker state
    var showAppsPicker by remember { mutableStateOf(false) }
    var appPickerFilter by remember { mutableStateOf(AppListFilter.ALL) }
    var appPickerQuery by remember { mutableStateOf("") }

    val installedPackageMap = remember(installedApps) {
        installedApps.associateBy { it.packageName }
    }
    val userAppsCount = remember(installedApps) { installedApps.count { !it.isSystemApp } }
    val systemAppsCount = remember(installedApps) { installedApps.count { it.isSystemApp } }
    val filteredPickerApps = remember(installedApps, appPickerFilter, appPickerQuery) {
        val byCategory = when (appPickerFilter) {
            AppListFilter.ALL -> installedApps
            AppListFilter.USER -> installedApps.filter { !it.isSystemApp }
            AppListFilter.SYSTEM -> installedApps.filter { it.isSystemApp }
        }
        val q = appPickerQuery.trim().lowercase()
        if (q.isEmpty()) byCategory
        else byCategory.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    val suggestedApps = remember(currentPreset) {
        currentPreset?.suggestedApps?.takeIf { it.isNotEmpty() }
            ?: ScenarioPresetsCatalog.generalSuggestedApps
    }

    val currentTriggerType by rememberUpdatedState(triggerType)
    val currentLang by rememberUpdatedState(lang)

    fun applyPreset(preset: ScenarioPreset) {
        currentPreset = preset
        if (!isEditing) {
            name = ScenarioHelpers.uniqueScenarioName(preset.localizedTitle(lang), existingScenarioNames)
        }
        addedSteps.clear()
        addedSteps.addAll(ScenarioHelpers.deduplicateSteps(preset.defaultSteps))
        volumeSliderExpanded = false
        ringerPickerExpanded = false
        wifiPickerExpanded = false
        btPickerExpanded = false
        timerPickerExpanded = false
        expandedYandexIndex = null
        expandedAppIndex = null
        draggingStepIndex = null
        dragOffsetY = 0f
        preset.defaultSteps.filterIsInstance<ActionStep.SetMediaVolume>().firstOrNull()?.let {
            mediaVolumePercent = it.percent.toFloat()
        }
        preset.defaultSteps.filterIsInstance<ActionStep.SetRingerMode>().firstOrNull()?.let {
            ringerTarget = it.mode
        }
        preset.defaultSteps.filterIsInstance<ActionStep.WifiToggle>().firstOrNull()?.let {
            wifiEnable = it.enable
        }
        preset.defaultSteps.filterIsInstance<ActionStep.BluetoothToggle>().firstOrNull()?.let {
            bluetoothEnable = it.enable
            bluetoothDeviceMac = it.deviceMac
            bluetoothDeviceName = it.deviceName
            bluetoothPairedMode = it.hasTargetDevice
        }
        preset.defaultSteps.filterIsInstance<ActionStep.StartTimer>().firstOrNull()?.let {
            timerMinutes = it.minutes.toString()
            timerLabel = it.label
        }
        selectedTemplate = when (preset.kind) {
            ScenarioPresetKind.CAR_MODE -> ActionTemplate.LAUNCH_APP
            ScenarioPresetKind.HOME_MODE -> ActionTemplate.YANDEX_HOME
            ScenarioPresetKind.YANDEX_HOME -> ActionTemplate.YANDEX_HOME
            ScenarioPresetKind.DESK_PC -> ActionTemplate.WAKE_ON_LAN
            ScenarioPresetKind.NIGHT_SLEEP -> ActionTemplate.WIFI
            ScenarioPresetKind.LAUNDRY_TIMER -> ActionTemplate.SOUND_PROFILE
        }
        if (preset.defaultSteps.any { it is ActionStep.BluetoothToggle }) {
            onRequestBluetoothPermission()
        }
    }

    // Keep live capture mode active while this dialog is open so tapping a physical NFC tag
    // appends its UID without accidentally firing existing scenarios.
    DisposableEffect(Unit) {
        onSetLiveCapture(true)
        onDispose {
            onSetLiveCapture(false)
        }
    }

    LaunchedEffect(liveScannedTags) {
        liveScannedTags.collect { tag ->
            capturedTag = tag
            showTriggerSection = true
            when (currentTriggerType) {
                TriggerType.UID_MATCH -> {
                    val uid = tag.uid.uidHex
                    if (uid !in boundUids) {
                        boundUids += uid
                    }
                    if (name.isBlank()) {
                        name = ScenarioHelpers.uniqueScenarioName(
                            tr(currentLang, "Метка ${uid.take(8)}", "Tag ${uid.take(8)}"),
                            existingScenarioNames
                        )
                    }
                    captureStatusNote = null
                }
                TriggerType.NDEF_URI_PREFIX -> {
                    val uri = tag.records.firstOrNull { it.kind == "URI" }?.summary
                    if (!uri.isNullOrBlank()) {
                        triggerValueInput = uri
                        captureStatusNote = null
                    } else {
                        captureStatusNote = tr(
                            currentLang,
                            "На метке нет URL-записи — переключите на UID или введите префикс",
                            "No URL record on this tag — switch to UID or type a prefix"
                        )
                    }
                }
                TriggerType.NDEF_TEXT_CONTAINS -> {
                    val text = tag.records.firstOrNull { it.kind == "TEXT" }?.summary
                    if (!text.isNullOrBlank()) {
                        triggerValueInput = text
                        captureStatusNote = null
                    } else {
                        captureStatusNote = tr(
                            currentLang,
                            "На метке нет текстовой записи — переключите на UID или введите текст",
                            "No text record on this tag — switch to UID or type text"
                        )
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            cornerRadius = 28.dp,
            elevated = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEditing) tr("Редактировать сценарий", "Edit Scenario")
                        else tr("Новый сценарий", "New Scenario"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LiquidColors.TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                    }
                }

                // Quick preset chips (visible for new scenarios)
                if (!isEditing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("Быстрый пресет", "Quick Preset"),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextSecondary
                        )
                        if (isPresetModified) {
                            LiquidGlassBadge(tr("изменён", "edited"), LiquidColors.AccentAmber)
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val (icon, accent) = presetVisual(preset.kind)
                            LiquidGlassChip(
                                label = preset.localizedTitle(lang),
                                icon = icon,
                                selected = currentPreset?.kind == preset.kind,
                                accentColor = accent,
                                onClick = { applyPreset(preset) }
                            )
                        }
                    }
                }

                LiquidGlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = tr("Название сценария", "Scenario Name"),
                    placeholder = tr("Например: В машине / Дом", "e.g. Car Mode / Home"),
                    supportingText = autoDescription.takeIf { it.isNotBlank() }?.let {
                        tr("Состав: $it", "Summary: $it")
                    }
                )

                // Current scenario pipeline steps
                if (addedSteps.isNotEmpty()) {
                    val editorForegroundIdx = ScenarioHelpers.foregroundAppStepIndex(addedSteps)
                    val stepSpacingPx = with(LocalDensity.current) { 6.dp.toPx() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Шаги сценария (${addedSteps.size})", "Scenario Steps (${addedSteps.size})"),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextSecondary
                        )
                        if (addedSteps.size > 1) {
                            Text(
                                text = tr("⋮⋮ — порядок", "⋮⋮ — reorder"),
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextMuted
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        addedSteps.forEachIndexed { i, step ->
                            val isBeingDragged = draggingStepIndex == i
                            val latestIndex by rememberUpdatedState(i)
                            val isForegroundApp = editorForegroundIdx == i
                            val isBackgroundApp = editorForegroundIdx != null &&
                                i != editorForegroundIdx &&
                                ScenarioHelpers.isVisualLaunchStep(step)
                            val isVolumeStep = step is ActionStep.SetMediaVolume
                            val isRingerStep = step is ActionStep.SetRingerMode
                            val isWifiStep = step is ActionStep.WifiToggle
                            val isBtStep = step is ActionStep.BluetoothToggle
                            val isTimerStep = step is ActionStep.StartTimer
                            val isLaunchAppStep = step is ActionStep.LaunchApp
                            val isAppExpandedHere = isLaunchAppStep && expandedAppIndex == i
                            val displayedEditorApp = if (isAppExpandedHere && inlineDraftApp != null) {
                                inlineDraftApp!!
                            } else {
                                step as? ActionStep.LaunchApp
                            }
                            val isYandexStep = step is ActionStep.YandexScenarioRun || step is ActionStep.YandexDeviceControl
                            val isYandexExpandedHere = isYandexStep && expandedYandexIndex == i
                            val displayedEditorYandex = if (isYandexExpandedHere && inlineDraftYandexStep != null) {
                                inlineDraftYandexStep!!
                            } else step

                            val displayedEditorVolume = if (step is ActionStep.SetMediaVolume) {
                                if (volumeSliderExpanded) inlineDraftVolume.roundToInt() else step.percent
                            } else 0
                            val displayedEditorRinger = if (step is ActionStep.SetRingerMode) {
                                if (ringerPickerExpanded) inlineDraftRinger else step.mode
                            } else RingerTarget.NORMAL
                            val displayedEditorWifi = if (step is ActionStep.WifiToggle) {
                                if (wifiPickerExpanded) inlineDraftWifi else step.enable
                            } else true
                            val displayedEditorBt = if (step is ActionStep.BluetoothToggle) {
                                if (btPickerExpanded) inlineDraftBt else step
                            } else ActionStep.BluetoothToggle(true)
                            val displayedEditorTimer = if (step is ActionStep.StartTimer) {
                                if (timerPickerExpanded) {
                                    val parsed = inlineDraftTimerMinutes.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440) ?: step.minutes
                                    ActionStep.StartTimer(parsed, inlineDraftTimerLabel.trim())
                                } else step
                            } else null

                            val ringerAccent = ringerAccentColor(displayedEditorRinger)
                            val wifiAccent = if (displayedEditorWifi) LiquidColors.AccentEmerald else LiquidColors.AccentAmber
                            val btAccent = when {
                                displayedEditorBt.hasTargetDevice -> LiquidColors.AccentViolet
                                displayedEditorBt.enable -> LiquidColors.AccentCyan
                                else -> LiquidColors.AccentAmber
                            }
                            val yandexAccent = if (displayedEditorYandex is ActionStep.YandexScenarioRun) {
                                LiquidColors.AccentViolet
                            } else {
                                LiquidColors.AccentCyan
                            }

                            val isInlineOpenForThisRow = (isVolumeStep && volumeSliderExpanded) ||
                                (isRingerStep && ringerPickerExpanded) ||
                                (isWifiStep && wifiPickerExpanded) ||
                                (isBtStep && btPickerExpanded) ||
                                (isTimerStep && timerPickerExpanded) ||
                                isAppExpandedHere ||
                                isYandexExpandedHere

                            val activeHighlightAccent: Color? = when {
                                isBeingDragged -> LiquidColors.AccentViolet
                                isRingerStep && ringerPickerExpanded -> ringerAccent
                                isVolumeStep && volumeSliderExpanded -> LiquidColors.AccentCyan
                                isWifiStep && wifiPickerExpanded -> wifiAccent
                                isBtStep && btPickerExpanded -> btAccent
                                isTimerStep && timerPickerExpanded -> LiquidColors.AccentAmber
                                isAppExpandedHere -> if (isForegroundApp) LiquidColors.AccentEmerald else LiquidColors.AccentCyan
                                isYandexExpandedHere -> yandexAccent
                                else -> null
                            }

                            val stepBg = activeHighlightAccent?.copy(alpha = if (LiquidColors.IsLight) 0.13f else 0.18f)
                                ?: LiquidColors.SurfaceSubtle
                            val stepBorderWidth = if (activeHighlightAccent != null) 1.3.dp else 0.8.dp
                            val stepBorderColor = when {
                                activeHighlightAccent != null -> activeHighlightAccent.copy(alpha = 0.78f)
                                isForegroundApp -> LiquidColors.AccentEmerald.copy(alpha = 0.5f)
                                else -> LiquidColors.BorderSubtle
                            }

                            val contentLongPressModifier = Modifier
                                .let { base ->
                                    when {
                                        isVolumeStep -> base.combinedClickable(
                                            enabled = !volumeSliderExpanded && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineVolumeBeforeEdit = step.percent
                                                inlineDraftVolume = step.percent.toFloat()
                                                volumeSliderExpanded = true
                                            }
                                        )
                                        isRingerStep -> base.combinedClickable(
                                            enabled = !ringerPickerExpanded && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineRingerBeforeEdit = step.mode
                                                inlineDraftRinger = step.mode
                                                ringerPickerExpanded = true
                                            }
                                        )
                                        isWifiStep -> base.combinedClickable(
                                            enabled = !wifiPickerExpanded && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineWifiBeforeEdit = step.enable
                                                inlineDraftWifi = step.enable
                                                wifiPickerExpanded = true
                                            }
                                        )
                                        isBtStep -> base.combinedClickable(
                                            enabled = !btPickerExpanded && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineBtBeforeEdit = step
                                                inlineDraftBt = step
                                                inlineBtPairedMode = step.hasTargetDevice
                                                if (step.hasTargetDevice) {
                                                    onRefreshBluetoothDevices()
                                                }
                                                btPickerExpanded = true
                                            }
                                        )
                                        isTimerStep -> base.combinedClickable(
                                            enabled = !timerPickerExpanded && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineTimerBeforeEdit = step
                                                inlineDraftTimerMinutes = step.minutes.toString()
                                                inlineDraftTimerLabel = step.label
                                                timerPickerExpanded = true
                                            }
                                        )
                                        isLaunchAppStep -> base.combinedClickable(
                                            enabled = !isAppExpandedHere && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineAppBeforeEdit = step
                                                inlineDraftApp = step
                                                expandedAppIndex = i
                                            }
                                        )
                                        isYandexStep -> base.combinedClickable(
                                            enabled = !isYandexExpandedHere && draggingStepIndex == null,
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                inlineYandexBeforeEdit = step
                                                inlineDraftYandexStep = step
                                                expandedYandexIndex = i
                                            }
                                        )
                                        else -> base
                                    }
                                }

                            val stepModifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isBeingDragged) 10f else 0f)
                                .graphicsLayer {
                                    translationY = if (isBeingDragged) dragOffsetY else 0f
                                    scaleX = if (isBeingDragged) 1.02f else 1f
                                    scaleY = if (isBeingDragged) 1.02f else 1f
                                    shadowElevation = if (isBeingDragged) 16f else 0f
                                    shape = RoundedCornerShape(12.dp)
                                }
                                .onSizeChanged { stepHeightsPx[i] = it.height }
                                .clip(RoundedCornerShape(12.dp))
                                .background(stepBg)
                                .border(stepBorderWidth, stepBorderColor, RoundedCornerShape(12.dp))
                                .padding(
                                    start = if (addedSteps.size > 1 && !isInlineOpenForThisRow) 4.dp else 10.dp,
                                    end = if (isInlineOpenForThisRow) 10.dp else 6.dp,
                                    top = 7.dp,
                                    bottom = 7.dp
                                )

                            Column(modifier = stepModifier) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (addedSteps.size > 1 && !isInlineOpenForThisRow) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 30.dp, height = 40.dp)
                                                .pointerInput(Unit) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            volumeSliderExpanded = false
                                                            ringerPickerExpanded = false
                                                            wifiPickerExpanded = false
                                                            btPickerExpanded = false
                                                            timerPickerExpanded = false
                                                            expandedYandexIndex = null
                                                            expandedAppIndex = null
                                                            draggingStepIndex = latestIndex
                                                            dragOffsetY = 0f
                                                        },
                                                        onVerticalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            val cur = draggingStepIndex ?: return@detectVerticalDragGestures
                                                            dragOffsetY += dragAmount
                                                            if (dragOffsetY > 0f && cur < addedSteps.lastIndex) {
                                                                val nextH = (stepHeightsPx[cur + 1] ?: 140).toFloat()
                                                                if (dragOffsetY > nextH * 0.5f) {
                                                                    val reordered = ScenarioHelpers.moveStep(addedSteps.toList(), cur, cur + 1)
                                                                    addedSteps.clear()
                                                                    addedSteps.addAll(reordered)
                                                                    draggingStepIndex = cur + 1
                                                                    dragOffsetY -= (nextH + stepSpacingPx)
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            } else if (dragOffsetY < 0f && cur > 0) {
                                                                val prevH = (stepHeightsPx[cur - 1] ?: 140).toFloat()
                                                                if (dragOffsetY < -(prevH * 0.5f)) {
                                                                    val reordered = ScenarioHelpers.moveStep(addedSteps.toList(), cur, cur - 1)
                                                                    addedSteps.clear()
                                                                    addedSteps.addAll(reordered)
                                                                    draggingStepIndex = cur - 1
                                                                    dragOffsetY += (prevH + stepSpacingPx)
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            draggingStepIndex = null
                                                            dragOffsetY = 0f
                                                        },
                                                        onDragCancel = {
                                                            draggingStepIndex = null
                                                            dragOffsetY = 0f
                                                        }
                                                    )
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragIndicator,
                                                contentDescription = tr("Перетащить шаг", "Drag to reorder step"),
                                                tint = if (isBeingDragged) {
                                                    LiquidColors.AccentViolet
                                                } else {
                                                    LiquidColors.TextMuted.copy(alpha = 0.78f)
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(2.dp))
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(contentLongPressModifier),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            itemVerticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${i + 1}. ${(if (isYandexStep) displayedEditorYandex else step).localizedTitle(lang)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = LiquidColors.TextPrimary,
                                                fontWeight = if (activeHighlightAccent != null) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (isLaunchAppStep && displayedEditorApp != null) {
                                                LiquidGlassBadge(
                                                    displayedEditorApp.localizedSubtitle(lang),
                                                    if (isForegroundApp) LiquidColors.AccentEmerald else LiquidColors.AccentCyan
                                                )
                                                if (isForegroundApp) {
                                                    LiquidGlassBadge(tr("На экране", "On screen"), LiquidColors.AccentEmerald)
                                                } else if (isBackgroundApp) {
                                                    LiquidGlassBadge(tr("Фон", "Bg"), LiquidColors.TextMuted)
                                                }
                                            } else if (isForegroundApp) {
                                                LiquidGlassBadge(tr("На экране", "On screen"), LiquidColors.AccentEmerald)
                                            } else if (isBackgroundApp) {
                                                LiquidGlassBadge(tr("Фон", "Bg"), LiquidColors.TextMuted)
                                            } else if (isVolumeStep) {
                                                LiquidGlassBadge("$displayedEditorVolume%", LiquidColors.AccentCyan)
                                            } else if (isRingerStep) {
                                                LiquidGlassBadge(displayedEditorRinger.localizedName(lang), ringerAccent)
                                            } else if (isWifiStep) {
                                                LiquidGlassBadge(
                                                    if (displayedEditorWifi) tr("Включить", "Turn on") else tr("Выключить", "Turn off"),
                                                    wifiAccent
                                                )
                                            } else if (isBtStep) {
                                                LiquidGlassBadge(
                                                    when {
                                                        displayedEditorBt.hasTargetDevice ->
                                                            displayedEditorBt.deviceName.ifBlank { displayedEditorBt.deviceMac }
                                                        displayedEditorBt.enable -> tr("Включить", "Turn on")
                                                        else -> tr("Выключить", "Turn off")
                                                    },
                                                    btAccent
                                                )
                                            } else if (isTimerStep && displayedEditorTimer != null) {
                                                LiquidGlassBadge(
                                                    displayedEditorTimer.localizedSubtitle(lang),
                                                    LiquidColors.AccentAmber
                                                )
                                            } else if (isYandexStep) {
                                                LiquidGlassBadge(
                                                    displayedEditorYandex.localizedSubtitle(lang),
                                                    yandexAccent
                                                )
                                            }
                                        }
                                        Text(
                                            text = when {
                                                isVolumeStep && !volumeSliderExpanded ->
                                                    tr("Удерживайте для настройки громкости", "Hold to adjust volume")
                                                isVolumeStep -> "$displayedEditorVolume%"
                                                isRingerStep && !ringerPickerExpanded ->
                                                    tr("Удерживайте для смены профиля", "Hold to change profile")
                                                isRingerStep -> displayedEditorRinger.localizedName(lang)
                                                isWifiStep && !wifiPickerExpanded ->
                                                    tr("Удерживайте для смены Wi-Fi", "Hold to change Wi-Fi")
                                                isWifiStep -> if (displayedEditorWifi) tr("Проверить / включить", "Check / turn on") else tr("Проверить / выключить", "Check / turn off")
                                                isBtStep && !btPickerExpanded ->
                                                    tr("Удерживайте для смены Bluetooth", "Hold to change Bluetooth")
                                                isBtStep -> displayedEditorBt.localizedSubtitle(lang)
                                                isTimerStep && !timerPickerExpanded ->
                                                    tr("Удерживайте для настройки таймера", "Hold to edit timer")
                                                isTimerStep -> displayedEditorTimer?.localizedSubtitle(lang) ?: step.localizedSubtitle(lang)
                                                isLaunchAppStep && !isAppExpandedHere ->
                                                    tr("Удерживайте для выбора приложения", "Hold to choose app")
                                                isLaunchAppStep -> displayedEditorApp?.localizedSubtitle(lang) ?: step.localizedSubtitle(lang)
                                                isYandexStep && !isYandexExpandedHere ->
                                                    tr("Удерживайте для настройки устройства", "Hold to edit device")
                                                isYandexStep -> displayedEditorYandex.localizedSubtitle(lang)
                                                else -> step.localizedSubtitle(lang)
                                            },
                                            style = MonoCodeStyle.copy(
                                                fontSize = 11.sp,
                                                color = if (activeHighlightAccent != null && !isInlineOpenForThisRow && !isBeingDragged) {
                                                    activeHighlightAccent
                                                } else {
                                                    LiquidColors.TextMuted
                                                }
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isInlineOpenForThisRow) {
                                        IconButton(
                                            onClick = {
                                                if (isVolumeStep) volumeSliderExpanded = false
                                                if (isRingerStep) ringerPickerExpanded = false
                                                if (isWifiStep) wifiPickerExpanded = false
                                                if (isBtStep) btPickerExpanded = false
                                                if (isTimerStep) timerPickerExpanded = false
                                                expandedYandexIndex = null
                                                expandedAppIndex = null
                                                draggingStepIndex = null
                                                dragOffsetY = 0f
                                                addedSteps.removeAt(i)
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = tr("Убрать", "Remove"),
                                                tint = LiquidColors.TextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                if (step is ActionStep.SetMediaVolume) {
                                    AnimatedVisibility(visible = volumeSliderExpanded) {
                                        InlineVolumeSliderPanel(
                                            volumePercent = displayedEditorVolume,
                                            onVolumeChange = { pct ->
                                                inlineDraftVolume = pct.toFloat()
                                            },
                                            onCancel = {
                                                inlineDraftVolume = inlineVolumeBeforeEdit.toFloat()
                                                volumeSliderExpanded = false
                                            },
                                            onDone = {
                                                val committed = inlineDraftVolume.roundToInt()
                                                mediaVolumePercent = committed.toFloat()
                                                val updated = ScenarioHelpers.updateMediaVolume(addedSteps.toList(), committed)
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                volumeSliderExpanded = false
                                            }
                                        )
                                    }
                                }
                                if (step is ActionStep.SetRingerMode) {
                                    AnimatedVisibility(visible = ringerPickerExpanded) {
                                        InlineRingerModePanel(
                                            selectedMode = displayedEditorRinger,
                                            onSelectMode = { mode -> inlineDraftRinger = mode },
                                            onCancel = {
                                                inlineDraftRinger = inlineRingerBeforeEdit
                                                ringerPickerExpanded = false
                                            },
                                            onDone = {
                                                ringerTarget = inlineDraftRinger
                                                val updated = ScenarioHelpers.updateRingerMode(addedSteps.toList(), inlineDraftRinger)
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                ringerPickerExpanded = false
                                            }
                                        )
                                    }
                                }
                                if (step is ActionStep.WifiToggle) {
                                    AnimatedVisibility(visible = wifiPickerExpanded) {
                                        InlineToggleModePanel(
                                            selectedEnable = displayedEditorWifi,
                                            icon = Icons.Rounded.Wifi,
                                            onAccent = LiquidColors.AccentEmerald,
                                            onSelect = { en -> inlineDraftWifi = en },
                                            onCancel = {
                                                inlineDraftWifi = inlineWifiBeforeEdit
                                                wifiPickerExpanded = false
                                            },
                                            onDone = {
                                                wifiEnable = inlineDraftWifi
                                                val updated = ScenarioHelpers.updateWifiToggle(addedSteps.toList(), inlineDraftWifi)
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                wifiPickerExpanded = false
                                            }
                                        )
                                    }
                                }
                                if (step is ActionStep.BluetoothToggle) {
                                    AnimatedVisibility(visible = btPickerExpanded) {
                                        InlineBluetoothModePanel(
                                            selectedEnable = displayedEditorBt.enable,
                                            selectedDeviceMac = displayedEditorBt.deviceMac,
                                            selectedDeviceName = displayedEditorBt.deviceName,
                                            pairedModeActive = inlineBtPairedMode,
                                            pairedDevices = pairedBluetoothDevices,
                                            hasBluetoothPermission = hasBluetoothPermission,
                                            onRequestPermission = onRequestBluetoothPermission,
                                            onRefreshDevices = onRefreshBluetoothDevices,
                                            onSelectToggle = { en ->
                                                inlineBtPairedMode = false
                                                inlineDraftBt = ActionStep.BluetoothToggle(enable = en)
                                            },
                                            onOpenPairedMode = {
                                                inlineBtPairedMode = true
                                                if (!hasBluetoothPermission) {
                                                    onRequestBluetoothPermission()
                                                } else {
                                                    onRefreshBluetoothDevices()
                                                }
                                            },
                                            onSelectPairedDevice = { dev ->
                                                inlineBtPairedMode = true
                                                inlineDraftBt = ActionStep.BluetoothToggle(
                                                    enable = true,
                                                    deviceMac = dev.macAddress,
                                                    deviceName = dev.name
                                                )
                                            },
                                            onCancel = {
                                                inlineDraftBt = inlineBtBeforeEdit
                                                inlineBtPairedMode = inlineBtBeforeEdit.hasTargetDevice
                                                btPickerExpanded = false
                                            },
                                            onDone = {
                                                bluetoothEnable = inlineDraftBt.enable
                                                bluetoothDeviceMac = inlineDraftBt.deviceMac
                                                bluetoothDeviceName = inlineDraftBt.deviceName
                                                bluetoothPairedMode = inlineDraftBt.hasTargetDevice
                                                val updated = ScenarioHelpers.updateBluetoothToggle(
                                                    steps = addedSteps.toList(),
                                                    enable = inlineDraftBt.enable,
                                                    deviceMac = inlineDraftBt.deviceMac,
                                                    deviceName = inlineDraftBt.deviceName
                                                )
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                btPickerExpanded = false
                                            }
                                        )
                                    }
                                }
                                if (isYandexStep) {
                                    AnimatedVisibility(visible = isYandexExpandedHere) {
                                        InlineYandexStepPanel(
                                            draftStep = displayedEditorYandex,
                                            yandexState = yandexState,
                                            onRefreshYandexHome = onRefreshYandexHome,
                                            onOpenConnect = { showYandexConnectDialog = true },
                                            onChangeStep = { updated -> inlineDraftYandexStep = updated },
                                            onCancel = {
                                                inlineDraftYandexStep = inlineYandexBeforeEdit
                                                expandedYandexIndex = null
                                            },
                                            onDone = {
                                                val committed = inlineDraftYandexStep ?: step
                                                val updated = ScenarioHelpers.replaceStepAt(addedSteps.toList(), i, committed)
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                when (committed) {
                                                    is ActionStep.YandexScenarioRun -> {
                                                        yandexSubModeIsScenario = true
                                                        selectedYandexScenarioId = committed.scenarioId
                                                    }
                                                    is ActionStep.YandexDeviceControl -> {
                                                        yandexSubModeIsScenario = false
                                                        selectedYandexDeviceId = committed.deviceId
                                                        yandexDeviceCommand = committed.command
                                                        yandexSetBrightness = committed.brightnessPercent != null
                                                        if (committed.brightnessPercent != null) {
                                                            yandexBrightnessPercent = committed.brightnessPercent.toFloat()
                                                        }
                                                    }
                                                    else -> Unit
                                                }
                                                expandedYandexIndex = null
                                            }
                                        )
                                    }
                                }
                                if (step is ActionStep.LaunchApp && displayedEditorApp != null) {
                                    AnimatedVisibility(visible = isAppExpandedHere) {
                                        InlineLaunchAppPanel(
                                            selectedPackage = displayedEditorApp.packageName,
                                            suggestedApps = suggestedApps,
                                            installedAppsCount = installedApps.size,
                                            installedPackageMap = installedPackageMap,
                                            onSelectApp = { pkg, label ->
                                                inlineDraftApp = ActionStep.LaunchApp(packageName = pkg, appLabel = label)
                                            },
                                            onOpenFullList = {
                                                appsPickerForInlineStep = true
                                                showAppsPicker = true
                                            },
                                            onCancel = {
                                                inlineDraftApp = inlineAppBeforeEdit
                                                expandedAppIndex = null
                                            },
                                            onDone = {
                                                val committed = inlineDraftApp ?: step
                                                val updated = ScenarioHelpers.replaceStepAt(addedSteps.toList(), i, committed)
                                                addedSteps.clear()
                                                addedSteps.addAll(updated)
                                                expandedAppIndex = null
                                            }
                                        )
                                    }
                                }
                                if (step is ActionStep.StartTimer) {
                                    AnimatedVisibility(visible = timerPickerExpanded) {
                                        InlineTimerPanel(
                                            minutesText = inlineDraftTimerMinutes,
                                            labelText = inlineDraftTimerLabel,
                                            onMinutesChange = { inlineDraftTimerMinutes = it },
                                            onLabelChange = { inlineDraftTimerLabel = it },
                                            onCancel = {
                                                inlineDraftTimerMinutes = inlineTimerBeforeEdit.minutes.toString()
                                                inlineDraftTimerLabel = inlineTimerBeforeEdit.label
                                                timerPickerExpanded = false
                                            },
                                            onDone = {
                                                val parsed = inlineDraftTimerMinutes.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440)
                                                if (parsed != null) {
                                                    timerMinutes = parsed.toString()
                                                    timerLabel = inlineDraftTimerLabel.trim()
                                                    val updated = ScenarioHelpers.updateTimer(addedSteps.toList(), parsed, inlineDraftTimerLabel.trim())
                                                    addedSteps.clear()
                                                    addedSteps.addAll(updated)
                                                    timerPickerExpanded = false
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (editorForegroundIdx != null) {
                        Text(
                            text = tr(
                                "При запуске нескольких приложений поверх остальных остаётся нижнее — перетаскивайте шаги за ⋮⋮.",
                                "When launching multiple apps, the bottom one stays on screen — drag steps by ⋮⋮ to reorder."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    }
                }

                Text(tr("Добавить действие", "Add Action"), style = MaterialTheme.typography.labelMedium, color = LiquidColors.TextSecondary)
                LazyRow(
                    state = templateRowState,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(ActionTemplate.entries, key = { it.name }) { tpl ->
                        LiquidGlassChip(
                            label = tpl.localizedLabel(lang),
                            selected = selectedTemplate == tpl,
                            accentColor = LiquidColors.AccentViolet,
                            onClick = { selectedTemplate = tpl }
                        )
                    }
                }

                // Dedicated visually distinct parameter container so options never blend into the action tags above
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiquidColors.SurfaceSubtle)
                        .border(1.dp, LiquidColors.AccentViolet.copy(alpha = 0.32f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                when (selectedTemplate) {
                    ActionTemplate.SOUND_PROFILE -> {
                        val hasExistingRinger = addedSteps.any { it is ActionStep.SetRingerMode }
                        if (hasExistingRinger) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Профиль звука» уже добавлен — удерживайте его в списке выше, чтобы изменить.",
                                    "Sound Profile is already added — hold it in the list above to edit."
                                )
                            )
                        } else {
                            Text(
                                text = tr("Выберите профиль звука", "Select Sound Profile"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            RingerModeTilesRow(
                                selectedMode = ringerTarget,
                                onSelect = { target -> ringerTarget = target }
                            )
                            if (ringerTarget == RingerTarget.SILENT) {
                                Text(
                                    text = tr(
                                        "Для режима «Без звука» Android запросит стандартный доступ «Не беспокоить».",
                                        "Silent mode requires standard Do Not Disturb access on Android."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidColors.TextMuted
                                )
                            }
                        }
                    }

                    ActionTemplate.MEDIA_VOLUME -> {
                        val hasExistingVolume = addedSteps.any { it is ActionStep.SetMediaVolume }
                        if (hasExistingVolume) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Громкость медиа» уже добавлен — удерживайте его в списке выше, чтобы изменить.",
                                    "Media Volume is already added — hold it in the list above to edit."
                                )
                            )
                        } else {
                            val pct = mediaVolumePercent.roundToInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = LiquidColors.AccentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tr("Уровень громкости медиа", "Media volume level"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LiquidColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "$pct%",
                                    style = MonoCodeStyle.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LiquidColors.AccentCyan
                                    )
                                )
                            }
                            Slider(
                                value = mediaVolumePercent,
                                onValueChange = { newVal -> mediaVolumePercent = newVal },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = LiquidColors.AccentCyan,
                                    activeTrackColor = LiquidColors.AccentCyan,
                                    inactiveTrackColor = LiquidColors.BorderSubtle
                                )
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(0, 25, 50, 85, 100).forEach { presetPct ->
                                    LiquidGlassChip(
                                        label = "$presetPct%",
                                        selected = pct == presetPct,
                                        onClick = { mediaVolumePercent = presetPct.toFloat() }
                                    )
                                }
                            }
                        }
                    }

                    ActionTemplate.MEDIA_PLAYBACK -> {
                        if (addedSteps.any { it is ActionStep.MediaPlayback }) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Музыка: Play» уже добавлен в сценарий.",
                                    "Music: Play is already added to this scenario."
                                )
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LiquidColors.SurfaceSubtle)
                                    .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = LiquidColors.AccentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr(
                                        "При считывании метки запускает воспроизведение музыки в последнем плеере в фоне, не перекрывая Навигатор.",
                                        "Starts music playback in the last active player in the background on tag tap without covering Navigation."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidColors.TextSecondary
                                )
                            }
                        }
                    }

                    ActionTemplate.BLUETOOTH -> {
                        val hasExistingBt = addedSteps.any { it is ActionStep.BluetoothToggle }
                        if (hasExistingBt) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Bluetooth» уже добавлен — удерживайте его в списке выше, чтобы изменить или выбрать сопряжённое устройство.",
                                    "Bluetooth is already added — hold it in the list above to edit or pick a paired device."
                                )
                            )
                        } else {
                            Text(
                                text = tr("Действие с Bluetooth", "Bluetooth Action"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            BluetoothActionSelector(
                                selectedEnable = bluetoothEnable,
                                selectedDeviceMac = bluetoothDeviceMac,
                                selectedDeviceName = bluetoothDeviceName,
                                pairedModeActive = bluetoothPairedMode,
                                pairedDevices = pairedBluetoothDevices,
                                hasBluetoothPermission = hasBluetoothPermission,
                                onRequestPermission = onRequestBluetoothPermission,
                                onRefreshDevices = onRefreshBluetoothDevices,
                                onSelectToggle = { targetEnable ->
                                    bluetoothPairedMode = false
                                    bluetoothEnable = targetEnable
                                    bluetoothDeviceMac = ""
                                    bluetoothDeviceName = ""
                                },
                                onOpenPairedMode = {
                                    bluetoothPairedMode = true
                                    bluetoothEnable = true
                                    if (!hasBluetoothPermission) {
                                        onRequestBluetoothPermission()
                                    } else {
                                        onRefreshBluetoothDevices()
                                    }
                                },
                                onSelectPairedDevice = { dev ->
                                    bluetoothPairedMode = true
                                    bluetoothEnable = true
                                    bluetoothDeviceMac = dev.macAddress
                                    bluetoothDeviceName = dev.name
                                }
                            )
                            Text(
                                text = when {
                                    bluetoothPairedMode -> tr(
                                        "Если этот шаг единственный и записан на NFC-метку — Android подключит устройство сам в 1 касание (стандарт Bluetooth OOB). В сценарии с другими шагами включит Bluetooth и проверит подключение.",
                                        "If this is the only step and written to an NFC tag, Android connects natively in 1 tap (Bluetooth OOB). In multi-step scenarios, turns on Bluetooth and checks connection."
                                    )
                                    bluetoothEnable -> tr(
                                        "Если Bluetooth уже включён — шаг проходит незаметно. Если выключен — откроет системный запрос включения в 1 тап.",
                                        "Passes silently if Bluetooth is already on; opens the 1-tap system enable dialog if off."
                                    )
                                    else -> tr(
                                        "Если Bluetooth уже выключен — пройдёт молча. Если включён — откроет системную панель Bluetooth (ограничение Android 13+).",
                                        "Passes silently if Bluetooth is already off; opens Bluetooth settings if on (Android 13+ restriction)."
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextMuted
                            )
                        }
                    }

                    ActionTemplate.WIFI -> {
                        val hasExistingWifi = addedSteps.any { it is ActionStep.WifiToggle }
                        if (hasExistingWifi) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Wi-Fi» уже добавлен — удерживайте его в списке выше, чтобы изменить.",
                                    "Wi-Fi is already added — hold it in the list above to edit."
                                )
                            )
                        } else {
                            Text(
                                text = tr("Действие с Wi-Fi", "Wi-Fi Action"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            ToggleModeTilesRow(
                                selectedEnable = wifiEnable,
                                icon = Icons.Rounded.Wifi,
                                onAccent = LiquidColors.AccentEmerald,
                                onSelect = { targetEnable -> wifiEnable = targetEnable }
                            )
                            Text(
                                text = tr(
                                    "Если Wi-Fi уже в нужном состоянии — ничего лишнего не откроется. Иначе выезжает быстрая системная панель Wi-Fi в 1 тап.",
                                    "Skips silently if Wi-Fi is already in the desired state; otherwise shows the floating system Wi-Fi toggle panel."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextMuted
                            )
                        }
                    }

                    ActionTemplate.LAUNCH_APP -> {
                        Text(
                            text = tr(
                                "Примеры приложений (нажмите, чтобы добавить · ✓ — установлено):",
                                "Suggested apps (tap to add · ✓ — installed):"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suggestedApps.forEach { option ->
                                val installedItem = installedPackageMap[option.packageName]
                                val isInstalled = installedItem != null
                                val displayLabel = installedItem?.label ?: option.localizedLabel(lang)
                                val alreadyInScenario = addedSteps.any {
                                    it is ActionStep.LaunchApp && it.packageName == option.packageName
                                }
                                LiquidGlassChip(
                                    label = if (isInstalled) "✓ $displayLabel" else displayLabel,
                                    selected = alreadyInScenario,
                                    accentColor = if (isInstalled) LiquidColors.AccentEmerald else LiquidColors.AccentCyan,
                                    onClick = {
                                        if (!alreadyInScenario) {
                                            addedSteps.add(
                                                ActionStep.LaunchApp(
                                                    packageName = option.packageName,
                                                    appLabel = displayLabel
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                        Text(
                            text = tr(
                                "Чтобы изменить приложение в шаге — удерживайте шаг в списке выше.",
                                "Hold any app step in the list above to change it or open the full list."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    }

                    ActionTemplate.TIMER -> {
                        val hasExistingTimer = addedSteps.any { it is ActionStep.StartTimer }
                        if (hasExistingTimer) {
                            AlreadyInScenarioHint(
                                text = tr(
                                    "Шаг «Таймер» уже добавлен — удерживайте его в списке выше, чтобы изменить.",
                                    "Timer is already added — hold it in the list above to edit."
                                )
                            )
                        } else {
                            Text(
                                text = tr("Настройка таймера", "Timer Settings"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(10, 15, 25, 45, 60).forEach { mins ->
                                    LiquidGlassChip(
                                        label = "$mins " + tr("мин", "min"),
                                        selected = timerMinutes == mins.toString(),
                                        accentColor = LiquidColors.AccentAmber,
                                        onClick = { timerMinutes = mins.toString() }
                                    )
                                }
                            }
                            LiquidGlassTextField(
                                value = timerMinutes,
                                onValueChange = { raw ->
                                    timerMinutes = raw.filter { ch -> ch.isDigit() }.take(4)
                                },
                                label = tr("Длительность (минуты)", "Duration (minutes)"),
                                placeholder = "45",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            LiquidGlassTextField(
                                value = timerLabel,
                                onValueChange = { nextLabel -> timerLabel = nextLabel },
                                label = tr("Подпись таймера", "Timer Label"),
                                placeholder = tr("Например: Стирка / Духовка", "e.g. Laundry / Focus")
                            )
                        }
                    }

                    ActionTemplate.YANDEX_HOME -> {
                        if (!yandexState.isConnected) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = LiquidColors.AccentViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tr("Умные устройства (OAuth)", "Smart Devices (OAuth)"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = tr(
                                    "Подключите умные устройства, чтобы запускать ваши сценарии и управлять техникой по NFC (свет, розетки, колонка, климат, пылесос).",
                                    "Connect smart devices to run your scenarios and control devices via NFC (lights, outlets, speaker, climate, vacuum)."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextSecondary
                            )
                            LiquidGlassSecondaryButton(
                                text = tr("Подключить умные устройства", "Connect Smart Devices"),
                                icon = Icons.Rounded.Lightbulb,
                                accentColor = LiquidColors.AccentViolet,
                                onClick = { showYandexConnectDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("Умные устройства", "Smart Devices"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onRefreshYandexHome,
                                        enabled = !yandexState.isSyncing,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = tr("Обновить дом", "Refresh home"),
                                            tint = LiquidColors.AccentCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showYandexConnectDialog = true },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = tr("Настроить подключение", "Manage connection"),
                                            tint = LiquidColors.TextSecondary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    Triple(true, tr("Сценарий (${yandexState.scenarios.size})", "Scenario (${yandexState.scenarios.size})"), LiquidColors.AccentViolet),
                                    Triple(false, tr("Устройства (${yandexState.devices.size})", "Devices (${yandexState.devices.size})"), LiquidColors.AccentCyan)
                                ).forEach { (isScn, title, accent) ->
                                    val selected = yandexSubModeIsScenario == isScn
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (selected) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                                                else LiquidColors.CardBase
                                            )
                                            .border(
                                                width = if (selected) 1.3.dp else 0.9.dp,
                                                color = if (selected) accent else LiquidColors.BorderSubtle,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { yandexSubModeIsScenario = isScn }
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (yandexSubModeIsScenario) {
                                if (yandexState.scenarios.isEmpty()) {
                                    Text(
                                        text = tr(
                                            "Активных сценариев не найдено. Создайте сценарий в вашем приложении для техники (например: включить свет + музыку на колонке) и нажмите ↻.",
                                            "No active scenarios found. Create one in your device app (e.g. lights + music on speaker) and tap ↻."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        yandexState.scenarios.forEach { scn ->
                                            LiquidGlassChip(
                                                label = scn.name,
                                                selected = selectedYandexScenarioId == scn.id,
                                                accentColor = LiquidColors.AccentViolet,
                                                onClick = { selectedYandexScenarioId = scn.id }
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr(
                                            "Запустит выбранный сценарий умной техники (свет, розетки, колонка, климат и др.).",
                                            "Runs the selected smart device scenario (lights, outlets, speaker, climate, etc.)."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted
                                    )
                                }
                            } else {
                                if (controllableYandexDevices.isEmpty()) {
                                    if (scenarioOnlyYandexDevices.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            scenarioOnlyYandexDevices.forEach { dev ->
                                                val base = if (dev.roomName.isNotBlank()) "${dev.name} · ${dev.roomName}" else dev.name
                                                LiquidGlassChip(
                                                    label = "$base · ${tr(lang, "через сценарий", "via scenario")}",
                                                    selected = false,
                                                    accentColor = LiquidColors.AccentViolet,
                                                    onClick = { yandexSubModeIsScenario = true }
                                                )
                                            }
                                        }
                                        Text(
                                            text = tr(
                                                "У колонки нет прямой команды вкл/выкл — нажмите на неё или откройте вкладку «Сценарий», чтобы запускать музыку и команды.",
                                                "Speakers have no direct on/off action — tap it or open the Scenario tab to run music and commands."
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidColors.TextMuted
                                        )
                                    } else {
                                        Text(
                                            text = tr(
                                                "Устройств не найдено. Проверьте подключённый аккаунт и нажмите ↻.",
                                                "No devices found. Check your connected account and tap ↻."
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidColors.TextMuted
                                        )
                                    }
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        controllableYandexDevices.forEach { dev ->
                                            val label = if (dev.roomName.isNotBlank()) "${dev.name} · ${dev.roomName}" else dev.name
                                            LiquidGlassChip(
                                                label = label,
                                                selected = selectedYandexDeviceId == dev.id,
                                                accentColor = LiquidColors.AccentCyan,
                                                onClick = { selectedYandexDeviceId = dev.id }
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            Triple(YandexDeviceCommand.TOGGLE, LiquidColors.AccentCyan, tr("Переключить", "Toggle")),
                                            Triple(YandexDeviceCommand.ON, LiquidColors.AccentEmerald, tr("Включить", "Turn on")),
                                            Triple(YandexDeviceCommand.OFF, LiquidColors.AccentAmber, tr("Выключить", "Turn off"))
                                        ).forEach { (cmd, accent, label) ->
                                            val sel = yandexDeviceCommand == cmd
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(
                                                        if (sel) accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f)
                                                        else LiquidColors.CardBase
                                                    )
                                                    .border(
                                                        width = if (sel) 1.3.dp else 0.9.dp,
                                                        color = if (sel) accent else LiquidColors.BorderSubtle,
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                    .clickable { yandexDeviceCommand = cmd }
                                                    .padding(horizontal = 4.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (sel) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    val chosenDevice = controllableYandexDevices.firstOrNull { it.id == selectedYandexDeviceId }
                                    if (chosenDevice?.supportsBrightness == true && yandexDeviceCommand == YandexDeviceCommand.ON) {
                                        LiquidGlassSwitchRow(
                                            title = tr("Задать яркость лампочки", "Set light brightness"),
                                            subtitle = if (yandexSetBrightness) "${yandexBrightnessPercent.roundToInt()}%" else tr("Оставить текущую яркость", "Keep current brightness"),
                                            checked = yandexSetBrightness,
                                            onCheckedChange = { yandexSetBrightness = it }
                                        )
                                        if (yandexSetBrightness) {
                                            Slider(
                                                value = yandexBrightnessPercent,
                                                onValueChange = { yandexBrightnessPercent = it },
                                                valueRange = 5f..100f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = LiquidColors.AccentAmber,
                                                    activeTrackColor = LiquidColors.AccentAmber,
                                                    inactiveTrackColor = LiquidColors.BorderSubtle
                                                )
                                            )
                                        }
                                    }
                                    if (scenarioOnlyYandexDevices.isNotEmpty()) {
                                        Text(
                                            text = tr(
                                                "Также найдено (через сценарии): ${scenarioOnlyYandexDevices.joinToString(", ") { it.name }}",
                                                "Also found (via scenarios): ${scenarioOnlyYandexDevices.joinToString(", ") { it.name }}"
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ActionTemplate.HOME_ASSISTANT -> {
                        LiquidGlassTextField(value = haUrl, onValueChange = { haUrl = it }, label = "Home Assistant URL")
                        LiquidGlassTextField(value = haWebhook, onValueChange = { haWebhook = it }, label = "Webhook ID")
                    }

                    ActionTemplate.WAKE_ON_LAN -> {
                        LiquidGlassTextField(value = wolMac, onValueChange = { wolMac = it }, label = tr("MAC-адрес ПК", "PC MAC Address"))
                        LiquidGlassTextField(value = wolBroadcast, onValueChange = { wolBroadcast = it }, label = "Broadcast IP")
                    }

                    ActionTemplate.OPEN_URL -> {
                        LiquidGlassTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = "URL / Deep Link",
                            placeholder = "https://..."
                        )
                    }
                }
                }

                val hasVolumeStep = addedSteps.any { it is ActionStep.SetMediaVolume }
                val hasPlayMusicStep = addedSteps.any { it is ActionStep.MediaPlayback }
                val hasSoundStep = addedSteps.any { it is ActionStep.SetRingerMode }
                val hasBtStep = addedSteps.any { it is ActionStep.BluetoothToggle }
                val hasWifiStep = addedSteps.any { it is ActionStep.WifiToggle }
                val hasTimerStep = addedSteps.any { it is ActionStep.StartTimer }

                val parsedTimerMinutes = timerMinutes.toIntOrNull()?.takeIf { it > 0 }?.coerceIn(1, 1440)
                val desiredBtMac = if (bluetoothPairedMode) bluetoothDeviceMac.trim() else ""
                val desiredBtName = if (bluetoothPairedMode && desiredBtMac.isNotEmpty()) bluetoothDeviceName.trim() else ""
                val desiredBtEnable = if (bluetoothPairedMode) true else bluetoothEnable

                val isAlreadyApplied = (selectedTemplate == ActionTemplate.MEDIA_PLAYBACK && hasPlayMusicStep) ||
                    (selectedTemplate == ActionTemplate.SOUND_PROFILE && hasSoundStep) ||
                    (selectedTemplate == ActionTemplate.MEDIA_VOLUME && hasVolumeStep) ||
                    (selectedTemplate == ActionTemplate.WIFI && hasWifiStep) ||
                    (selectedTemplate == ActionTemplate.BLUETOOTH && hasBtStep) ||
                    (selectedTemplate == ActionTemplate.TIMER && hasTimerStep)

                val addStepButtonLabel = when {
                    isAlreadyApplied -> tr("Уже в сценарии", "Already in scenario")
                    selectedTemplate == ActionTemplate.BLUETOOTH && bluetoothPairedMode && desiredBtMac.isEmpty() -> tr(
                        "Выберите устройство из списка выше",
                        "Select a paired device above"
                    )
                    selectedTemplate == ActionTemplate.LAUNCH_APP -> tr(
                        "Добавить из всех приложений (${installedApps.size})",
                        "Add from all apps (${installedApps.size})"
                    )
                    else -> tr("Добавить шаг в сценарий", "Add Step to Scenario")
                }

                val canAddYandexStep = selectedTemplate != ActionTemplate.YANDEX_HOME || (
                    yandexState.isConnected && (
                        (yandexSubModeIsScenario && yandexState.scenarios.any { it.id == selectedYandexScenarioId }) ||
                            (!yandexSubModeIsScenario && controllableYandexDevices.any { it.id == selectedYandexDeviceId })
                        )
                    )
                val canAddTimerStep = selectedTemplate != ActionTemplate.TIMER || parsedTimerMinutes != null
                val canAddBtStep = selectedTemplate != ActionTemplate.BLUETOOTH ||
                    !bluetoothPairedMode ||
                    desiredBtMac.isNotEmpty()

                val addStepButtonAccent = if (isAlreadyApplied) LiquidColors.AccentEmerald else LiquidColors.AccentCyan

                LiquidGlassSecondaryButton(
                    text = addStepButtonLabel,
                    icon = if (isAlreadyApplied) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.Add
                    },
                    accentColor = addStepButtonAccent,
                    enabled = !isAlreadyApplied && canAddYandexStep && canAddTimerStep && canAddBtStep,
                    onClick = {
                        val step: ActionStep? = when (selectedTemplate) {
                            ActionTemplate.SOUND_PROFILE -> ActionStep.SetRingerMode(ringerTarget)
                            ActionTemplate.MEDIA_VOLUME -> ActionStep.SetMediaVolume(mediaVolumePercent.roundToInt())
                            ActionTemplate.MEDIA_PLAYBACK -> ActionStep.MediaPlayback(MediaControlCommand.PLAY)
                            ActionTemplate.BLUETOOTH -> {
                                onRequestBluetoothPermission()
                                ActionStep.BluetoothToggle(
                                    enable = desiredBtEnable,
                                    deviceMac = desiredBtMac,
                                    deviceName = desiredBtName
                                )
                            }
                            ActionTemplate.WIFI -> ActionStep.WifiToggle(enable = wifiEnable)
                            ActionTemplate.LAUNCH_APP -> {
                                appsPickerForInlineStep = false
                                showAppsPicker = true
                                null
                            }
                            ActionTemplate.TIMER ->
                                parsedTimerMinutes?.let { ActionStep.StartTimer(it, timerLabel.trim()) }
                            ActionTemplate.YANDEX_HOME -> {
                                if (!yandexState.isConnected) null
                                else if (yandexSubModeIsScenario) {
                                    yandexState.scenarios.firstOrNull { it.id == selectedYandexScenarioId }?.let { scn ->
                                        ActionStep.YandexScenarioRun(scenarioId = scn.id, scenarioName = scn.name)
                                    }
                                } else {
                                    yandexState.devices.firstOrNull { it.id == selectedYandexDeviceId }?.let { dev ->
                                        ActionStep.YandexDeviceControl(
                                            deviceId = dev.id,
                                            deviceName = dev.name,
                                            command = yandexDeviceCommand,
                                            brightnessPercent = if (
                                                yandexDeviceCommand == YandexDeviceCommand.ON &&
                                                dev.supportsBrightness &&
                                                yandexSetBrightness
                                            ) {
                                                yandexBrightnessPercent.roundToInt().coerceIn(1, 100)
                                            } else null
                                        )
                                    }
                                }
                            }
                            ActionTemplate.HOME_ASSISTANT ->
                                if (haUrl.isNotBlank() && haWebhook.isNotBlank()) {
                                    ActionStep.HomeAssistantWebhook(haUrl.trim(), haWebhook.trim())
                                } else null
                            ActionTemplate.WAKE_ON_LAN ->
                                if (wolMac.isNotBlank()) {
                                    ActionStep.WakeOnLan(wolMac.trim(), wolBroadcast.trim())
                                } else null
                            ActionTemplate.OPEN_URL ->
                                if (urlInput.isNotBlank()) ActionStep.OpenUrl(urlInput.trim()) else null
                        }
                        if (step != null) {
                            val updated = ScenarioHelpers.addOrReplaceStep(addedSteps.toList(), step)
                            addedSteps.clear()
                            addedSteps.addAll(updated)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Optional collapsible UID / NDEF trigger binding (supports multiple UIDs for Read-Only tags!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiquidColors.SurfaceSubtle)
                        .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTriggerSection = !showTriggerSection },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "Привязка по UID (опционально)",
                                    "UID Tag Binding (optional)"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = LiquidColors.TextPrimary
                            )
                            Text(
                                text = when {
                                    triggerType == TriggerType.UID_MATCH && boundUids.isNotEmpty() -> tr(
                                        "Привязано меток: ${boundUids.size} (приложите ещё, чтобы добавить)",
                                        "Bound tags: ${boundUids.size} (tap another tag to add)"
                                    )
                                    triggerType != TriggerType.UID_MATCH && triggerValueInput.isNotBlank() -> triggerValueInput
                                    else -> tr(
                                        "Не обязательно — сценарий можно просто записать на любые метки кнопкой ниже",
                                        "Optional — you can write this scenario onto any tags using the button below"
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextMuted
                            )
                        }
                        Icon(
                            imageVector = if (showTriggerSection) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = LiquidColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = showTriggerSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TriggerType.entries.forEach { t ->
                                    LiquidGlassChip(
                                        label = t.localizedName(lang),
                                        selected = triggerType == t,
                                        onClick = { triggerType = t }
                                    )
                                }
                            }

                            val isRandomUidWarning = capturedTag?.uid?.isRandomUid == true && triggerType == TriggerType.UID_MATCH
                            val captureAccent = when {
                                isRandomUidWarning || captureStatusNote != null -> LiquidColors.AccentAmber
                                capturedTag != null -> LiquidColors.AccentEmerald
                                else -> LiquidColors.AccentCyan
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(captureAccent.copy(alpha = 0.13f))
                                    .border(1.dp, captureAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isRandomUidWarning || captureStatusNote != null -> Icons.Rounded.WarningAmber
                                        capturedTag != null -> Icons.Rounded.CheckCircle
                                        else -> Icons.Rounded.Nfc
                                    },
                                    contentDescription = null,
                                    tint = captureAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = when {
                                        isRandomUidWarning -> tr(
                                            "Random UID (${capturedTag!!.chip.displayName}): меняется при каждом касании, триггер по UID нестабилен",
                                            "Random UID (${capturedTag!!.chip.displayName}): changes on every tap, UID trigger won't be stable"
                                        )
                                        captureStatusNote != null -> captureStatusNote.orEmpty()
                                        capturedTag != null -> tr(
                                            "Добавлена метка: ${capturedTag!!.chip.displayName} • ${capturedTag!!.uid.uidHex}",
                                            "Added tag: ${capturedTag!!.chip.displayName} • ${capturedTag!!.uid.uidHex}"
                                        )
                                        else -> tr(
                                            "Приложите одну или несколько меток — их UID добавятся в список",
                                            "Tap one or more NFC tags to add their UIDs"
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = captureAccent,
                                    lineHeight = 14.sp
                                )
                            }

                            if (triggerType == TriggerType.UID_MATCH) {
                                if (boundUids.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        boundUids.forEach { uid ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(percent = 50))
                                                    .background(LiquidColors.AccentCyan.copy(alpha = 0.16f))
                                                    .border(1.dp, LiquidColors.AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(percent = 50))
                                                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = uid,
                                                    style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextPrimary)
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = tr("Убрать UID", "Remove UID"),
                                                    tint = LiquidColors.TextSecondary,
                                                    modifier = Modifier
                                                        .size(15.dp)
                                                        .clickable { boundUids.remove(uid) }
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LiquidGlassTextField(
                                        value = triggerValueInput,
                                        onValueChange = { triggerValueInput = it },
                                        label = tr("Добавить UID вручную", "Add UID manually"),
                                        placeholder = "04:A2:1F:9B:33:80:01",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (triggerValueInput.isNotBlank()) {
                                        IconButton(
                                            onClick = {
                                                val parsed = ScenarioHelpers.parseTriggerUids(triggerValueInput)
                                                parsed.forEach { if (it !in boundUids) boundUids += it }
                                                triggerValueInput = ""
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = tr("Добавить UID", "Add UID"),
                                                tint = LiquidColors.AccentCyan
                                            )
                                        }
                                    }
                                }
                            } else {
                                LiquidGlassTextField(
                                    value = triggerValueInput,
                                    onValueChange = { triggerValueInput = it },
                                    label = when (triggerType) {
                                        TriggerType.NDEF_URI_PREFIX -> tr("Префикс URL", "URL Prefix")
                                        TriggerType.NDEF_TEXT_CONTAINS -> tr("Фрагмент текста NDEF", "NDEF Text Substring")
                                        TriggerType.UID_MATCH -> ""
                                    },
                                    placeholder = when (triggerType) {
                                        TriggerType.NDEF_URI_PREFIX -> "https://my.home/"
                                        TriggerType.NDEF_TEXT_CONTAINS -> "car_mode"
                                        TriggerType.UID_MATCH -> ""
                                    }
                                )
                            }
                        }
                    }
                }

                LiquidGlassSwitchRow(
                    title = tr("Закрепить в Glance-виджете", "Pin to Home Widget"),
                    subtitle = tr(
                        "Появится на рабочем столе для быстрого запуска",
                        "Shows on your home screen widget for 1-tap launch"
                    ),
                    checked = pinToWidget,
                    onCheckedChange = { pinToWidget = it }
                )

                val canSave = name.isNotBlank() && addedSteps.isNotEmpty()
                val missingHint = when {
                    name.isBlank() -> tr("Введите название сценария", "Enter a scenario name")
                    addedSteps.isEmpty() -> tr("Добавьте хотя бы один шаг выше", "Add at least one step above")
                    else -> null
                }
                if (missingHint != null) {
                    Text(
                        text = missingHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.AccentAmber
                    )
                }

                val finalTriggerValue = if (triggerType == TriggerType.UID_MATCH) {
                    val merged = (boundUids + ScenarioHelpers.parseTriggerUids(triggerValueInput)).distinct()
                    ScenarioHelpers.formatTriggerUids(merged)
                } else {
                    triggerValueInput.trim()
                }

                // Direct Write-to-Tag button right inside the dialog (great when customizing a tag for a friend!)
                if (addedSteps.isNotEmpty()) {
                    val sizeLabel = draftTagEstimate?.let { " (${it.totalTagBytes} $byteUnit)" }.orEmpty()
                    LiquidGlassSecondaryButton(
                        text = tr("Записать на NFC-метку$sizeLabel", "Write to NFC Tag$sizeLabel"),
                        icon = Icons.Rounded.Nfc,
                        accentColor = LiquidColors.AccentCyan,
                        onClick = {
                            onWriteDraftToTag(
                                name.trim().ifBlank { tr(lang, "Сценарий", "Scenario") },
                                addedSteps.toList()
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                LiquidGlassPrimaryButton(
                    text = if (isEditing) tr("Сохранить изменения", "Save Changes")
                    else tr("Сохранить сценарий", "Save Scenario"),
                    enabled = canSave,
                    onClick = {
                        onSave(
                            name.trim(),
                            autoDescription,
                            triggerType,
                            finalTriggerValue,
                            addedSteps.toList(),
                            pinToWidget
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showAppsPicker) {
        FullAppsPickerDialog(
            allCount = installedApps.size,
            userCount = userAppsCount,
            systemCount = systemAppsCount,
            activeFilter = appPickerFilter,
            onSelectFilter = { appPickerFilter = it },
            apps = filteredPickerApps,
            selectedPackage = if (appsPickerForInlineStep) inlineDraftApp?.packageName.orEmpty() else "",
            searchQuery = appPickerQuery,
            onSearchChange = { appPickerQuery = it },
            onSelect = { pkg ->
                val resolvedLabel = installedPackageMap[pkg]?.label.orEmpty()
                if (appsPickerForInlineStep) {
                    inlineDraftApp = ActionStep.LaunchApp(packageName = pkg, appLabel = resolvedLabel)
                } else {
                    addedSteps.add(ActionStep.LaunchApp(packageName = pkg, appLabel = resolvedLabel))
                }
                showAppsPicker = false
            },
            onDismiss = { showAppsPicker = false }
        )
    }

    if (showYandexConnectDialog) {
        YandexSmartHomeConnectDialog(
            repository = yandexSmartHome,
            onDismiss = { showYandexConnectDialog = false }
        )
    }
}
