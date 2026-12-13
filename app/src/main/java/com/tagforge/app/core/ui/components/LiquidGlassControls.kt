package com.tagforge.app.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalTagForgePalette

@Composable
fun LiquidGlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentStart: Color = LiquidColors.AccentCyan,
    accentEnd: Color = LiquidColors.AccentBlue
) {
    val palette = LocalTagForgePalette.current
    val shape = if (palette.cardCornerScale < 0.8f) {
        RoundedCornerShape(14.dp)
    } else {
        RoundedCornerShape(percent = 50)
    }
    val alpha = if (enabled) 1f else 0.42f

    // Automatically guarantee razor-sharp text contrast on bright accents (e.g. Forest brushed brass)
    val avgLuminance = (accentStart.luminance() + accentEnd.luminance()) * 0.5f
    val contentColor = when {
        accentStart == palette.accentCyan &&
            (accentEnd == palette.accentBlue || accentEnd == palette.orbSapphire) -> palette.onAccent
        avgLuminance > 0.39f -> Color(0xFF0A1410)
        else -> Color.White
    }

    val borderBrush = when {
        palette.isLight -> Brush.verticalGradient(
            listOf(accentStart.copy(alpha = 0.25f * alpha), accentEnd.copy(alpha = 0.45f * alpha))
        )
        palette.cardCornerScale < 0.8f -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.26f * alpha), Color.Black.copy(alpha = 0.24f * alpha))
        )
        else -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.50f * alpha), Color.White.copy(alpha = 0.12f * alpha))
        )
    }

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accentStart.copy(alpha = 0.96f * alpha),
                        accentEnd.copy(alpha = 0.96f * alpha)
                    )
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor.copy(alpha = alpha),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                color = contentColor.copy(alpha = alpha),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
fun LiquidGlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = LiquidColors.AccentCyan,
    enabled: Boolean = true
) {
    val palette = LocalTagForgePalette.current
    val shape = if (palette.cardCornerScale < 0.8f) {
        RoundedCornerShape(12.dp)
    } else {
        RoundedCornerShape(percent = 50)
    }
    val alpha = if (enabled) 1f else 0.45f
    val isNeutralAccent = accentColor == palette.textSecondary || accentColor == palette.textMuted

    val fillColor = when {
        isNeutralAccent -> palette.surfaceSubtle.copy(alpha = palette.surfaceSubtle.alpha * alpha)
        palette.isLight -> accentColor.copy(alpha = 0.10f * alpha)
        else -> accentColor.copy(alpha = 0.13f * alpha)
    }

    val borderBrush = when {
        isNeutralAccent -> Brush.linearGradient(
            listOf(
                palette.borderStrong.copy(alpha = palette.borderStrong.alpha * alpha),
                palette.borderSubtle.copy(alpha = palette.borderSubtle.alpha * alpha)
            )
        )
        palette.isLight -> Brush.linearGradient(
            listOf(accentColor.copy(alpha = 0.38f * alpha), accentColor.copy(alpha = 0.22f * alpha))
        )
        else -> Brush.linearGradient(
            listOf(accentColor.copy(alpha = 0.56f * alpha), palette.borderSubtle.copy(alpha = alpha))
        )
    }

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(fillColor)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = alpha),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                color = LiquidColors.TextPrimary.copy(alpha = alpha),
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = LiquidColors.AccentCyan
) {
    val palette = LocalTagForgePalette.current
    val shape = if (palette.cardCornerScale < 0.8f) {
        RoundedCornerShape(10.dp)
    } else {
        RoundedCornerShape(percent = 50)
    }
    val bgColor by animateColorAsState(
        targetValue = when {
            selected && palette.isLight -> accentColor.copy(alpha = 0.13f)
            selected -> accentColor.copy(alpha = 0.22f)
            else -> palette.surfaceSubtle
        },
        label = "chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && palette.isLight -> accentColor.copy(alpha = 0.62f)
            selected -> accentColor.copy(alpha = 0.78f)
            else -> palette.borderSubtle
        },
        label = "chip_border"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            selected && palette.isLight -> accentColor
            selected -> palette.textPrimary
            else -> palette.textSecondary
        },
        label = "chip_text"
    )

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accentColor else LiquidColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun LiquidGlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
    supportingText: String? = null
) {
    val palette = LocalTagForgePalette.current
    val shape = RoundedCornerShape((18f * palette.cardCornerScale).dp)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)

    // Re-request BringIntoView whenever the field is focused and the soft keyboard opens/resizes
    LaunchedEffect(isFocused, imeBottomPx) {
        if (isFocused && imeBottomPx > 0) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { isFocused = it.isFocused },
            label = { Text(label) },
            placeholder = placeholder?.let { { Text(it, color = LiquidColors.TextMuted) } },
            singleLine = singleLine,
            maxLines = maxLines,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (palette.isLight) palette.cardElevated else palette.glassTintInput.copy(alpha = 0.84f),
                unfocusedContainerColor = if (palette.isLight) palette.glassTintInput else palette.glassTintInput.copy(alpha = 0.62f),
                focusedBorderColor = palette.accentCyan,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = palette.accentCyan,
                unfocusedLabelColor = palette.textSecondary,
                cursorColor = palette.accentCyan
            )
        )
        if (!supportingText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}

@Composable
fun LiquidGlassSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 10.dp else 0.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = LiquidColors.TextPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextMuted
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun LiquidGlassSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalTagForgePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = LiquidColors.TextPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextMuted
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accentCyan,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.surfaceSubtle,
                uncheckedBorderColor = palette.borderStrong
            )
        )
    }
}
