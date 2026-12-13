package com.tagforge.app.feature.scenarios

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tagforge.app.core.automation.SuggestedAppOption
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.tr
import com.tagforge.app.feature.writer.InstalledAppItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InlineLaunchAppPanel(
    selectedPackage: String,
    suggestedApps: List<SuggestedAppOption>,
    installedAppsCount: Int,
    installedPackageMap: Map<String, InstalledAppItem>,
    onSelectApp: (packageName: String, appLabel: String) -> Unit,
    onOpenFullList: () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = tr(
                "Примеры приложений (✓ — установлено):",
                "Suggested apps (✓ — installed):"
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
                LiquidGlassChip(
                    label = if (isInstalled) "✓ $displayLabel" else displayLabel,
                    selected = selectedPackage == option.packageName,
                    accentColor = if (isInstalled) LiquidColors.AccentEmerald else LiquidColors.AccentCyan,
                    onClick = { onSelectApp(option.packageName, displayLabel) }
                )
            }
        }
        if (installedAppsCount > 0) {
            LiquidGlassSecondaryButton(
                text = tr(
                    "Открыть весь список ($installedAppsCount)",
                    "Open full app list ($installedAppsCount)"
                ),
                icon = Icons.Rounded.Apps,
                accentColor = LiquidColors.AccentCyan,
                onClick = onOpenFullList,
                modifier = Modifier.fillMaxWidth()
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
                enabled = selectedPackage.isNotBlank(),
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
