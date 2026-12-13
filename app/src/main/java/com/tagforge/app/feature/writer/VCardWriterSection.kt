package com.tagforge.app.feature.writer

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.tagforge.app.core.contacts.ContactFieldItem
import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.ContactSummary
import com.tagforge.app.core.contacts.PhoneNumberFormatter
import com.tagforge.app.core.contacts.PhoneType
import com.tagforge.app.core.contacts.SocialPlatform
import com.tagforge.app.core.ndef.VCardEncoder
import com.tagforge.app.core.ui.components.AlphabetIndexedList
import com.tagforge.app.core.ui.components.LiquidGlassBadge
import com.tagforge.app.core.ui.components.LiquidGlassCapsule
import com.tagforge.app.core.ui.components.LiquidGlassCard
import com.tagforge.app.core.ui.components.LiquidGlassChip
import com.tagforge.app.core.ui.components.LiquidGlassPrimaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSecondaryButton
import com.tagforge.app.core.ui.components.LiquidGlassSectionHeader
import com.tagforge.app.core.ui.components.LiquidGlassTextField
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.ui.components.PhoneNumberVisualTransformation
import com.tagforge.app.core.ui.theme.LiquidColors
import com.tagforge.app.core.ui.theme.LocalAppLanguage
import com.tagforge.app.core.ui.theme.LocalHazeState
import com.tagforge.app.core.ui.theme.MonoCodeStyle
import com.tagforge.app.core.ui.theme.tr

@Stable
class VCardWriterHostState {
    var isAccountMenuExpanded by mutableStateOf(false)
    var showFullContactsDialog by mutableStateOf(false)
    var showDisconnectContactsDialog by mutableStateOf(false)
    var showAddFieldDialog by mutableStateOf(false)
    var showContactQrCamera by mutableStateOf(false)
    var editingField by mutableStateOf<ContactFieldItem?>(null)
}

@Composable
fun rememberVCardWriterHostState(): VCardWriterHostState = remember { VCardWriterHostState() }

/**
 * Adds the three vCard composer cards as independently keyed LazyColumn items so
 * expanding/editing one card never causes the parent LazyColumn viewport to jump.
 */
fun LazyListScope.vcardWriterItems(
    state: WriterUiState,
    viewModel: WriterViewModel,
    hostState: VCardWriterHostState,
    onRequestContactsPermission: () -> Unit,
    onSwitchToManual: () -> Unit,
    onRequestQrScreenshot: () -> Unit,
    onRequestQrCamera: () -> Unit
) {
    item(key = "vcard_contacts") {
        VCardContactsCard(
            state = state,
            viewModel = viewModel,
            hostState = hostState,
            onRequestContactsPermission = onRequestContactsPermission,
            onSwitchToManual = onSwitchToManual
        )
    }
    item(key = "vcard_qr") {
        VCardQrImportCard(
            onRequestQrScreenshot = onRequestQrScreenshot,
            onRequestQrCamera = onRequestQrCamera
        )
    }
    item(key = "vcard_fields") {
        VCardFieldsCard(
            state = state,
            viewModel = viewModel,
            hostState = hostState
        )
    }
}

@Composable
fun VCardWriterDialogsHost(
    state: WriterUiState,
    viewModel: WriterViewModel,
    hostState: VCardWriterHostState
) {
    val filteredContacts = remember(state.accountContacts, state.contactSearchQuery) {
        val q = state.contactSearchQuery.trim().lowercase()
        if (q.isEmpty()) state.accountContacts
        else state.accountContacts.filter { it.displayName.lowercase().contains(q) }
    }

    if (hostState.showFullContactsDialog) {
        FullContactsPickerDialog(
            accountName = state.selectedGoogleAccount.orEmpty(),
            contacts = filteredContacts,
            selectedContactName = state.selectedContactName.takeIf { !state.isManualVCardMode },
            searchQuery = state.contactSearchQuery,
            onSearchChange = viewModel::onContactSearchChange,
            onSelect = { contact ->
                if (state.selectedContactName == contact.displayName && !state.isManualVCardMode) {
                    viewModel.clearSelectedContact()
                } else {
                    viewModel.selectContact(contact)
                    hostState.showFullContactsDialog = false
                }
            },
            onClear = {
                viewModel.clearSelectedContact()
            },
            onDismiss = { hostState.showFullContactsDialog = false }
        )
    }

    if (hostState.showDisconnectContactsDialog) {
        val context = LocalContext.current
        DisconnectGoogleContactsDialog(
            onDisconnectOnly = {
                hostState.showDisconnectContactsDialog = false
                hostState.isAccountMenuExpanded = false
                hostState.showFullContactsDialog = false
                viewModel.disconnectGoogleContacts(revokePermission = false, showToast = true)
            },
            onDisconnectAndRevoke = {
                hostState.showDisconnectContactsDialog = false
                hostState.isAccountMenuExpanded = false
                hostState.showFullContactsDialog = false
                viewModel.disconnectGoogleContacts(revokePermission = true, showToast = true)
            },
            onOpenAppSettings = {
                hostState.showDisconnectContactsDialog = false
                hostState.isAccountMenuExpanded = false
                hostState.showFullContactsDialog = false
                viewModel.disconnectGoogleContacts(revokePermission = false, showToast = false)
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                }
            },
            onDismiss = { hostState.showDisconnectContactsDialog = false }
        )
    }

    if (hostState.showContactQrCamera) {
        ContactQrCameraScannerDialog(
            onContactQrDetected = { parsed ->
                hostState.showContactQrCamera = false
                viewModel.applyContactQr(parsed)
            },
            onDismiss = { hostState.showContactQrCamera = false }
        )
    }

    if (hostState.showAddFieldDialog) {
        val isManualMode = state.isManualVCardMode || state.selectedContactName == null
        AddVCardFieldDialog(
            allowEmpty = isManualMode,
            onAdd = { type, value, socialPlatform, phoneType ->
                viewModel.addVCardField(
                    type = type,
                    value = value,
                    socialPlatform = socialPlatform,
                    phoneType = phoneType,
                    allowEmpty = isManualMode
                )
                hostState.showAddFieldDialog = false
            },
            onDismiss = { hostState.showAddFieldDialog = false }
        )
    }

    hostState.editingField?.let { fieldToEdit ->
        EditVCardFieldDialog(
            field = fieldToEdit,
            onSave = { updatedValue ->
                viewModel.updateVCardFieldValue(fieldToEdit.id, updatedValue)
                hostState.editingField = null
            },
            onRevert = if (fieldToEdit.originalValue != null) {
                {
                    viewModel.revertVCardField(fieldToEdit.id)
                    hostState.editingField = null
                }
            } else null,
            onDismiss = { hostState.editingField = null }
        )
    }
}

