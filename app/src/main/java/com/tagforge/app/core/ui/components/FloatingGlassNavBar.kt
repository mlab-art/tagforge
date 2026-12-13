package com.tagforge.app.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

enum class TagForgeTab(
    val label: String,
    val labelEn: String,
    val icon: ImageVector
) {
    SCANNER("Сканер", "Scanner", Icons.Rounded.Nfc),
    WRITER("Запись", "Write", Icons.Rounded.EditNote),
    SCENARIOS("Сценарии", "Scenarios", Icons.Rounded.AutoAwesome),
    SETTINGS("Настройки", "Settings", Icons.Rounded.Settings);

    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else label
}

private data class TabSlotBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * Docked bottom navigation bar adapting to every TagForge visual theme
 * (including Ceramic Light, Industrial Lab, Atelier Forest, AMOLED Titanium, and Nordic Glass)
 * with a continuous gliding highlight synced 1:1 to pager swipe/scroll.
 */
@Composable
fun FloatingGlassNavBar(
    selectedTab: TagForgeTab,
    onSelectTab: (TagForgeTab) -> Unit,
    modifier: Modifier = Modifier,
    pagerPosition: Float = when (selectedTab) {
        TagForgeTab.SCANNER -> 0f
        TagForgeTab.WRITER -> 1f
        TagForgeTab.SCENARIOS -> 2f
        TagForgeTab.SETTINGS -> 0f
    },
    hazeState: HazeState? = null
) {
    val palette = LocalTagForgePalette.current
    val lang = LocalAppLanguage.current
    val mainTabs = remember {
        listOf(TagForgeTab.SCANNER, TagForgeTab.WRITER, TagForgeTab.SCENARIOS)
    }
    val settingsSelected = selectedTab == TagForgeTab.SETTINGS
    val clampedPosition = pagerPosition.coerceIn(0f, (mainTabs.size - 1).toFloat())

    val mainHighlightAlpha by animateFloatAsState(
        targetValue = if (settingsSelected) 0f else 1f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "main_nav_highlight_alpha"
    )
    val settingsFocus by animateFloatAsState(
        targetValue = if (settingsSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "settings_nav_focus"
    )

    val slotBounds = remember { mutableStateMapOf<Int, TabSlotBounds>() }

    val dockBackgroundBrush = Brush.verticalGradient(
        colors = listOf(palette.dockTop, palette.dockBottom)
    )
    val topDividerBrush = Brush.horizontalGradient(
        colors = listOf(
            palette.dockDivider.copy(alpha = 0.35f),
            palette.dockDivider,
            palette.dockDivider.copy(alpha = 0.35f)
        )
    )

    // Pre-hoist palette colors for non-composable drawBehind scope
    val accentPrimary = palette.accentCyan
    val accentCompanion = palette.accentBlue
    val isLight = palette.isLight
    val pillHighlightRimTop = if (isLight) accentPrimary.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.45f)
    val pillHighlightRimBottom = accentPrimary.copy(alpha = if (isLight) 0.20f else 0.25f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(dockBackgroundBrush)
    ) {
        // Clean 1dp top separator
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(topDividerBrush)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pillShape = RoundedCornerShape(percent = 50)
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(pillShape)
                    .background(palette.navPillBg)
                    .border(
                        width = 1.dp,
                        color = palette.borderSubtle,
                        shape = pillShape
                    )
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.drawBehind {
                        if (mainHighlightAlpha <= 0.01f) return@drawBehind
                        val lowIdx = floor(clampedPosition).toInt().coerceIn(0, mainTabs.lastIndex)
                        val highIdx = ceil(clampedPosition).toInt().coerceIn(0, mainTabs.lastIndex)
                        val low = slotBounds[lowIdx] ?: return@drawBehind
                        val high = slotBounds[highIdx] ?: low
                        val f = (clampedPosition - lowIdx).coerceIn(0f, 1f)

                        val left = lerpFloat(low.left, high.left, f)
                        val top = lerpFloat(low.top, high.top, f)
                        val width = lerpFloat(low.width, high.width, f)
                        val height = lerpFloat(low.height, high.height, f)
                        if (width <= 0f || height <= 0f) return@drawBehind

                        val radius = CornerRadius(height / 2f, height / 2f)
                        val rectTopLeft = Offset(left, top)
                        val rectSize = Size(width, height)

                        if (isLight) {
                            // Crisp solid cobalt highlight pill on porcelain daylight theme
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        accentPrimary.copy(alpha = 0.96f * mainHighlightAlpha),
                                        accentCompanion.copy(alpha = 0.96f * mainHighlightAlpha)
                                    ),
                                    startX = left,
                                    endX = left + width
                                ),
                                topLeft = rectTopLeft,
                                size = rectSize,
                                cornerRadius = radius
                            )
                        } else {
                            // Translucent luminous accent pill on dark themes
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        accentPrimary.copy(alpha = 0.28f * mainHighlightAlpha),
                                        accentCompanion.copy(alpha = 0.28f * mainHighlightAlpha)
                                    ),
                                    startX = left,
                                    endX = left + width
                                ),
                                topLeft = rectTopLeft,
                                size = rectSize,
                                cornerRadius = radius
                            )

                            val strokePx = 1.dp.toPx()
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        pillHighlightRimTop.copy(alpha = pillHighlightRimTop.alpha * mainHighlightAlpha),
                                        pillHighlightRimBottom.copy(alpha = pillHighlightRimBottom.alpha * mainHighlightAlpha)
                                    ),
                                    startY = top,
                                    endY = top + height
                                ),
                                topLeft = Offset(left + strokePx / 2f, top + strokePx / 2f),
                                size = Size((width - strokePx).coerceAtLeast(0f), (height - strokePx).coerceAtLeast(0f)),
                                cornerRadius = radius,
                                style = Stroke(width = strokePx)
                            )
                        }
                    },
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    mainTabs.forEachIndexed { index, tab ->
                        val rawFocus = (1f - abs(clampedPosition - index)).coerceIn(0f, 1f)
                        val focus = rawFocus * mainHighlightAlpha
                        val activeTextTarget = if (isLight) palette.onAccent else palette.textPrimary
                        val activeIconTarget = if (isLight) palette.onAccent else palette.accentCyan
                        val textColor = lerpColor(palette.textMuted, activeTextTarget, focus)
                        val iconTint = lerpColor(palette.textMuted, activeIconTarget, focus)

                        Row(
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInParent()
                                    slotBounds[index] = TabSlotBounds(
                                        left = pos.x,
                                        top = pos.y,
                                        width = coords.size.width.toFloat(),
                                        height = coords.size.height.toFloat()
                                    )
                                }
                                .clip(RoundedCornerShape(percent = 50))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectTab(tab) }
                                )
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            val tabLabel = tab.localizedLabel(lang)
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tabLabel,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tabLabel,
                                color = textColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            // Perfectly circular framed Settings gear button synced with active theme palette
            val outerRingColor = lerpColor(palette.borderStrong, palette.accentCyan, settingsFocus)
            val innerBorderColor = lerpColor(palette.borderSubtle, palette.accentCyan.copy(alpha = 0.65f), settingsFocus)
            val gearTint = if (isLight) {
                lerpColor(palette.textSecondary, palette.onAccent, settingsFocus)
            } else {
                lerpColor(palette.textSecondary, palette.accentCyan, settingsFocus)
            }

            Box(
                modifier = Modifier
                    .requiredSize(52.dp)
                    .clip(CircleShape)
                    .background(palette.navPillBg)
                    .border(
                        width = 1.3.dp,
                        color = outerRingColor,
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectTab(TagForgeTab.SETTINGS) }
                    )
                    .padding(5.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isLight) {
                                    listOf(
                                        palette.accentCyan.copy(alpha = 0.96f * settingsFocus),
                                        palette.accentBlue.copy(alpha = 0.96f * settingsFocus)
                                    )
                                } else {
                                    listOf(
                                        palette.accentCyan.copy(alpha = 0.30f * settingsFocus),
                                        palette.accentBlue.copy(alpha = 0.30f * settingsFocus)
                                    )
                                }
                            )
                        )
                        .border(
                            width = if (settingsFocus > 0.5f) 1.dp else 0.8.dp,
                            color = innerBorderColor,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = TagForgeTab.SETTINGS.localizedLabel(lang),
                        tint = gearTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}
