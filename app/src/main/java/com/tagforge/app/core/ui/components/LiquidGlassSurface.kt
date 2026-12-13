package com.tagforge.app.core.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ui.theme.LocalHazeState
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Adaptive themed surface modifier supporting all 5 bespoke TagForge visual styles:
 * - CERAMIC_LIGHT: Tactile crisp white card with soft ambient shadow & clean hairline border.
 * - AMOLED_BLACK / INDUSTRIAL_LAB / FOREST_ATELIER: Precision matte hardware surfaces with tailored rims (zero GPU blur cost).
 * - LIQUID_GLASS (Nordic Glass): Haze 2.1 GPU backdrop blur on Android 12+ with restrained specular rim.
 */
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    hazeState: HazeState? = null,
    blurRadius: Dp = 22.dp,
    tintColor: Color = Color.Unspecified,
    borderWidth: Dp = 1.dp,
    accentRim: Color? = null,
    elevated: Boolean = false
): Modifier = composed {
    val palette = LocalTagForgePalette.current
    val activeHazeState = hazeState ?: LocalHazeState.current
    val supportsGpuBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val resolvedTint = if (tintColor == Color.Unspecified) palette.glassTintBase else tintColor

    // 1. Daylight Porcelain Light theme — clean tactile white surfaces with soft elevation shadow
    if (palette.isLight) {
        val bg = if (elevated) palette.cardElevated else palette.cardBase
        val borderCol = accentRim?.copy(alpha = 0.72f)
            ?: if (elevated) palette.borderStrong else palette.borderSubtle
        val shadowDp = if (elevated) 5.dp else 2.dp
        return@composed this
            .shadow(
                elevation = shadowDp,
                shape = shape,
                ambientColor = Color(0x1E3D2E1E),
                spotColor = Color(0x223D2E1E)
            )
            .clip(shape)
            .background(bg)
            .border(width = borderWidth, color = borderCol, shape = shape)
    }

    // 2. Matte Hardware Dark Themes (AMOLED Titanium, Industrial Lab TE-1, Atelier Forest)
    if (!palette.useHazeBlur) {
        val bg = if (elevated) palette.cardElevated else palette.cardBase
        val borderCol = accentRim?.copy(alpha = 0.72f)
            ?: if (elevated) palette.borderStrong else palette.borderSubtle
        val topSpec = palette.specularInnerGlow
        return@composed this
            .clip(shape)
            .background(bg)
            .drawBehind {
                if (topSpec.alpha > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topSpec, Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.22f
                        )
                    )
                }
            }
            .border(width = borderWidth, color = borderCol, shape = shape)
    }

    // 3. Nordic Glass (Haze 2.1 GPU blur on Android 12+ with refined frosted fallback)
    val rimBrush = remember(accentRim, elevated, palette) {
        val topLeft = accentRim?.copy(alpha = 0.75f)
            ?: if (elevated) palette.specularTopLeft else palette.specularTopLeft.copy(alpha = 0.52f)
        val bottomRight = accentRim?.copy(alpha = 0.30f) ?: palette.specularBottomRight
        Brush.linearGradient(
            colors = listOf(topLeft, palette.specularMid, bottomRight),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }

    val blurStyle = remember(blurRadius, resolvedTint) {
        HazeBlurStyle {
            blurRadius(blurRadius)
        }
    }

    val baseModifier = this.clip(shape)
    val innerGlow = palette.specularInnerGlow

    val glassSurfaceModifier = if (supportsGpuBlur && activeHazeState != null) {
        baseModifier
            .hazeBlur(
                input = HazeInput.Sources(activeHazeState),
                style = blurStyle
            )
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        resolvedTint.copy(alpha = (resolvedTint.alpha + 0.14f).coerceAtMost(0.58f)),
                        resolvedTint
                    )
                )
            )
    } else {
        baseModifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    if (elevated) palette.glassFallbackTop else palette.glassFallbackTop.copy(alpha = 0.84f),
                    if (elevated) palette.glassFallbackBottom else palette.glassFallbackBottom.copy(alpha = 0.88f)
                )
            )
        )
    }

    glassSurfaceModifier
        .drawBehind {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(innerGlow, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.30f
                )
            )
        }
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    tintColor: Color = Color.Unspecified,
    accentRim: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalTagForgePalette.current
    val scaledRadius = (cornerRadius.value * palette.cardCornerScale).dp
    val shape = RoundedCornerShape(scaledRadius)
    val base = modifier.liquidGlass(
        shape = shape,
        tintColor = tintColor,
        accentRim = accentRim,
        borderWidth = palette.cardBorderWidth,
        elevated = elevated
    )
    val clickableModifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(
        modifier = clickableModifier.padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassCapsule(
    modifier: Modifier = Modifier,
    tintColor: Color = Color.Unspecified,
    accentRim: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalTagForgePalette.current
    val resolvedTint = if (tintColor == Color.Unspecified) palette.glassTintElevated else tintColor
    val shape = RoundedCornerShape(percent = 50)
    val base = modifier.liquidGlass(
        shape = shape,
        blurRadius = 18.dp,
        tintColor = resolvedTint,
        accentRim = accentRim,
        elevated = true
    )
    val clickableModifier = if (onClick != null) base.clickable(onClick = onClick) else base
    Box(
        modifier = clickableModifier.padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun LiquidGlassBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val isLight = LocalTagForgePalette.current.isLight
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = if (isLight) 0.13f else 0.18f))
            .border(1.dp, color.copy(alpha = if (isLight) 0.42f else 0.55f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
