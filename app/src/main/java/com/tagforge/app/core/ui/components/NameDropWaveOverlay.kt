package com.tagforge.app.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ui.effects.NameDropHaptics
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.hypot
import kotlin.math.sin

enum class NameDropKind {
    WIFI,
    VCARD,
    NFC_TAG,
    URL,
    TOUCH_SHARE_SENT,
    WRITE_DONE
}

data class NameDropEvent(
    val id: Long = System.nanoTime(),
    val title: String,
    val subtitle: String,
    val kind: NameDropKind
)

/**
 * Global event bus allowing any screen/ViewModel/NFC callback to trigger
 * the full-screen NameDrop-style top-edge liquid light wave + floating glass pill.
 */
object NameDropEffectBus {
    private val _events = MutableSharedFlow<NameDropEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<NameDropEvent> = _events.asSharedFlow()

    fun emit(
        title: String,
        subtitle: String,
        kind: NameDropKind
    ) {
        _events.tryEmit(NameDropEvent(title = title, subtitle = subtitle, kind = kind))
    }
}

@Composable
private fun paletteFor(kind: NameDropKind): Pair<Color, Color> {
    val isLight = LocalTagForgePalette.current.isLight
    if (isLight) {
        return when (kind) {
            NameDropKind.WIFI -> Color(0xFFB8522A) to Color(0xFFD68649)
            NameDropKind.VCARD -> Color(0xFF335C67) to Color(0xFFB8522A)
            NameDropKind.NFC_TAG -> Color(0xFFB8522A) to Color(0xFFD68649)
            NameDropKind.URL -> Color(0xFF335C67) to Color(0xFFD68649)
            NameDropKind.TOUCH_SHARE_SENT -> Color(0xFFB8522A) to Color(0xFFD68649)
            NameDropKind.WRITE_DONE -> Color(0xFFB8522A) to Color(0xFF335C67)
        }
    }
    return when (kind) {
        NameDropKind.WIFI -> LiquidColors.AccentCyan to LiquidColors.AccentBlue
        NameDropKind.VCARD -> LiquidColors.AccentViolet to LiquidColors.AccentCyan
        NameDropKind.NFC_TAG -> LiquidColors.AccentCyan to LiquidColors.AccentBlue
        NameDropKind.URL -> LiquidColors.AccentBlue to LiquidColors.AccentCyan
        NameDropKind.TOUCH_SHARE_SENT -> LiquidColors.AccentCyan to LiquidColors.AccentViolet
        NameDropKind.WRITE_DONE -> LiquidColors.AccentCyan to LiquidColors.AccentEmerald
    }
}

/**
 * Root full-screen overlay rendering the signature NameDrop liquid light shockwave
 * emanating from the top edge of the display + a floating glass arrival banner.
 * Non-blocking: does not intercept touch gestures.
 */
