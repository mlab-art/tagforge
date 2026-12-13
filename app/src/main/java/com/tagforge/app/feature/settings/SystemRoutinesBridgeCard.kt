package com.tagforge.app.feature.settings

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tagforge.app.core.automation.SystemBridgeSignal
import com.tagforge.app.core.automation.SystemRoutinesBridge
import com.tagforge.app.core.automation.SystemRoutinesBridgeCapability
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassSwitchRow
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SystemRoutinesBridgeCard(
    bridge: SystemRoutinesBridge,
    enabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    val capability = remember(context) { SystemRoutinesBridge.detectCapability(context) }
    val hasSamsungRoutines = capability == SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT ||
        capability == SystemRoutinesBridgeCapability.SAMSUNG_MANUAL_CODES
    val supportsNativeRtnImport = capability == SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT
    val allSignals = remember { SystemBridgeSignal.entries }

    var lastFeedback by remember { mutableStateOf<String?>(null) }
    var importedSignals by remember { mutableStateOf<Set<SystemBridgeSignal>>(emptySet()) }
    var activeImportSignal by remember { mutableStateOf<SystemBridgeSignal?>(null) }
    var isWizardRunning by remember { mutableStateOf(false) }
    var wizardAutoJob by remember { mutableStateOf<Job?>(null) }
    var pendingSignalAfterPerm by remember { mutableStateOf<Pair<SystemBridgeSignal, Boolean>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            wizardAutoJob?.cancel()
            wizardAutoJob = null
        }
    }

    val notifDeniedToast = tr(
        "Разрешите уведомления для TagForge, чтобы системные сценарии могли получать команды",
        "Allow TagForge notifications so system routines can receive toggle triggers"
    )
    val importFailedPrefix = tr("Не удалось открыть импорт: ", "Failed to launch import: ")

    fun stopWizard() {
        wizardAutoJob?.cancel()
        wizardAutoJob = null
        isWizardRunning = false
        activeImportSignal = null
        lastFeedback = if (lang == AppLanguage.ENGLISH) {
            "Auto-install paused (${importedSignals.size}/4)"
        } else {
            "Автоустановка остановлена (${importedSignals.size}/4)"
        }
    }

    lateinit var launchSignalImport: (SystemBridgeSignal, Boolean) -> Unit

    val importResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val finished = activeImportSignal
        val wasWizard = isWizardRunning
        activeImportSignal = null

        if (finished != null) {
            val updated = importedSignals + finished
            importedSignals = updated
            val nextSignal = allSignals.firstOrNull { it !in updated }

            if (wasWizard && nextSignal != null) {
                val stepNum = updated.size + 1
                val nextLabel = if (lang == AppLanguage.ENGLISH) nextSignal.labelEn else nextSignal.labelRu
                lastFeedback = if (lang == AppLanguage.ENGLISH) {
                    "Opening $stepNum/4: $nextLabel — tap Save in Samsung…"
                } else {
                    "Открываю $stepNum/4: $nextLabel — нажмите «Сохранить» в Samsung…"
                }
                val pauseMs = if (result.resultCode == Activity.RESULT_OK) 300L else 850L
                wizardAutoJob?.cancel()
                wizardAutoJob = scope.launch {
                    delay(pauseMs)
                    if (isWizardRunning) {
                        launchSignalImport(nextSignal, true)
                    }
                }
            } else {
                wizardAutoJob?.cancel()
                wizardAutoJob = null
                isWizardRunning = false
                if (nextSignal == null) {
                    lastFeedback = if (lang == AppLanguage.ENGLISH) {
                        "✓ All 4 Samsung routines installed — tap Test above to verify!"
                    } else {
                        "✓ Все 4 сценария установлены — проверьте кнопкой «Тест» выше!"
                    }
                }
            }
        }
    }

    launchSignalImport = { signal, wizard ->
        val built = SystemRoutinesBridge.buildSamsungRoutineImportIntent(
            context = context,
            assetFileName = signal.samsungAssetFileName,
            forActivityResult = true
        )
        built.onSuccess { intent ->
            activeImportSignal = signal
            isWizardRunning = wizard
            runCatching {
                importResultLauncher.launch(intent)
            }.onFailure { err ->
                activeImportSignal = null
                isWizardRunning = false
                val msg = "$importFailedPrefix${err.localizedMessage ?: err.javaClass.simpleName}"
                lastFeedback = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }.onFailure { err ->
            isWizardRunning = false
            val msg = "$importFailedPrefix${err.localizedMessage ?: err.javaClass.simpleName}"
            lastFeedback = msg
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val queued = pendingSignalAfterPerm
        pendingSignalAfterPerm = null
        if (granted) {
            onToggleEnabled(true)
        } else {
            Toast.makeText(context, notifDeniedToast, Toast.LENGTH_LONG).show()
        }
        if (queued != null) {
            launchSignalImport(queued.first, queued.second)
        }
    }

    fun requestEnableAndOptionallyImport(
        target: Boolean,
        signalToImport: SystemBridgeSignal? = null,
        wizard: Boolean = false
    ) {
        if (!target) {
            wizardAutoJob?.cancel()
            isWizardRunning = false
            onToggleEnabled(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingSignalAfterPerm = signalToImport?.let { it to wizard }
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onToggleEnabled(true)
            if (signalToImport != null) {
                launchSignalImport(signalToImport, wizard)
            }
        }
    }

    fun copyAndTestSignal(signal: SystemBridgeSignal) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("TagForge Bridge Code", signal.code))

        val label = if (lang == AppLanguage.ENGLISH) signal.labelEn else signal.labelRu
        scope.launch {
            val sent = bridge.sendTestSignal(signal)
            val msg = if (sent) {
                if (lang == AppLanguage.ENGLISH) {
                    "Sent test ${signal.code} ($label) & copied to clipboard"
                } else {
                    "Отправлен тест ${signal.code} ($label) и скопирован в буфер"
                }
            } else {
                if (lang == AppLanguage.ENGLISH) {
                    "Copied ${signal.code} (enable notifications to send live trigger)"
                } else {
                    "Скопирован ${signal.code} (разрешите уведомления для отправки сигнала)"
                }
            }
            lastFeedback = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Мост «Режимы и сценарии»", "System Routines Bridge"),
            subtitle = tr(
                "Тихий Wi-Fi и Bluetooth через системные сценарии, без root",
                "Silent Wi-Fi & Bluetooth via system routines, no root"
            ),
            trailing = {
                if (capability == SystemRoutinesBridgeCapability.DIRECT_OS_SUPPORTED) {
                    LiquidGlassBadge(
                        text = tr("Не нужен", "Not needed"),
                        color = LiquidColors.AccentEmerald
                    )
                } else {
                    LiquidGlassBadge(
                        text = if (enabled) tr("Активен", "Active") else tr("Выкл.", "Off"),
                        color = if (enabled) LiquidColors.AccentEmerald else LiquidColors.TextMuted
                    )
                }
            }
        )

        Spacer(Modifier.height(10.dp))

        if (capability == SystemRoutinesBridgeCapability.DIRECT_OS_SUPPORTED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(LiquidColors.AccentEmerald.copy(alpha = if (LiquidColors.IsLight) 0.10f else 0.14f))
                    .border(0.8.dp, LiquidColors.AccentEmerald.copy(alpha = 0.40f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = LiquidColors.AccentEmerald,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp)
                )
                Text(
                    text = tr(
                        "На этой версии Android Wi-Fi и Bluetooth переключаются напрямую — дополнительная настройка системных сценариев не требуется.",
                        "On this Android version Wi-Fi and Bluetooth toggle directly — no system routine setup is needed."
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary,
                    lineHeight = 17.sp
                )
            }
            return@LiquidGlassCard
        }

        LiquidGlassSwitchRow(
            title = tr("Использовать системные сценарии", "Use system routines"),
            subtitle = tr(
                "Срабатывает в фоне вместо системного окна",
                "Runs silently in the background instead of system popups"
            ),
            checked = enabled,
            onCheckedChange = { requestEnableAndOptionallyImport(it) }
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = LiquidColors.BorderSubtle, thickness = 0.8.dp)
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(LiquidColors.SurfaceSubtle)
                .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(13.dp))
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = LiquidColors.AccentCyan,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(16.dp)
            )
            Text(
                text = when (capability) {
                    SystemRoutinesBridgeCapability.SAMSUNG_NATIVE_IMPORT -> tr(
                        "Android по умолчанию не разрешает сторонним приложениям включать и выключать Wi-Fi и Bluetooth. Чтобы переключать их тихо и без окон подтверждения при касании NFC-метки, добавьте сценарии ниже.",
                        "Android blocks third-party apps from toggling Wi-Fi and Bluetooth by default. To switch them silently without confirmation popups when tapping an NFC tag, add the routines below."
                    )
                    SystemRoutinesBridgeCapability.SAMSUNG_MANUAL_CODES -> tr(
                        "На этой версии One UI автоимпорт .rtn не поддерживается. Создайте правила в «Режимы и сценарии» вручную: Если → Уведомление от TagForge с ключевым словом ниже → То → Wi-Fi / Bluetooth. Нажмите на код, чтобы скопировать.",
                        "This One UI version does not support .rtn import. Create rules manually in Samsung Routines: If → Notification received from TagForge containing a code below → Then → Wi-Fi / Bluetooth. Tap any code to copy."
                    )
                    else -> tr(
                        "Android не разрешает сторонним приложениям тихо переключать Wi-Fi и Bluetooth. Настройте в MacroDroid или Tasker триггер на уведомление от TagForge с кодами ниже.",
                        "Android blocks silent Wi-Fi and Bluetooth toggles for third-party apps. Set up a notification trigger in MacroDroid or Tasker matching the TagForge codes below."
                    )
                },
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.TextMuted,
                lineHeight = 17.sp
            )
        }

        if (supportsNativeRtnImport) {
            Spacer(Modifier.height(12.dp))

            val nextWizardSignal = allSignals.firstOrNull { it !in importedSignals }
            val primaryLabel = when {
                isWizardRunning -> {
                    val stepNum = (importedSignals.size + 1).coerceAtMost(allSignals.size)
                    tr(
                        "Остановить установку ($stepNum/4)…",
                        "Stop Auto-Install ($stepNum/4)…"
                    )
                }
                nextWizardSignal == null -> {
                    tr("✓ Все 4 сценария установлены (повторить)", "✓ All 4 Routines Installed (Run Again)")
                }
                importedSignals.isNotEmpty() -> {
                    tr(
                        "Продолжить установку (${importedSignals.size}/4 готово)",
                        "Continue Installing (${importedSignals.size}/4 done)"
                    )
                }
                else -> {
                    tr("Установить все 4 сценария", "Install All 4 Routines")
                }
            }

            LiquidGlassPrimaryButton(
                text = primaryLabel,
                icon = when {
                    isWizardRunning -> Icons.Rounded.Close
                    nextWizardSignal == null -> Icons.Rounded.CheckCircle
                    else -> Icons.Rounded.AutoAwesome
                },
                accentStart = if (isWizardRunning) LiquidColors.AccentCrimson else LiquidColors.AccentEmerald,
                accentEnd = if (isWizardRunning) LiquidColors.AccentAmber else LiquidColors.AccentCyan,
                onClick = {
                    if (isWizardRunning) {
                        stopWizard()
                    } else {
                        val targetSignal = if (nextWizardSignal == null) {
                            importedSignals = emptySet()
                            allSignals.first()
                        } else {
                            nextWizardSignal
                        }
                        requestEnableAndOptionallyImport(
                            target = true,
                            signalToImport = targetSignal,
                            wizard = true
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = tr(
                    "Откроются 4 окна Samsung по очереди — нажимайте «Сохранить» в каждом. Либо добавьте нужный сценарий кнопкой «Импорт» и нажмите «Сохранить».",
                    "4 Samsung screens will open one by one — tap \"Save\" in each. Or add a single routine via \"Import\" and tap \"Save\"."
                ),
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.TextMuted,
                lineHeight = 17.sp
            )
        }

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            allSignals.forEach { signal ->
                val actionLabel = if (lang == AppLanguage.ENGLISH) signal.labelEn else signal.labelRu
                val isImported = signal in importedSignals
                val accent = when (signal) {
                    SystemBridgeSignal.WIFI_ON, SystemBridgeSignal.BT_ON -> LiquidColors.AccentEmerald
                    SystemBridgeSignal.WIFI_OFF, SystemBridgeSignal.BT_OFF -> LiquidColors.AccentCyan
                }
                val signalIcon = when (signal) {
                    SystemBridgeSignal.WIFI_ON -> Icons.Rounded.Wifi
                    SystemBridgeSignal.WIFI_OFF -> Icons.Rounded.WifiOff
                    SystemBridgeSignal.BT_ON -> Icons.Rounded.Bluetooth
                    SystemBridgeSignal.BT_OFF -> Icons.Rounded.BluetoothDisabled
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(accent.copy(alpha = if (LiquidColors.IsLight) 0.08f else 0.12f))
                        .border(
                            width = if (isImported) 1.3.dp else 1.dp,
                            color = if (isImported) LiquidColors.AccentEmerald.copy(alpha = 0.65f) else accent.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(13.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { copyAndTestSignal(signal) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = if (LiquidColors.IsLight) 0.14f else 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = signalIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = actionLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LiquidColors.TextPrimary
                                )
                                if (isImported) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = LiquidColors.AccentEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            if (!supportsNativeRtnImport) {
                                Text(
                                    text = signal.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = LiquidColors.TextMuted
                                )
                            }
                        }
                    }

                    // 1-tap test + copy pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LiquidColors.SurfaceSubtle)
                            .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { copyAndTestSignal(signal) }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (supportsNativeRtnImport) Icons.Rounded.PlayArrow else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = LiquidColors.TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (supportsNativeRtnImport) tr("Тест", "Test") else tr("Код / Тест", "Copy / Test"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = LiquidColors.TextPrimary
                        )
                    }

                    // Individual 1-tap Samsung `.rtn` import pill
                    if (supportsNativeRtnImport) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.22f))
                                .border(0.8.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable {
                                    wizardAutoJob?.cancel()
                                    isWizardRunning = false
                                    requestEnableAndOptionallyImport(
                                        target = true,
                                        signalToImport = signal,
                                        wizard = false
                                    )
                                }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = tr("Импорт", "Import"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = LiquidColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }

        lastFeedback?.let { feedback ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = feedback,
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.AccentEmerald
            )
        }

        Spacer(Modifier.height(10.dp))

        LiquidGlassSecondaryButton(
            text = if (hasSamsungRoutines) {
                tr("Открыть «Режимы и сценарии» Samsung", "Open Samsung Modes & Routines")
            } else {
                tr("Открыть настройки системы", "Open System Settings")
            },
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            accentColor = LiquidColors.AccentCyan,
            onClick = { SystemRoutinesBridge.openSystemRoutinesApp(context) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
