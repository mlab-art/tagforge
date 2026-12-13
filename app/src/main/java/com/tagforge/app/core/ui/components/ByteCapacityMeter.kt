package com.tagforge.app.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr

/**
 * Live NDEF byte capacity meter showing exact encoded bytes against NTAG213 / 215 / 216 limits.
 */
@Composable
fun ByteCapacityMeter(
    usedBytes: Int,
    ndefRawBytes: Int,
    selectedChip: NtagTarget,
    onSelectChip: (NtagTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxBytes = selectedChip.usableNdefBytes
    val ratio = (usedBytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
    val animatedRatio by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 280),
        label = "byte_meter_fill"
    )
    val isOverflow = usedBytes > maxBytes
    val isWarning = !isOverflow && ratio >= 0.80f

    val statusColor by animateColorAsState(
        targetValue = when {
            isOverflow -> LiquidColors.AccentCrimson
            isWarning -> LiquidColors.AccentAmber
            else -> LiquidColors.AccentEmerald
        },
        label = "byte_meter_color"
    )

    val byteUnit = tr("Б", "B")

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(16.dp),
        accentRim = if (isOverflow) LiquidColors.AccentCrimson else null,
        elevated = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = tr("Размер NDEF-пакета", "NDEF Payload Size"),
                    color = LiquidColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "$usedBytes",
                        style = MonoCodeStyle.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    )
                    Text(
                        text = " / $maxBytes $byteUnit (${selectedChip.displayName})",
                        style = MonoCodeStyle.copy(
                            fontSize = 13.sp,
                            color = LiquidColors.TextMuted
                        ),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            LiquidGlassBadge(
                text = when {
                    isOverflow -> tr("Превышение +${usedBytes - maxBytes} Б", "Overflow +${usedBytes - maxBytes} B")
                    usedBytes == 0 -> tr("Пусто", "Empty")
                    else -> tr("Свободно ${maxBytes - usedBytes} Б", "${maxBytes - usedBytes} B free")
                },
                color = statusColor
            )
        }

        Spacer(Modifier.height(10.dp))

        // Animated progress rail
        val palette = LocalTagForgePalette.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(palette.surfaceSubtle)
                .border(0.6.dp, palette.borderSubtle, RoundedCornerShape(percent = 50))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .height(8.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LiquidColors.AccentCyan,
                                statusColor
                            )
                        )
                    )
            )
        }

        Spacer(Modifier.height(12.dp))

        // NTAG213 / 215 / 216 selector & compatibility matrix
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NtagTarget.entries.forEach { chip ->
                val fits = usedBytes <= chip.usableNdefBytes
                val isSelected = chip == selectedChip
                val chipShape = RoundedCornerShape((14f * palette.cardCornerScale).dp)
                val borderCol = when {
                    isSelected -> if (fits) LiquidColors.AccentCyan else LiquidColors.AccentCrimson
                    else -> palette.borderSubtle
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(chipShape)
                        .background(
                            if (isSelected) borderCol.copy(alpha = if (palette.isLight) 0.13f else 0.18f)
                            else palette.surfaceSubtle
                        )
                        .border(1.dp, borderCol, chipShape)
                        .clickable { onSelectChip(chip) }
                        .padding(vertical = 7.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${chip.shortName} ${if (fits) "✓" else "✕"}",
                            color = if (fits) LiquidColors.TextPrimary else LiquidColors.AccentCrimson,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${chip.usableNdefBytes} $byteUnit",
                            color = LiquidColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        if (ndefRawBytes > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr(
                    "NDEF: $ndefRawBytes Б + TLV-служебные: ${usedBytes - ndefRawBytes} Б",
                    "NDEF: $ndefRawBytes B + TLV overhead: ${usedBytes - ndefRawBytes} B"
                ),
                color = LiquidColors.TextMuted,
                fontSize = 11.sp
            )
        }
    }
}
