package com.tagforge.app.core.ndef

import com.tagforge.app.core.contacts.ContactFieldItem
import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.PhoneNumberFormatter
import com.tagforge.app.core.contacts.SocialPlatform

/**
 * Compact vCard 3.0 encoder optimized for constrained NFC chips (NTAG213 / 215 / 216).
 * Supports structured Russian/international names (First / Last / Middle -> FN + N),
 * Organization, Title, Mobile Phone, Email, Website, Social Profile handles, Address, and Note.
 */
object VCardEncoder {

    const val MIME_TYPE = "text/vcard"

    fun encode(fields: List<ContactFieldItem>): String {
        val selected = fields.filter { it.selected && it.value.isNotBlank() }
        if (selected.isEmpty()) return ""

        val lines = mutableListOf(
            "BEGIN:VCARD",
            "VERSION:3.0"
        )

        // Assemble structured name fields (FN + N:Last;First;Middle;;)
        val firstName = selected.firstOrNull { it.type == ContactFieldType.FIRST_NAME }?.value?.trim().orEmpty()
        val lastName = selected.firstOrNull { it.type == ContactFieldType.LAST_NAME }?.value?.trim().orEmpty()
        val middleName = selected.firstOrNull { it.type == ContactFieldType.MIDDLE_NAME }?.value?.trim().orEmpty()
        val explicitFullName = selected.firstOrNull { it.type == ContactFieldType.FULL_NAME }?.value?.trim().orEmpty()

        val hasStructuredName = firstName.isNotEmpty() || lastName.isNotEmpty() || middleName.isNotEmpty()
        if (hasStructuredName) {
            val formattedFullName = explicitFullName.ifBlank {
                listOf(firstName, middleName, lastName).filter { it.isNotEmpty() }.joinToString(" ")
            }
            lines += "FN:${escapeVCardValue(formattedFullName)}"
            lines += "N:${escapeVCardValue(lastName)};${escapeVCardValue(firstName)};${escapeVCardValue(middleName)};;"
        } else if (explicitFullName.isNotEmpty()) {
            lines += "FN:${escapeVCardValue(explicitFullName)}"
        }

        // Identify the primary phone when multiple active phones exist so iOS/Android mark it PREF
        val activePhoneIds = selected
            .filter { it.type == ContactFieldType.PHONE && formatPhoneForVCard(it.value.trim()) != null }
            .map { it.id }
        val primaryPrefPhoneId = if (activePhoneIds.size >= 2) activePhoneIds.first() else null

        // Remaining non-name fields
        selected.forEach { field ->
            when (field.type) {
                ContactFieldType.FIRST_NAME,
                ContactFieldType.LAST_NAME,
                ContactFieldType.MIDDLE_NAME,
                ContactFieldType.FULL_NAME -> Unit // handled above
                else -> formatLine(field, markAsPreferred = field.id == primaryPrefPhoneId)?.let { lines += it }
            }
        }

        lines += "END:VCARD"
        return lines.joinToString("\r\n")
    }

    fun formatLine(field: ContactFieldItem, markAsPreferred: Boolean = false): String? {
        val raw = field.value.trim()
        if (raw.isEmpty()) return null
        val escaped = escapeVCardValue(raw)
        return when (field.type) {
            ContactFieldType.FIRST_NAME,
            ContactFieldType.LAST_NAME,
            ContactFieldType.MIDDLE_NAME,
            ContactFieldType.FULL_NAME -> "FN:$escaped"
            ContactFieldType.PHONE -> {
                val telValue = formatPhoneForVCard(raw) ?: return null
                val subtype = field.vCardSubType?.takeIf { it.isNotBlank() }
                val typeParam = when {
                    subtype != null && markAsPreferred -> "$subtype,PREF"
                    subtype != null -> subtype
                    markAsPreferred -> "PREF"
                    else -> null
                }
                if (typeParam != null) "TEL;TYPE=$typeParam:$telValue" else "TEL:$telValue"
            }
            ContactFieldType.EMAIL -> {
                val subtype = field.vCardSubType?.takeIf { it.isNotBlank() }
                if (subtype != null) "EMAIL;TYPE=$subtype:$escaped" else "EMAIL:$escaped"
            }
            ContactFieldType.ORGANIZATION -> "ORG:$escaped"
            ContactFieldType.TITLE -> "TITLE:$escaped"
            ContactFieldType.WEBSITE -> "URL:$escaped"
            ContactFieldType.SOCIAL -> {
                val platform = SocialPlatform.fromSubType(field.vCardSubType)
                val profileUrl = platform.buildProfileUrl(raw)
                if (profileUrl.isBlank()) null
                else "URL;TYPE=${platform.vCardType}:${escapeVCardValue(profileUrl)}"
            }
            ContactFieldType.ADDRESS -> "ADR:;;$escaped;;;;"
            ContactFieldType.NOTE -> "NOTE:$escaped"
        }
    }

    /**
     * Exact UTF-8 byte cost contributed by a single field line including its trailing CRLF.
     */
    fun fieldLineByteCost(field: ContactFieldItem): Int {
        if (field.value.isBlank()) return 0
        return when (field.type) {
            ContactFieldType.FIRST_NAME,
            ContactFieldType.LAST_NAME,
            ContactFieldType.MIDDLE_NAME -> {
                // Appears once in FN and once in N
                val escapedSize = escapeVCardValue(field.value.trim()).toByteArray(Charsets.UTF_8).size
                escapedSize * 2 + 2
            }
            else -> {
                val line = formatLine(field) ?: return 0
                (line + "\r\n").toByteArray(Charsets.UTF_8).size
            }
        }
    }

    /**
     * Exact delta in encoded vCard payload bytes when toggling [targetField] on/off
     * in the context of [allFields].
     */
    fun exactFieldToggleByteDelta(allFields: List<ContactFieldItem>, targetField: ContactFieldItem): Int {
        if (targetField.value.isBlank()) return 0
        val withField = allFields.map { if (it.id == targetField.id) it.copy(selected = true) else it }
        val withoutField = allFields.map { if (it.id == targetField.id) it.copy(selected = false) else it }
        val withBytes = encode(withField).toByteArray(Charsets.UTF_8).size
        val withoutBytes = encode(withoutField).toByteArray(Charsets.UTF_8).size
        return (withBytes - withoutBytes).coerceAtLeast(0)
    }

    /**
     * Encodes phone numbers cleanly for iOS & Android vCard 3.0 import:
     * preserves unescaped `,` DTMF auto-dial pause for office extensions (e.g. `+74951234567,1234`),
     * omits incomplete extension-only values (`,1234`), and trims formatting noise to save NFC bytes.
     */
    private fun formatPhoneForVCard(raw: String): String? {
        val parts = PhoneNumberFormatter.splitMainAndExtension(raw)
        if (!parts.hasMainDigits) {
            return if (raw.contains(',') || raw.contains(';')) null else escapeVCardValue(raw)
        }
        return if (parts.extension.isNotEmpty()) {
            "${parts.mainNumber},${parts.extension}"
        } else {
            parts.mainNumber
        }
    }

    private fun escapeVCardValue(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace(";", "\\;")
            .replace(",", "\\,")
}
