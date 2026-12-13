package com.tagforge.app.feature.writer

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.tagforge.app.core.security.BiometricHelper
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCapsule
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.core.wifi.WifiSecurityType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WifiWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val context = LocalContext.current
    var showPassword by remember { mutableStateOf(false) }
    var showQrCamera by remember { mutableStateOf(false) }
    var isManualWifiExpanded by rememberSaveable { mutableStateOf(false) }
    var isVaultListExpanded by rememberSaveable { mutableStateOf(false) }

    val wifiPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshWifiEnvironment(autoFillIfBlank = false)
    }

    val cameraPermToast = tr(
        "Нужно разрешение камеры для сканирования Wi-Fi QR",
        "Camera permission is required to scan Wi-Fi QR"
    )
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showQrCamera = true
        } else {
            Toast.makeText(context, cameraPermToast, Toast.LENGTH_SHORT).show()
        }
    }

    val screenshotPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importWifiQrFromScreenshot(uri)
        }
    }

    fun requestWifiScan() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.NEARBY_WIFI_DEVICES
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        wifiPermissionsLauncher.launch(perms)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Import password via Android / Samsung "Поделиться Wi-Fi" QR (Direct Share, Screenshot, or Camera)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            val openWifiErrText = tr("Не удалось открыть настройки Wi-Fi", "Failed to open Wi-Fi settings")
            LiquidGlassSectionHeader(
                title = tr("Взять пароль из QR «Поделиться Wi-Fi»", "Import Password from \"Share Wi-Fi\" QR"),
                subtitle = tr(
                    "Откройте настройки Wi-Fi → ⚙ у сети → QR-код → «Поделиться» → TagForge",
                    "Open Wi-Fi Settings → ⚙ on network → QR Code → Share → TagForge"
                )
            )
            Spacer(Modifier.height(10.dp))
            LiquidGlassSecondaryButton(
                text = tr("Открыть настройки Wi-Fi (для QR)", "Open Wi-Fi Settings (for QR)"),
                icon = Icons.Rounded.QrCode2,
                accentColor = LiquidColors.AccentEmerald,
                onClick = {
                    runCatching {
                        val wifiIntent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(wifiIntent)
                    }.onFailure {
                        Toast.makeText(context, openWifiErrText, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassSecondaryButton(
                    text = tr("Из скриншота", "From Screenshot"),
                    icon = Icons.Rounded.ImageSearch,
                    accentColor = LiquidColors.AccentCyan,
                    onClick = {
                        screenshotPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassSecondaryButton(
                    text = tr("Камерой QR", "Camera QR"),
                    icon = Icons.Rounded.QrCodeScanner,
                    accentColor = LiquidColors.AccentViolet,
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Current connected Wi-Fi auto-detection card (right above manual credentials editor!)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = state.nearbyNetworks.isNotEmpty()) {
                        viewModel.toggleWifiNearbyExpanded()
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Текущая Wi-Fi сеть", "Current Wi-Fi Network"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = if (state.nearbyNetworks.isNotEmpty()) {
                            if (state.wifiNearbyExpanded) {
                                tr(
                                    "Нажмите, чтобы свернуть сети рядом (${state.nearbyNetworks.size})",
                                    "Tap to collapse nearby networks (${state.nearbyNetworks.size})"
                                )
                            } else {
                                tr(
                                    "Сети рядом скрыты (${state.nearbyNetworks.size}) — нажмите, чтобы развернуть",
                                    "Nearby networks hidden (${state.nearbyNetworks.size}) — tap to expand"
                                )
                            }
                        } else {
                            tr("Автоопределение SSID и шифрования", "Auto-detects SSID & security")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.nearbyNetworks.isNotEmpty()) {
                        Icon(
                            imageVector = if (state.wifiNearbyExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = tr("Свернуть или развернуть сети рядом", "Toggle nearby networks"),
                            tint = LiquidColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = ::requestWifiScan) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = tr("Обновить Wi-Fi", "Refresh Wi-Fi"),
                            tint = LiquidColors.AccentCyan
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            val current = state.currentWifi
            if (current != null && !current.ssid.isNullOrBlank()) {
                val isCurrentSelected = state.wifiSsid == current.ssid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(LiquidColors.AccentCyan.copy(alpha = if (isCurrentSelected) 0.22f else 0.14f))
                        .border(
                            width = 1.dp,
                            color = LiquidColors.AccentCyan.copy(alpha = if (isCurrentSelected) 0.72f else 0.45f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            if (isCurrentSelected) {
                                viewModel.clearWifiSelection()
                            } else {
                                viewModel.applyCurrentWifi()
                                // Collapse other nearby networks so they don't clutter the screen
                                if (state.nearbyNetworks.isNotEmpty()) {
                                    viewModel.setWifiNearbyExpanded(false)
                                }
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = LiquidColors.AccentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = current.ssid,
                            style = MaterialTheme.typography.titleSmall,
                            color = LiquidColors.TextPrimary
                        )
                        Text(
                            text = "${current.security.displayName} • " +
                                if (isCurrentSelected) {
                                    tr("Выбрано (нажмите, чтобы сбросить)", "Selected (tap to clear)")
                                } else {
                                    tr("Нажмите, чтобы подставить", "Tap to autofill")
                                },
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextSecondary
                        )
                    }
                    if (isCurrentSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Сбросить выбранную сеть", "Clear selected network"),
                            tint = LiquidColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        LiquidGlassBadge(tr("Подключено", "Connected"), LiquidColors.AccentEmerald)
                    }
                }
            } else {
                Text(
                    text = state.wifiInfoMessage ?: tr(
                        "Нажмите «Определить Wi-Fi», чтобы считать SSID текущей сети и список сетей рядом.",
                        "Tap \"Detect Wi-Fi\" to read the current SSID and scan nearby networks."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidColors.TextMuted
                )
                Spacer(Modifier.height(8.dp))
                LiquidGlassSecondaryButton(
                    text = if (state.isScanningWifi) tr("Поиск сетей...", "Scanning...") else tr("Определить Wi-Fi и сети рядом", "Detect Wi-Fi & Nearby"),
                    icon = Icons.Rounded.Wifi,
                    onClick = ::requestWifiScan,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Collapsible Nearby Wi-Fi chips (hidden smoothly when collapsed)
            if (state.nearbyNetworks.isNotEmpty()) {
                AnimatedVisibility(visible = state.wifiNearbyExpanded) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Сети рядом (${state.nearbyNetworks.size})", "Nearby Networks (${state.nearbyNetworks.size})"),
                                style = MaterialTheme.typography.labelMedium,
                                color = LiquidColors.TextSecondary
                            )
                            if (state.wifiSsid.isNotBlank() || state.wifiPassword.isNotBlank()) {
                                LiquidGlassCapsule(
                                    onClick = viewModel::clearWifiSelection,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = tr("Сбросить Wi-Fi", "Reset Wi-Fi"),
                                            tint = LiquidColors.TextSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = tr("Сбросить", "Reset"),
                                            color = LiquidColors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.nearbyNetworks.take(8).forEach { net ->
                                val band = if (net.bandLabel.isNotBlank()) " · ${net.bandLabel}" else ""
                                val isSelected = state.wifiSsid == net.ssid
                                LiquidGlassChip(
                                    label = "${net.ssid}$band",
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) viewModel.clearWifiSelection()
                                        else viewModel.selectNearbyNetwork(net)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Collapsible WSC Credentials Editor ("Ввести вручную" collapsed by default)
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val hasCredentials = state.wifiSsid.isNotBlank() || state.wifiPassword.isNotBlank()
            val needsPassword = state.wifiSsid.isNotBlank() &&
                state.wifiSecurity.requiresPassword &&
                state.wifiPassword.isBlank()
            val isReady = state.wifiSsid.isNotBlank() && !needsPassword

            val collapsedSubtitle = when {
                state.wifiSsid.isBlank() -> tr(
                    "SSID, шифрование и пароль",
                    "SSID, security & password"
                )
                isReady -> tr(
                    "«${state.wifiSsid}» · ${state.wifiSecurity.displayName} · готово",
                    "\"${state.wifiSsid}\" · ${state.wifiSecurity.displayName} · ready"
                )
                else -> tr(
                    "«${state.wifiSsid}» · ${state.wifiSecurity.displayName} · нужен пароль",
                    "\"${state.wifiSsid}\" · ${state.wifiSecurity.displayName} · password needed"
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isManualWifiExpanded = !isManualWifiExpanded }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isReady -> LiquidColors.AccentEmerald.copy(alpha = 0.18f)
                                needsPassword -> LiquidColors.AccentAmber.copy(alpha = 0.18f)
                                else -> LiquidColors.AccentCyan.copy(alpha = 0.14f)
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                isReady -> LiquidColors.AccentEmerald.copy(alpha = 0.50f)
                                needsPassword -> LiquidColors.AccentAmber.copy(alpha = 0.50f)
                                else -> LiquidColors.BorderSubtle
                            },
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = when {
                            isReady -> LiquidColors.AccentEmerald
                            needsPassword -> LiquidColors.AccentAmber
                            else -> LiquidColors.AccentCyan
                        },
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isManualWifiExpanded) {
                            tr("Параметры Wi-Fi", "Wi-Fi Parameters")
                        } else {
                            tr("Ввести вручную", "Enter Manually")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = LiquidColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = collapsedSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isReady -> LiquidColors.AccentEmerald
                            needsPassword -> LiquidColors.AccentAmber
                            else -> LiquidColors.TextMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasCredentials) {
                    IconButton(
                        onClick = viewModel::clearWifiSelection,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Сбросить Wi-Fi", "Reset Wi-Fi"),
                            tint = LiquidColors.AccentCrimson.copy(alpha = 0.85f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (isManualWifiExpanded) {
                        Icons.Rounded.KeyboardArrowUp
                    } else {
                        Icons.Rounded.KeyboardArrowDown
                    },
                    contentDescription = tr("Раскрыть или свернуть параметры Wi-Fi", "Toggle Wi-Fi parameters"),
                    tint = LiquidColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(
                visible = isManualWifiExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val focusManager = LocalFocusManager.current
                val passwordFocusRequester = remember { FocusRequester() }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(12.dp))

                    LiquidGlassTextField(
                        value = state.wifiSsid,
                        onValueChange = viewModel::onWifiSsidChange,
                        label = tr("Имя сети (SSID)", "Network Name (SSID)"),
                        placeholder = tr("Например: Home_5G", "e.g. Home_5G"),
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (state.wifiSecurity.requiresPassword) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { runCatching { passwordFocusRequester.requestFocus() } },
                            onDone = { focusManager.clearFocus() }
                        ),
                        trailingIcon = if (state.wifiSsid.isNotEmpty()) {
                            {
                                IconButton(onClick = { viewModel.onWifiSsidChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("Очистить SSID", "Clear SSID"),
                                        tint = LiquidColors.TextMuted
                                    )
                                }
                            }
                        } else null
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = tr("Тип шифрования", "Security Type"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WifiSecurityType.entries.forEach { sec ->
                            LiquidGlassChip(
                                label = sec.displayName,
                                selected = state.wifiSecurity == sec,
                                onClick = { viewModel.onWifiSecurityChange(sec) }
                            )
                        }
                    }

                    if (state.wifiSecurity.requiresPassword) {
                        Spacer(Modifier.height(10.dp))
                        LiquidGlassTextField(
                            value = state.wifiPassword,
                            onValueChange = viewModel::onWifiPasswordChange,
                            label = tr("Пароль Wi-Fi", "Wi-Fi Password"),
                            placeholder = tr("Введите или импортируйте из QR", "Enter or import from QR"),
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { focusManager.clearFocus() }
                            ),
                            focusRequester = passwordFocusRequester,
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = tr("Показать пароль", "Show password"),
                                        tint = LiquidColors.TextMuted
                                    )
                                }
                            }
                        )
                    }

                    val currentInVault = state.wifiSsid.isNotBlank() &&
                        state.savedWifiNetworks.any { it.ssid.equals(state.wifiSsid.trim(), ignoreCase = true) }
                    Spacer(Modifier.height(12.dp))
                    LiquidGlassSecondaryButton(
                        text = if (currentInVault) {
                            tr("Обновить в сейфе", "Update in Vault")
                        } else {
                            tr("Сохранить в сейф", "Save to Vault")
                        },
                        icon = Icons.Rounded.BookmarkAdd,
                        accentColor = LiquidColors.AccentEmerald,
                        enabled = state.wifiSsid.isNotBlank(),
                        onClick = {
                            viewModel.saveCurrentWifiToVault()
                            isVaultListExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Encrypted Wi-Fi Vault (Android Keystore AES-256-GCM + BiometricPrompt)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            val trimmedSsid = state.wifiSsid.trim()
            val hasSsid = trimmedSsid.isNotEmpty()
            val needsPasswordForVault = hasSsid &&
                state.wifiSecurity.requiresPassword &&
                state.wifiPassword.isBlank()
            val isCurrentAlreadyInVault = hasSsid &&
                state.savedWifiNetworks.any { it.ssid.equals(trimmedSsid, ignoreCase = true) }
            val activeVaultEntry = state.savedWifiNetworks.firstOrNull { entry ->
                trimmedSsid.equals(entry.ssid, ignoreCase = true) &&
                    (!entry.security.requiresPassword || state.wifiPassword.isNotBlank())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = state.savedWifiNetworks.isNotEmpty()) {
                        isVaultListExpanded = !isVaultListExpanded
                    }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Защищённый сейф сетей", "Encrypted Wi-Fi Vault"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                    Text(
                        text = when {
                            state.savedWifiNetworks.isEmpty() -> tr(
                                "Шифрование AES-256 и защита биометрией",
                                "AES-256 encryption & biometric protection"
                            )
                            isVaultListExpanded -> tr(
                                "Нажмите, чтобы свернуть сохранённые сети (${state.savedWifiNetworks.size})",
                                "Tap to collapse saved networks (${state.savedWifiNetworks.size})"
                            )
                            activeVaultEntry != null -> tr(
                                "Из сейфа: «${activeVaultEntry.ssid}» · нажмите, чтобы открыть список",
                                "From vault: \"${activeVaultEntry.ssid}\" · tap to expand"
                            )
                            else -> tr(
                                "Сохранённые сети скрыты (${state.savedWifiNetworks.size}) — нажмите, чтобы раскрыть",
                                "Saved networks hidden (${state.savedWifiNetworks.size}) — tap to expand"
                            )
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (!isVaultListExpanded && activeVaultEntry != null) {
                            LiquidColors.AccentEmerald
                        } else {
                            LiquidColors.TextMuted
                        }
                    )
                }
                if (state.savedWifiNetworks.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    LiquidColors.AccentEmerald.copy(
                                        alpha = if (LiquidColors.IsLight) 0.13f else 0.18f
                                    )
                                )
                                .border(
                                    1.dp,
                                    LiquidColors.AccentEmerald.copy(
                                        alpha = if (LiquidColors.IsLight) 0.42f else 0.55f
                                    ),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${state.savedWifiNetworks.size}",
                                style = MonoCodeStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LiquidColors.AccentEmerald
                                )
                            )
                        }
                        Icon(
                            imageVector = if (isVaultListExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = tr("Свернуть или раскрыть сейф", "Toggle saved networks"),
                            tint = LiquidColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Direct vault save / add button right inside the Vault card so users never have to hunt in "Enter Manually"
            when {
                hasSsid && !needsPasswordForVault -> {
                    LiquidGlassSecondaryButton(
                        text = if (isCurrentAlreadyInVault) {
                            tr("Обновить «$trimmedSsid» в сейфе", "Update \"$trimmedSsid\" in Vault")
                        } else {
                            tr("Сохранить «$trimmedSsid» в сейф", "Save \"$trimmedSsid\" to Vault")
                        },
                        icon = Icons.Rounded.BookmarkAdd,
                        accentColor = LiquidColors.AccentEmerald,
                        onClick = {
                            viewModel.saveCurrentWifiToVault()
                            isVaultListExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                hasSsid && needsPasswordForVault -> {
                    LiquidGlassSecondaryButton(
                        text = tr("Ввести пароль для «$trimmedSsid» и сохранить", "Enter password for \"$trimmedSsid\" & save"),
                        icon = Icons.Rounded.Edit,
                        accentColor = LiquidColors.AccentAmber,
                        onClick = { isManualWifiExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                else -> {
                    LiquidGlassSecondaryButton(
                        text = tr("Добавить сеть в сейф", "Add Network to Vault"),
                        icon = Icons.Rounded.BookmarkAdd,
                        accentColor = LiquidColors.AccentCyan,
                        onClick = { isManualWifiExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (state.savedWifiNetworks.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = LiquidColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tr(
                            "Сохранённых сетей пока нет. Импортируйте QR, выберите сеть выше или добавьте вручную — пароль зашифруется аппаратным ключом Android Keystore.",
                            "No saved networks yet. Import a QR, pick a network above, or add manually — the password is encrypted with an Android Keystore hardware key."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidColors.TextMuted
                    )
                }
            } else {
                val bioTitlePrefix = tr("Доступ к паролю ", "Unlock password for ")
                val bioSubtitle = tr(
                    "Подтвердите личность, чтобы открыть пароль",
                    "Authenticate to unlock password"
                )
                val tapToUnlockLabel = tr("Нажмите, чтобы расшифровать и подставить", "Tap to unlock & fill")
                val activeInVaultLabel = tr("Подставлено для записи / Touch Share", "Loaded for write / Touch Share")
                AnimatedVisibility(
                    visible = isVaultListExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.savedWifiNetworks.forEach { entry ->
                            val isLoadedFromVault = trimmedSsid.equals(entry.ssid, ignoreCase = true) &&
                                (!entry.security.requiresPassword || state.wifiPassword.isNotBlank())
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isLoadedFromVault) {
                                            LiquidColors.AccentEmerald.copy(alpha = if (LiquidColors.IsLight) 0.13f else 0.18f)
                                        } else {
                                            LiquidColors.SurfaceSubtle
                                        }
                                    )
                                    .border(
                                        width = if (isLoadedFromVault) 1.3.dp else 1.dp,
                                        color = if (isLoadedFromVault) {
                                            LiquidColors.AccentEmerald.copy(alpha = 0.65f)
                                        } else {
                                            LiquidColors.BorderSubtle
                                        },
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        val activity = context.findFragmentActivity()
                                        if (activity != null && entry.requiresBiometricReveal) {
                                            BiometricHelper.authenticate(
                                                activity = activity,
                                                title = "$bioTitlePrefix«${entry.ssid}»",
                                                subtitle = bioSubtitle,
                                                onSuccess = { viewModel.fillFromSavedVault(entry.id) },
                                                onError = { msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        } else {
                                            viewModel.fillFromSavedVault(entry.id)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isLoadedFromVault) Icons.Rounded.CheckCircle else Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = LiquidColors.AccentEmerald,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.ssid,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LiquidColors.TextPrimary,
                                            fontWeight = if (isLoadedFromVault) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isLoadedFromVault) {
                                            LiquidGlassBadge(tr("В сейфе", "Saved"), LiquidColors.AccentEmerald)
                                        }
                                    }
                                    Text(
                                        text = "${entry.security.displayName} • " +
                                            if (isLoadedFromVault) activeInVaultLabel else tapToUnlockLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLoadedFromVault) LiquidColors.AccentEmerald else LiquidColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteSavedWifi(entry.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = tr("Удалить", "Delete"),
                                        tint = LiquidColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrCamera) {
        QrCameraScannerDialog(
            onWifiQrDetected = { qrData ->
                showQrCamera = false
                viewModel.applyWifiQr(qrData)
            },
            onDismiss = { showQrCamera = false }
        )
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
