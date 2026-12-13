package com.tagforge.app.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tagforge.app.core.settings.AppThemeMode

/**
 * Complete bespoke design-token palette for each TagForge visual theme.
 * Drives backgrounds, cards, borders, inputs, primary/secondary accents, nav dock,
 * and contrast-safe text colors across both dark and daylight themes.
 */
@Immutable
data class TagForgePalette(
    val isLight: Boolean,
    val useHazeBlur: Boolean,
    val useDotGrid: Boolean,
    val cardCornerScale: Float,
    val cardBorderWidth: Dp,

    // Backdrop canvas
    val canvasDeep: Color,
    val canvasMid: Color,
    val canvasBottom: Color,

    // Ambient backdrop / button gradient accents
    val orbSapphire: Color,
    val orbAqua: Color,
    val orbViolet: Color,
    val orbEmerald: Color,
    val orbRose: Color,

    // Card & surface hierarchy
    val cardBase: Color,
    val cardElevated: Color,
    val glassTintBase: Color,
    val glassTintElevated: Color,
    val glassTintNavBar: Color,
    val glassTintInput: Color,
    val glassFallbackTop: Color,
    val glassFallbackBottom: Color,

    // Subtle interactive sub-surfaces & borders
    val surfaceSubtle: Color,
    val surfacePressed: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val specularTopLeft: Color,
    val specularMid: Color,
    val specularBottomRight: Color,
    val specularInnerGlow: Color,

    // Docked bottom navigation bar
    val dockTop: Color,
    val dockBottom: Color,
    val dockDivider: Color,
    val navPillBg: Color,

    // Typography hierarchy
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val onAccent: Color,

    // Semantic accents (tailored to each theme's identity — no generic AI neon!)
    val accentCyan: Color,
    val accentBlue: Color,
    val accentViolet: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentCrimson: Color
)

/**
 * 1. AMOLED Titanium — Pure #000000 OLED canvas, matte carbon surfaces, icon-matched Ice/Royal Blue.
 */
val AmoledTitaniumPalette = TagForgePalette(
    isLight = false,
    useHazeBlur = false,
    useDotGrid = false,
    cardCornerScale = 0.92f,
    cardBorderWidth = 1.dp,

    canvasDeep = Color(0xFF000000),
    canvasMid = Color(0xFF000000),
    canvasBottom = Color(0xFF000000),

    orbSapphire = Color(0xFF2563EB),
    orbAqua = Color(0xFF38BDF8),
    orbViolet = Color(0xFF3B82F6),
    orbEmerald = Color(0xFF10B981),
    orbRose = Color(0xFFF43F5E),

    cardBase = Color(0xFF0B0D12),
    cardElevated = Color(0xFF121620),
    glassTintBase = Color(0xFF0B0D12),
    glassTintElevated = Color(0xFF141925),
    glassTintNavBar = Color(0xFF0D1119),
    glassTintInput = Color(0xFF121621),
    glassFallbackTop = Color(0xFF121620),
    glassFallbackBottom = Color(0xFF0A0D12),

    surfaceSubtle = Color(0xFF131722),
    surfacePressed = Color(0xFF1B2232),
    borderSubtle = Color(0xFF212736),
    borderStrong = Color(0xFF334155),
    specularTopLeft = Color(0x38FFFFFF),
    specularMid = Color(0x16FFFFFF),
    specularBottomRight = Color(0x303B82F6),
    specularInnerGlow = Color(0x0BFFFFFF),

    dockTop = Color(0xFF06080D),
    dockBottom = Color(0xFF000000),
    dockDivider = Color(0xFF1E2636),
    navPillBg = Color(0xFF0F131C),

    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF7D8DA6),
    onAccent = Color(0xFFFFFFFF),

    accentCyan = Color(0xFF38BDF8),
    accentBlue = Color(0xFF2563EB),
    accentViolet = Color(0xFF60A5FA),
    accentEmerald = Color(0xFF34D399),
    accentAmber = Color(0xFFFBBF24),
    accentCrimson = Color(0xFFFB7185)
)

/**
 * 2. Industrial Lab (TE-1) — Inspired by Teenage Engineering, Braun & Leica.
 * Warm matte anthracite + subtle technical dot-matrix + International Signal Orange (#FF5A1F).
 */
