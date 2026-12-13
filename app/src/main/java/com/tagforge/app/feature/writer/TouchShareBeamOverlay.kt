package com.tagforge.app.feature.writer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.nfc.HcePayloadKind
import com.tagforge.app.core.nfc.HceShareSession
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCapsule
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.NameDropEffectBus
import com.tagforge.app.core.ui.components.NameDropKind
import com.tagforge.app.core.ui.components.TopEdgeAuroraGlow
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalHazeState
import com.tagforge.app.core.ui.theme.LocalTagForgePalette
import com.tagforge.app.core.ui.theme.tr

/**
 * Full-screen NameDrop-inspired Touch Share (HCE Type 4 NDEF) beam overlay.
 * Rendered inside TagForgeRootApp right beneath NameDropWaveOverlay so the
 * top-edge aurora touches the physical top of the screen and the delivery shockwave
 * explodes right over this experience.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TouchShareBeamOverlay(
    session: HceShareSession?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = session != null) {
        onClose()
    }

    AnimatedVisibility(
        visible = session != null,
        enter = fadeIn() + scaleIn(initialScale = 0.96f),
        exit = fadeOut() + scaleOut(targetScale = 0.97f),
        modifier = modifier.fillMaxSize()
    ) {
        val active = session ?: return@AnimatedVisibility
        val palette = LocalTagForgePalette.current

        // Disable underlying-screen Haze blur inside this opaque full-screen overlay so cards
        // never bleed through the screen behind Touch Share.
        CompositionLocalProvider(LocalHazeState provides null) {
        val byteUnit = tr("Б", "B")

        val (primaryAccent, secondaryAccent) = when {
            active.kind == HcePayloadKind.WIFI && active.wifiMissingPassword ->
                LiquidColors.AccentAmber to LiquidColors.AccentCrimson
            palette.isLight -> when (active.kind) {
                // Warm Ceramic: kiln terracotta + sunlit copper-amber (zero clashing green)
                HcePayloadKind.WIFI -> Color(0xFFB8522A) to Color(0xFFD68649)
                HcePayloadKind.VCARD -> Color(0xFF335C67) to Color(0xFFB8522A)
                HcePayloadKind.URL -> Color(0xFFB8522A) to Color(0xFF335C67)
                else -> Color(0xFFB8522A) to Color(0xFFD68649)
            }
            else -> when (active.kind) {
                HcePayloadKind.WIFI -> LiquidColors.AccentCyan to LiquidColors.AccentBlue
                HcePayloadKind.VCARD -> LiquidColors.AccentViolet to LiquidColors.AccentCyan
                HcePayloadKind.URL -> LiquidColors.AccentCyan to LiquidColors.AccentViolet
                HcePayloadKind.TEXT -> LiquidColors.AccentBlue to LiquidColors.AccentCyan
                HcePayloadKind.AAR -> LiquidColors.AccentCyan to LiquidColors.AccentViolet
                HcePayloadKind.SMS -> LiquidColors.AccentEmerald to LiquidColors.AccentCyan
                HcePayloadKind.PHONE -> LiquidColors.AccentEmerald to LiquidColors.AccentBlue
                HcePayloadKind.GEO -> LiquidColors.AccentAmber to LiquidColors.AccentCyan
            }
        }

        val kindIcon = when (active.kind) {
            HcePayloadKind.WIFI -> Icons.Rounded.Wifi
            HcePayloadKind.VCARD -> Icons.Rounded.ContactPage
            HcePayloadKind.URL -> Icons.Rounded.Link
            HcePayloadKind.TEXT -> Icons.AutoMirrored.Rounded.Notes
            HcePayloadKind.AAR -> Icons.Rounded.Apps
            HcePayloadKind.SMS -> Icons.Rounded.Sms
            HcePayloadKind.PHONE -> Icons.Rounded.Call
            HcePayloadKind.GEO -> Icons.Rounded.LocationOn
        }

        val previewWaveTitle = tr("Передано касанием!", "Sent by Touch!")

        Box(
            modifier = Modifier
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
                // Consume touches so underlying screens cannot be clicked while beaming
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            // Top-edge NameDrop breathing aurora glow
            TopEdgeAuroraGlow(
                primaryColor = primaryAccent,
                secondaryColor = secondaryAccent,
                peerConnected = active.isPeerConnected
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top NFC contact cue anchored right below the camera/earpiece edge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(38.dp))
                    LiquidGlassCapsule(
                        accentRim = if (active.isPeerConnected) LiquidColors.AccentEmerald else primaryAccent,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = if (active.isPeerConnected) LiquidColors.AccentEmerald else primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (active.isPeerConnected) {
                                    tr("Контакт! Передача…", "Connected! Beaming…")
                                } else {
                                    tr("Поднесите второй телефон", "Bring Another Phone Close")
                                },
                                color = LiquidColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(LiquidColors.CardElevated)
                            .border(1.dp, LiquidColors.BorderStrong, CircleShape)
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Закрыть", "Close"),
                            tint = LiquidColors.TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Scrollable middle payload card so bottom buttons can never be squeezed or clipped
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                // Central glowing payload card
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 30.dp,
                    accentRim = if (active.transferCount > 0) LiquidColors.AccentEmerald else primaryAccent,
                    elevated = true
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = if (palette.isLight) {
                                            listOf(
                                                primaryAccent.copy(alpha = 0.22f),
                                                secondaryAccent.copy(alpha = 0.08f)
                                            )
                                        } else {
                                            listOf(
                                                primaryAccent.copy(alpha = 0.40f),
                                                secondaryAccent.copy(alpha = 0.16f)
                                            )
                                        }
                                    )
                                )
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(
                                        colors = if (palette.isLight) {
                                            listOf(
                                                primaryAccent.copy(alpha = 0.65f),
                                                secondaryAccent.copy(alpha = 0.35f)
                                            )
                                        } else {
                                            listOf(
                                                palette.specularTopLeft,
                                                primaryAccent.copy(alpha = 0.80f)
                                            )
                                        }
                                    ),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = kindIcon,
                                contentDescription = null,
                                tint = if (palette.isLight) primaryAccent else LiquidColors.TextPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Text(
                            text = tr("Передача касанием", "Touch Share Active"),
                            style = MaterialTheme.typography.headlineSmall,
                            color = LiquidColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = active.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = primaryAccent,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (active.subtitle.isNotBlank()) {
                            Text(
                                text = active.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = LiquidColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LiquidGlassBadge(
                                text = "HCE Type 4 • ${active.payloadByteCount} $byteUnit",
                                color = primaryAccent
                            )
                            if (active.kind == HcePayloadKind.WIFI) {
                                when {
                                    active.wifiMissingPassword -> LiquidGlassBadge(
                                        text = tr("⚠ Пароль не задан", "⚠ No password"),
                                        color = LiquidColors.AccentAmber
                                    )
                                    active.wifiHasPassword -> LiquidGlassBadge(
                                        text = tr("✓ С паролем", "✓ With password"),
                                        color = LiquidColors.AccentEmerald
                                    )
                                    else -> LiquidGlassBadge(
                                        text = tr("✓ Открытая сеть", "✓ Open network"),
                                        color = LiquidColors.AccentEmerald
                                    )
                                }
                            }
                            if (active.transferCount > 0) {
                                LiquidGlassBadge(
                                    text = tr("Передано: ${active.transferCount}", "Sent: ${active.transferCount}"),
                                    color = LiquidColors.AccentEmerald
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        // Honest platform & password guidance box
                        val compatText = when {
                            active.kind == HcePayloadKind.WIFI && active.wifiMissingPassword -> tr(
                                "Внимание: передаётся только имя сети без пароля! Чтобы передать с паролем, закройте экран и импортируйте пароль через QR «Поделиться Wi-Fi» или введите его вручную.",
                                "Warning: only the network SSID will be shared without a password! Close this screen and import the password via \"Share Wi-Fi\" QR or enter it manually."
                            )
                            active.kind == HcePayloadKind.URL -> tr(
                                "Приложите спинку к NFC-антенне другого Android или верхней грани iPhone — ссылка откроется мгновенно.",
                                "Touch backs with another Android or the top edge of an iPhone — the URL opens immediately."
                            )
                            else -> tr(
                                "Приложите спинку к NFC другого Android — данные придут сразу без физической метки.\n(iPhone в фоне читает только ссылки URL.)",
                                "Touch backs with another Android to beam directly without a physical tag.\n(iPhone background NFC supports URLs only.)"
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (active.wifiMissingPassword) LiquidColors.AccentAmber.copy(alpha = 0.12f)
                                    else LiquidColors.SurfaceSubtle
                                )
                                .border(
                                    1.dp,
                                    if (active.wifiMissingPassword) LiquidColors.AccentAmber.copy(alpha = 0.45f)
                                    else LiquidColors.BorderSubtle,
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        active.wifiMissingPassword -> Icons.Rounded.WarningAmber
                                        active.transferCount > 0 -> Icons.Rounded.CheckCircle
                                        else -> Icons.Rounded.Sensors
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        active.wifiMissingPassword -> LiquidColors.AccentAmber
                                        active.transferCount > 0 -> LiquidColors.AccentEmerald
                                        else -> LiquidColors.TextSecondary
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = compatText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active.wifiMissingPassword) LiquidColors.AccentAmber else LiquidColors.TextSecondary,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
                }

                Spacer(Modifier.height(14.dp))

                // Preview wave button + Close button
                val previewKind = when (active.kind) {
                    HcePayloadKind.WIFI -> NameDropKind.WIFI
                    HcePayloadKind.VCARD -> NameDropKind.VCARD
                    HcePayloadKind.URL -> NameDropKind.URL
                    else -> NameDropKind.TOUCH_SHARE_SENT
                }
                val btnBackdropShape = if (palette.cardCornerScale < 0.8f) {
                    RoundedCornerShape(12.dp)
                } else {
                    RoundedCornerShape(percent = 50)
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassSecondaryButton(
                        text = tr("Проверить эффект волны", "Preview Wave Effect"),
                        icon = Icons.Rounded.AutoAwesome,
                        accentColor = primaryAccent,
                        onClick = {
                            NameDropEffectBus.emit(
                                title = previewWaveTitle,
                                subtitle = active.label,
                                kind = previewKind
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (palette.isLight) Modifier.background(palette.cardElevated, btnBackdropShape)
                                else Modifier
                            )
                    )
                    LiquidGlassSecondaryButton(
                        text = tr("Завершить передачу", "Stop Touch Share"),
                        icon = Icons.Rounded.Close,
                        accentColor = LiquidColors.AccentCrimson,
                        onClick = onClose,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (palette.isLight) Modifier.background(palette.cardElevated, btnBackdropShape)
                                else Modifier
                            )
                    )
                }
            }
        }
        }
    }
}