@Composable
fun NameDropWaveOverlay(
    hapticEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentHapticEnabled by rememberUpdatedState(hapticEnabled)
    var activeEvent by remember { mutableStateOf<NameDropEvent?>(null) }
    var showBanner by remember { mutableStateOf(false) }
    val waveProgress = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        NameDropEffectBus.events.collectLatest { event ->
            waveProgress.snapTo(0f)
            activeEvent = event
            showBanner = true
            NameDropHaptics.playWaveArrival(context, currentHapticEnabled)
            waveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
            )
            delay(950L)
            showBanner = false
            delay(320L)
            activeEvent = null
        }
    }

    val event = activeEvent ?: return
    val (primaryAccent, secondaryAccent) = paletteFor(event.kind)
    val isLightTheme = LocalTagForgePalette.current.isLight
    val progress = waveProgress.value

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Full-screen top-originating liquid light shockwave + edge aura
        if (progress < 0.999f) {
            val coreHighlight = if (isLightTheme) primaryAccent else Color.White
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width * 0.5f, 0f)
                val maxRadius = hypot(size.width * 0.72f, size.height * 1.05f)
                val envelope = sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)

                // Soft luminous bloom anchored at the top NFC/camera edge
                val bloomRadius = (size.width * (0.68f + progress * 0.95f)).coerceAtLeast(1f)
                val bloomAlpha = ((1f - progress) * if (isLightTheme) 0.72f else 0.92f).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to coreHighlight.copy(alpha = (if (isLightTheme) 0.55f else 0.85f) * bloomAlpha),
                            0.20f to primaryAccent.copy(alpha = 0.56f * bloomAlpha),
                            0.52f to secondaryAccent.copy(alpha = 0.24f * bloomAlpha),
                            1.0f to Color.Transparent
                        ),
                        center = origin,
                        radius = bloomRadius
                    ),
                    radius = bloomRadius,
                    center = origin
                )

                // Primary expanding liquid shockwave ring
                val ring1Radius = (24.dp.toPx() + maxRadius * progress).coerceAtLeast(1f)
                val ring1Alpha = ((1f - progress) * 0.98f).coerceIn(0f, 1f)
                drawCircle(
                    color = primaryAccent.copy(alpha = 0.30f * ring1Alpha),
                    radius = ring1Radius,
                    center = origin,
                    style = Stroke(width = (58.dp * (1f - progress * 0.45f)).toPx())
                )
                drawCircle(
                    color = secondaryAccent.copy(alpha = 0.62f * ring1Alpha),
                    radius = ring1Radius,
                    center = origin,
                    style = Stroke(width = (16.dp * (1f - progress * 0.35f)).toPx())
                )
                drawCircle(
                    color = coreHighlight.copy(alpha = (if (isLightTheme) 0.78f else 0.85f) * ring1Alpha),
                    radius = ring1Radius,
                    center = origin,
                    style = Stroke(width = 3.5.dp.toPx())
                )

                // Trailing chromatic refraction ring (NameDrop prismatic ripple)
                val trailProgress = ((progress - 0.11f) / 0.89f).coerceIn(0f, 1f)
                if (trailProgress > 0f && trailProgress < 1f) {
                    val ring2Radius = (18.dp.toPx() + maxRadius * trailProgress).coerceAtLeast(1f)
                    val ring2Alpha = ((1f - trailProgress) * 0.72f).coerceIn(0f, 1f)
                    drawCircle(
                        color = secondaryAccent.copy(alpha = 0.38f * ring2Alpha),
                        radius = ring2Radius,
                        center = origin,
                        style = Stroke(width = 26.dp.toPx())
                    )
                    drawCircle(
                        color = primaryAccent.copy(alpha = 0.58f * ring2Alpha),
                        radius = ring2Radius,
                        center = origin,
                        style = Stroke(width = 4.5.dp.toPx())
                    )
                }

                // Luminous screen-edge rim wrap sweeping top-to-bottom
                val edgeAlpha = (envelope * 0.72f).coerceIn(0f, 1f)
                val sweepY = size.height * progress
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to coreHighlight.copy(alpha = 0.82f * edgeAlpha),
                            0.25f to primaryAccent.copy(alpha = 0.76f * edgeAlpha),
                            0.65f to secondaryAccent.copy(alpha = 0.46f * edgeAlpha),
                            1.0f to Color.Transparent
                        ),
                        startY = (sweepY - size.height * 0.55f).coerceAtLeast(0f),
                        endY = (sweepY + size.height * 0.55f).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
                    style = Stroke(width = 7.dp.toPx())
                )
            }
        }

        // 2. Dynamic floating arrival pill descending from top edge
        AnimatedVisibility(
            visible = showBanner,
            enter = slideInVertically(
                initialOffsetY = { -it - 40 },
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { -it - 40 },
                animationSpec = tween(260)
            ) + scaleOut(targetScale = 0.92f, animationSpec = tween(220)) + fadeOut(tween(220)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 20.dp, end = 20.dp)
        ) {
            val icon = when (event.kind) {
                NameDropKind.WIFI -> Icons.Rounded.Wifi
                NameDropKind.VCARD -> Icons.Rounded.ContactPage
                NameDropKind.NFC_TAG -> Icons.Rounded.Nfc
                NameDropKind.URL -> Icons.Rounded.Link
                NameDropKind.TOUCH_SHARE_SENT -> Icons.Rounded.Sensors
                NameDropKind.WRITE_DONE -> Icons.Rounded.CheckCircle
            }

            val themePalette = LocalTagForgePalette.current
            val pillShape = RoundedCornerShape((28f * themePalette.cardCornerScale).dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                themePalette.cardElevated.copy(alpha = 0.96f),
                                themePalette.cardBase.copy(alpha = 0.95f)
                            )
                        )
                    )
                    .border(
                        width = 1.25.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                themePalette.borderStrong,
                                primaryAccent.copy(alpha = 0.88f),
                                secondaryAccent.copy(alpha = 0.78f)
                            )
                        ),
                        shape = pillShape
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    primaryAccent.copy(alpha = if (themePalette.isLight) 0.22f else 0.40f),
                                    secondaryAccent.copy(alpha = if (themePalette.isLight) 0.10f else 0.18f)
                                )
                            )
                        )
                        .border(1.dp, primaryAccent.copy(alpha = 0.48f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (themePalette.isLight) primaryAccent else themePalette.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = themePalette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (event.subtitle.isNotBlank()) {
                        Text(
                            text = event.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = primaryAccent,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ambient breathing NameDrop-style aurora light anchored at the top edge of the screen
 * while waiting for another phone in Touch Share (HCE) mode.
 */
@Composable
fun TopEdgeAuroraGlow(
    primaryColor: Color,
    secondaryColor: Color,
    peerConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "touch_share_aurora")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (peerConnected) 850 else 2200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_wave"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_breathe"
    )

    val isLight = LocalTagForgePalette.current.isLight
    val coreHighlight = if (isLight) primaryColor else Color.White
    val rippleHighlight = if (isLight) secondaryColor else Color.White

    Canvas(modifier = modifier.fillMaxSize()) {
        val origin = Offset(size.width * 0.5f, 0f)
        val baseRadius = size.width * (if (peerConnected) 0.92f else 0.72f) * breathe

        // Breathing top-edge NameDrop aurora glow
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to coreHighlight.copy(alpha = if (isLight) (if (peerConnected) 0.34f else 0.22f) else (if (peerConnected) 0.75f else 0.48f)),
                    0.26f to secondaryColor.copy(alpha = if (isLight) (if (peerConnected) 0.22f else 0.14f) else (if (peerConnected) 0.50f else 0.32f)),
                    0.60f to primaryColor.copy(alpha = if (isLight) (if (peerConnected) 0.08f else 0.05f) else (if (peerConnected) 0.22f else 0.12f)),
                    1.0f to Color.Transparent
                ),
                center = origin,
                radius = baseRadius.coerceAtLeast(1f)
            ),
            radius = baseRadius.coerceAtLeast(1f),
            center = origin
        )

        // Two continuous slow ripples radiating down from the top NFC edge
        listOf(pulse, (pulse + 0.5f) % 1f).forEach { p ->
            val r = (18.dp.toPx() + size.width * 1.15f * p).coerceAtLeast(1f)
            val a = ((1f - p) * (if (peerConnected) 0.65f else 0.38f)).coerceIn(0f, 1f)
            if (isLight) {
                // Refined architectural rings on warm beige ceramic (soft halo + crisp fine line)
                drawCircle(
                    color = secondaryColor.copy(alpha = a * 0.32f),
                    radius = r,
                    center = origin,
                    style = Stroke(width = (6.dp * (1f - p * 0.5f)).toPx())
                )
                drawCircle(
                    color = primaryColor.copy(alpha = a * 0.78f),
                    radius = r,
                    center = origin,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            } else {
                drawCircle(
                    color = primaryColor.copy(alpha = a),
                    radius = r,
                    center = origin,
                    style = Stroke(width = (10.dp * (1f - p * 0.6f)).toPx())
                )
                drawCircle(
                    color = rippleHighlight.copy(alpha = a * 0.50f),
                    radius = r,
                    center = origin,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}
