package com.tagforge.app.core.contacts

import java.io.ByteArrayOutputStream

sealed interface ParsedContactQr {
    data class FullCard(
        val displayName: String,
        val fields: List<ContactFieldItem>
    ) : ParsedContactQr

    data class SingleField(
        val field: ContactFieldItem
    ) : ParsedContactQr
}

/**
 * Parses contacts from QR codes and Android Share intents:
 * - vCard (2.1 / 3.0 / 4.0, including QUOTED-PRINTABLE UTF-8 used by Samsung Contacts)
 * - MECARD
 * - Samsung Contacts / Android plain-text contact shares (`[Имя]`, `[Мобильный]`, `Имя:`, multiline name + phone/email)
 * - Single-field contact/social formats (`t.me`, `instagram.com`, `vk.com`, `wa.me`, `tel:`, `mailto:`, URL)
 */
object VCardQrParser {

    fun countVCards(raw: String): Int =
        Regex("""(?im)^\s*BEGIN:VCARD\b""").findAll(raw.trimStart('\uFEFF')).count()

    fun parse(rawQr: String): ParsedContactQr? {
        val trimmed = rawQr.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) return null

        val vcardStart = trimmed.indexOf("BEGIN:VCARD", ignoreCase = true)
        return when {
            vcardStart >= 0 -> parseVCard(trimmed.substring(vcardStart))
            trimmed.startsWith("MECARD:", ignoreCase = true) -> parseMeCard(trimmed)
            else -> parseSingleContactQr(trimmed)
        }
    }

    /**
     * Parses a contact received via Android Share (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`),
     * supporting `.vcf` vCard streams, MECARD, Samsung Contacts "Share as Text",
     * multiline name+phone/email text snippets, and single-field links (`tel:`, `mailto:`, social URLs).
     */
    fun parseSharedContact(rawText: String, subjectHint: String? = null): ParsedContactQr? {
        val trimmed = rawText.trimStart('\uFEFF').trim()
        if (trimmed.isEmpty()) return null

        val vcardStart = trimmed.indexOf("BEGIN:VCARD", ignoreCase = true)
        if (vcardStart >= 0) {
            return parseVCard(trimmed.substring(vcardStart))
        }
        if (trimmed.startsWith("MECARD:", ignoreCase = true)) {
            return parseMeCard(trimmed)
        }
        parsePlainTextContact(trimmed, subjectHint)?.let { return it }
        return parseSingleContactQr(trimmed)
    }

    private fun parseVCard(raw: String): ParsedContactQr.FullCard? {
        val unfoldedLines = unfoldVCardLines(raw)
        val fields = mutableListOf<ContactFieldItem>()
        val groupLabels = mutableMapOf<String, String>()
        val pendingUrls = mutableListOf<Triple<String?, String?, String>>() // group, typeParam, url

        var displayName = ""
        var hasStructuredName = false
        var counter = 0
        var insideCard = false

        for (line in unfoldedLines) {
            val trimmedLine = line.trim()
            if (trimmedLine.equals("BEGIN:VCARD", ignoreCase = true)) {
                insideCard = true
                continue
            }
            if (trimmedLine.equals("END:VCARD", ignoreCase = true)) {
                if (insideCard) break
                continue
            }

            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue

            val left = line.substring(0, colonIdx).trim()
            val rawValue = line.substring(colonIdx + 1)

            val parts = left.split(';')
            val keyWithGroup = parts.first().trim()
            val group = keyWithGroup.substringBefore('.', "").takeIf { keyWithGroup.contains('.') }?.lowercase()
            val propName = keyWithGroup.substringAfter('.').uppercase()

            // Skip binary/non-NFC properties
            if (propName == "PHOTO" || propName == "LOGO" || propName == "SOUND" || propName == "KEY") {
                continue
            }

            val params = parts.drop(1).map { it.trim() }.filter { it.isNotEmpty() }

            val isQuotedPrintable = params.any {
                it.equals("ENCODING=QUOTED-PRINTABLE", ignoreCase = true) ||
                    it.equals("QUOTED-PRINTABLE", ignoreCase = true)
            }
            val typeTokens = params.flatMap { param ->
                when {
                    param.startsWith("TYPE=", ignoreCase = true) ->
                        param.substringAfter('=').split(',').map { it.trim() }
                    param.startsWith("X-SERVICE-TYPE=", ignoreCase = true) ->
                        listOf(param.substringAfter('=').trim())
                    !param.contains('=') &&
                        !param.equals("QUOTED-PRINTABLE", ignoreCase = true) &&
                        !param.equals("UTF-8", ignoreCase = true) &&
                        !param.equals("BASE64", ignoreCase = true) ->
                        listOf(param)
                    else -> emptyList()
                }
            }.filter { it.isNotEmpty() }
            val joinedTypes = typeTokens.joinToString(",")
            val primaryHint = typeTokens.firstOrNull {
                !it.equals("PREF", ignoreCase = true) &&
                    !it.equals("INTERNET", ignoreCase = true) &&
                    !it.equals("VOICE", ignoreCase = true)
            }

            val decoded = if (isQuotedPrintable) decodeQuotedPrintableUtf8(rawValue) else rawValue
            val value = unescapeVCard(decoded).trim()
            if (value.isEmpty()) continue

            when (propName) {
                "X-ABLABEL" -> {
                    if (group != null) {
                        groupLabels[group] = value.removePrefix("_\$!<").removeSuffix(">!\$_")
                    }
                }

                "FN" -> {
                    displayName = value
                }

                "N" -> {
                    // N:Last;First;Middle;Prefix;Suffix
                    val segs = splitUnescaped(decoded, ';').map { unescapeVCard(it).trim() }
                    val last = segs.getOrNull(0).orEmpty()
                    val first = segs.getOrNull(1).orEmpty()
                    val middle = segs.getOrNull(2).orEmpty()
                    if (first.isNotEmpty()) {
                        fields += qrField("qr_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", first)
                        hasStructuredName = true
                    }
                    if (last.isNotEmpty()) {
                        fields += qrField("qr_last_${counter++}", ContactFieldType.LAST_NAME, "Фамилия", last)
                        hasStructuredName = true
                    }
                    if (middle.isNotEmpty()) {
                        fields += qrField("qr_middle_${counter++}", ContactFieldType.MIDDLE_NAME, "Отчество", middle)
                        hasStructuredName = true
                    }
                }

                "ORG" -> {
                    val org = value.split(';').firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                    if (org.isNotEmpty()) {
                        fields += qrField("qr_org_${counter++}", ContactFieldType.ORGANIZATION, "Организация", org)
                    }
                }

                "TITLE" -> {
                    fields += qrField("qr_title_${counter++}", ContactFieldType.TITLE, "Должность", value)
                }

                "TEL" -> {
                    val sub = normalizePhoneSubType(joinedTypes)
                    val label = when (sub) {
                        "WORK" -> "Рабочий тел."
                        "HOME" -> "Домашний тел."
                        else -> "Номер мобильного"
                    }
                    fields += qrField("qr_tel_${counter++}", ContactFieldType.PHONE, label, value, sub)
                }

                "EMAIL" -> {
                    val up = joinedTypes.uppercase()
                    val sub = when {
                        "WORK" in up -> "WORK"
                        "HOME" in up -> "HOME"
                        else -> null
                    }
                    fields += qrField("qr_email_${counter++}", ContactFieldType.EMAIL, "Email", value, sub)
                }

                "URL", "X-SOCIALPROFILE", "IMPP" -> {
                    val cleanVal = value.removePrefix("x-apple:").trim()
                    if (cleanVal.isNotEmpty()) {
                        pendingUrls += Triple(group, primaryHint, cleanVal)
                    }
                }

                "X-WECHAT", "X-WECHAT-UID" -> {
                    pendingUrls += Triple(group, SocialPlatform.WECHAT.vCardType, value)
                }

                "ADR" -> {
                    val cleanAdr = splitUnescaped(decoded, ';')
                        .map { unescapeVCard(it).trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString(", ")
                    if (cleanAdr.isNotEmpty()) {
                        fields += qrField("qr_adr_${counter++}", ContactFieldType.ADDRESS, "Адрес", cleanAdr)
                    }
                }

                "NOTE" -> {
                    fields += qrField("qr_note_${counter++}", ContactFieldType.NOTE, "Заметка", value)
                }
            }
        }

        // Convert URLs into either recognized SocialPlatform or generic Website
        for ((group, typeParam, url) in pendingUrls) {
            val labelHint = group?.let { groupLabels[it] } ?: typeParam
            val detected = detectSocialFromUrlOrHint(url, labelHint)
            if (detected != null) {
                val (platform, handle) = detected
                fields += qrField(
                    id = "qr_soc_${counter++}",
                    type = ContactFieldType.SOCIAL,
                    label = platform.displayName,
                    value = handle,
                    subType = platform.name
                )
            } else {
                fields += qrField(
                    id = "qr_url_${counter++}",
                    type = ContactFieldType.WEBSITE,
                    label = labelHint?.takeIf {
                        it.isNotBlank() &&
                            !it.equals("INTERNET", true) &&
                            !it.equals("PREF", true) &&
                            !it.equals("OTHER", true)
                    } ?: "Сайт",
                    value = url
                )
            }
        }

        if (!hasStructuredName && displayName.isNotEmpty()) {
            fields.add(0, qrField("qr_first_fn", ContactFieldType.FIRST_NAME, "Имя", displayName))
        }

        val unique = fields.distinctBy { it.type to it.value.trim().lowercase() }
        if (unique.isEmpty()) return null

        val resolvedName = displayName.ifBlank {
            unique.filter {
                it.type == ContactFieldType.FIRST_NAME || it.type == ContactFieldType.LAST_NAME
            }.joinToString(" ") { it.value }.ifBlank { "Контакт" }
        }

        return ParsedContactQr.FullCard(displayName = resolvedName, fields = unique)
    }

    private fun parseMeCard(raw: String): ParsedContactQr.FullCard? {
        val body = raw.substring(7)
        val tokens = splitUnescaped(body, ';')
        val fields = mutableListOf<ContactFieldItem>()
        var displayName = ""
        var counter = 0

        for (token in tokens) {
            if (token.isBlank()) continue
            val colon = token.indexOf(':')
            if (colon <= 0) continue
            val key = token.substring(0, colon).uppercase()
            val rawVal = token.substring(colon + 1)
            val value = unescapeVCard(rawVal).trim()
            if (value.isEmpty()) continue

            when (key) {
                "N" -> {
                    val parts = rawVal.split(',').map { unescapeVCard(it).trim() }
                    if (parts.size >= 2) {
                        val last = parts[0]
                        val first = parts[1]
                        if (first.isNotEmpty()) fields += qrField("qr_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", first)
                        if (last.isNotEmpty()) fields += qrField("qr_last_${counter++}", ContactFieldType.LAST_NAME, "Фамилия", last)
                        displayName = listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ")
                    } else {
                        fields += qrField("qr_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", value)
                        displayName = value
                    }
                }
                "ORG" -> fields += qrField("qr_org_${counter++}", ContactFieldType.ORGANIZATION, "Организация", value)
                "TITLE" -> fields += qrField("qr_title_${counter++}", ContactFieldType.TITLE, "Должность", value)
                "TEL" -> fields += qrField("qr_tel_${counter++}", ContactFieldType.PHONE, "Номер мобильного", value, "CELL")
                "EMAIL" -> fields += qrField("qr_email_${counter++}", ContactFieldType.EMAIL, "Email", value)
                "URL" -> {
                    val detected = detectSocialFromUrlOrHint(value, null)
                    if (detected != null) {
                        fields += qrField("qr_soc_${counter++}", ContactFieldType.SOCIAL, detected.first.displayName, detected.second, detected.first.name)
                    } else {
                        fields += qrField("qr_url_${counter++}", ContactFieldType.WEBSITE, "Сайт", value)
                    }
                }
                "ADR" -> {
                    val cleanAdr = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
                    if (cleanAdr.isNotEmpty()) {
                        fields += qrField("qr_adr_${counter++}", ContactFieldType.ADDRESS, "Адрес", cleanAdr)
                    }
                }
                "NOTE" -> fields += qrField("qr_note_${counter++}", ContactFieldType.NOTE, "Заметка", value)
            }
        }

        if (fields.isEmpty()) return null
        return ParsedContactQr.FullCard(
            displayName = displayName.ifBlank { "Контакт из QR" },
            fields = fields.distinctBy { it.type to it.value.trim().lowercase() }
        )
    }

    private fun parseSingleContactQr(raw: String): ParsedContactQr.SingleField? {
        val lower = raw.lowercase()
        val id = "qr_single_${System.currentTimeMillis()}"

        if (lower.startsWith("tel:")) {
            val phone = raw.substring(4).trim()
            if (phone.isEmpty()) return null
            return ParsedContactQr.SingleField(
                qrField(id, ContactFieldType.PHONE, "Номер мобильного", phone, "CELL", isCustom = true)
            )
        }

        if (lower.startsWith("mailto:")) {
            val email = raw.substring(7).substringBefore('?').trim()
            if (email.isEmpty()) return null
            return ParsedContactQr.SingleField(
                qrField(id, ContactFieldType.EMAIL, "Email", email, isCustom = true)
            )
        }

        if (lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("tg://") ||
            lower.startsWith("weixin://")
        ) {
            val detected = detectSocialFromUrlOrHint(raw, null)
            if (detected != null) {
                val (platform, handle) = detected
                return ParsedContactQr.SingleField(
                    qrField(id, ContactFieldType.SOCIAL, platform.displayName, handle, platform.name, isCustom = true)
                )
            }
            return ParsedContactQr.SingleField(
                qrField(id, ContactFieldType.WEBSITE, "Сайт", raw, isCustom = true)
            )
        }

        return null
    }

    private fun detectSocialFromUrlOrHint(url: String, hint: String?): Pair<SocialPlatform, String>? {
        val cleanUrl = url.trim().trimEnd('/')
        val lower = cleanUrl.lowercase()

        fun extractLastSegment(prefixRegex: Regex): String? {
            val match = prefixRegex.find(cleanUrl) ?: return null
            return match.groupValues.getOrNull(1)?.substringBefore('?')?.trim('/')?.takeIf { it.isNotBlank() }
        }

        return when {
            "t.me/" in lower || "telegram.me/" in lower -> {
                val handle = extractLastSegment(Regex("""(?:t\.me|telegram\.me)/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.TELEGRAM to it.removePrefix("@") }
            }
            lower.startsWith("tg://resolve") -> {
                val handle = Regex("""domain=([^&]+)""", RegexOption.IGNORE_CASE).find(cleanUrl)?.groupValues?.getOrNull(1)
                handle?.let { SocialPlatform.TELEGRAM to it }
            }
            "instagram.com/" in lower -> {
                val handle = extractLastSegment(Regex("""instagram\.com/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.INSTAGRAM to it.removePrefix("@") }
            }
            "wa.me/" in lower -> {
                val phone = extractLastSegment(Regex("""wa\.me/([^/?#]+)""", RegexOption.IGNORE_CASE))
                phone?.let { SocialPlatform.WHATSAPP to "+${it.removePrefix("+")}" }
            }
            "u.wechat.com/" in lower || "weixin.qq.com/" in lower -> {
                SocialPlatform.WECHAT to cleanUrl
            }
            lower.startsWith("weixin://") -> {
                val id = cleanUrl.substringAfter("chat?", "").ifBlank {
                    cleanUrl.substringAfter("weixin://").trimStart('/')
                }.trim()
                id.takeIf { it.isNotEmpty() }?.let { SocialPlatform.WECHAT to it }
            }
            lower.startsWith("wechat:") -> {
                val id = cleanUrl.substringAfter(':').trim()
                id.takeIf { it.isNotEmpty() }?.let { SocialPlatform.WECHAT to it }
            }
            "vk.com/" in lower -> {
                val handle = extractLastSegment(Regex("""vk\.com/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.VK to it }
            }
            "x.com/" in lower || "twitter.com/" in lower -> {
                val handle = extractLastSegment(Regex("""(?:x\.com|twitter\.com)/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.X_TWITTER to it.removePrefix("@") }
            }
            "linkedin.com/in/" in lower -> {
                val handle = extractLastSegment(Regex("""linkedin\.com/in/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.LINKEDIN to it }
            }
            "youtube.com/" in lower -> {
                val handle = extractLastSegment(Regex("""youtube\.com/@?([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.YOUTUBE to it.removePrefix("@") }
            }
            "tiktok.com/" in lower -> {
                val handle = extractLastSegment(Regex("""tiktok\.com/@?([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.TIKTOK to it.removePrefix("@") }
            }
            "github.com/" in lower -> {
                val handle = extractLastSegment(Regex("""github\.com/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.GITHUB to it }
            }
            "facebook.com/" in lower || "fb.com/" in lower -> {
                val handle = extractLastSegment(Regex("""(?:facebook\.com|fb\.com)/([^/?#]+)""", RegexOption.IGNORE_CASE))
                handle?.let { SocialPlatform.FACEBOOK to it }
            }
            !hint.isNullOrBlank() -> {
                val hintLower = hint.trim().lowercase()
                val platform = if (hintLower in setOf("wechat", "weixin", "вичат", "wechat id")) {
                    SocialPlatform.WECHAT
                } else {
                    SocialPlatform.entries.firstOrNull {
                        it.vCardType.equals(hint, ignoreCase = true) || it.displayName.equals(hint, ignoreCase = true)
                    }
                }
                platform?.let { it to cleanUrl }
            }
            else -> null
        }
    }

    private fun qrField(
        id: String,
        type: ContactFieldType,
        label: String,
        value: String,
        subType: String? = null,
        isCustom: Boolean = false
    ): ContactFieldItem = ContactFieldItem(
        id = id,
        type = type,
        label = label,
        value = value,
        vCardSubType = subType,
        selected = true,
        isCustom = isCustom,
        originalValue = value
    )

    private fun normalizePhoneSubType(typeParam: String?): String {
        val up = typeParam?.uppercase().orEmpty()
        return when {
            "WORK" in up -> "WORK"
            "HOME" in up -> "HOME"
            else -> "CELL"
        }
    }

    private fun parsePlainTextContact(raw: String, subjectHint: String?): ParsedContactQr.FullCard? {
        val rawLines = raw.replace("\r\n", "\n").replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return null

        val fields = mutableListOf<ContactFieldItem>()
        var displayName = ""
        var counter = 0
        var hasStructuredContactSignal = false
        val unlabeledLines = mutableListOf<String>()

        fun addNameParts(fullName: String) {
            val clean = fullName.trim()
            if (clean.isEmpty()) return
            if (displayName.isEmpty()) displayName = clean
            val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
            when (words.size) {
                1 -> fields += qrField("sh_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", words[0])
                2 -> {
                    fields += qrField("sh_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", words[0])
                    fields += qrField("sh_last_${counter++}", ContactFieldType.LAST_NAME, "Фамилия", words[1])
                }
                else -> {
                    fields += qrField("sh_first_${counter++}", ContactFieldType.FIRST_NAME, "Имя", words[0])
                    fields += qrField("sh_middle_${counter++}", ContactFieldType.MIDDLE_NAME, "Отчество", words[1])
                    fields += qrField("sh_last_${counter++}", ContactFieldType.LAST_NAME, "Фамилия", words.drop(2).joinToString(" "))
                }
            }
        }

        fun addLabeled(rawLabel: String, rawValue: String): Boolean {
            val key = rawLabel.trim().lowercase()
            val value = rawValue.trim()
            if (value.isEmpty()) return false

            return when {
                key in setOf("имя", "фио", "контакт", "name", "full name", "contact") -> {
                    addNameParts(value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("фамилия", "last name", "surname") -> {
                    fields += qrField("sh_last_${counter++}", ContactFieldType.LAST_NAME, "Фамилия", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("отчество", "middle name") -> {
                    fields += qrField("sh_middle_${counter++}", ContactFieldType.MIDDLE_NAME, "Отчество", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("мобильный", "моб.", "телефон", "тел.", "тел", "сотовый", "основной", "другой", "mobile", "cell", "phone", "main", "other") -> {
                    fields += qrField("sh_tel_${counter++}", ContactFieldType.PHONE, "Номер мобильного", value, "CELL")
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("рабочий", "раб.", "рабочий телефон", "work", "work phone") -> {
                    fields += qrField("sh_tel_${counter++}", ContactFieldType.PHONE, "Рабочий тел.", value, "WORK")
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("домашний", "дом.", "домашний телефон", "home", "home phone") -> {
                    fields += qrField("sh_tel_${counter++}", ContactFieldType.PHONE, "Домашний тел.", value, "HOME")
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("эл. почта", "почта", "email", "e-mail", "mail", "рабочая почта", "личная почта") -> {
                    fields += qrField("sh_email_${counter++}", ContactFieldType.EMAIL, "Email", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("компания", "организация", "место работы", "company", "organization", "org") -> {
                    fields += qrField("sh_org_${counter++}", ContactFieldType.ORGANIZATION, "Организация", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("должность", "title", "job title", "position") -> {
                    fields += qrField("sh_title_${counter++}", ContactFieldType.TITLE, "Должность", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("веб-сайт", "сайт", "website", "web", "url", "ссылка") -> {
                    val detected = detectSocialFromUrlOrHint(value, null)
                    if (detected != null) {
                        fields += qrField("sh_soc_${counter++}", ContactFieldType.SOCIAL, detected.first.displayName, detected.second, detected.first.name)
                    } else {
                        fields += qrField("sh_url_${counter++}", ContactFieldType.WEBSITE, "Сайт", value)
                    }
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("адрес", "address") -> {
                    fields += qrField("sh_adr_${counter++}", ContactFieldType.ADDRESS, "Адрес", value)
                    hasStructuredContactSignal = true
                    true
                }
                key in setOf("заметки", "заметка", "примечание", "note", "notes") -> {
                    fields += qrField("sh_note_${counter++}", ContactFieldType.NOTE, "Заметка", value)
                    hasStructuredContactSignal = true
                    true
                }
                else -> {
                    val socialPlatform = if (key in setOf("вичат", "weixin", "wechat id")) {
                        SocialPlatform.WECHAT
                    } else {
                        SocialPlatform.entries.firstOrNull {
                            it.displayName.equals(key, ignoreCase = true) ||
                                it.vCardType.equals(key, ignoreCase = true)
                        }
                    }
                    if (socialPlatform != null) {
                        val detected = detectSocialFromUrlOrHint(value, socialPlatform.displayName)
                        val handle = detected?.second ?: value.removePrefix("@")
                        fields += qrField("sh_soc_${counter++}", ContactFieldType.SOCIAL, socialPlatform.displayName, handle, socialPlatform.name)
                        hasStructuredContactSignal = true
                        true
                    } else {
                        false
                    }
                }
            }
        }

        val bracketInlineRegex = Regex("""^\[([^\]]+)]\s*(.+)$""")
        val bracketOnlyRegex = Regex("""^\[([^\]]+)]$""")
        val colonLabelRegex = Regex("""^([A-Za-zА-Яа-яЁё.\-\s]{2,24}):\s+(.+)$""")
        val emailRegex = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")
        val phoneRegex = Regex("""^[+\d][\d\s()\-./,;]{5,28}\d$""")

        var idx = 0
        while (idx < rawLines.size) {
            val line = rawLines[idx]

            // 1. Samsung One UI: `[Имя] Артур Иванов`
            val bracketInline = bracketInlineRegex.matchEntire(line)
            if (bracketInline != null) {
                val handled = addLabeled(bracketInline.groupValues[1], bracketInline.groupValues[2])
                if (handled) {
                    idx++
                    continue
                }
            }

            // 2. Samsung One UI multi-line: `[Имя]\nАртур Иванов`
            val bracketOnly = bracketOnlyRegex.matchEntire(line)
            if (bracketOnly != null && idx + 1 < rawLines.size && !rawLines[idx + 1].startsWith("[")) {
                val handled = addLabeled(bracketOnly.groupValues[1], rawLines[idx + 1])
                if (handled) {
                    idx += 2
                    continue
                }
            }

            // 3. Colon format: `Мобильный: +7 999 123-45-67` (avoid URL schemes)
            if (!line.startsWith("http://", true) && !line.startsWith("https://", true) && !line.startsWith("tg://", true)) {
                val colonMatch = colonLabelRegex.matchEntire(line)
                if (colonMatch != null) {
                    val handled = addLabeled(colonMatch.groupValues[1], colonMatch.groupValues[2])
                    if (handled) {
                        idx++
                        continue
                    }
                }
            }

            // 4. Unlabeled phone / email / social URL lines
            val digitsCount = line.count { it.isDigit() }
            when {
                emailRegex.matches(line) -> {
                    fields += qrField("sh_email_${counter++}", ContactFieldType.EMAIL, "Email", line)
                    hasStructuredContactSignal = true
                }
                phoneRegex.matches(line) && digitsCount in 7..20 -> {
                    fields += qrField("sh_tel_${counter++}", ContactFieldType.PHONE, "Номер мобильного", line, "CELL")
                    hasStructuredContactSignal = true
                }
                line.startsWith("http://", true) || line.startsWith("https://", true) || line.startsWith("tg://", true) -> {
                    val detected = detectSocialFromUrlOrHint(line, null)
                    if (detected != null) {
                        fields += qrField("sh_soc_${counter++}", ContactFieldType.SOCIAL, detected.first.displayName, detected.second, detected.first.name)
                        hasStructuredContactSignal = true
                    } else if (hasStructuredContactSignal || rawLines.size > 1) {
                        fields += qrField("sh_url_${counter++}", ContactFieldType.WEBSITE, "Сайт", line)
                    } else {
                        unlabeledLines += line
                    }
                }
                else -> unlabeledLines += line
            }
            idx++
        }

        if (!hasStructuredContactSignal) return null

        // If no explicit name field was parsed, infer from first clean unlabeled line or EXTRA_SUBJECT
        val hasNameField = fields.any {
            it.type == ContactFieldType.FIRST_NAME ||
                it.type == ContactFieldType.LAST_NAME ||
                it.type == ContactFieldType.FULL_NAME
        }
        if (!hasNameField) {
            val candidateName = unlabeledLines.firstOrNull { it.length in 2..60 }
                ?: subjectHint?.trim()?.takeIf { it.length in 2..60 }
            if (!candidateName.isNullOrBlank()) {
                val beforeSize = fields.size
                addNameParts(candidateName)
                // Move newly added name fields to the front
                if (fields.size > beforeSize) {
                    val added = fields.subList(beforeSize, fields.size).toList()
                    repeat(added.size) { fields.removeAt(fields.lastIndex) }
                    fields.addAll(0, added)
                }
            }
        }

        val unique = fields.distinctBy { it.type to it.value.trim().lowercase() }
        if (unique.isEmpty()) return null

        val resolvedName = displayName.ifBlank {
            unique.filter {
                it.type == ContactFieldType.FIRST_NAME || it.type == ContactFieldType.LAST_NAME
            }.joinToString(" ") { it.value }.ifBlank { "Контакт" }
        }
        return ParsedContactQr.FullCard(displayName = resolvedName, fields = unique)
    }

    private fun unfoldVCardLines(raw: String): List<String> {
        val result = mutableListOf<String>()
        val rawLines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        for (line in rawLines) {
            if (result.isNotEmpty() && (line.startsWith(" ") || line.startsWith("\t"))) {
                result[result.lastIndex] = result.last() + line.substring(1)
            } else if (
                result.isNotEmpty() &&
                result.last().endsWith("=") &&
                result.last().substringBefore(':').contains("QUOTED-PRINTABLE", ignoreCase = true) &&
                !line.trimStart().startsWith("END:VCARD", ignoreCase = true)
            ) {
                // Quoted-printable soft line break (only for QUOTED-PRINTABLE properties, never Base64 PHOTO)
                result[result.lastIndex] = result.last().dropLast(1) + line
            } else {
                result += line
            }
        }
        return result
    }

    private fun decodeQuotedPrintableUtf8(input: String): String {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '=' && i + 2 < input.length) {
                val hex = input.substring(i + 1, i + 3)
                val byteVal = hex.toIntOrNull(16)
                if (byteVal != null) {
                    out.write(byteVal)
                    i += 3
                    continue
                }
            }
            out.write(ch.code and 0xFF)
            i++
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun splitUnescaped(input: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                parts += current.toString()
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        parts += current.toString()
        return parts
    }

    private fun unescapeVCard(value: String): String =
        value.replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\:", ":")
            .replace("\\\\", "\\")
}
