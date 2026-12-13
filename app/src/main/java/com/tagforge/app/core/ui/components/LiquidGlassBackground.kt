package com.tagforge.app.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tagforge.app.core.settings.AppThemeMode
import com.tagforge.app.core.ui.theme.LocalAppThemeMode
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke themed backdrop canvas tailored to each of the 5 TagForge visual identities:
 * - AMOLED_BLACK: Pure #000000 OLED canvas (0% GPU/animation overhead).
 * - INDUSTRIAL_LAB: Warm matte anthracite + subtle technical dot-matrix grid (Teenage Engineering / Braun feel).
 * - CERAMIC_LIGHT: Glare-free alabaster porcelain with soft daylight zenith wash.
 * - FOREST_ATELIER: Velvet British Racing Green with subtle brushed-brass ambient depth.
 * - LIQUID_GLASS: Restrained Nordic frost glass with slow glacial light drift (no garish AI neon blobs).
 */
@Composable
fun LiquidGlassBackground(
    modifier: Modifier = Modifier
) {
    val mode = LocalAppThemeMode.current
    val palette = LocalTagForgePalette.current

    when (mode) {
        AppThemeMode.AMOLED_BLACK -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }

        AppThemeMode.INDUSTRIAL_LAB -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.canvasDeep,
                                palette.canvasMid,
                                palette.canvasBottom
                            )
                        )
                    )
            ) {
                // Precision dot-matrix micro-grid (static, zero battery cost)
                val dotColor = Color(0x16F4F1EA)
                val accentGlow = palette.accentCyan.copy(alpha = 0.08f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepPx = 22.dp.toPx()
                    val dotRadius = 0.95.dp.toPx()
                    // Subtle warm technical top-right glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentGlow, Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.06f),
                            radius = size.width * 0.65f
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.92f, size.height * 0.06f)
                    )
                    var y = stepPx * 0.5f
                    while (y < size.height) {
                        var x = stepPx * 0.5f
                        while (x < size.width) {
                            drawCircle(
                                color = dotColor,
                                radius = dotRadius,
                                center = Offset(x, y)
                            )
                            x += stepPx
                        }
                        y += stepPx
                    }
                }
            }
        }

        AppThemeMode.CERAMIC_LIGHT -> {
            val warmHighlight = Color(0x40F8F1E4)
            val terracottaWash = palette.accentCyan.copy(alpha = 0.06f)
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.canvasDeep,
                                palette.canvasMid,
                                palette.canvasBottom
                            )
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Soft sunlit travertine sheen from upper edge (zero harsh white glare)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                warmHighlight,
                                terracottaWash,
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.92f
                        ),
                        radius = size.width * 0.92f,
                        center = Offset(size.width * 0.5f, 0f)
                    )
                }
            }
        }

        AppThemeMode.FOREST_ATELIER -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                palette.canvasDeep,
                                palette.canvasMid,
                                palette.canvasBottom
                            )
                        )
                    )
            ) {
                val brassGlow = palette.accentCyan
                val jadeGlow = palette.accentViolet
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle warm brushed-brass top-right atmosphere
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                brassGlow.copy(alpha = 0.14f),
                                brassGlow.copy(alpha = 0.04f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.10f),
                            radius = size.width * 0.78f
                        ),
                        radius = size.width * 0.78f,
                        center = Offset(size.width * 0.88f, size.height * 0.10f)
                    )
                    // Deep alpine jade lower-left depth
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                jadeGlow.copy(alpha = 0.09f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.12f, size.height * 0.82f),
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * 0.12f, size.height * 0.82f)
                    )
                }
            }
        }

        AppThemeMode.LIQUID_GLASS -> {
            NordicGlassAnimatedBackground(modifier = modifier)
        }
    }
}

@Composable
private fun NordicGlassAnimatedBackground(modifier: Modifier = Modifier) {
    val palette = LocalTagForgePalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "nordic_glass")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nordic_phase"
    )

    val sapphire = palette.orbSapphire
    val aqua = palette.orbAqua
    val emerald = palette.orbEmerald

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.canvasDeep,
                        palette.canvasMid,
                        palette.canvasBottom
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Calm glacial blue wash — restrained & refined (no loud purple/pink neon)
            val orb1Center = Offset(
                x = w * (0.24f + 0.12f * cos(phase)),
                y = h * (0.14f + 0.06f * sin(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sapphire.copy(alpha = 0.34f),
                        sapphire.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = orb1Center,
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = orb1Center
            )

            val orb2Center = Offset(
                x = w * (0.82f + 0.09f * sin(phase * 0.9f)),
                y = h * (0.42f + 0.08f * cos(phase * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        aqua.copy(alpha = 0.22f),
                        aqua.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = orb2Center,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = orb2Center
            )

            val orb3Center = Offset(
                x = w * (0.28f + 0.10f * cos(phase * 0.7f + 1.5f)),
                y = h * (0.86f + 0.05f * sin(phase * 0.85f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        emerald.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = orb3Center
            )
        }
    }
}
