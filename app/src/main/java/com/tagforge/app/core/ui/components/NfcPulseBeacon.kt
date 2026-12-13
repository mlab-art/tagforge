package com.tagforge.app.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalTagForgePalette

/**
 * Animated concentric liquid-glass radar pulse for active NFC Reader/Writer state.
 */
@Composable
fun NfcPulseBeacon(
    active: Boolean,
    accentColor: Color = LiquidColors.AccentCyan,
    icon: ImageVector = Icons.Rounded.Nfc,
    size: Dp = 132.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "nfc_pulse")
    val pulse1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )
    val pulse2 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Canvas(modifier = Modifier.size(size)) {
                val maxRadius = this.size.minDimension / 2f
                val innerBase = maxRadius * 0.44f

                val p1 = pulse1
                drawCircle(
                    color = accentColor.copy(alpha = (1f - p1) * 0.52f),
                    radius = innerBase + (maxRadius - innerBase) * p1,
                    style = Stroke(width = 2.4.dp.toPx())
                )

                val p2 = pulse2 % 1f
                drawCircle(
                    color = accentColor.copy(alpha = (1f - p2) * 0.42f),
                    radius = innerBase + (maxRadius - innerBase) * p2,
                    style = Stroke(width = 2.0.dp.toPx())
                )
            }
        }

        // Core theme-adapted medallion
        val palette = LocalTagForgePalette.current
        Box(
            modifier = Modifier
                .size(size * 0.56f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = if (palette.isLight) {
                            listOf(
                                accentColor.copy(alpha = if (active) 0.22f else 0.10f),
                                palette.cardBase
                            )
                        } else {
                            listOf(
                                accentColor.copy(alpha = if (active) 0.36f else 0.14f),
                                palette.cardElevated
                            )
                        }
                    )
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        colors = if (palette.isLight) {
                            listOf(
                                accentColor.copy(alpha = if (active) 0.65f else 0.26f),
                                palette.borderSubtle
                            )
                        } else {
                            listOf(
                                palette.specularTopLeft,
                                accentColor.copy(alpha = 0.42f)
                            )
                        }
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "NFC",
                tint = when {
                    !active -> LiquidColors.TextMuted
                    palette.isLight -> accentColor
                    else -> palette.textPrimary
                },
                modifier = Modifier.size(size * 0.28f)
            )
        }
    }
}