@Composable
private fun VCardContactsCard(
    state: WriterUiState,
    viewModel: WriterViewModel,
    hostState: VCardWriterHostState,
    onRequestContactsPermission: () -> Unit,
    onSwitchToManual: () -> Unit
) {
    // 1. Constant-height Google / Gmail Account + Contact Picker card (opens full-screen picker with zero scroll jump)
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Контакты из Gmail-аккаунта", "Google / Gmail Contacts"),
            trailing = if (state.hasContactsPermission) {
                {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(LiquidColors.AccentCyan.copy(alpha = 0.14f))
                                .border(1.dp, LiquidColors.AccentCyan.copy(alpha = 0.45f), CircleShape)
                                .clickable { viewModel.loadGoogleAccounts() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = tr("Обновить контакты", "Refresh contacts"),
                                tint = LiquidColors.AccentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(LiquidColors.SurfaceSubtle)
                                .border(1.dp, LiquidColors.BorderSubtle, CircleShape)
                                .clickable { hostState.showDisconnectContactsDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = tr("Отключить контакты Gmail", "Disconnect Gmail contacts"),
                                tint = LiquidColors.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else null
        )

        Spacer(Modifier.height(10.dp))

        val pickedName = state.selectedContactName.takeIf { !state.isManualVCardMode }

        if (!state.hasContactsPermission) {
            if (pickedName != null) {
                SelectedContactCapsule(
                    contactName = pickedName,
                    canPickAnother = false,
                    onPickAnother = {},
                    onClear = { viewModel.clearSelectedContact() }
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = tr(
                    "Предоставьте доступ к контактам, чтобы выбрать нужный Gmail-аккаунт на смартфоне и импортировать поля контакта с подсчётом байтов.",
                    "Grant Contacts access to pick a Google account on your device and import contact fields with live byte counting."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = LiquidColors.TextMuted
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassSecondaryButton(
                    text = tr("Контакты", "Contacts"),
                    icon = Icons.Rounded.Contacts,
                    onClick = onRequestContactsPermission,
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassSecondaryButton(
                    text = tr("Вручную", "Manual"),
                    icon = Icons.Rounded.Edit,
                    accentColor = LiquidColors.AccentViolet,
                    onClick = onSwitchToManual,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (state.googleAccounts.isEmpty()) {
            if (pickedName != null) {
                SelectedContactCapsule(
                    contactName = pickedName,
                    canPickAnother = false,
                    onPickAnother = {},
                    onClear = { viewModel.clearSelectedContact() }
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(
                text = if (state.isLoadingContacts) {
                    tr("Поиск Gmail-аккаунтов...", "Finding Google accounts...")
                } else {
                    tr(
                        "Google-аккаунты с контактами не найдены. Используйте ручной ввод визитки ниже.",
                        "No Google accounts with contacts found. Use manual vCard entry below."
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LiquidColors.TextMuted
            )
            if (!state.isLoadingContacts) {
                Spacer(Modifier.height(10.dp))
                LiquidGlassSecondaryButton(
                    text = tr("Ввести вручную", "Enter Manually"),
                    icon = Icons.Rounded.Edit,
                    accentColor = LiquidColors.AccentViolet,
                    onClick = onSwitchToManual,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            val activeAccount = state.googleAccounts.firstOrNull {
                it.accountName == state.selectedGoogleAccount
            } ?: state.googleAccounts.first()
            val hasMultipleAccounts = state.googleAccounts.size > 1

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LiquidColors.AccentCyan.copy(alpha = 0.14f))
                    .border(1.dp, LiquidColors.AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .clickable(enabled = hasMultipleAccounts) {
                        hostState.isAccountMenuExpanded = !hostState.isAccountMenuExpanded
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = LiquidColors.AccentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeAccount.accountName,
                        style = MaterialTheme.typography.titleSmall,
                        color = LiquidColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr("Контактов: ${activeAccount.contactCount}", "Contacts: ${activeAccount.contactCount}") +
                            if (hasMultipleAccounts) {
                                tr(
                                    " • Ещё аккаунтов: ${state.googleAccounts.size - 1}",
                                    " • More accounts: ${state.googleAccounts.size - 1}"
                                )
                            } else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiquidColors.TextSecondary
                    )
                }
                if (hasMultipleAccounts) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (hostState.isAccountMenuExpanded) tr("Скрыть", "Hide") else tr("Сменить", "Switch"),
                            color = LiquidColors.AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (hostState.isAccountMenuExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = LiquidColors.AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = hostState.isAccountMenuExpanded && hasMultipleAccounts) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.googleAccounts
                        .filter { it.accountName != activeAccount.accountName }
                        .forEach { otherAcc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LiquidColors.SurfaceSubtle)
                                    .border(1.dp, LiquidColors.BorderSubtle, RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.selectGoogleAccount(otherAcc.accountName)
                                        hostState.isAccountMenuExpanded = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = LiquidColors.TextMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = otherAcc.accountName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${otherAcc.contactCount}",
                                    style = MonoCodeStyle.copy(fontSize = 12.sp, color = LiquidColors.TextMuted)
                                )
                            }
                        }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Fixed-height contact selector slot: SelectedContactCapsule and SelectContactTriggerCapsule
            // have identical height so selecting or clearing a contact causes ZERO viewport shift.
            if (pickedName != null) {
                SelectedContactCapsule(
                    contactName = pickedName,
                    canPickAnother = true,
                    onPickAnother = { hostState.showFullContactsDialog = true },
                    onClear = { viewModel.clearSelectedContact() }
                )
            } else {
                SelectContactTriggerCapsule(
                    contactCount = state.accountContacts.size,
                    isLoading = state.isLoadingContacts,
                    onClick = { hostState.showFullContactsDialog = true }
                )
            }
        }
    }
}

@Composable
private fun VCardQrImportCard(
    onRequestQrScreenshot: () -> Unit,
    onRequestQrCamera: () -> Unit
) {
    // 2. Import vCard / MECARD / Social Profile from QR Code (Screenshot or Camera)
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        LiquidGlassSectionHeader(
            title = tr("Импорт из QR-кода", "Import from QR Code"),
            subtitle = tr(
                "vCard, MECARD (Samsung/iOS) или QR соцсети (Telegram, Instagram, VK, WhatsApp, WeChat и др.)",
                "vCard, MECARD (Samsung/iOS), or social QR (Telegram, Instagram, VK, WhatsApp, WeChat, etc.)"
            )
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassSecondaryButton(
                text = tr("Из скриншота", "From Screenshot"),
                icon = Icons.Rounded.ImageSearch,
                accentColor = LiquidColors.AccentCyan,
                onClick = onRequestQrScreenshot,
                modifier = Modifier.weight(1f)
            )
            LiquidGlassSecondaryButton(
                text = tr("Камерой QR", "Camera QR"),
                icon = Icons.Rounded.QrCodeScanner,
                accentColor = LiquidColors.AccentViolet,
                onClick = onRequestQrCamera,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun VCardFieldsCard(
    state: WriterUiState,
    viewModel: WriterViewModel,
    hostState: VCardWriterHostState
) {
    val lang = LocalAppLanguage.current
    val byteUnit = tr("Б", "B")
    val phonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 999 123-45-67"

    // 3. vCard Fields Card: toggle, edit, remove, restore to stock, and manually add extra fields & social profiles!
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            val isManualFields = state.isManualVCardMode || state.selectedContactName == null
            val standardManualFields = remember(lang) { defaultManualVCardFields(lang) }
            val missingStandardCount = remember(isManualFields, standardManualFields, state.vcardFields) {
                if (!isManualFields) 0
                else standardManualFields.count { std -> state.vcardFields.none { it.id == std.id } }
            }
            val canRestoreManualDefaults = isManualFields && missingStandardCount > 0
            val canClearFieldsCard = state.selectedContactName != null ||
                state.vcardFields.any { it.value.isNotBlank() }
            val deletedOriginalCount = remember(state.originalVCardFields, state.vcardFields) {
                state.originalVCardFields.count { orig -> state.vcardFields.none { it.id == orig.id } }
            }
            val canRestoreStockContact = !state.isManualVCardMode &&
                state.originalVCardFields.isNotEmpty() &&
                state.vcardFields != state.originalVCardFields
            val canRestoreAny = canRestoreStockContact || canRestoreManualDefaults

            LiquidGlassSectionHeader(
                title = if (state.selectedContactName != null && !state.isManualVCardMode) {
                    tr("Поля визитки: ${state.selectedContactName}", "vCard Fields: ${state.selectedContactName}")
                } else {
                    tr("Поля визитки vCard 3.0", "vCard 3.0 Fields")
                },
                subtitle = tr(
                    "Отмечайте, редактируйте и добавляйте любые поля или соцсети",
                    "Toggle, edit, or add any contact fields and social profiles"
                ),
                trailing = if (canClearFieldsCard || canRestoreAny) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (canRestoreAny) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(LiquidColors.AccentAmber.copy(alpha = 0.16f))
                                        .border(1.dp, LiquidColors.AccentAmber.copy(alpha = 0.55f), CircleShape)
                                        .clickable {
                                            if (canRestoreStockContact) {
                                                viewModel.restoreOriginalContactFields()
                                            } else {
                                                viewModel.restoreDefaultManualVCardFields()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = if (canRestoreStockContact) {
                                            tr("Вернуть поля к стоку", "Restore original fields")
                                        } else {
                                            tr("Вернуть стандартные поля", "Restore standard fields")
                                        },
                                        tint = LiquidColors.AccentAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (canClearFieldsCard) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(LiquidColors.SurfaceSubtle)
                                        .border(1.dp, LiquidColors.BorderSubtle, CircleShape)
                                        .clickable {
                                            if (isManualFields) {
                                                viewModel.clearManualVCardValues()
                                            } else {
                                                viewModel.clearSelectedContact()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = if (isManualFields) tr("Очистить поля", "Clear fields") else tr("Сбросить контакт", "Reset contact"),
                                        tint = LiquidColors.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else null
            )

            Spacer(Modifier.height(10.dp))

            if (state.vcardFields.isEmpty()) {
                Text(
                    text = when {
                        canRestoreStockContact -> tr(
                            "Все поля контакта удалены. Нажмите кнопку ниже, чтобы вернуть исходные поля контакта.",
                            "All contact fields were removed. Tap below to restore the original contact."
                        )
                        canRestoreManualDefaults -> tr(
                            "Все поля визитки удалены. Нажмите кнопку ниже, чтобы вернуть стандартные поля.",
                            "All vCard fields were removed. Tap below to restore the standard fields."
                        )
                        else -> tr(
                            "Выберите контакт из списка выше или нажмите «Добавить поле или соцсеть», чтобы собрать визитку вручную.",
                            "Pick a contact above or tap \"Add field or social\" to build a vCard manually."
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidColors.TextMuted
                )
            }

            val phoneTransformation = remember { PhoneNumberVisualTransformation() }
            val extShortLabel = tr("доб.", "ext.")
            val workPhonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 495 123-45-67"
            val focusManager = LocalFocusManager.current
            val fieldFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
            val extFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
            val activeFieldIds = state.vcardFields.map { it.id }.toSet()
            fieldFocusRequesters.keys.retainAll(activeFieldIds)
            extFocusRequesters.keys.retainAll(activeFieldIds)
            state.vcardFields.forEach { f ->
                fieldFocusRequesters.getOrPut(f.id) { FocusRequester() }
                extFocusRequesters.getOrPut(f.id) { FocusRequester() }
            }

            val typeCounts = remember(state.vcardFields) {
                state.vcardFields.groupingBy { it.type }.eachCount()
            }
            val firstIdByType = remember(state.vcardFields) {
                val map = mutableMapOf<ContactFieldType, String>()
                state.vcardFields.forEach { f -> map.putIfAbsent(f.type, f.id) }
                map
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.vcardFields.forEachIndexed { index, field ->
                    val byteCost = VCardEncoder.exactFieldToggleByteDelta(state.vcardFields, field)
                    val isPhoneField = field.type == ContactFieldType.PHONE ||
                        (field.type == ContactFieldType.SOCIAL && SocialPlatform.fromSubType(field.vCardSubType) == SocialPlatform.WHATSAPP)
                    val phoneParts = if (field.type == ContactFieldType.PHONE) {
                        PhoneNumberFormatter.splitMainAndExtension(field.value)
                    } else null
                    val supportsExtensionInput = field.type == ContactFieldType.PHONE &&
                        (PhoneType.fromSubType(field.vCardSubType) == PhoneType.WORK || (phoneParts?.extension?.isNotEmpty() == true))
                    val sameTypeCount = typeCounts[field.type] ?: 1
                    val isFirstInGroup = firstIdByType[field.type] == field.id
                    val canMoveUp = sameTypeCount >= 2 && !isFirstInGroup
                    val isPrimaryOfMultiplePhones = field.type == ContactFieldType.PHONE && sameTypeCount >= 2 && isFirstInGroup
                    val displayLabel = field.localizedDisplayLabel(lang)
                    val manualInputLabel = if (isPrimaryOfMultiplePhones) {
                        "$displayLabel (${tr("осн.", "primary")})"
                    } else displayLabel
                    val nextField = state.vcardFields.getOrNull(index + 1)

                    if (state.isManualVCardMode || state.selectedContactName == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val placeholder = when (field.type) {
                                ContactFieldType.PHONE -> if (PhoneType.fromSubType(field.vCardSubType) == PhoneType.WORK) {
                                    workPhonePlaceholder
                                } else phonePlaceholder
                                ContactFieldType.EMAIL -> "name@example.com"
                                ContactFieldType.WEBSITE -> "https://tagforge.app"
                                ContactFieldType.SOCIAL -> {
                                    val platform = SocialPlatform.fromSubType(field.vCardSubType)
                                    if (platform == SocialPlatform.WHATSAPP) phonePlaceholder
                                    else "${platform.handlePrefix}${platform.placeholder}"
                                }
                                else -> null
                            }

                            val imeAction = if (nextField != null) ImeAction.Next else ImeAction.Done
                            val fieldCapitalization = when (field.type) {
                                ContactFieldType.FIRST_NAME,
                                ContactFieldType.LAST_NAME,
                                ContactFieldType.MIDDLE_NAME,
                                ContactFieldType.FULL_NAME,
                                ContactFieldType.ORGANIZATION,
                                ContactFieldType.TITLE -> KeyboardCapitalization.Words
                                ContactFieldType.ADDRESS,
                                ContactFieldType.NOTE -> KeyboardCapitalization.Sentences
                                else -> KeyboardCapitalization.None
                            }
                            val fieldKeyboard = when {
                                isPhoneField -> KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = if (supportsExtensionInput) ImeAction.Next else imeAction
                                )
                                field.type == ContactFieldType.EMAIL -> KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = imeAction
                                )
                                field.type == ContactFieldType.WEBSITE -> KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = imeAction
                                )
                                else -> KeyboardOptions(
                                    capitalization = fieldCapitalization,
                                    imeAction = imeAction
                                )
                            }
                            val advanceFocus: KeyboardActionScope.() -> Unit = {
                                if (nextField != null) {
                                    runCatching { fieldFocusRequesters[nextField.id]?.requestFocus() }
                                } else {
                                    focusManager.clearFocus()
                                }
                            }

                            if (supportsExtensionInput && phoneParts != null) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val moveToExt: KeyboardActionScope.() -> Unit = {
                                        runCatching { extFocusRequesters[field.id]?.requestFocus() }
                                    }
                                    LiquidGlassTextField(
                                        value = phoneParts.mainNumber,
                                        onValueChange = { rawInput ->
                                            val updated = PhoneNumberFormatter.combineMainAndExtension(
                                                rawInput,
                                                phoneParts.extension
                                            )
                                            viewModel.updateVCardFieldValue(field.id, updated)
                                        },
                                        label = manualInputLabel,
                                        placeholder = placeholder,
                                        visualTransformation = phoneTransformation,
                                        keyboardOptions = fieldKeyboard,
                                        keyboardActions = KeyboardActions(
                                            onNext = moveToExt,
                                            onDone = moveToExt
                                        ),
                                        focusRequester = fieldFocusRequesters[field.id],
                                        trailingIcon = if (phoneParts.mainNumber.isNotEmpty()) {
                                            {
                                                IconButton(
                                                    onClick = {
                                                        val updated = PhoneNumberFormatter.combineMainAndExtension(
                                                            "",
                                                            phoneParts.extension
                                                        )
                                                        viewModel.updateVCardFieldValue(field.id, updated)
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = tr("Очистить поле", "Clear field"),
                                                        tint = LiquidColors.TextMuted,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else null
                                    )
                                    LiquidGlassTextField(
                                        value = phoneParts.extension,
                                        onValueChange = { rawExt ->
                                            val updated = PhoneNumberFormatter.combineMainAndExtension(
                                                phoneParts.mainNumber,
                                                rawExt
                                            )
                                            viewModel.updateVCardFieldValue(field.id, updated)
                                        },
                                        label = tr("Добавочный (автонабор)", "Extension (auto-dial)"),
                                        placeholder = tr("Например: 1234", "e.g. 1234"),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = imeAction
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = advanceFocus,
                                            onDone = advanceFocus
                                        ),
                                        focusRequester = extFocusRequesters[field.id],
                                        supportingText = if (phoneParts.hasMainDigits && phoneParts.extension.isNotEmpty()) {
                                            tr(
                                                "В контакте: ${PhoneNumberFormatter.formatWithMapping(phoneParts.mainNumber).formatted},${phoneParts.extension}",
                                                "Saved as: ${PhoneNumberFormatter.formatWithMapping(phoneParts.mainNumber).formatted},${phoneParts.extension}"
                                            )
                                        } else null,
                                        trailingIcon = if (phoneParts.extension.isNotEmpty()) {
                                            {
                                                IconButton(
                                                    onClick = {
                                                        viewModel.updateVCardFieldValue(field.id, phoneParts.mainNumber)
                                                    }
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = tr("Очистить добавочный", "Clear extension"),
                                                        tint = LiquidColors.TextMuted,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else null
                                    )
                                }
                            } else {
                                LiquidGlassTextField(
                                    value = if (isPhoneField) PhoneNumberFormatter.sanitizeMainNumber(field.value) else field.value,
                                    onValueChange = { rawInput ->
                                        val updated = if (isPhoneField) PhoneNumberFormatter.sanitizeMainNumber(rawInput) else rawInput
                                        viewModel.updateVCardFieldValue(field.id, updated)
                                    },
                                    label = manualInputLabel,
                                    placeholder = placeholder,
                                    visualTransformation = if (isPhoneField) phoneTransformation else VisualTransformation.None,
                                    keyboardOptions = fieldKeyboard,
                                    keyboardActions = KeyboardActions(
                                        onNext = advanceFocus,
                                        onDone = advanceFocus
                                    ),
                                    focusRequester = fieldFocusRequesters[field.id],
                                    trailingIcon = if (field.value.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { viewModel.updateVCardFieldValue(field.id, "") }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = tr("Очистить поле", "Clear field"),
                                                    tint = LiquidColors.TextMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    } else null,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (byteCost > 0) {
                                Text(
                                    text = "+$byteCost $byteUnit",
                                    style = MonoCodeStyle.copy(
                                        fontSize = 11.sp,
                                        color = LiquidColors.AccentCyan
                                    )
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (canMoveUp) {
                                    IconButton(
                                        onClick = { viewModel.moveVCardFieldUp(field.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = tr("Поднять выше", "Move up"),
                                            tint = LiquidColors.AccentCyan,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.removeVCardField(field.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = tr("Удалить поле", "Delete field"),
                                        tint = LiquidColors.AccentCrimson.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        val socialPreview = if (field.type == ContactFieldType.SOCIAL) {
                            SocialPlatform.fromSubType(field.vCardSubType).buildProfileUrl(field.value)
                        } else null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (field.selected) LiquidColors.AccentCyan.copy(alpha = if (LiquidColors.IsLight) 0.10f else 0.12f)
                                    else LiquidColors.SurfaceSubtle
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (field.selected) LiquidColors.AccentCyan.copy(alpha = 0.45f)
                                    else LiquidColors.BorderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { viewModel.toggleVCardField(field.id) }
                                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = field.selected,
                                onCheckedChange = { viewModel.toggleVCardField(field.id) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = LiquidColors.AccentCyan,
                                    uncheckedColor = LiquidColors.TextMuted,
                                    checkmarkColor = LiquidColors.OnAccent
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = displayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LiquidColors.TextMuted
                                    )
                                    if (isPrimaryOfMultiplePhones) {
                                        Text(
                                            text = tr("· осн.", "· main"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidColors.AccentCyan
                                        )
                                    }
                                    if (field.isModified) {
                                        Text(
                                            text = tr("· изменено", "· edited"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidColors.AccentAmber
                                        )
                                    }
                                }
                                Text(
                                    text = if (isPhoneField) PhoneNumberFormatter.formatForDisplay(field.value, extShortLabel) else field.value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LiquidColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!socialPreview.isNullOrBlank()) {
                                    Text(
                                        text = socialPreview,
                                        style = MonoCodeStyle.copy(
                                            fontSize = 10.sp,
                                            color = LiquidColors.AccentCyan.copy(alpha = 0.85f)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            LiquidGlassBadge(
                                text = "+$byteCost $byteUnit",
                                color = if (field.selected) LiquidColors.AccentCyan else LiquidColors.TextMuted
                            )
                            if (canMoveUp) {
                                IconButton(
                                    onClick = { viewModel.moveVCardFieldUp(field.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = tr("Поднять выше", "Move up"),
                                        tint = LiquidColors.AccentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (field.isModified) {
                                IconButton(
                                    onClick = { viewModel.revertVCardField(field.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                                        contentDescription = tr("Отменить изменения поля", "Revert field"),
                                        tint = LiquidColors.AccentAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { hostState.editingField = field },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = tr("Редактировать", "Edit"),
                                    tint = LiquidColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.removeVCardField(field.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = tr("Удалить поле", "Delete field"),
                                    tint = LiquidColors.AccentCrimson.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            AnimatedVisibility(visible = canRestoreAny) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LiquidGlassSecondaryButton(
                        text = when {
                            canRestoreStockContact && deletedOriginalCount > 0 -> tr(
                                "Вернуть удалённые поля ($deletedOriginalCount) к стоку",
                                "Restore removed fields ($deletedOriginalCount) to original"
                            )
                            canRestoreStockContact -> tr(
                                "Вернуть контакт к исходным полям",
                                "Restore original contact fields"
                            )
                            else -> tr(
                                "Вернуть стандартные поля ($missingStandardCount)",
                                "Restore standard fields ($missingStandardCount)"
                            )
                        },
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        accentColor = LiquidColors.AccentAmber,
                        onClick = {
                            if (canRestoreStockContact) {
                                viewModel.restoreOriginalContactFields()
                            } else {
                                viewModel.restoreDefaultManualVCardFields()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            LiquidGlassSecondaryButton(
                text = tr("Добавить поле или соцсеть", "Add Field or Social"),
                icon = Icons.Rounded.Add,
                accentColor = LiquidColors.AccentViolet,
                onClick = { hostState.showAddFieldDialog = true },
                modifier = Modifier.fillMaxWidth()
            )
        }
}

@Composable
private fun SelectContactTriggerCapsule(
    contactCount: Int,
    isLoading: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LiquidColors.SurfaceSubtle)
            .border(
                width = 1.dp,
                color = LiquidColors.BorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(LiquidColors.AccentCyan.copy(alpha = 0.16f))
                .border(1.dp, LiquidColors.AccentCyan.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Contacts,
                contentDescription = null,
                tint = LiquidColors.AccentCyan,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("Выбрать контакт", "Select contact"),
                style = MaterialTheme.typography.titleSmall,
                color = LiquidColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isLoading) {
                    tr("Загрузка списка...", "Loading list...")
                } else {
                    tr("Поиск и алфавит · $contactCount", "Search & A–Z index · $contactCount")
                },
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LiquidGlassCapsule(
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = tr("Открыть", "Open"),
                color = LiquidColors.AccentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SelectedContactCapsule(
    contactName: String,
    canPickAnother: Boolean,
    onPickAnother: () -> Unit,
    onClear: () -> Unit
) {
    val pickedInitial = contactName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LiquidColors.GlassTintElevated)
            .border(
                width = 1.dp,
                color = LiquidColors.AccentCyan.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = canPickAnother, onClick = onPickAnother)
            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(LiquidColors.AccentCyan.copy(alpha = if (LiquidColors.IsLight) 0.16f else 0.24f))
                .border(1.dp, LiquidColors.AccentCyan.copy(alpha = 0.50f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = pickedInitial,
                color = if (LiquidColors.IsLight) LiquidColors.AccentCyan else LiquidColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tr("Выбранный контакт", "Selected contact"),
                style = MaterialTheme.typography.labelSmall,
                color = LiquidColors.TextMuted
            )
            Text(
                text = contactName,
                style = MaterialTheme.typography.titleSmall,
                color = LiquidColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canPickAnother) {
            LiquidGlassCapsule(
                onClick = onPickAnother,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = tr("Сменить", "Change"),
                    color = LiquidColors.AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(LiquidColors.SurfaceSubtle)
                .border(1.dp, LiquidColors.BorderSubtle, CircleShape)
                .clickable(onClick = onClear),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = tr("Сбросить контакт", "Clear contact"),
                tint = LiquidColors.TextPrimary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * Scrollable contacts container with a right-side Alphabet Index rail, haptic feedback,
 * magnified letter lens, and strictly contained vertical scrolling within the list bounds.
 */
@Composable
private fun ScrollableContactsWithAlphabetIndex(
    contacts: List<ContactSummary>,
    selectedContactName: String?,
    onSelect: (ContactSummary) -> Unit,
    onClear: () -> Unit,
    maxVisibleRailLabels: Int,
    modifier: Modifier = Modifier
) {
    AlphabetIndexedList(
        items = contacts,
        key = { it.rawContactId },
        labelForLetter = { it.displayName },
        maxVisibleRailLabels = maxVisibleRailLabels,
        accentColor = LiquidColors.AccentCyan,
        containScrollWithinList = true,
        modifier = modifier
    ) { contact ->
        ContactPickerRow(
            contact = contact,
            isPicked = selectedContactName == contact.displayName,
            onClick = { onSelect(contact) },
            onClear = onClear
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddVCardFieldDialog(
    allowEmpty: Boolean,
    onAdd: (ContactFieldType, String, SocialPlatform?, PhoneType?) -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val byteUnit = tr("Б", "B")
    val phonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 999 123-45-67"
    val workPhonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 495 123-45-67"

    val availableTypes = remember(lang) {
        buildList {
            add(ContactFieldType.FIRST_NAME)
            add(ContactFieldType.LAST_NAME)
            if (lang == AppLanguage.RUSSIAN) {
                add(ContactFieldType.MIDDLE_NAME)
            }
            add(ContactFieldType.ORGANIZATION)
            add(ContactFieldType.TITLE)
            add(ContactFieldType.PHONE)
            add(ContactFieldType.EMAIL)
            add(ContactFieldType.WEBSITE)
            add(ContactFieldType.SOCIAL)
            add(ContactFieldType.ADDRESS)
            add(ContactFieldType.NOTE)
        }
    }

    var selectedType by remember { mutableStateOf(ContactFieldType.SOCIAL) }
    var selectedSocial by remember { mutableStateOf(SocialPlatform.TELEGRAM) }
    var selectedPhoneType by remember { mutableStateOf(PhoneType.WORK) }
    var inputValue by remember { mutableStateOf("") }
    var extensionValue by remember { mutableStateOf("") }

    val focusManager = LocalFocusManager.current
    val extFocusRequester = remember { FocusRequester() }

    val showExtensionField = selectedType == ContactFieldType.PHONE && selectedPhoneType == PhoneType.WORK
    val effectiveValue = remember(selectedType, selectedPhoneType, inputValue, extensionValue) {
        if (selectedType == ContactFieldType.PHONE) {
            PhoneNumberFormatter.combineMainAndExtension(
                inputValue,
                if (selectedPhoneType == PhoneType.WORK) extensionValue else ""
            )
        } else {
            inputValue
        }
    }

    val previewField = remember(selectedType, selectedSocial, selectedPhoneType, effectiveValue, lang) {
        ContactFieldItem(
            id = "preview",
            type = selectedType,
            label = when (selectedType) {
                ContactFieldType.SOCIAL -> selectedSocial.displayName
                ContactFieldType.PHONE -> selectedPhoneType.localizedLabel(lang)
                else -> selectedType.localizedLabel(lang)
            },
            value = effectiveValue,
            vCardSubType = when (selectedType) {
                ContactFieldType.SOCIAL -> selectedSocial.name
                ContactFieldType.PHONE -> selectedPhoneType.vCardType
                else -> null
            },
            selected = true
        )
    }
    val previewCost = remember(previewField) { VCardEncoder.fieldLineByteCost(previewField) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            cornerRadius = 28.dp,
            elevated = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Добавить поле визитки", "Add vCard Field"),
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidColors.TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                    }
                }

                Text(
                    text = tr("Тип поля", "Field Type"),
                    style = MaterialTheme.typography.labelMedium,
                    color = LiquidColors.TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableTypes.forEach { type ->
                        LiquidGlassChip(
                            label = if (type == ContactFieldType.PHONE) tr("Телефон", "Phone") else type.localizedLabel(lang),
                            selected = selectedType == type,
                            accentColor = if (type == ContactFieldType.SOCIAL) LiquidColors.AccentViolet else LiquidColors.AccentCyan,
                            onClick = { selectedType = type }
                        )
                    }
                }

                if (selectedType == ContactFieldType.PHONE) {
                    Text(
                        text = tr("Тип номера", "Phone Type"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PhoneType.entries.forEach { pType ->
                            LiquidGlassChip(
                                label = pType.localizedLabel(lang),
                                selected = selectedPhoneType == pType,
                                accentColor = LiquidColors.AccentCyan,
                                onClick = { selectedPhoneType = pType }
                            )
                        }
                    }
                }

                if (selectedType == ContactFieldType.SOCIAL) {
                    Text(
                        text = tr("Популярные соцсети и мессенджеры", "Popular Socials & Messengers"),
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidColors.TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SocialPlatform.entries.forEach { platform ->
                            LiquidGlassChip(
                                label = platform.displayName,
                                selected = selectedSocial == platform,
                                accentColor = LiquidColors.AccentViolet,
                                onClick = { selectedSocial = platform }
                            )
                        }
                    }
                }

                val fieldLabel = when {
                    selectedType == ContactFieldType.PHONE -> selectedPhoneType.localizedLabel(lang)
                    selectedType == ContactFieldType.SOCIAL && selectedSocial == SocialPlatform.WECHAT ->
                        tr("WeChat ID или ссылка QR", "WeChat ID or QR link")
                    selectedType == ContactFieldType.SOCIAL ->
                        tr("Короткое имя (${selectedSocial.displayName})", "Handle (${selectedSocial.displayName})")
                    else -> selectedType.localizedLabel(lang)
                }

                val isPhoneInput = selectedType == ContactFieldType.PHONE ||
                    (selectedType == ContactFieldType.SOCIAL && selectedSocial == SocialPlatform.WHATSAPP)
                val phoneTransformation = remember { PhoneNumberVisualTransformation() }

                val fieldPlaceholder = when (selectedType) {
                    ContactFieldType.FIRST_NAME -> tr("Например: Артур", "e.g. Alex")
                    ContactFieldType.LAST_NAME -> tr("Например: Иванов", "e.g. Morgan")
                    ContactFieldType.MIDDLE_NAME -> tr("Например: Сергеевич", "e.g. James")
                    ContactFieldType.ORGANIZATION -> tr("Например: TagForge Lab", "e.g. TagForge Lab")
                    ContactFieldType.TITLE -> tr("Например: Product Manager", "e.g. Product Manager")
                    ContactFieldType.PHONE -> if (selectedPhoneType == PhoneType.WORK) workPhonePlaceholder else phonePlaceholder
                    ContactFieldType.EMAIL -> "name@example.com"
                    ContactFieldType.WEBSITE -> "https://tagforge.app"
                    ContactFieldType.SOCIAL -> when (selectedSocial) {
                        SocialPlatform.WHATSAPP -> phonePlaceholder
                        SocialPlatform.WECHAT -> "wechat_id / https://u.wechat.com/..."
                        else -> "${selectedSocial.handlePrefix}${selectedSocial.placeholder}"
                    }
                    ContactFieldType.ADDRESS -> tr("Город, улица, офис", "City, street, suite")
                    ContactFieldType.NOTE -> tr("Короткая заметка", "Short note")
                    ContactFieldType.FULL_NAME -> tr("Полное имя", "Full name")
                }

                val cleanMainForPreview = if (selectedType == ContactFieldType.PHONE) {
                    PhoneNumberFormatter.sanitizeMainNumber(inputValue)
                } else ""
                val cleanExtForPreview = if (showExtensionField) {
                    PhoneNumberFormatter.sanitizeExtension(extensionValue)
                } else ""

                val supporting = when {
                    showExtensionField && cleanMainForPreview.any { it.isDigit() } && cleanExtForPreview.isNotEmpty() -> tr(
                        "Автонабор в vCard: ${PhoneNumberFormatter.formatWithMapping(cleanMainForPreview).formatted},$cleanExtForPreview (+$previewCost $byteUnit)",
                        "vCard auto-dial: ${PhoneNumberFormatter.formatWithMapping(cleanMainForPreview).formatted},$cleanExtForPreview (+$previewCost $byteUnit)"
                    )
                    selectedType == ContactFieldType.SOCIAL && inputValue.isNotBlank() -> tr(
                        "Ссылка в vCard: ${selectedSocial.buildProfileUrl(inputValue)} (+$previewCost $byteUnit)",
                        "vCard URL: ${selectedSocial.buildProfileUrl(inputValue)} (+$previewCost $byteUnit)"
                    )
                    previewCost > 0 -> tr(
                        "Добавит примерно +$previewCost $byteUnit к размеру vCard",
                        "Adds approx. +$previewCost $byteUnit to vCard size"
                    )
                    allowEmpty -> tr(
                        "Можно оставить пустым — поле добавится в форму ниже",
                        "Optional — you can add the empty field and fill it in below"
                    )
                    else -> null
                }

                val addKeyboard = when {
                    isPhoneInput -> KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = if (showExtensionField) ImeAction.Next else ImeAction.Done
                    )
                    selectedType == ContactFieldType.EMAIL -> KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    )
                    selectedType == ContactFieldType.WEBSITE -> KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    )
                    else -> KeyboardOptions(imeAction = ImeAction.Done)
                }

                LiquidGlassTextField(
                    value = if (isPhoneInput) PhoneNumberFormatter.sanitizeMainNumber(inputValue) else inputValue,
                    onValueChange = { rawInput ->
                        inputValue = if (isPhoneInput) PhoneNumberFormatter.sanitizeMainNumber(rawInput) else rawInput
                    },
                    label = fieldLabel,
                    placeholder = fieldPlaceholder,
                    visualTransformation = if (isPhoneInput) phoneTransformation else VisualTransformation.None,
                    keyboardOptions = addKeyboard,
                    keyboardActions = KeyboardActions(
                        onNext = { if (showExtensionField) runCatching { extFocusRequester.requestFocus() } },
                        onDone = { focusManager.clearFocus() }
                    ),
                    supportingText = if (!showExtensionField) supporting else null
                )

                if (showExtensionField) {
                    LiquidGlassTextField(
                        value = extensionValue,
                        onValueChange = { rawExt ->
                            extensionValue = PhoneNumberFormatter.sanitizeExtension(rawExt)
                        },
                        label = tr("Добавочный номер (опционально)", "Extension (optional)"),
                        placeholder = tr("Например: 1234 · автонабор через «,»", "e.g. 1234 · auto-dial via \",\""),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        focusRequester = extFocusRequester,
                        supportingText = supporting
                    )
                }

                val canSubmit = allowEmpty || if (selectedType == ContactFieldType.PHONE) {
                    PhoneNumberFormatter.splitMainAndExtension(effectiveValue).hasMainDigits
                } else {
                    effectiveValue.isNotBlank()
                }

                LiquidGlassPrimaryButton(
                    text = tr("Добавить в визитку", "Add to vCard"),
                    icon = Icons.Rounded.Add,
                    enabled = canSubmit,
                    accentStart = LiquidColors.AccentViolet,
                    accentEnd = LiquidColors.OrbSapphire,
                    onClick = {
                        onAdd(
                            selectedType,
                            effectiveValue,
                            if (selectedType == ContactFieldType.SOCIAL) selectedSocial else null,
                            if (selectedType == ContactFieldType.PHONE) selectedPhoneType else null
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EditVCardFieldDialog(
    field: ContactFieldItem,
    onSave: (String) -> Unit,
    onRevert: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val extShortLabel = tr("доб.", "ext.")
    val phonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 999 123-45-67"
    val workPhonePlaceholder = if (lang == AppLanguage.ENGLISH) "+1 202 555-0143" else "+7 495 123-45-67"
    val fieldDisplayLabel = field.localizedDisplayLabel(lang)
    val isRegularPhone = field.type == ContactFieldType.PHONE
    val isPhoneField = isRegularPhone ||
        (field.type == ContactFieldType.SOCIAL && SocialPlatform.fromSubType(field.vCardSubType) == SocialPlatform.WHATSAPP)
    val phoneTransformation = remember { PhoneNumberVisualTransformation() }
    val focusManager = LocalFocusManager.current
    val extFocusRequester = remember { FocusRequester() }

    val initialParts = remember(field) {
        if (isRegularPhone) PhoneNumberFormatter.splitMainAndExtension(field.value) else null
    }
    var value by remember(field) {
        mutableStateOf(
            when {
                isRegularPhone -> initialParts?.mainNumber.orEmpty()
                isPhoneField -> PhoneNumberFormatter.sanitizeMainNumber(field.value)
                else -> field.value
            }
        )
    }
    var extValue by remember(field) {
        mutableStateOf(initialParts?.extension.orEmpty())
    }
    val combinedValue = if (isRegularPhone) {
        PhoneNumberFormatter.combineMainAndExtension(value, extValue)
    } else value

    val canRevert = field.originalValue != null && (
        if (isPhoneField) {
            PhoneNumberFormatter.sanitizeInput(combinedValue) != PhoneNumberFormatter.sanitizeInput(field.originalValue) || field.isModified
        } else {
            combinedValue.trim() != field.originalValue || field.isModified
        }
    )

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Изменить: $fieldDisplayLabel", "Edit: $fieldDisplayLabel"),
                    style = MaterialTheme.typography.titleMedium,
                    color = LiquidColors.TextPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                }
            }

            Spacer(Modifier.height(8.dp))

            val originalSupporting = field.originalValue?.takeIf { canRevert }?.let { orig ->
                val formattedOrig = if (isPhoneField) PhoneNumberFormatter.formatForDisplay(orig, extShortLabel) else orig
                tr("Исходное из контакта: $formattedOrig", "Original from contact: $formattedOrig")
            }

            LiquidGlassTextField(
                value = value,
                onValueChange = { rawInput ->
                    value = if (isPhoneField) PhoneNumberFormatter.sanitizeMainNumber(rawInput) else rawInput
                },
                label = fieldDisplayLabel,
                placeholder = when {
                    isRegularPhone && PhoneType.fromSubType(field.vCardSubType) == PhoneType.WORK -> workPhonePlaceholder
                    isPhoneField -> phonePlaceholder
                    else -> null
                },
                visualTransformation = if (isPhoneField) phoneTransformation else VisualTransformation.None,
                keyboardOptions = if (isPhoneField) {
                    KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = if (isRegularPhone) ImeAction.Next else ImeAction.Done
                    )
                } else KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onNext = { if (isRegularPhone) runCatching { extFocusRequester.requestFocus() } },
                    onDone = { focusManager.clearFocus() }
                ),
                supportingText = if (!isRegularPhone) originalSupporting else null
            )

            if (isRegularPhone) {
                Spacer(Modifier.height(8.dp))
                LiquidGlassTextField(
                    value = extValue,
                    onValueChange = { rawExt ->
                        extValue = PhoneNumberFormatter.sanitizeExtension(rawExt)
                    },
                    label = tr("Добавочный (автонабор «,»)", "Extension (auto-dial \",\")"),
                    placeholder = tr("Опционально, например: 1234", "Optional, e.g. 1234"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    focusRequester = extFocusRequester,
                    supportingText = originalSupporting
                )
            }

            Spacer(Modifier.height(14.dp))

            if (canRevert && onRevert != null) {
                LiquidGlassSecondaryButton(
                    text = tr("Отменить изменения", "Revert Changes"),
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    accentColor = LiquidColors.AccentAmber,
                    onClick = onRevert,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }

            val canSave = if (isRegularPhone) {
                PhoneNumberFormatter.splitMainAndExtension(combinedValue).hasMainDigits
            } else {
                combinedValue.isNotBlank()
            }

            LiquidGlassPrimaryButton(
                text = tr("Сохранить", "Save"),
                enabled = canSave,
                onClick = { onSave(combinedValue.trim()) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ContactPickerRow(
    contact: ContactSummary,
    isPicked: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    val initial = contact.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isPicked) LiquidColors.AccentCyan.copy(alpha = if (LiquidColors.IsLight) 0.13f else 0.22f)
                else LiquidColors.SurfaceSubtle
            )
            .border(
                width = 1.dp,
                color = if (isPicked) LiquidColors.AccentCyan.copy(alpha = 0.70f)
                else LiquidColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    if (isPicked) LiquidColors.AccentCyan.copy(alpha = if (LiquidColors.IsLight) 0.18f else 0.30f)
                    else LiquidColors.CardElevated
                )
                .border(
                    1.dp,
                    if (isPicked) LiquidColors.AccentCyan else LiquidColors.BorderSubtle,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                color = if (isPicked) {
                    if (LiquidColors.IsLight) LiquidColors.AccentCyan else LiquidColors.TextPrimary
                } else LiquidColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = contact.displayName,
            style = MaterialTheme.typography.bodyLarge,
            color = LiquidColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isPicked) {
            Spacer(Modifier.width(6.dp))
            LiquidGlassBadge(tr("Выбран", "Selected"), LiquidColors.AccentCyan)
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(LiquidColors.SurfaceSubtle)
                    .border(1.dp, LiquidColors.BorderSubtle, CircleShape)
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = tr("Сбросить контакт", "Clear contact"),
                    tint = LiquidColors.TextPrimary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun FullContactsPickerDialog(
    accountName: String,
    contacts: List<ContactSummary>,
    selectedContactName: String?,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onSelect: (ContactSummary) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            dialogWindow?.setDimAmount(0.45f)
        }

        CompositionLocalProvider(LocalHazeState provides null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(14.dp),
                    elevated = true
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Выбор контакта (${contacts.size})", "Select Contact (${contacts.size})"),
                                style = MaterialTheme.typography.titleMedium,
                                color = LiquidColors.TextPrimary
                            )
                            Text(
                                text = accountName,
                                style = MaterialTheme.typography.labelSmall,
                                color = LiquidColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = tr("Закрыть", "Close"), tint = LiquidColors.TextMuted)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    LiquidGlassTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        label = tr("Поиск контакта", "Search contacts"),
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = LiquidColors.TextMuted)
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("Очистить", "Clear"), tint = LiquidColors.TextMuted)
                                }
                            }
                        } else null
                    )

                    Spacer(Modifier.height(10.dp))

                    ScrollableContactsWithAlphabetIndex(
                        contacts = contacts,
                        selectedContactName = selectedContactName,
                        onSelect = onSelect,
                        onClear = onClear,
                        maxVisibleRailLabels = 28,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DisconnectGoogleContactsDialog(
    onDisconnectOnly: () -> Unit,
    onDisconnectAndRevoke: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val supportsAutoRevoke = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Отключить контакты Gmail?", "Disconnect Gmail contacts?"),
                    style = MaterialTheme.typography.titleMedium,
                    color = LiquidColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Закрыть", "Close"),
                        tint = LiquidColors.TextMuted
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = if (supportsAutoRevoke) {
                    tr(
                        "Вы можете просто скрыть контакты Gmail по умолчанию или дополнительно отозвать системное разрешение «Контакты».\n\nВернуть их можно в любой момент кнопкой «Контакты».",
                        "You can simply hide Gmail contacts by default or also revoke the Android Contacts permission.\n\nYou can reconnect anytime via the \"Contacts\" button."
                    )
                } else {
                    tr(
                        "Аккаунты и список контактов Gmail сразу скроются и больше не будут отображаться по умолчанию.\n\nЧтобы также отозвать системное разрешение «Контакты» на Android 8–12, откройте настройки разрешений.",
                        "Gmail accounts and contacts will hide immediately and stop showing by default.\n\nTo also revoke the Android Contacts permission on Android 8–12, open permission settings."
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = LiquidColors.TextSecondary
            )

            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassSecondaryButton(
                    text = tr("Отключить", "Disconnect"),
                    icon = Icons.Rounded.Close,
                    accentColor = LiquidColors.AccentAmber,
                    onClick = onDisconnectOnly,
                    modifier = Modifier.fillMaxWidth()
                )
                if (supportsAutoRevoke) {
                    LiquidGlassSecondaryButton(
                        text = tr("Отключить и отозвать", "Disconnect & Revoke"),
                        icon = Icons.Rounded.DeleteOutline,
                        accentColor = LiquidColors.AccentCrimson,
                        onClick = onDisconnectAndRevoke,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                LiquidGlassSecondaryButton(
                    text = tr("Настройки разрешений", "Permission Settings"),
                    icon = Icons.Rounded.Settings,
                    accentColor = LiquidColors.AccentCyan,
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth()
                )
                LiquidGlassSecondaryButton(
                    text = tr("Отмена", "Cancel"),
                    accentColor = LiquidColors.TextSecondary,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
