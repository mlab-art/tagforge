package com.tagforge.app.feature.writer

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tagforge.app.core.ndef.GeoUriFormat
import com.tagforge.app.core.ndef.NdefQuickUriEncoder
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr

@Composable
fun SmsWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val previewUri = remember(state.smsPhone, state.smsMessage) {
        NdefQuickUriEncoder.buildSmsUri(state.smsPhone, state.smsMessage)
    }

    val hasSmsData = state.smsPhone.isNotBlank() || state.smsMessage.isNotBlank()

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Отправка SMS", "Send SMS"),
            subtitle = tr(
                "Открывает готовое сообщение на Android и iPhone по касанию NFC",
                "Opens a pre-filled SMS on Android & iPhone with one NFC tap"
            ),
            trailing = if (hasSmsData) {
                {
                    QuickSectionClearButton(
                        contentDescription = tr("Очистить SMS", "Clear SMS"),
                        onClick = viewModel::clearSmsSection
                    )
                }
            } else null
        )
        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.smsPhone,
            onValueChange = viewModel::onSmsPhoneChange,
            label = tr("Номер получателя", "Recipient phone number"),
            placeholder = "+7 999 123-45-67",
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Sms,
                    contentDescription = null,
                    tint = LiquidColors.AccentEmerald
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.smsMessage,
            onValueChange = viewModel::onSmsMessageChange,
            label = tr("Текст сообщения (необязательно)", "Message text (optional)"),
            placeholder = tr("Например: Я приехал, открывай!", "e.g. I'm outside!"),
            singleLine = false,
            maxLines = 4,
            supportingText = tr(
                "Можно оставить пустым — тогда просто откроется чат с номером",
                "Leave blank to simply open a new message to this number"
            )
        )

        if (previewUri != null) {
            Spacer(Modifier.height(10.dp))
            QuickUriPreviewPill(previewUri)
        }
    }
}

