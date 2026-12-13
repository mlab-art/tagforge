package com.tagforge.app.core.contacts

import com.tagforge.app.core.settings.AppLanguage

enum class SocialPlatform(
    val displayName: String,
    val vCardType: String,
    val handlePrefix: String,
    val placeholder: String
) {
    TELEGRAM("Telegram", "Telegram", "@", "username"),
    INSTAGRAM("Instagram", "Instagram", "@", "username"),
    WHATSAPP("WhatsApp", "WhatsApp", "+", "79991234567"),
    WECHAT("WeChat", "WeChat", "", "wechat_id"),
    VK("VK", "VK", "", "username"),
    X_TWITTER("X (Twitter)", "X", "@", "username"),
    LINKEDIN("LinkedIn", "LinkedIn", "", "username"),
    YOUTUBE("YouTube", "YouTube", "@", "channel"),
    TIKTOK("TikTok", "TikTok", "@", "username"),
    GITHUB("GitHub", "GitHub", "", "username"),
    FACEBOOK("Facebook", "Facebook", "", "username");

    fun buildProfileUrl(rawHandle: String): String {
        val trimmed = rawHandle.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("weixin://", ignoreCase = true)
        ) {
            return trimmed
        }
        val clean = trimmed.removePrefix("@").trimStart('/')
        return when (this) {
            TELEGRAM -> "https://t.me/$clean"
            INSTAGRAM -> "https://instagram.com/$clean"
            WHATSAPP -> {
                val digits = trimmed.replace(Regex("[^0-9]"), "")
                "https://wa.me/$digits"
            }
            WECHAT -> "weixin://dl/chat?$clean"
            VK -> "https://vk.com/$clean"
            X_TWITTER -> "https://x.com/$clean"
            LINKEDIN -> "https://linkedin.com/in/$clean"
            YOUTUBE -> "https://youtube.com/@$clean"
            TIKTOK -> "https://tiktok.com/@$clean"
            GITHUB -> "https://github.com/$clean"
            FACEBOOK -> "https://facebook.com/$clean"
        }
    }

    companion object {
        fun fromSubType(subType: String?): SocialPlatform =
            entries.firstOrNull {
                it.name.equals(subType, ignoreCase = true) ||
                    it.vCardType.equals(subType, ignoreCase = true)
            } ?: TELEGRAM
    }
}

enum class PhoneType(
    val vCardType: String,
    val labelRu: String,
    val labelEn: String
) {
    MOBILE("CELL", "Номер мобильного", "Mobile phone"),
    WORK("WORK", "Рабочий тел.", "Work phone"),
    HOME("HOME", "Домашний тел.", "Home phone");

    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else labelRu

    companion object {
        fun fromSubType(subType: String?): PhoneType = when (subType?.uppercase()) {
            "WORK" -> WORK
            "HOME" -> HOME
            else -> MOBILE
        }
    }
}

enum class ContactFieldType(
    val label: String,
    val labelEn: String,
    val sectionOrder: Int
) {
    FIRST_NAME("Имя", "First name", 0),
    LAST_NAME("Фамилия", "Last name", 1),
    MIDDLE_NAME("Отчество", "Middle name", 2),
    FULL_NAME("Полное имя", "Full name", 3),
    ORGANIZATION("Организация", "Company", 4),
    TITLE("Должность", "Job title", 5),
    PHONE("Номер мобильного", "Mobile phone", 6),
    EMAIL("Email", "Email", 7),
    WEBSITE("Сайт", "Website", 8),
    SOCIAL("Соцсеть", "Social", 9),
    ADDRESS("Адрес", "Address", 10),
    NOTE("Заметка", "Note", 11);

    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else label
}

/**
 * Ordering helpers for vCard fields:
 * - Inserts newly added fields directly after existing fields of the same type (or in natural contact section order).
 * - Reorders same-type fields (e.g. choosing which phone number or social profile appears first / primary).
 */
object ContactFieldOrdering {

    fun insertGrouped(
        fields: List<ContactFieldItem>,
        newField: ContactFieldItem
    ): List<ContactFieldItem> {
        val result = fields.toMutableList()
        val lastSameTypeIndex = result.indexOfLast { it.type == newField.type }
        if (lastSameTypeIndex >= 0) {
            result.add(lastSameTypeIndex + 1, newField)
            return result
        }
        val nextSectionIndex = result.indexOfFirst { it.type.sectionOrder > newField.type.sectionOrder }
        if (nextSectionIndex >= 0) {
            result.add(nextSectionIndex, newField)
        } else {
            result.add(newField)
        }
        return result
    }

    fun moveUpWithinType(
        fields: List<ContactFieldItem>,
        fieldId: String
    ): List<ContactFieldItem> {
        val currentIdx = fields.indexOfFirst { it.id == fieldId }
        if (currentIdx <= 0) return fields
        val targetType = fields[currentIdx].type
        val prevSameTypeIdx = (currentIdx - 1 downTo 0).firstOrNull { fields[it].type == targetType }
            ?: return fields
        val result = fields.toMutableList()
        val tmp = result[prevSameTypeIdx]
        result[prevSameTypeIdx] = result[currentIdx]
        result[currentIdx] = tmp
        return result
    }

    /**
     * Re-inserts any deleted standard fields from [defaults] into [current] in natural section order,
     * while preserving all existing field values, custom fields, and user-chosen order.
     */
    fun restoreMissingDefaults(
        current: List<ContactFieldItem>,
        defaults: List<ContactFieldItem>
    ): List<ContactFieldItem> {
        val existingIds = current.map { it.id }.toSet()
        var result = current
        for (std in defaults) {
            if (std.id !in existingIds) {
                result = insertGrouped(result, std)
            }
        }
        return result
    }
}

data class GoogleAccountInfo(
    val accountName: String,
    val contactCount: Int
)

data class ContactSummary(
    val contactId: Long,
    val rawContactId: Long,
    val displayName: String,
    val accountName: String,
    val primaryPreview: String = ""
)

data class ContactFieldItem(
    val id: String,
    val type: ContactFieldType,
    val label: String,
    val value: String,
    val vCardSubType: String? = null,
    val selected: Boolean = true,
    val isCustom: Boolean = false,
    val originalValue: String? = null
) {
    val isModified: Boolean
        get() = originalValue != null && value != originalValue

    fun localizedDisplayLabel(lang: AppLanguage): String {
        if (lang == AppLanguage.RUSSIAN) {
            return when (type) {
                ContactFieldType.PHONE -> if (label in setOf("Mobile phone", "Work phone", "Home phone")) {
                    PhoneType.fromSubType(vCardSubType).labelRu
                } else label
                else -> label
            }
        }
        return when (type) {
            ContactFieldType.SOCIAL -> SocialPlatform.fromSubType(vCardSubType).displayName
            ContactFieldType.PHONE -> PhoneType.fromSubType(vCardSubType).labelEn
            ContactFieldType.EMAIL -> when (vCardSubType?.uppercase()) {
                "WORK" -> "Work email"
                "HOME" -> "Personal email"
                else -> "Email"
            }
            else -> type.labelEn
        }
    }
}

data class ContactDetail(
    val contactId: Long,
    val rawContactId: Long,
    val displayName: String,
    val accountName: String,
    val fields: List<ContactFieldItem>
)
