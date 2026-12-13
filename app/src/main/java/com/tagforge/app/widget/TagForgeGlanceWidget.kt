package com.tagforge.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.nfc.NfcAdapter
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.tagforge.app.MainActivity
import com.tagforge.app.R
import com.tagforge.app.SilentNfcDispatchActivity
import com.tagforge.app.TagForgeApp
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppThemeMode
import com.tagforge.app.core.settings.UserPreferences
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.data.db.ScanHistoryEntity
import com.tagforge.app.data.db.ScenarioEntity
import kotlinx.coroutines.flow.flowOf

/**
 * Redesigned Jetpack Glance Home Screen Widget for TagForge.
 *
 * Visual style adapts to the user's selected theme (AMOLED Black + Blue vs Liquid Glass),
 * displays live NFC hardware status, 3 primary glass action tiles (Сканер / Запись / Стереть),
 * 3 quick-jump composer pills (Wi-Fi / Визитка / Сценарии), and live pinned scenarios or latest tag info.
 */
class TagForgeGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as? TagForgeApp
        val prefsRepo = app?.container?.userPreferences
        val scenarioDao = app?.container?.database?.scenarioDao()
        val scanHistoryDao = app?.container?.database?.scanHistoryDao()

        val initialPrefs = prefsRepo?.preferences?.value ?: UserPreferences(themeMode = AppThemeMode.LIQUID_GLASS)
        val initialPinned = runCatching {
            scenarioDao?.getWidgetScenarios().orEmpty()
        }.getOrDefault(emptyList())
        val initialLatest = runCatching {
            scanHistoryDao?.getLatest()
        }.getOrNull()

        provideContent {
            // Read Glance state nonce so updateAppWidgetState forces live recomposition even inside an active session
            val widgetPrefs = currentState<Preferences>()
            val refreshNonce = widgetPrefs[REFRESH_NONCE_KEY] ?: 0L

            // Collect live Room & preferences Flows directly inside the Glance composition
            // so pinning/unpinning scenarios updates the Home Screen widget instantaneously!
            val prefs by (prefsRepo?.preferences ?: flowOf(initialPrefs)).collectAsState(initial = initialPrefs)
            val pinnedScenarios by (scenarioDao?.observeWidgetScenarios() ?: flowOf(initialPinned))
                .collectAsState(initial = initialPinned)
            val latestScan by (scanHistoryDao?.observeLatest() ?: flowOf(initialLatest))
                .collectAsState(initial = initialLatest)

            val nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
            val hasNfc = nfcAdapter != null
            val isNfcEnabled = nfcAdapter?.isEnabled == true && refreshNonce >= 0L

            TagForgeWidgetContent(
                context = context,
                themeMode = prefs.themeMode,
                lang = prefs.language,
                silentRun = prefs.silentBackgroundScenarios,
                hasNfc = hasNfc,
                isNfcEnabled = isNfcEnabled,
                pinnedScenarios = pinnedScenarios,
                latestScan = latestScan
            )
        }
    }

    @Composable
    private fun TagForgeWidgetContent(
        context: Context,
        themeMode: AppThemeMode,
        lang: AppLanguage,
        silentRun: Boolean,
        hasNfc: Boolean,
        isNfcEnabled: Boolean,
        pinnedScenarios: List<ScenarioEntity>,
        latestScan: ScanHistoryEntity?
    ) {
        val size = LocalSize.current
        val showQuickRow = size.height >= 122.dp
        val showFooter = size.height >= 160.dp || (pinnedScenarios.isNotEmpty() && size.height >= 145.dp)
        val compactPrimary = size.height < 110.dp

        val bgDrawable = if (themeMode == AppThemeMode.AMOLED_BLACK) {
            R.drawable.widget_bg_amoled
        } else {
            R.drawable.widget_bg_glass
        }

        val scanIntent = deepLinkIntent(context, "tagforge://open?tab=scanner")
        val writeIntent = deepLinkIntent(context, "tagforge://open?tab=writer")
        val eraseIntent = deepLinkIntent(context, "tagforge://open?tab=scanner&action=erase")
        val wifiIntent = deepLinkIntent(context, "tagforge://open?tab=writer&writerTab=wifi")
        val vcardIntent = deepLinkIntent(context, "tagforge://open?tab=writer&writerTab=vcard")
        val scenariosIntent = deepLinkIntent(context, "tagforge://open?tab=scenarios")
        val nfcSettingsIntent = Intent(Settings.ACTION_NFC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(bgDrawable))
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Header: TagForge brand + live NFC hardware pill
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.clickable(actionStartActivity(scanIntent)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_nfc),
                        contentDescription = "TagForge",
                        colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF38BDF8))),
                        modifier = GlanceModifier.size(18.dp)
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = "TagForge",
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFF8FAFC)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(GlanceModifier.defaultWeight())

                val statusText = when {
                    !hasNfc -> tr(lang, "Нет NFC", "No NFC")
                    isNfcEnabled -> tr(lang, "● NFC Активен", "● NFC Active")
                    else -> tr(lang, "● NFC Выкл", "● NFC Off")
                }
                val statusColor = when {
                    !hasNfc -> Color(0xFF94A3B8)
                    isNfcEnabled -> Color(0xFF7DD3FC)
                    else -> Color(0xFFFBBF24)
                }
                val statusBg = if (isNfcEnabled) R.drawable.widget_badge_on else R.drawable.widget_badge_off
                val statusModifier = GlanceModifier
                    .background(ImageProvider(statusBg))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .let { base ->
                        if (hasNfc && !isNfcEnabled) {
                            base.clickable(actionStartActivity(nfcSettingsIntent))
                        } else {
                            base.clickable(actionRunCallback<RefreshTagForgeWidgetAction>())
                        }
                    }

                Box(modifier = statusModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = statusText,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(statusColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(GlanceModifier.height(if (compactPrimary) 6.dp else 9.dp))

            // Primary Row: Сканер | Запись | Стереть (expands vertically to fill comfortable touch area)
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryActionTile(
                    title = tr(lang, "Сканер", "Scanner"),
                    iconRes = R.drawable.ic_widget_nfc,
                    iconTint = Color(0xFF38BDF8),
                    bgRes = R.drawable.widget_tile_cyan,
                    compact = compactPrimary,
                    modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                    onClickIntent = scanIntent
                )
                Spacer(GlanceModifier.width(7.dp))
                PrimaryActionTile(
                    title = tr(lang, "Запись", "Write"),
                    iconRes = R.drawable.ic_widget_write,
                    iconTint = Color(0xFF60A5FA),
                    bgRes = R.drawable.widget_tile_violet,
                    compact = compactPrimary,
                    modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                    onClickIntent = writeIntent
                )
                Spacer(GlanceModifier.width(7.dp))
                PrimaryActionTile(
                    title = tr(lang, "Стереть", "Erase"),
                    iconRes = R.drawable.ic_widget_erase,
                    iconTint = Color(0xFF93C5FD),
                    bgRes = R.drawable.widget_tile_crimson,
                    compact = compactPrimary,
                    modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                    onClickIntent = eraseIntent
                )
            }

            // Secondary Row: Full-height comfortable touch tiles for Wi-Fi, Визитка, Сценарии
            if (showQuickRow) {
                Spacer(GlanceModifier.height(7.dp))
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickShortcutTile(
                        title = "Wi-Fi",
                        iconRes = R.drawable.ic_widget_wifi,
                        iconTint = Color(0xFF38BDF8),
                        modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                        onClickIntent = wifiIntent
                    )
                    Spacer(GlanceModifier.width(7.dp))
                    QuickShortcutTile(
                        title = tr(lang, "Визитка", "vCard"),
                        iconRes = R.drawable.ic_widget_vcard,
                        iconTint = Color(0xFF60A5FA),
                        modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                        onClickIntent = vcardIntent
                    )
                    Spacer(GlanceModifier.width(7.dp))
                    QuickShortcutTile(
                        title = tr(lang, "Сценарии", "Scenarios"),
                        iconRes = R.drawable.ic_widget_scenarios,
                        iconTint = Color(0xFF3B82F6),
                        modifier = GlanceModifier.fillMaxHeight().defaultWeight(),
                        onClickIntent = scenariosIntent
                    )
                }
            }

            // Footer (for taller widget sizes): Pinned Scenarios or Last Scanned Tag strip
            if (showFooter) {
                Spacer(GlanceModifier.height(8.dp))
                if (pinnedScenarios.isNotEmpty()) {
                    val visiblePinned = pinnedScenarios.take(if (size.height >= 230.dp) 4 else 2)
                    val rows = visiblePinned.chunked(2)
                    rows.forEachIndexed { rowIdx, rowItems ->
                        if (rowIdx > 0) Spacer(GlanceModifier.height(5.dp))
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowItems.forEachIndexed { colIdx, scenario ->
                                if (colIdx > 0) Spacer(GlanceModifier.width(6.dp))
                                val runIntent = if (silentRun) {
                                    SilentNfcDispatchActivity.buildWidgetRunIntent(context, scenario.id)
                                } else {
                                    deepLinkIntent(
                                        context,
                                        "tagforge://open?tab=scenarios&runId=${scenario.id}"
                                    )
                                }
                                Row(
                                    modifier = GlanceModifier
                                        .defaultWeight()
                                        .background(ImageProvider(R.drawable.widget_tile_subtle))
                                        .clickable(actionStartActivity(runIntent))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        provider = ImageProvider(R.drawable.ic_widget_scenarios),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF38BDF8))),
                                        modifier = GlanceModifier.size(14.dp)
                                    )
                                    Spacer(GlanceModifier.width(6.dp))
                                    Text(
                                        text = scenario.name,
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = ColorProvider(Color(0xFFF1F5F9)),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else if (latestScan != null) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(ImageProvider(R.drawable.widget_tile_subtle))
                            .clickable(actionStartActivity(scanIntent))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${latestScan.chipName} · ${latestScan.ndefSummary}",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFCBD5E1)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                } else {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(ImageProvider(R.drawable.widget_tile_subtle))
                            .clickable(actionStartActivity(scanIntent))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = tr(
                                lang,
                                "Поднесите метку в Сканере или запишите Wi-Fi / визитку",
                                "Tap a tag in Scanner or write Wi-Fi / vCard"
                            ),
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF94A3B8)),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Normal
                            )
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun PrimaryActionTile(
        title: String,
        @DrawableRes iconRes: Int,
        iconTint: Color,
        @DrawableRes bgRes: Int,
        compact: Boolean,
        modifier: GlanceModifier,
        onClickIntent: Intent
    ) {
        Column(
            modifier = modifier
                .background(ImageProvider(bgRes))
                .clickable(actionStartActivity(onClickIntent))
                .padding(horizontal = 6.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = title,
                colorFilter = ColorFilter.tint(ColorProvider(iconTint)),
                modifier = GlanceModifier.size(if (compact) 19.dp else 23.dp)
            )
            Spacer(GlanceModifier.height(if (compact) 2.dp else 4.dp))
            Text(
                text = title,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFFFFFFF)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }

    @Composable
    private fun QuickShortcutTile(
        title: String,
        @DrawableRes iconRes: Int,
        iconTint: Color,
        modifier: GlanceModifier,
        onClickIntent: Intent
    ) {
        Column(
            modifier = modifier
                .background(ImageProvider(R.drawable.widget_tile_subtle))
                .clickable(actionStartActivity(onClickIntent))
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = title,
                colorFilter = ColorFilter.tint(ColorProvider(iconTint)),
                modifier = GlanceModifier.size(19.dp)
            )
            Spacer(GlanceModifier.height(3.dp))
            Text(
                text = title,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF1F5F9)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }

    private fun deepLinkIntent(context: Context, uri: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(uri)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

    companion object {
        private val REFRESH_NONCE_KEY = longPreferencesKey("refresh_nonce")

        suspend fun requestUpdate(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                val manager = GlanceAppWidgetManager(appCtx)
                val ids = manager.getGlanceIds(TagForgeGlanceWidget::class.java)
                val widget = TagForgeGlanceWidget()
                val nonce = System.nanoTime()
                ids.forEach { glanceId ->
                    updateAppWidgetState(appCtx, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[REFRESH_NONCE_KEY] = nonce
                        }
                    }
                    widget.update(appCtx, glanceId)
                }
            }
        }
    }
}

class RefreshTagForgeWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        TagForgeGlanceWidget.requestUpdate(context)
    }
}