@Composable
fun PhoneWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val previewUri = remember(state.phoneNumber) {
        NdefQuickUriEncoder.buildTelUri(state.phoneNumber)
    }

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Быстрый звонок (tel:)", "Quick Phone Call (tel:)"),
            subtitle = tr(
                "Набирает номер в одно касание на Android и iPhone без установки TagForge",
                "Dials a phone number in one tap on Android & iPhone without TagForge"
            ),
            trailing = if (state.phoneNumber.isNotBlank()) {
                {
                    QuickSectionClearButton(
                        contentDescription = tr("Очистить номер", "Clear phone number"),
                        onClick = viewModel::clearPhoneSection
                    )
                }
            } else null
        )
        Spacer(Modifier.height(10.dp))

        LiquidGlassTextField(
            value = state.phoneNumber,
            onValueChange = viewModel::onPhoneNumberChange,
            label = tr("Номер телефона", "Phone number"),
            placeholder = "+7 999 123-45-67",
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = null,
                    tint = LiquidColors.AccentEmerald
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            supportingText = tr(
                "Поддерживаются международные (+7...) и короткие сервисные номера",
                "Supports international (+1...) and short service numbers"
            )
        )

        if (previewUri != null) {
            Spacer(Modifier.height(10.dp))
            QuickUriPreviewPill(previewUri)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeoWriterSection(
    state: WriterUiState,
    viewModel: WriterViewModel
) {
    val context = LocalContext.current
    val locationDeniedToast = tr(
        "Нужно разрешение геолокации, чтобы подставить текущие координаты",
        "Location permission is needed to fill current coordinates"
    )
    val emptyClipboardToast = tr(
        "В буфере обмена нет текста с координатами",
        "Clipboard does not contain coordinate text"
    )

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            viewModel.fillCurrentDeviceLocation()
        } else {
            Toast.makeText(context, locationDeniedToast, Toast.LENGTH_SHORT).show()
        }
    }

    val previewUri = remember(
        state.geoLatitude,
        state.geoLongitude,
        state.geoLabel,
        state.geoFormat,
        state.geoAppendAar
    ) {
        NdefQuickUriEncoder.buildGeoUri(
            latitudeRaw = state.geoLatitude,
            longitudeRaw = state.geoLongitude,
            label = state.geoLabel,
            format = state.geoFormat,
            preferredAppPackage = state.geoAppendAar
        )
    }

    val hasGeoData = state.geoLatitude.isNotBlank() ||
        state.geoLongitude.isNotBlank() ||
        state.geoLabel.isNotBlank() ||
        state.geoAppendAar.isNotBlank()

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Геолокация на карте", "Map Location"),
            subtitle = tr(
                "Открывает точку в навигаторе или картах при касании NFC-метки",
                "Opens a map pin on tap using standard geo: URI or universal link"
            ),
            trailing = if (hasGeoData) {
                {
                    QuickSectionClearButton(
                        contentDescription = tr("Очистить геолокацию", "Clear location"),
                        onClick = viewModel::clearGeoSection
                    )
                }
            } else null
        )
        Spacer(Modifier.height(10.dp))

        // Quick fill actions: Current GPS / Paste coordinates or map link from clipboard
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Мои координаты", "My Location"),
                icon = Icons.Rounded.MyLocation,
                accentColor = LiquidColors.AccentCyan,
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarse = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine || hasCoarse) {
                        viewModel.fillCurrentDeviceLocation()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Из буфера", "Paste"),
                icon = Icons.Rounded.ContentPaste,
                accentColor = LiquidColors.AccentViolet,
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    if (text.isBlank()) {
                        Toast.makeText(context, emptyClipboardToast, Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.pasteGeoFromClipboard(text)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        // Format chips: Android native geo: vs Universal Android + iOS link
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LiquidGlassChip(
                label = tr("Стандарт geo: (Android)", "Standard geo: (Android)"),
                selected = state.geoFormat == GeoUriFormat.GEO_STANDARD,
                onClick = { viewModel.onGeoFormatChange(GeoUriFormat.GEO_STANDARD) }
            )
            LiquidGlassChip(
                label = tr("Ссылка (Android + iOS)", "Web Link (Android + iOS)"),
                selected = state.geoFormat == GeoUriFormat.UNIVERSAL_MAPS_LINK,
                onClick = { viewModel.onGeoFormatChange(GeoUriFormat.UNIVERSAL_MAPS_LINK) }
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassTextField(
                value = state.geoLatitude,
                onValueChange = viewModel::onGeoLatitudeChange,
                label = tr("Широта (lat)", "Latitude"),
                placeholder = "55.755826",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            LiquidGlassTextField(
                value = state.geoLongitude,
                onValueChange = viewModel::onGeoLongitudeChange,
                label = tr("Долгота (lon)", "Longitude"),
                placeholder = "37.617300",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedVisibility(visible = state.geoFormat == GeoUriFormat.GEO_STANDARD) {
            Column(modifier = Modifier.padding(top = 10.dp)) {
                LiquidGlassTextField(
                    value = state.geoLabel,
                    onValueChange = viewModel::onGeoLabelChange,
                    label = tr("Подпись точки (необязательно)", "Pin label (optional)"),
                    placeholder = tr("Например: Дом, Офис, Парковка", "e.g. Home, Office, Parking"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = LiquidColors.AccentAmber
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Optional AAR map app selector (quick presets: Yandex Maps / Google Maps + manual package input)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isYandexSelected = state.geoAppendAar.trim() == NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE
            val isGoogleSelected = state.geoAppendAar.trim() == NdefQuickUriEncoder.GOOGLE_MAPS_PACKAGE
            LiquidGlassChip(
                label = tr("Яндекс Карты", "Yandex Maps"),
                icon = Icons.Rounded.Apps,
                selected = isYandexSelected,
                accentColor = LiquidColors.AccentCyan,
                onClick = {
                    viewModel.onGeoAppendAarChange(
                        if (isYandexSelected) "" else NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE
                    )
                }
            )
            LiquidGlassChip(
                label = tr("Google Карты", "Google Maps"),
                icon = Icons.Rounded.Apps,
                selected = isGoogleSelected,
                accentColor = LiquidColors.AccentCyan,
                onClick = {
                    viewModel.onGeoAppendAarChange(
                        if (isGoogleSelected) "" else NdefQuickUriEncoder.GOOGLE_MAPS_PACKAGE
                    )
                }
            )
        }

        Spacer(Modifier.height(8.dp))

        LiquidGlassTextField(
            value = state.geoAppendAar,
            onValueChange = viewModel::onGeoAppendAarChange,
            label = tr("Опционально: открыть в приложении (AAR)", "Optional: open in app (AAR)"),
            placeholder = NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE,
            trailingIcon = if (state.geoAppendAar.isNotEmpty()) {
                {
                    IconButton(onClick = { viewModel.onGeoAppendAarChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Сбросить приложение", "Clear app"),
                            tint = LiquidColors.TextMuted
                        )
                    }
                }
            } else null,
            supportingText = tr(
                "Заставляет Android открыть точку сразу в выбранных картах без окна выбора",
                "Forces Android to open this location directly in the chosen maps app"
            )
        )

        Spacer(Modifier.height(8.dp))
        Text(
            text = tr(
                "Кнопка «Из буфера» понимает координаты и скопированные ссылки из карт.",
                "\"Paste\" understands raw coordinates as well as copied map links."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = LiquidColors.TextMuted
        )

        if (previewUri != null) {
            val shareGeoTitle = tr("Поделиться геолокацией", "Share location")
            Spacer(Modifier.height(10.dp))
            QuickUriPreviewPill(previewUri)
            Spacer(Modifier.height(8.dp))
            LiquidGlassSecondaryButton(
                text = tr("Поделиться", "Share"),
                icon = Icons.Rounded.Share,
                accentColor = LiquidColors.AccentViolet,
                onClick = {
                    val shareText = NdefQuickUriEncoder.buildShareableGeoText(
                        latitudeRaw = state.geoLatitude,
                        longitudeRaw = state.geoLongitude,
                        label = state.geoLabel,
                        preferredAppPackage = state.geoAppendAar
                    ) ?: previewUri
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, shareGeoTitle))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun QuickSectionClearButton(
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(LiquidColors.SurfaceSubtle)
            .border(1.dp, LiquidColors.BorderSubtle, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = contentDescription,
            tint = LiquidColors.TextPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun QuickUriPreviewPill(uri: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LiquidColors.AccentEmerald.copy(alpha = if (LiquidColors.IsLight) 0.10f else 0.14f))
            .border(0.9.dp, LiquidColors.AccentEmerald.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = LiquidColors.AccentEmerald,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = uri,
            style = MonoCodeStyle.copy(fontSize = 11.sp, color = LiquidColors.TextPrimary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
