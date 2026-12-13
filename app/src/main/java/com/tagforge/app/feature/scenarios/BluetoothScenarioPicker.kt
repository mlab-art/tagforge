package com.tagforge.app.feature.scenarios

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ndef.PairedBluetoothDevice
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr

@Composable
internal fun BluetoothActionSelector(
    selectedEnable: Boolean,
    selectedDeviceMac: String,
    selectedDeviceName: String,
    pairedModeActive: Boolean,
    pairedDevices: List<PairedBluetoothDevice>,
    hasBluetoothPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectToggle: (Boolean) -> Unit,
    onOpenPairedMode: () -> Unit,
    onSelectPairedDevice: (PairedBluetoothDevice) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // Row 1: Turn On / Turn Off tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple(true, tr("Включить", "Turn on"), LiquidColors.AccentCyan),
                Triple(false, tr("Выключить", "Turn off"), LiquidColors.AccentAmber)
            ).forEach { (targetEnable, label, accent) ->
                val isSelected = !pairedModeActive && selectedEnable == targetEnable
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
                        .clickable { onSelectToggle(targetEnable) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bluetooth,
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

        // Row 2: Paired devices button ("Сопряжённые")
        val pairedAccent = LiquidColors.AccentViolet
        val hasChosenDevice = pairedModeActive && selectedDeviceMac.isNotBlank()
        val pairedLabel = if (hasChosenDevice) {
            val devTitle = selectedDeviceName.ifBlank { selectedDeviceMac }
            tr("Сопряжённые · $devTitle", "Paired · $devTitle")
        } else {
            tr("Сопряжённые", "Paired devices")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(
                    if (pairedModeActive) pairedAccent.copy(alpha = if (LiquidColors.IsLight) 0.15f else 0.22f)
                    else LiquidColors.CardBase
                )
                .border(
                    width = if (pairedModeActive) 1.4.dp else 0.9.dp,
                    color = if (pairedModeActive) pairedAccent else LiquidColors.BorderSubtle,
                    shape = RoundedCornerShape(13.dp)
                )
                .clickable(onClick = onOpenPairedMode)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.BluetoothSearching,
                contentDescription = null,
                tint = if (pairedModeActive) pairedAccent else LiquidColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = pairedLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (pairedModeActive) FontWeight.Bold else FontWeight.Medium,
                color = if (pairedModeActive) LiquidColors.TextPrimary else LiquidColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (hasBluetoothPermission && pairedDevices.isNotEmpty()) {
                LiquidGlassBadge(
                    text = "${pairedDevices.size}",
                    color = if (pairedModeActive) pairedAccent else LiquidColors.TextMuted
                )
            }
            Icon(
                imageVector = if (pairedModeActive) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (pairedModeActive) pairedAccent else LiquidColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        // Expandable paired Bluetooth devices list
        AnimatedVisibility(visible = pairedModeActive) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(LiquidColors.SurfaceSubtle)
                    .border(0.9.dp, pairedAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (!hasBluetoothPermission) {
                    Text(
                        text = tr(
                            "Разрешите доступ к «Устройствам поблизости», чтобы выбрать сопряжённую колонку, наушники или авто.",
                            "Allow Nearby Devices permission to pick a paired speaker, headphones, or car audio."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.TextSecondary
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Показать сопряжённые устройства", "Show Paired Devices"),
                        icon = Icons.Rounded.Bluetooth,
                        accentColor = pairedAccent,
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (pairedDevices.isNotEmpty()) {
                                tr("Выберите устройство (${pairedDevices.size})", "Select device (${pairedDevices.size})")
                            } else {
                                tr("Сопряжённые устройства", "Paired devices")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidColors.TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        IconButton(
                            onClick = onRefreshDevices,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = tr("Обновить", "Refresh"),
                                tint = LiquidColors.AccentCyan,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    if (pairedDevices.isEmpty()) {
                        Text(
                            text = tr(
                                "Сопряжённых устройств пока нет. Подключите устройство в системных настройках Bluetooth и нажмите «Обновить».",
                                "No paired devices yet. Pair a device in system Bluetooth settings and tap Refresh."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = LiquidColors.TextMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pairedDevices.forEach { dev ->
                                val isChosen = selectedDeviceMac.equals(dev.macAddress, ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isChosen) pairedAccent.copy(alpha = if (LiquidColors.IsLight) 0.14f else 0.20f)
                                            else LiquidColors.CardBase
                                        )
                                        .border(
                                            width = if (isChosen) 1.2.dp else 0.8.dp,
                                            color = if (isChosen) pairedAccent.copy(alpha = 0.78f) else LiquidColors.BorderSubtle,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectPairedDevice(dev) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isChosen) Icons.Rounded.CheckCircle else Icons.Rounded.Bluetooth,
                                        contentDescription = null,
                                        tint = if (isChosen) pairedAccent else LiquidColors.TextMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dev.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = LiquidColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = dev.macAddress,
                                            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextMuted),
                                            maxLines = 1
                                        )
                                    }
                                    if (isChosen) {
                                        LiquidGlassBadge(tr("Выбрано", "Selected"), pairedAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun InlineBluetoothModePanel(
    selectedEnable: Boolean,
    selectedDeviceMac: String,
    selectedDeviceName: String,
    pairedModeActive: Boolean,
    pairedDevices: List<PairedBluetoothDevice>,
    hasBluetoothPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshDevices: () -> Unit,
    onSelectToggle: (Boolean) -> Unit,
    onOpenPairedMode: () -> Unit,
    onSelectPairedDevice: (PairedBluetoothDevice) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit
) {
    val canSave = !pairedModeActive || selectedDeviceMac.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BluetoothActionSelector(
            selectedEnable = selectedEnable,
            selectedDeviceMac = selectedDeviceMac,
            selectedDeviceName = selectedDeviceName,
            pairedModeActive = pairedModeActive,
            pairedDevices = pairedDevices,
            hasBluetoothPermission = hasBluetoothPermission,
            onRequestPermission = onRequestPermission,
            onRefreshDevices = onRefreshDevices,
            onSelectToggle = onSelectToggle,
            onOpenPairedMode = onOpenPairedMode,
            onSelectPairedDevice = onSelectPairedDevice
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Готово", "Done"),
                icon = Icons.Rounded.CheckCircle,
                accentColor = LiquidColors.AccentEmerald,
                enabled = canSave,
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