val IndustrialLabPalette = TagForgePalette(
    isLight = false,
    useHazeBlur = false,
    useDotGrid = true,
    cardCornerScale = 0.68f,
    cardBorderWidth = 1.dp,

    canvasDeep = Color(0xFF111110),
    canvasMid = Color(0xFF151412),
    canvasBottom = Color(0xFF0E0E0D),

    orbSapphire = Color(0xFFCC4112),
    orbAqua = Color(0xFFFF5A1F),
    orbViolet = Color(0xFFD97706),
    orbEmerald = Color(0xFF22C55E),
    orbRose = Color(0xFFEF4444),

    cardBase = Color(0xFF1A1917),
    cardElevated = Color(0xFF22211E),
    glassTintBase = Color(0xFF1A1917),
    glassTintElevated = Color(0xFF252420),
    glassTintNavBar = Color(0xFF1B1A17),
    glassTintInput = Color(0xFF141311),
    glassFallbackTop = Color(0xFF22211E),
    glassFallbackBottom = Color(0xFF181715),

    surfaceSubtle = Color(0xFF24231F),
    surfacePressed = Color(0xFF2F2D28),
    borderSubtle = Color(0xFF33312C),
    borderStrong = Color(0xFF4D4941),
    specularTopLeft = Color(0x36F4F1EA),
    specularMid = Color(0x16F4F1EA),
    specularBottomRight = Color(0x38FF5A1F),
    specularInnerGlow = Color(0x0AF4F1EA),

    dockTop = Color(0xFF141311),
    dockBottom = Color(0xFF0E0D0C),
    dockDivider = Color(0xFF2E2C27),
    navPillBg = Color(0xFF1E1D1A),

    textPrimary = Color(0xFFF4F1EA),
    textSecondary = Color(0xFFC8C2B6),
    textMuted = Color(0xFF8C867B),
    onAccent = Color(0xFFFFFFFF),

    accentCyan = Color(0xFFFF5A1F),    // Signal Orange primary
    accentBlue = Color(0xFFEA580C),
    accentViolet = Color(0xFFF59E0B),  // Warm technical amber secondary
    accentEmerald = Color(0xFF34D399),
    accentAmber = Color(0xFFFBBF24),
    accentCrimson = Color(0xFFEF4444)
)

/**
 * 3. Warm Ceramic — Cozy glare-free beige travertine & terracotta theme.
 * Soft sand canvas, warm cream cards, deep espresso ink, and kiln-fired terracotta accents.
 */
val CeramicLightPalette = TagForgePalette(
    isLight = true,
    useHazeBlur = false,
    useDotGrid = false,
    cardCornerScale = 0.88f,
    cardBorderWidth = 1.dp,

    canvasDeep = Color(0xFFE9E0D1),
    canvasMid = Color(0xFFE3D9C8),
    canvasBottom = Color(0xFFDDD2BF),

    orbSapphire = Color(0xFF963D1C),
    orbAqua = Color(0xFFB8522A),
    orbViolet = Color(0xFF335C67),
    orbEmerald = Color(0xFF247A57),
    orbRose = Color(0xFFC43B3B),

    cardBase = Color(0xFFF3ECE0),
    cardElevated = Color(0xFFF7F1E6),
    glassTintBase = Color(0xFFF3ECE0),
    glassTintElevated = Color(0xFFF7F1E6),
    glassTintNavBar = Color(0xFFF0E8DA),
    glassTintInput = Color(0xFFEAE1D2),
    glassFallbackTop = Color(0xFFF7F1E6),
    glassFallbackBottom = Color(0xFFF1E9DC),

    surfaceSubtle = Color(0xFFE9E0D0),
    surfacePressed = Color(0xFFDFD5C3),
    borderSubtle = Color(0xFFD2C5B0),
    borderStrong = Color(0xFFB9A890),
    specularTopLeft = Color(0xFFCBBBA4),
    specularMid = Color(0xFFE0D5C3),
    specularBottomRight = Color(0xFFD8C9B4),
    specularInnerGlow = Color(0x00FFFFFF),

    dockTop = Color(0xFFF0E8DA),
    dockBottom = Color(0xFFE7DEC9),
    dockDivider = Color(0xFFD1C4AE),
    navPillBg = Color(0xFFE6DCCB),

    textPrimary = Color(0xFF211C17),
    textSecondary = Color(0xFF574D42),
    textMuted = Color(0xFF7D7164),
    onAccent = Color(0xFFFBF7F0),

    accentCyan = Color(0xFFB8522A),    // Kiln-fired Terracotta primary
    accentBlue = Color(0xFF963D1C),
    accentViolet = Color(0xFF335C67),  // Deep Slate Petrol secondary
    accentEmerald = Color(0xFF247A57),
    accentAmber = Color(0xFFC2780A),
    accentCrimson = Color(0xFFC43B3B)
)

/**
 * 4. Atelier Forest — British Racing Green velvet & brushed warm brass.
 * Understated watchmaker luxury with ivory typography and subtle golden rims.
 */
