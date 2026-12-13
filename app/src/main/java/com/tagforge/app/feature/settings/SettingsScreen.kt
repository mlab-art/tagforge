package com.tagforge.app.feature.settings

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tagforge.app.BuildConfig
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppListFilter
import com.tagforge.app.core.settings.AppThemeMode
import com.tagforge.app.core.automation.SystemRoutinesBridge
import com.tagforge.app.core.settings.UserPreferencesRepository
import com.tagforge.app.core.smarthome.YandexSmartHomeRepository
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassSwitchRow
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import com.tagforge.app.core.ui.theme.TagForgePalette
import com.tagforge.app.core.ui.theme.paletteForTheme
import com.tagforge.app.core.ui.theme.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    yandexSmartHome: YandexSmartHomeRepository,
    systemRoutinesBridge: SystemRoutinesBridge,
    modifier: Modifier = Modifier
) {
    val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle()
    val lang = LocalAppLanguage.current
    val byteUnit = tr("Б", "B")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = tr("Настройки", "Settings"),
                    style = MaterialTheme.typography.displaySmall,
                    color = LiquidColors.TextPrimary
                )
                Text(
                    text = tr(
                        "Авторские темы, экономия батареи, фильтры и язык",
                        "Bespoke themes, battery saving, defaults, and language"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidColors.TextMuted
                )
            }
        }

        // 1. Bespoke 5-theme gallery with live mini-UI previews
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                LiquidGlassSectionHeader(
                    title = tr("Тема оформления", "Appearance Theme"),
                    subtitle = tr(
                        "Меняет палитру, материалы карточек, геометрию и акценты",
                        "Transforms palette, card materials, geometry & accents"
                    )
                )
                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = prefs.themeMode == mode
                        ThemeOptionRow(
                            mode = mode,
                            lang = lang,
                            selected = selected,
                            onClick = { preferencesRepository.setThemeMode(mode) }
                        )
                    }
                }
            }
        }

        // 2. Saved writer & filter defaults
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                LiquidGlassSectionHeader(
                    title = tr("Фильтры и параметры по умолчанию", "Default Filters & Options"),
                    subtitle = tr(
                        "Все выбранные значения запоминаются при закрытии",
                        "All selected values are remembered automatically"
                    )
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = tr("Фильтр списка приложений (AAR)", "App Picker Filter (AAR)"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppListFilter.entries.forEach { filter ->
                        LiquidGlassChip(
                            label = filter.localizedName(lang),
                            selected = prefs.appListFilter == filter,
                            onClick = { preferencesRepository.setAppListFilter(filter) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = tr("Целевой чип счётчика байтов (по умолчанию)", "Default Target Chip for Byte Meter"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NtagTarget.entries.forEach { chip ->
                        LiquidGlassChip(
                            label = "${chip.displayName} (${chip.usableNdefBytes} $byteUnit)",
                            selected = prefs.defaultNtagTarget == chip,
                            onClick = { preferencesRepository.setDefaultNtagTarget(chip) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                LiquidGlassSwitchRow(
                    title = tr("Проверять метку после записи", "Verify tag after writing"),
                    subtitle = tr(
                        "Автоматическая верификация записанного NDEF",
                        "Automatically read back and verify written NDEF"
                    ),
                    checked = prefs.verifyAfterWrite,
                    onCheckedChange = preferencesRepository::setVerifyAfterWrite
                )

                LiquidGlassSwitchRow(
                    title = tr("Тихий запуск сценариев в фоне", "Silent background scenario run"),
                    subtitle = tr(
                        "Срабатывает без открытия окна TagForge, когда приложение закрыто",
                        "Runs NFC & widget scenarios invisibly without opening TagForge"
                    ),
                    checked = prefs.silentBackgroundScenarios,
                    onCheckedChange = preferencesRepository::setSilentBackgroundScenarios
                )

                LiquidGlassSwitchRow(
                    title = tr("История сканирований", "Scan history"),
                    subtitle = tr(
                        "Сохранять считанные метки и показывать список на главном экране",
                        "Save scanned tags and show scan history on the main screen"
                    ),
                    checked = prefs.scanHistoryEnabled,
                    onCheckedChange = preferencesRepository::setScanHistoryEnabled
                )

                LiquidGlassSwitchRow(
                    title = tr("Пароль меток NTAG", "NTAG tag password"),
                    subtitle = tr(
                        "Показывать кнопку «Пароль» в «Сканере» и обратимую защиту NTAG213/215/216 при записи",
                        "Show Password button in Scanner and reversible NTAG213/215/216 write protection in Writer"
                    ),
                    checked = prefs.ntagPasswordEnabled,
                    onCheckedChange = preferencesRepository::setNtagPasswordEnabled
                )

                LiquidGlassSwitchRow(
                    title = tr("Виброотклик при сканировании и записи", "Haptic feedback on scan & write"),
                    subtitle = tr(
                        "Короткая тактильная отдача при касании NFC-метки",
                        "Short tactile vibration when touching an NFC tag"
                    ),
                    checked = prefs.hapticEnabled,
                    onCheckedChange = preferencesRepository::setHapticEnabled
                )

                LiquidGlassSwitchRow(
                    title = tr("Показывать «Сети рядом» развёрнутыми", "Expand \"Nearby networks\" by default"),
                    subtitle = tr(
                        "Если выключено — список других Wi-Fi скрыт до нажатия",
                        "When off, other Wi-Fi networks stay collapsed until tapped"
                    ),
                    checked = prefs.wifiNearbyExpanded,
                    onCheckedChange = preferencesRepository::setWifiNearbyExpanded
                )
            }
        }

        // 2b. Yandex Smart Home («Дом с Алисой») integration
        item {
            YandexSmartHomeConnectCard(repository = yandexSmartHome)
        }

        // 2b+. Universal System Routines Bridge (Samsung Modes & Routines / MacroDroid / Tasker — NO debugging!)
        item {
            SystemRoutinesBridgeCard(
                bridge = systemRoutinesBridge,
                enabled = prefs.routinesBridgeEnabled,
                onToggleEnabled = preferencesRepository::setRoutinesBridgeEnabled
            )
        }

        // 3. Language selector (Русский / English)
        item {
            val currentPalette = LocalTagForgePalette.current
            val rowShape = RoundedCornerShape((18f * currentPalette.cardCornerScale).dp)

            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                LiquidGlassSectionHeader(
                    title = tr("Язык интерфейса", "App Language"),
                    subtitle = tr(
                        "Меняет язык всего приложения, виджета и формат полей визитки",
                        "Updates the entire app, home widget, and vCard field layout"
                    )
                )
                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { option ->
                        val selected = prefs.language == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(
                                    if (selected) LiquidColors.AccentCyan.copy(alpha = if (currentPalette.isLight) 0.11f else 0.16f)
                                    else LiquidColors.SurfaceSubtle
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) LiquidColors.AccentCyan.copy(alpha = 0.72f)
                                    else LiquidColors.BorderSubtle,
                                    shape = rowShape
                                )
                                .clickable { preferencesRepository.setLanguage(option) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) LiquidColors.AccentCyan.copy(alpha = if (currentPalette.isLight) 0.16f else 0.24f)
                                        else LiquidColors.CardElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) LiquidColors.AccentCyan.copy(alpha = 0.55f) else LiquidColors.BorderSubtle,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = if (selected) LiquidColors.AccentCyan else LiquidColors.TextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.nativeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LiquidColors.TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = option.localizedSubtitle(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = tr("Выбрано", "Selected"),
                                    tint = LiquidColors.AccentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. About card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TagForge",
                            style = MaterialTheme.typography.titleMedium,
                            color = LiquidColors.TextPrimary
                        )
                        Text(
                            text = tr(
                                "Версия ${BuildConfig.VERSION_NAME} • Без Root-прав",
                                "Version ${BuildConfig.VERSION_NAME} • Non-Root"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeOptionRow(
    mode: AppThemeMode,
    lang: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit
) {
    val activePalette = LocalTagForgePalette.current
    val previewPalette = paletteForTheme(mode)
    val rowShape = RoundedCornerShape((18f * activePalette.cardCornerScale).dp)

    // Ensure badge accent stays legible even when browsing dark/gold themes while Porcelain Light is active
    val badgeColor = if (activePalette.isLight && previewPalette.accentCyan.luminance() > 0.44f) {
        previewPalette.accentBlue
    } else {
        previewPalette.accentCyan
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(
                if (selected) LiquidColors.AccentCyan.copy(alpha = if (activePalette.isLight) 0.10f else 0.14f)
                else LiquidColors.SurfaceSubtle
            )
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) LiquidColors.AccentCyan.copy(alpha = 0.80f)
                else LiquidColors.BorderSubtle,
                shape = rowShape
            )
            .clickable(onClick = onClick)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThemeMiniPreview(
            palette = previewPalette,
            selected = selected
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = mode.localizedName(lang),
                    style = MaterialTheme.typography.titleSmall,
                    color = LiquidColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                mode.localizedBadge(lang)?.let { badge ->
                    LiquidGlassBadge(badge, badgeColor)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = mode.localizedDescription(lang),
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
            Spacer(Modifier.height(6.dp))
            // Miniature 4-dot material swatch strip (canvas, card, primary accent, secondary accent)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    previewPalette.canvasDeep,
                    previewPalette.cardElevated,
                    previewPalette.accentCyan,
                    previewPalette.accentViolet
                ).forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(0.7.dp, activePalette.borderStrong.copy(alpha = 0.7f), CircleShape)
                    )
                }
            }
        }

        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = tr("Выбрано", "Selected"),
                tint = LiquidColors.AccentCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Crisp miniature UI screen preview showing each theme's real canvas, dot-grid or frost glow,
 * card corner geometry, typography tone, primary accent CTA, and bottom navigation dock.
 */
@Composable
private fun ThemeMiniPreview(
    palette: TagForgePalette,
    selected: Boolean
) {
    val frameShape = RoundedCornerShape((13f * palette.cardCornerScale).dp)
    val miniCardShape = RoundedCornerShape((7f * palette.cardCornerScale).dp)
    val miniButtonShape = if (palette.cardCornerScale < 0.8f) {
        RoundedCornerShape(4.dp)
    } else {
        RoundedCornerShape(percent = 50)
    }

    Box(
        modifier = Modifier
            .width(66.dp)
            .height(62.dp)
            .clip(frameShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.canvasDeep, palette.canvasMid, palette.canvasBottom)
                )
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accentCyan else palette.borderStrong.copy(alpha = 0.75f),
                shape = frameShape
            )
    ) {
        // Theme signature backdrop texture (dot-matrix for Industrial Lab / frost wash for Nordic Glass)
        if (palette.useDotGrid || palette.useHazeBlur) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (palette.useDotGrid) {
                    val step = 7.dp.toPx()
                    val r = 0.7.dp.toPx()
                    val dotColor = Color(0x2EF4F1EA)
                    var y = step * 0.5f
                    while (y < size.height) {
                        var x = step * 0.5f
                        while (x < size.width) {
                            drawCircle(color = dotColor, radius = r, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(palette.orbAqua.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.15f),
                            radius = size.width * 0.9f
                        )
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Miniature elevated card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(miniCardShape)
                    .background(if (palette.useHazeBlur) palette.glassFallbackTop else palette.cardBase)
                    .border(0.8.dp, palette.borderSubtle, miniCardShape)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.textPrimary.copy(alpha = 0.92f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(palette.textMuted.copy(alpha = 0.72f))
                    )
                }
                // Miniature primary accent button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(miniButtonShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(palette.accentCyan, palette.accentBlue)
                            )
                        )
                )
            }

            Spacer(Modifier.height(4.dp))

            // Miniature docked navigation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.dockTop)
                    .border(0.6.dp, palette.dockDivider, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.accentCyan)
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(palette.textMuted.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(palette.textMuted.copy(alpha = 0.55f))
                )
            }
        }
    }
}
