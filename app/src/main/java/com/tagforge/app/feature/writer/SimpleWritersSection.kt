package com.tagforge.app.feature.writer

import android.Manifest
import android.util.LruCache
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.drawable.toBitmap
import com.tagforge.app.core.ndef.PaymentLinkCatalog
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppListFilter
import com.tagforge.app.core.ui.components.AlphabetIndexedList
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCapsule
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalHazeState
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(180)
    fun get(packageName: String): ImageBitmap? = synchronized(cache) { cache.get(packageName) }
    fun put(packageName: String, bitmap: ImageBitmap) = synchronized(cache) { cache.put(packageName, bitmap) }
}

@Composable
private fun AppLauncherIcon(
    packageName: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = AppIconMemoryCache.get(packageName),
        key1 = packageName
    ) {
        if (value == null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    context.packageManager
                        .getApplicationIcon(packageName)
                        .toBitmap(96, 96)
                        .asImageBitmap()
                }.getOrNull()
            }
            if (loaded != null) {
                AppIconMemoryCache.put(packageName, loaded)
                value = loaded
            }
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(shape)
            .background(LiquidColors.SurfaceSubtle)
            .border(0.8.dp, LiquidColors.BorderSubtle, shape),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = LiquidColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UriWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    var showUrlQrCamera by remember { mutableStateOf(false) }

    val cameraPermToast = tr(
        "Нужно разрешение камеры для сканирования QR-кода",
        "Camera permission is required to scan a QR code"
    )
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showUrlQrCamera = true
        } else {
            Toast.makeText(context, cameraPermToast, Toast.LENGTH_SHORT).show()
        }
    }
    val qrScreenshotLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importUrlQrFromScreenshot(uri)
        }
    }

    val paymentPresets = remember(lang) { PaymentLinkCatalog.presetsForLanguage(lang) }
    val detectedPayment = remember(state.uriInput) { PaymentLinkCatalog.detect(state.uriInput) }

    val schemes = listOf(
        "https://",
        "http://",
        "tel:",
        "mailto:",
        "sms:",
        "tg://resolve?domain=",
        "whatsapp://send?phone=",
        "homeassistant://navigate/"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Payments, Bank Transfers & Tips Presets + Payment QR Import (works on any iPhone/Android without TagForge!)
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            LiquidGlassSectionHeader(
                title = tr("Приём оплаты и чаевые", "Payments & Tips"),
                subtitle = tr(
                    "Работает на любом iPhone и Android без TagForge — на NFC-метке или через Touch Share",
                    "Works on any iPhone or Android without TagForge — NFC tag or Touch Share"
                ),
                trailing = detectedPayment?.takeIf { it.isComplete }?.let { detected ->
                    {
                        LiquidGlassBadge(
                            text = detected.provider.localizedTitle(lang),
                            color = LiquidColors.AccentEmerald
                        )
                    }
                }
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassSecondaryButton(
                    text = tr("QR из галереи", "QR from Gallery"),
                    icon = Icons.Rounded.ImageSearch,
                    accentColor = LiquidColors.AccentEmerald,
                    onClick = {
                        qrScreenshotLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassSecondaryButton(
                    text = tr("Камерой QR", "Camera QR"),
                    icon = Icons.Rounded.QrCodeScanner,
                    accentColor = LiquidColors.AccentCyan,
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = tr("Быстрые шаблоны оплаты", "Quick Payment Presets"),
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                paymentPresets.forEach { provider ->
                    val isSelected = detectedPayment?.provider == provider ||
                        state.uriInput.startsWith(provider.urlPrefix, ignoreCase = true)
                    LiquidGlassChip(
                        label = provider.localizedTitle(lang),
                        icon = Icons.Rounded.Payments,
                        selected = isSelected,
                        accentColor = LiquidColors.AccentEmerald,
                        onClick = { viewModel.applyPaymentPreset(provider) }
                    )
                }
            }

            AnimatedVisibility(visible = detectedPayment != null) {
                detectedPayment?.let { detected ->
                    val ready = detected.isComplete
                    val bannerAccent = if (ready) LiquidColors.AccentEmerald else LiquidColors.AccentCyan
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(bannerAccent.copy(alpha = if (LiquidColors.IsLight) 0.11f else 0.16f))
                            .border(1.dp, bannerAccent.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Payments,
                            contentDescription = null,
                            tint = bannerAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (ready) {
                                tr(
                                    "Платёжная ссылка ${detected.provider.localizedTitle(lang)} готова — записывайте на метку или передавайте касанием.",
                                    "${detected.provider.localizedTitle(lang)} payment link ready — write to an NFC tag or use Touch Share."
                                )
                            } else {
                                tr(
                                    "Выбран шаблон ${detected.provider.localizedTitle(lang)} — допишите свой ID ниже или импортируйте QR из банка.",
                                    "${detected.provider.localizedTitle(lang)} template selected — complete your ID below or import a QR code."
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = bannerAccent
                        )
                    }
                }
            }
        }

        // 2. Standard URL / Deep Link Editor (RTD_URI)
        val hasUriData = (state.uriInput.isNotBlank() && state.uriInput.trim() != "https://") ||
            state.uriAppendAar.isNotBlank()
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            LiquidGlassSectionHeader(
                title = "URL / Deep Link (RTD_URI)",
                subtitle = tr(
                    "Автоматическое сжатие префиксов NFC Forum экономит до 12 Б",
                    "NFC Forum URI prefix compression saves up to 12 B"
                ),
                trailing = if (hasUriData) {
                    {
                        QuickSectionClearButton(
                            contentDescription = tr("Очистить ссылку", "Clear URL"),
                            onClick = viewModel::clearUriSection
                        )
                    }
                } else null
            )
            Spacer(Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                schemes.forEach { scheme ->
                    LiquidGlassChip(
                        label = scheme.removeSuffix("?domain=").removeSuffix("?phone="),
                        selected = state.uriInput.startsWith(scheme, ignoreCase = true),
                        onClick = { viewModel.applyUriSchemePreset(scheme) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val focusManager = LocalFocusManager.current
            val uriAarFocusRequester = remember { FocusRequester() }

            LiquidGlassTextField(
                value = state.uriInput,
                onValueChange = viewModel::onUriChange,
                label = tr("Адрес URL или платёжная ссылка", "URL or Payment Link"),
                placeholder = detectedPayment?.provider?.placeholder ?: "https://example.com",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { runCatching { uriAarFocusRequester.requestFocus() } }
                ),
                leadingIcon = {
                    Icon(
                        imageVector = if (detectedPayment != null) Icons.Rounded.Payments else Icons.Rounded.Link,
                        contentDescription = null,
                        tint = if (detectedPayment != null) LiquidColors.AccentEmerald else LiquidColors.AccentCyan
                    )
                },
                trailingIcon = if (state.uriInput.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.onUriChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Очистить ссылку", "Clear URL"),
                                tint = LiquidColors.TextMuted
                            )
                        }
                    }
                } else null
            )

            Spacer(Modifier.height(10.dp))

            LiquidGlassTextField(
                value = state.uriAppendAar,
                onValueChange = viewModel::onUriAppendAarChange,
                label = tr("Опционально: привязать AAR-пакет", "Optional: attach AAR package"),
                placeholder = tr("Например: org.telegram.messenger", "e.g. org.telegram.messenger"),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                focusRequester = uriAarFocusRequester,
                trailingIcon = if (state.uriAppendAar.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.onUriAppendAarChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Сбросить пакет", "Clear package"),
                                tint = LiquidColors.TextMuted
                            )
                        }
                    }
                } else null,
                supportingText = if (detectedPayment != null) {
                    tr(
                        "Для платёжных ссылок оставьте пустым — так оплата откроется на iPhone и в любом банке Android",
                        "Leave blank for payment links so iPhone and any Android banking app can open it"
                    )
                } else {
                    tr(
                        "Заставляет Android открыть ссылку именно в выбранном приложении",
                        "Forces Android to open the link in this specific app"
                    )
                }
            )
        }
    }

    if (showUrlQrCamera) {
        UrlQrCameraScannerDialog(
            onUrlDetected = { parsedUrl ->
                showUrlQrCamera = false
                viewModel.applyUrlQr(parsedUrl)
            },
            onDismiss = { showUrlQrCamera = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val languages = listOf("ru" to "Русский (ru)", "en" to "English (en)", "de" to "Deutsch (de)", "fr" to "Français (fr)")

    val hasTextData = state.textInput.isNotBlank() || state.textAppendAar.isNotBlank()

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Текстовая запись (RTD_TEXT)", "Text Record (RTD_TEXT)"),
            subtitle = tr("Кодировка UTF-8 с указанием кода языка", "UTF-8 encoding with ISO language code"),
            trailing = if (hasTextData) {
                {
                    QuickSectionClearButton(
                        contentDescription = tr("Очистить текст", "Clear text"),
                        onClick = viewModel::clearTextSection
                    )
                }
            } else null
        )
        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            languages.forEach { (code, label) ->
                LiquidGlassChip(
                    label = label,
                    selected = state.textLanguage == code,
                    onClick = { viewModel.onTextLanguageChange(code) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.textInput,
            onValueChange = viewModel::onTextChange,
            label = tr("Текст для записи на метку", "Text to write onto tag"),
            placeholder = tr("Введите заметку, код или триггерный текст...", "Enter a note, code, or trigger text..."),
            singleLine = false,
            maxLines = 5
        )

        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.textAppendAar,
            onValueChange = viewModel::onTextAppendAarChange,
            label = tr("Опционально: открыть в приложении (AAR)", "Optional: open in app (AAR)"),
            placeholder = "com.tagforge.app",
            trailingIcon = if (state.textAppendAar.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.onTextAppendAarChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Сбросить приложение", "Clear app"),
                            tint = LiquidColors.TextMuted
                        )
                    }
                }
            } else null
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AarWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val lang = LocalAppLanguage.current
    var showFullAppsDialog by remember { mutableStateOf(false) }

    val userAppsCount = remember(state.installedApps) { state.installedApps.count { !it.isSystemApp } }
    val systemAppsCount = remember(state.installedApps) { state.installedApps.count { it.isSystemApp } }

    val filteredApps = remember(state.installedApps, state.appListFilter, state.appSearchQuery) {
        val byCategory = when (state.appListFilter) {
            AppListFilter.ALL -> state.installedApps
            AppListFilter.USER -> state.installedApps.filter { !it.isSystemApp }
            AppListFilter.SYSTEM -> state.installedApps.filter { it.isSystemApp }
        }
        val q = state.appSearchQuery.trim().lowercase()
        if (q.isEmpty()) byCategory
        else byCategory.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Запуск приложения (AAR)", "Launch App (AAR)"),
            subtitle = "Android Application Record (android.com:pkg)"
        )
        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.aarPackageInput,
            onValueChange = viewModel::onAarPackageChange,
            label = tr("Имя пакета (Package Name)", "Package Name"),
            placeholder = tr("Например: com.spotify.music", "e.g. com.spotify.music"),
            leadingIcon = {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = LiquidColors.AccentViolet)
            },
            trailingIcon = if (state.aarPackageInput.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.onAarPackageChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Сбросить", "Clear"), tint = LiquidColors.TextMuted)
                    }
                }
            } else null
        )

        Spacer(Modifier.height(12.dp))

        // 3 persistent category filters: All (default) / User / System (single full-width row, always fits)
        AppFilterSegmentedRow(
            allCount = state.installedApps.size,
            userCount = userAppsCount,
            systemCount = systemAppsCount,
            activeFilter = state.appListFilter,
            lang = lang,
            onSelectFilter = viewModel::selectAppListFilter
        )

        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.appSearchQuery,
            onValueChange = viewModel::onAppSearchChange,
            label = tr("Поиск среди приложений", "Search installed apps"),
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = LiquidColors.TextMuted)
            },
            trailingIcon = if (state.appSearchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.onAppSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Очистить", "Clear"), tint = LiquidColors.TextMuted)
                    }
                }
            } else null
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.appSearchQuery.isBlank()) {
                    tr(
                        "Приложения (${filteredApps.size}) · алфавит справа",
                        "Apps (${filteredApps.size}) · A–Z index on right"
                    )
                } else {
                    tr("Найдено: ${filteredApps.size}", "Found: ${filteredApps.size}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (filteredApps.size > 4) {
                Spacer(Modifier.width(8.dp))
                LiquidGlassCapsule(
                    onClick = { showFullAppsDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = null,
                            tint = LiquidColors.AccentCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = tr("На весь экран", "Full screen"),
                            color = LiquidColors.AccentCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredApps.isEmpty()) {
            Text(
                text = tr("Приложения не найдены", "No apps found"),
                style = MaterialTheme.typography.labelMedium,
                color = LiquidColors.TextMuted
            )
        } else {
            val listHeight = when {
                filteredApps.size <= 1 -> 68.dp
                filteredApps.size <= 4 -> (filteredApps.size * 66).dp
                else -> 320.dp
            }

            AlphabetIndexedList(
                items = filteredApps,
                key = { it.packageName },
                labelForLetter = { it.label },
                maxVisibleRailLabels = 16,
                accentColor = LiquidColors.AccentCyan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(listHeight)
            ) { app ->
                AppPickerRow(
                    app = app,
                    selected = state.aarPackageInput == app.packageName,
                    onClick = {
                        if (state.aarPackageInput == app.packageName) {
                            viewModel.onAarPackageChange("")
                        } else {
                            viewModel.onAarPackageChange(app.packageName)
                        }
                    }
                )
            }
        }
    }

    if (showFullAppsDialog) {
        FullAppsPickerDialog(
            allCount = state.installedApps.size,
            userCount = userAppsCount,
            systemCount = systemAppsCount,
            activeFilter = state.appListFilter,
            onSelectFilter = viewModel::selectAppListFilter,
            apps = filteredApps,
            selectedPackage = state.aarPackageInput,
            searchQuery = state.appSearchQuery,
            onSearchChange = viewModel::onAppSearchChange,
            onSelect = { pkg ->
                viewModel.onAarPackageChange(pkg)
                showFullAppsDialog = false
            },
            onDismiss = { showFullAppsDialog = false }
        )
    }
}

@Composable
private fun AppFilterSegmentedRow(
    allCount: Int,
    userCount: Int,
    systemCount: Int,
    activeFilter: AppListFilter,
    lang: AppLanguage,
    onSelectFilter: (AppListFilter) -> Unit
) {
    val palette = LocalTagForgePalette.current
    val segShape = RoundedCornerShape((14f * palette.cardCornerScale).dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AppListFilter.entries.forEach { filter ->
            val count = when (filter) {
                AppListFilter.ALL -> allCount
                AppListFilter.USER -> userCount
                AppListFilter.SYSTEM -> systemCount
            }
            val selected = activeFilter == filter
            val segWeight = if (lang == AppLanguage.ENGLISH) {
                1f
            } else {
                when (filter) {
                    AppListFilter.ALL -> 0.72f
                    AppListFilter.USER -> 1.34f
                    AppListFilter.SYSTEM -> 0.94f
                }
            }
            val borderCol = if (selected) {
                LiquidColors.AccentCyan.copy(alpha = if (palette.isLight) 0.70f else 0.80f)
            } else {
                palette.borderSubtle
            }
            val bgCol = if (selected) {
                LiquidColors.AccentCyan.copy(alpha = if (palette.isLight) 0.13f else 0.19f)
            } else {
                palette.surfaceSubtle
            }

            Column(
                modifier = Modifier
                    .weight(segWeight)
                    .clip(segShape)
                    .background(bgCol)
                    .border(1.dp, borderCol, segShape)
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = filter.localizedName(lang),
                    color = if (selected) {
                        if (palette.isLight) LiquidColors.AccentCyan else LiquidColors.TextPrimary
                    } else LiquidColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count",
                    style = MonoCodeStyle.copy(
                        fontSize = 10.sp,
                        color = if (selected) LiquidColors.AccentCyan else LiquidColors.TextMuted
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AppPickerRow(
    app: InstalledAppItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) LiquidColors.AccentCyan.copy(alpha = if (LiquidColors.IsLight) 0.13f else 0.20f)
                else LiquidColors.SurfaceSubtle
            )
            .border(
                width = 1.dp,
                color = if (selected) LiquidColors.AccentCyan.copy(alpha = 0.65f)
                else LiquidColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLauncherIcon(packageName = app.packageName)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleSmall,
                color = LiquidColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = app.packageName,
                style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Spacer(Modifier.width(6.dp))
            LiquidGlassBadge(tr("Выбрано", "Selected"), LiquidColors.AccentCyan)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FullAppsPickerDialog(
    allCount: Int,
    userCount: Int,
    systemCount: Int,
    activeFilter: AppListFilter,
    onSelectFilter: (AppListFilter) -> Unit,
    apps: List<InstalledAppItem>,
    selectedPackage: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            dialogWindow?.setDimAmount(0.45f)
        }

        CompositionLocalProvider(LocalHazeState provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(14.dp),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Выбор приложения (${apps.size})", "Select App (${apps.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            color = LiquidColors.TextPrimary
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    AppFilterSegmentedRow(
                        allCount = allCount,
                        userCount = userCount,
                        systemCount = systemCount,
                        activeFilter = activeFilter,
                        lang = lang,
                        onSelectFilter = onSelectFilter
                    )

                    Spacer(Modifier.height(8.dp))

                    LiquidGlassTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        label = tr("Поиск приложения", "Search app"),
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = LiquidColors.TextMuted)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("Очистить", "Clear"), tint = LiquidColors.TextMuted)
                                }
                            }
                        } else null
                    )

                    Spacer(Modifier.height(10.dp))

                    AlphabetIndexedList(
                        items = apps,
                        key = { it.packageName },
                        labelForLetter = { it.label },
                        maxVisibleRailLabels = 28,
                        accentColor = LiquidColors.AccentCyan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) { app ->
                        AppPickerRow(
                            app = app,
                            selected = selectedPackage == app.packageName,
                            onClick = { onSelect(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}