val ForestAtelierPalette = TagForgePalette(
    isLight = false,
    useHazeBlur = false,
    useDotGrid = false,
    cardCornerScale = 0.90f,
    cardBorderWidth = 1.dp,

    canvasDeep = Color(0xFF06110E),
    canvasMid = Color(0xFF0A1B16),
    canvasBottom = Color(0xFF040B09),

    orbSapphire = Color(0xFFB8893D),
    orbAqua = Color(0xFFE2B86B),
    orbViolet = Color(0xFF2DD4BF),
    orbEmerald = Color(0xFF34D399),
    orbRose = Color(0xFFF87171),

    cardBase = Color(0xFF0D1E19),
    cardElevated = Color(0xFF132A23),
    glassTintBase = Color(0xFF0D1E19),
    glassTintElevated = Color(0xFF153028),
    glassTintNavBar = Color(0xFF0E211C),
    glassTintInput = Color(0xFF091612),
    glassFallbackTop = Color(0xFF132A23),
    glassFallbackBottom = Color(0xFF0B1A16),

    surfaceSubtle = Color(0xFF132922),
    surfacePressed = Color(0xFF1B382F),
    borderSubtle = Color(0xFF213F36),
    borderStrong = Color(0x55E2B86B),
    specularTopLeft = Color(0x4DE2B86B),
    specularMid = Color(0x1EE2B86B),
    specularBottomRight = Color(0x385EEAD4),
    specularInnerGlow = Color(0x0CE2B86B),

    dockTop = Color(0xFF081410),
    dockBottom = Color(0xFF040B08),
    dockDivider = Color(0x3AE2B86B),
    navPillBg = Color(0xFF0F231D),

    textPrimary = Color(0xFFF5F2E8),
    textSecondary = Color(0xFFC5CFC8),
    textMuted = Color(0xFF83998F),
    onAccent = Color(0xFF0A1611),      // Crisp dark ink on warm brushed gold buttons

    accentCyan = Color(0xFFE2B86B),    // Brushed Brass primary
    accentBlue = Color(0xFFC69644),
    accentViolet = Color(0xFF5EEAD4),  // Soft Alpine Jade secondary
    accentEmerald = Color(0xFF4ADE80),
    accentAmber = Color(0xFFFBBF24),
    accentCrimson = Color(0xFFF87171)
)

/**
 * 5. Nordic Glass — Restrained visionOS / Scandinavian frosted dark glass.
 * Calm deep slate with subtle glacial light and Haze GPU blur (zero loud AI neon blobs).
 */
val NordicGlassPalette = TagForgePalette(
    isLight = false,
    useHazeBlur = true,
    useDotGrid = false,
    cardCornerScale = 1.0f,
    cardBorderWidth = 1.dp,

    canvasDeep = Color(0xFF080D16),
    canvasMid = Color(0xFF0D1625),
    canvasBottom = Color(0xFF070B13),

    orbSapphire = Color(0xFF1E40AF),
    orbAqua = Color(0xFF38BDF8),
    orbViolet = Color(0xFF3B82F6),
    orbEmerald = Color(0xFF14B8A6),
    orbRose = Color(0xFF60A5FA),

    cardBase = Color(0x2817253D),
    cardElevated = Color(0x38203455),
    glassTintBase = Color(0x2817253D),
    glassTintElevated = Color(0x38203455),
    glassTintNavBar = Color(0x42131F36),
    glassTintInput = Color(0x380D1628),
    glassFallbackTop = Color(0xDF142138),
    glassFallbackBottom = Color(0xD40C1526),

    surfaceSubtle = Color(0x1AFFFFFF),
    surfacePressed = Color(0x28FFFFFF),
    borderSubtle = Color(0x24FFFFFF),
    borderStrong = Color(0x4DFFFFFF),
    specularTopLeft = Color(0x70FFFFFF),
    specularMid = Color(0x1CFFFFFF),
    specularBottomRight = Color(0x4093C5FD),
    specularInnerGlow = Color(0x16FFFFFF),

    dockTop = Color(0xFF0A1221),
    dockBottom = Color(0xFF060B15),
    dockDivider = Color(0x2E93C5FD),
    navPillBg = Color(0x28192842),

    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF8EA1BC),
    onAccent = Color(0xFFFFFFFF),

    accentCyan = Color(0xFF38BDF8),
    accentBlue = Color(0xFF2563EB),
    accentViolet = Color(0xFF7DD3FC),  // Cool Glacial Frost (replaces generic purple)
    accentEmerald = Color(0xFF34D399),
    accentAmber = Color(0xFFFBBF24),
    accentCrimson = Color(0xFFFB7185)
)

