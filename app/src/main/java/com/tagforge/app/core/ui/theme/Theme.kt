package com.tagforge.app.core.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.settings.AppThemeMode
import dev.chrisbanes.haze.HazeState

val LocalHazeState = compositionLocalOf<HazeState?> { null }
val LocalAppThemeMode = compositionLocalOf { AppThemeMode.LIQUID_GLASS }

@Composable
fun TagForgeTheme(
    themeMode: AppThemeMode = AppThemeMode.LIQUID_GLASS,
    language: AppLanguage = AppLanguage.RUSSIAN,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(themeMode)
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accentCyan,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surfaceSubtle,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.accentViolet,
            onSecondary = palette.onAccent,
            tertiary = palette.accentEmerald,
            onTertiary = palette.onAccent,
            background = palette.canvasDeep,
            onBackground = palette.textPrimary,
            surface = palette.cardBase,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.textSecondary,
            error = palette.accentCrimson,
            onError = palette.onAccent,
            outline = palette.borderSubtle
        )
    } else {
        darkColorScheme(
            primary = palette.accentCyan,
            onPrimary = palette.onAccent,
            primaryContainer = palette.cardElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.accentViolet,
            onSecondary = palette.onAccent,
            tertiary = palette.accentEmerald,
            onTertiary = palette.onAccent,
            background = palette.canvasDeep,
            onBackground = palette.textPrimary,
            surface = palette.cardBase,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardElevated,
            onSurfaceVariant = palette.textSecondary,
            error = palette.accentCrimson,
            onError = palette.onAccent,
            outline = palette.borderSubtle
        )
    }

    CompositionLocalProvider(
        LocalAppThemeMode provides themeMode,
        LocalTagForgePalette provides palette,
        LocalAppLanguage provides language,
        LocalContentColor provides palette.textPrimary
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = TagForgeTypography,
            content = content
        )
    }
}
