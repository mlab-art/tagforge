package com.tagforge.app.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tagforge.app.BuildConfig
import com.tagforge.app.core.smarthome.NativeYandexLoginResult
import com.tagforge.app.core.smarthome.YandexNativeAuthBridge
import com.tagforge.app.core.smarthome.YandexOAuthHelper
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.yandex.authsdk.YandexAuthLoginOptions
import com.yandex.authsdk.YandexAuthOptions
import com.yandex.authsdk.YandexAuthResult
import com.yandex.authsdk.YandexAuthSdk
import com.yandex.authsdk.internal.strategy.LoginType
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YandexSmartHomeConnectCard(
    repository: YandexSmartHomeRepository,
    modifier: Modifier = Modifier,
    elevated: Boolean = false
) {
    val state by repository.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = LocalAppLanguage.current

    var clientIdInput by remember(state.clientId) { mutableStateOf(state.clientId) }
    var showClientIdOverride by remember { mutableStateOf(!state.hasBuiltInClientId) }
    var showGuide by remember { mutableStateOf(false) }
    var showManualToken by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }
    var didAutoRefreshEmpty by remember { mutableStateOf(false) }
    var nativeLoginError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.isConnected) {
        if (state.isConnected) {
            tokenInput = ""
            showManualToken = false
            nativeLoginError = null
            if (state.devices.isEmpty() && state.scenarios.isEmpty() && !state.isSyncing && !didAutoRefreshEmpty) {
                didAutoRefreshEmpty = true
                repository.refreshHome()
            }
        } else {
            didAutoRefreshEmpty = false
        }
    }

    val appPackageName = context.packageName
    val appFingerprints = remember(context) { YandexNativeAuthBridge.getAppSigningFingerprints(context) }
    val copiedPkgToast = tr("Скопировано: $appPackageName", "Copied: $appPackageName")
    val copiedSha256Toast = tr("SHA-256 скопирован", "SHA-256 copied")
    val browserErrToast = tr("Не удалось открыть браузер", "Could not open browser")
    val nativeRejectTemplate = tr(
        "OAuth-вход отклонён — проверьте в oauth.yandex.ru, что выбрано «Для авторизации пользователей», указаны пакет $appPackageName и SHA-256 из инструкции ниже.",
        "OAuth sign-in was rejected — verify \"For user authentication\", package $appPackageName, and the SHA-256 fingerprint below in oauth.yandex.ru."
    )

    fun copyToClipboard(label: String, value: String, toastMessage: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
    }

    val nativeYandexApp = remember(context) { YandexNativeAuthBridge.findVerifiedYandexApp(context) }
    val yandexAuthSdk = remember(context) {
        runCatching { YandexAuthSdk.create(YandexAuthOptions(context.applicationContext)) }.getOrNull()
    }

    fun launchBrowserTokenPage(clientId: String) {
        val authUrl = YandexOAuthHelper.buildTokenBrowserUrl(clientId)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)))
        }.onFailure {
            Toast.makeText(context, browserErrToast, Toast.LENGTH_SHORT).show()
        }
    }

    // 1. Official YandexAuthSdk launcher (used when BuildConfig.YANDEX_OAUTH_CLIENT_ID is active)
    val sdkAuthLauncher = rememberLauncherForActivityResult(
        contract = remember(yandexAuthSdk) {
            yandexAuthSdk?.contract ?: YandexAuthSdk.create(YandexAuthOptions(context.applicationContext)).contract
        }
    ) { result ->
        when (result) {
            is YandexAuthResult.Success -> {
                nativeLoginError = null
                scope.launch { repository.connectWithToken(result.token.value) }
            }
            is YandexAuthResult.Failure -> {
                nativeLoginError = nativeRejectTemplate
                showGuide = true
            }
            YandexAuthResult.Cancelled -> Unit
        }
    }

    // 2. Native Yandex app launcher for runtime user-supplied Client IDs
    val nativeIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        when (val parsed = YandexNativeAuthBridge.parseNativeActivityResult(activityResult.resultCode, activityResult.data)) {
            is NativeYandexLoginResult.Success -> {
                nativeLoginError = null
                scope.launch { repository.connectWithToken(parsed.token) }
            }
            is NativeYandexLoginResult.Failure -> {
                nativeLoginError = nativeRejectTemplate
                showGuide = true
            }
            NativeYandexLoginResult.Cancelled -> Unit
        }
    }

    LiquidGlassCard(modifier = modifier.fillMaxWidth(), elevated = elevated) {
        LiquidGlassSectionHeader(
            title = tr("Умные устройства (OAuth)", "Smart Devices (OAuth)"),
            subtitle = tr(
                "Запуск ваших сценариев и управление техникой по касанию NFC (свет, розетки, колонка, климат, пылесос)",
                "Run your scenarios and control smart devices via NFC tap (lights, outlets, speaker, climate, vacuum)"
            ),
            trailing = if (state.isConnected) {
                {
                    LiquidGlassBadge(tr("Подключено", "Connected"), LiquidColors.AccentEmerald)
                }
            } else null
        )

        Spacer(Modifier.height(10.dp))

        if (state.isConnected) {
            // Connected summary box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LiquidColors.AccentEmerald.copy(alpha = if (LiquidColors.IsLight) 0.10f else 0.14f))
                    .border(1.dp, LiquidColors.AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LiquidColors.AccentEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tr(
                            "Устройств: ${state.devices.size} · Сценариев: ${state.scenarios.size}",
                            "Devices: ${state.devices.size} · Scenarios: ${state.scenarios.size}"
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = LiquidColors.TextPrimary
                    )
                }
                if (state.devices.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.devices.take(6).forEach { dev ->
                            val badgeAccent = if (dev.isDirectControllable) {
                                LiquidColors.AccentCyan
                            } else {
                                LiquidColors.AccentViolet
                            }
                            val badgeLabel = buildString {
                                append(dev.name)
                                if (dev.roomName.isNotBlank()) {
                                    append(" · ")
                                    append(dev.roomName)
                                }
                                if (!dev.isDirectControllable) {
                                    append(tr(lang, " (через сценарий)", " (via scenario)"))
                                }
                            }
                            LiquidGlassBadge(badgeLabel, badgeAccent)
                        }
                        if (state.devices.size > 6) {
                            LiquidGlassBadge("+${state.devices.size - 6}", LiquidColors.TextSecondary)
                        }
                    }
                    if (state.devices.none { it.isDirectControllable }) {
                        Text(
                            text = tr(
                                "Умные колонки управляются через сценарии (создайте сценарий в вашем приложении для техники и нажмите «Обновить»).",
                                "Smart speakers are controlled via scenarios (create one in your device app and tap Refresh)."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextSecondary
                        )
                    }
                } else if (state.scenarios.isEmpty() && !state.isSyncing) {
                    Text(
                        text = tr(
                            "Сервер вернул пустой список. Проверьте, что вы вошли в тот же аккаунт, где настроены ваши устройства.",
                            "The server returned an empty list. Make sure you signed into the same account where your devices are configured."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.AccentAmber
                    )
                }
                Text(
                    text = tr(
                        "Токен зашифрован в Android Keystore и никогда не записывается на NFC-метки.",
                        "OAuth token is encrypted in Android Keystore and never written to NFC tags."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = LiquidColors.TextSecondary
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassSecondaryButton(
                    text = if (state.isSyncing) tr("Обновляем...", "Syncing...") else tr("Обновить", "Refresh"),
                    icon = Icons.Rounded.Refresh,
                    accentColor = LiquidColors.AccentCyan,
                    enabled = !state.isSyncing,
                    onClick = { scope.launch { repository.refreshHome() } },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassSecondaryButton(
                    text = tr("Отключить", "Disconnect"),
                    icon = Icons.Rounded.Close,
                    accentColor = LiquidColors.AccentCrimson,
                    enabled = !state.isSyncing,
                    onClick = { repository.disconnect() },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // 1. Native Yandex ID SDK login (picks up installed Yandex apps) + seamless browser OAuth fallback
            if (nativeYandexApp != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(LiquidColors.AccentEmerald.copy(alpha = if (LiquidColors.IsLight) 0.10f else 0.14f))
                        .border(0.9.dp, LiquidColors.AccentEmerald.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LiquidColors.AccentEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = tr(
                            "На устройстве доступен быстрый OAuth-вход",
                            "Quick OAuth sign-in is available on this device"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.AccentEmerald
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            if (showClientIdOverride || !state.hasBuiltInClientId) {
                LiquidGlassTextField(
                    value = clientIdInput,
                    onValueChange = {
                        clientIdInput = it
                        nativeLoginError = null
                        repository.saveClientId(it)
                    },
                    label = tr("OAuth Client ID", "OAuth Client ID"),
                    placeholder = "a1b2c3d4e5f6...",
                    supportingText = tr(
                        "Публичный Client ID вашего OAuth-приложения",
                        "Public Client ID of your OAuth application"
                    )
                )
                Spacer(Modifier.height(8.dp))
            }

            val useBuiltInSdk = state.hasBuiltInClientId &&
                clientIdInput.trim().equals(BuildConfig.YANDEX_OAUTH_CLIENT_ID.trim(), ignoreCase = true)

            LiquidGlassPrimaryButton(
                text = when {
                    state.isSyncing -> tr("Подключаем...", "Connecting...")
                    nativeYandexApp != null || useBuiltInSdk -> tr("Подключить по OAuth", "Connect via OAuth")
                    else -> tr("Получить токен в браузере", "Get Token in Browser")
                },
                icon = Icons.AutoMirrored.Rounded.Login,
                accentStart = LiquidColors.AccentViolet,
                accentEnd = LiquidColors.OrbSapphire,
                enabled = clientIdInput.trim().isNotEmpty() && !state.isSyncing,
                onClick = {
                    val id = clientIdInput.trim()
                    nativeLoginError = null
                    repository.saveClientId(id)
                    when {
                        useBuiltInSdk -> {
                            runCatching {
                                sdkAuthLauncher.launch(YandexAuthLoginOptions(LoginType.NATIVE))
                            }.onFailure {
                                nativeLoginError = nativeRejectTemplate
                                showGuide = true
                            }
                        }
                        nativeYandexApp != null -> {
                            val intent = YandexNativeAuthBridge.buildNativeLoginIntent(nativeYandexApp.packageName, id)
                            runCatching {
                                nativeIntentLauncher.launch(intent)
                            }.onFailure {
                                nativeLoginError = nativeRejectTemplate
                                showGuide = true
                            }
                        }
                        else -> {
                            showManualToken = true
                            launchBrowserTokenPage(id)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            // Collapsible 1-minute setup guide with 1-tap package & SHA-1 / SHA-256 copy pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LiquidColors.SurfaceSubtle)
                    .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showGuide = !showGuide },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = LiquidColors.AccentAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Как получить Client ID за 1 минуту", "How to get a Client ID (1 min)"),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextPrimary
                        )
                    }
                    Icon(
                        imageVector = if (showGuide) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = LiquidColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = showGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr(
                                "1. Откройте oauth.yandex.ru/client/new и выберите «Для авторизации пользователей» (пункт «Для доступа к API» выбирать не нужно)\n2. Прохождение дополнительной верификации не требуется — этот шаг можно пропустить. Укажите название (например, TagForge) и любую картинку для иконки (до 1 МБ) → «Продолжить»\n3. Поставьте галочку «Android-приложение», вставьте пакет и SHA-256 кнопками ниже → «Продолжить»\n4. В правах доступа раскройте «Дополнительные» и отметьте iot:view и iot:control\n5. Скопируйте полученный Client ID в поле выше и нажмите «Подключить по OAuth»",
                                "1. Open oauth.yandex.ru/client/new and choose \"For user authentication\" (do not pick \"For API access\")\n2. Additional verification is not required — you can skip that step. Enter any app name (e.g. TagForge) and upload any icon image (< 1 MB) → Continue\n3. Check \"Android app\", paste the package name and SHA-256 below → Continue\n4. Under Permissions → Additional, enable iot:view and iot:control\n5. Paste the generated Client ID above and tap \"Connect via OAuth\""
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextMuted,
                            lineHeight = 17.sp
                        )
                        LiquidGlassSecondaryButton(
                            text = tr("Открыть oauth.yandex.ru", "Open oauth.yandex.ru"),
                            icon = Icons.Rounded.OpenInBrowser,
                            accentColor = LiquidColors.AccentCyan,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(YandexOAuthHelper.OAUTH_CONSOLE_URL))
                                    )
                                }.onFailure {
                                    Toast.makeText(context, browserErrToast, Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OAuthCopyValuePill(
                            label = tr("Пакет", "Package"),
                            displayValue = appPackageName,
                            onClick = { copyToClipboard("Package Name", appPackageName, copiedPkgToast) }
                        )
                        if (appFingerprints != null) {
                            OAuthCopyValuePill(
                                label = "SHA-256",
                                displayValue = abbreviateFingerprint(appFingerprints.sha256),
                                onClick = { copyToClipboard("SHA-256", appFingerprints.sha256, copiedSha256Toast) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // 2. Fallback: Paste OAuth token directly
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LiquidColors.SurfaceSubtle)
                    .border(0.8.dp, LiquidColors.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showManualToken = !showManualToken },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VpnKey,
                            contentDescription = null,
                            tint = LiquidColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr("Или вставить OAuth-токен вручную", "Or paste OAuth token manually"),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextSecondary
                        )
                    }
                    Icon(
                        imageVector = if (showManualToken) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = LiquidColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(visible = showManualToken) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = tr("OAuth-токен или ссылка с access_token", "OAuth token or redirect URL"),
                            placeholder = "y0_AgAA... / https://...#access_token=...",
                            visualTransformation = PasswordVisualTransformation()
                        )
                        LiquidGlassSecondaryButton(
                            text = if (state.isSyncing) tr("Проверяем...", "Checking...") else tr("Подключить по токену", "Connect with Token"),
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = LiquidColors.AccentEmerald,
                            enabled = tokenInput.isNotBlank() && !state.isSyncing,
                            onClick = { scope.launch { repository.connectWithToken(tokenInput) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Live status or error feedback
        val error = nativeLoginError ?: state.errorMessage
        val status = state.statusMessage
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = LiquidColors.AccentCrimson,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = error,
                    style = MaterialTheme.typography.labelSmall,
                    color = LiquidColors.AccentCrimson
                )
            }
        } else if (!status.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.AccentEmerald
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = tr(
                "Независимый клиент. Не связан с правообладателями сторонних сервисов; подключение выполняется через ваш собственный OAuth Client ID.",
                "Independent client. Not affiliated with third-party service owners; connection uses your own OAuth Client ID."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = LiquidColors.TextMuted,
            lineHeight = 15.sp
        )
    }
}

@Composable
fun YandexSmartHomeConnectDialog(
    repository: YandexSmartHomeRepository,
    onDismiss: () -> Unit
) {
    val state by repository.state.collectAsStateWithLifecycle()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            YandexSmartHomeConnectCard(
                repository = repository,
                elevated = true
            )
            LiquidGlassSecondaryButton(
                text = if (state.isConnected) tr("Готово, вернуться к сценарию", "Done, back to scenario") else tr("Закрыть", "Close"),
                icon = if (state.isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                accentColor = if (state.isConnected) LiquidColors.AccentEmerald else LiquidColors.AccentCrimson,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun abbreviateFingerprint(fp: String): String =
    if (fp.length > 26) "${fp.take(14)}…${fp.takeLast(8)}" else fp

@Composable
private fun OAuthCopyValuePill(
    label: String,
    displayValue: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LiquidColors.CardBase)
            .border(1.dp, LiquidColors.BorderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted
            )
            Text(
                text = displayValue,
                style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextPrimary),
                maxLines = 1
            )
        }
        Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = label,
            tint = LiquidColors.AccentCyan,
            modifier = Modifier.size(15.dp)
        )
    }
}