fun paletteForTheme(mode: AppThemeMode): TagForgePalette = when (mode) {
    AppThemeMode.AMOLED_BLACK -> AmoledTitaniumPalette
    AppThemeMode.INDUSTRIAL_LAB -> IndustrialLabPalette
    AppThemeMode.CERAMIC_LIGHT -> CeramicLightPalette
    AppThemeMode.FOREST_ATELIER -> ForestAtelierPalette
    AppThemeMode.LIQUID_GLASS -> NordicGlassPalette
}

val LocalTagForgePalette = staticCompositionLocalOf { NordicGlassPalette }

/**
 * Theme-reactive color facade backed by [LocalTagForgePalette].
 * Automatically updates every screen, control, card, dialog, and overlay when the user switches themes.
 */
object LiquidColors {
    val IsLight: Boolean @Composable get() = LocalTagForgePalette.current.isLight

    val CanvasDeep: Color @Composable get() = LocalTagForgePalette.current.canvasDeep
    val CanvasMid: Color @Composable get() = LocalTagForgePalette.current.canvasMid
    val CanvasBottom: Color @Composable get() = LocalTagForgePalette.current.canvasBottom

    val OrbSapphire: Color @Composable get() = LocalTagForgePalette.current.orbSapphire
    val OrbAqua: Color @Composable get() = LocalTagForgePalette.current.orbAqua
    val OrbViolet: Color @Composable get() = LocalTagForgePalette.current.orbViolet
    val OrbEmerald: Color @Composable get() = LocalTagForgePalette.current.orbEmerald
    val OrbRose: Color @Composable get() = LocalTagForgePalette.current.orbRose

    val CardBase: Color @Composable get() = LocalTagForgePalette.current.cardBase
    val CardElevated: Color @Composable get() = LocalTagForgePalette.current.cardElevated
    val GlassTintBase: Color @Composable get() = LocalTagForgePalette.current.glassTintBase
    val GlassTintElevated: Color @Composable get() = LocalTagForgePalette.current.glassTintElevated
    val GlassTintNavBar: Color @Composable get() = LocalTagForgePalette.current.glassTintNavBar
    val GlassTintInput: Color @Composable get() = LocalTagForgePalette.current.glassTintInput
    val GlassFallbackTop: Color @Composable get() = LocalTagForgePalette.current.glassFallbackTop
    val GlassFallbackBottom: Color @Composable get() = LocalTagForgePalette.current.glassFallbackBottom

    val SurfaceSubtle: Color @Composable get() = LocalTagForgePalette.current.surfaceSubtle
    val SurfacePressed: Color @Composable get() = LocalTagForgePalette.current.surfacePressed
    val BorderSubtle: Color @Composable get() = LocalTagForgePalette.current.borderSubtle
    val BorderStrong: Color @Composable get() = LocalTagForgePalette.current.borderStrong

    val SpecularTopLeft: Color @Composable get() = LocalTagForgePalette.current.specularTopLeft
    val SpecularMid: Color @Composable get() = LocalTagForgePalette.current.specularMid
    val SpecularBottomRight: Color @Composable get() = LocalTagForgePalette.current.specularBottomRight
    val SpecularInnerGlow: Color @Composable get() = LocalTagForgePalette.current.specularInnerGlow

    val DockTop: Color @Composable get() = LocalTagForgePalette.current.dockTop
    val DockBottom: Color @Composable get() = LocalTagForgePalette.current.dockBottom
    val DockDivider: Color @Composable get() = LocalTagForgePalette.current.dockDivider
    val NavPillBg: Color @Composable get() = LocalTagForgePalette.current.navPillBg

    val TextPrimary: Color @Composable get() = LocalTagForgePalette.current.textPrimary
    val TextSecondary: Color @Composable get() = LocalTagForgePalette.current.textSecondary
    val TextMuted: Color @Composable get() = LocalTagForgePalette.current.textMuted
    val OnAccent: Color @Composable get() = LocalTagForgePalette.current.onAccent

    val AccentCyan: Color @Composable get() = LocalTagForgePalette.current.accentCyan
    val AccentBlue: Color @Composable get() = LocalTagForgePalette.current.accentBlue
    val AccentViolet: Color @Composable get() = LocalTagForgePalette.current.accentViolet
    val AccentEmerald: Color @Composable get() = LocalTagForgePalette.current.accentEmerald
    val AccentAmber: Color @Composable get() = LocalTagForgePalette.current.accentAmber
    val AccentCrimson: Color @Composable get() = LocalTagForgePalette.current.accentCrimson
}
