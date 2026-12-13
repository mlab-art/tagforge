package com.tagforge.app.core.contacts

/**
 * Pure Kotlin phone number sanitizer and formatter with exact offset mapping
 * so Compose `VisualTransformation` formats numbers live as the user types
 * (`+7 999 123-45-67`, `8 999 123-45-67`, `+375 29 123-45-67`, `+1 202 555-0143`, etc.)
 * without ever jumping the cursor or fighting backspace.
 *
 * Also supports office DTMF extensions stored in standard `,ext` auto-dial format
 * (`+74951234567,1234`) and parses legacy/imported formats (`;1234`, `доб. 1234`, `ext. 1234`, `x1234`).
 */
object PhoneNumberFormatter {

    private const val MAX_PHONE_DIGITS = 15
    private const val MAX_EXTENSION_DIGITS = 8

    private val THREE_DIGIT_COUNTRY_PREFIXES = setOf(
        "+370", "+371", "+372", "+373", "+374", "+375", "+380",
        "+992", "+993", "+994", "+995", "+996", "+998"
    )

    private val TEXT_EXTENSION_REGEX = Regex(
        """(?i)(?:[\s,;/]+|\b)(?:доб\.?|вн\.?|ext\.?|extension|x|#)\s*[:=\-]?\s*(\d{1,8})\s*$"""
    )

    private val PAUSE_EXTENSION_REGEX = Regex("""[,;pPwW]+(?:ext\s*=\s*)?(\d{0,12})""", RegexOption.IGNORE_CASE)

    data class PhoneParts(
        val mainNumber: String,
        val extension: String
    ) {
        val hasMainDigits: Boolean
            get() = mainNumber.any { it in '0'..'9' }
    }

    data class FormattedPhoneResult(
        val formatted: String,
        val originalToTransformed: IntArray,
        val transformedToOriginal: IntArray
    )

    /**
     * Keeps an optional leading `+` and up to 15 ASCII digits for the main phone number.
     */
    fun sanitizeMainNumber(raw: String): String {
        val trimmed = raw.trimStart()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = StringBuilder(MAX_PHONE_DIGITS)
        for (ch in trimmed) {
            if (ch in '0'..'9') {
                digits.append(ch)
                if (digits.length >= MAX_PHONE_DIGITS) break
            }
        }
        return if (hasPlus) "+$digits" else digits.toString()
    }

    /**
     * Keeps up to 8 ASCII digits for an office extension (e.g. `1234`).
     */
    fun sanitizeExtension(raw: String): String {
        val digits = StringBuilder(MAX_EXTENSION_DIGITS)
        for (ch in raw) {
            if (ch in '0'..'9') {
                digits.append(ch)
                if (digits.length >= MAX_EXTENSION_DIGITS) break
            }
        }
        return digits.toString()
    }

    /**
     * Splits a phone string into sanitized main number + optional DTMF extension.
     * Supports `+74951234567,1234`, `+74951234567;1234`, `+7 (495) 123-45-67 доб. 1234`,
     * `+1 202 555-0143 ext. 402`, `+74951234567;ext=105`, etc.
     */
    fun splitMainAndExtension(raw: String): PhoneParts {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return PhoneParts("", "")

        // 1. Explicit text marker like "доб. 1234", "ext. 402", "x105", "#42"
        val textMatch = TEXT_EXTENSION_REGEX.find(trimmed)
        if (textMatch != null) {
            val mainPart = trimmed.substring(0, textMatch.range.first)
            val cleanMain = sanitizeMainNumber(mainPart)
            if (cleanMain.count { it in '0'..'9' } >= 4) {
                val cleanExt = sanitizeExtension(textMatch.groupValues[1])
                return PhoneParts(cleanMain, cleanExt)
            }
        }

        // 2. Standard DTMF pause/wait separator (`,` / `;` / `p` / `w`), including `;ext=1234`
        val pauseMatch = PAUSE_EXTENSION_REGEX.find(trimmed)
        if (pauseMatch != null) {
            val mainPart = trimmed.substring(0, pauseMatch.range.first)
            val extPart = trimmed.substring(pauseMatch.range.first)
            val cleanMain = sanitizeMainNumber(mainPart)
            val cleanExt = sanitizeExtension(extPart)
            return PhoneParts(cleanMain, cleanExt)
        }

        return PhoneParts(sanitizeMainNumber(trimmed), "")
    }

    /**
     * Combines main phone number and optional extension into compact DTMF auto-dial format (`+74951234567,1234`).
     */
    fun combineMainAndExtension(mainRaw: String, extensionRaw: String): String {
        val cleanMain = sanitizeMainNumber(mainRaw)
        val cleanExt = sanitizeExtension(extensionRaw)
        return when {
            cleanExt.isEmpty() -> cleanMain
            else -> "$cleanMain,$cleanExt"
        }
    }

    /**
     * Sanitizes full phone input preserving optional DTMF extension (`+74951234567` or `+74951234567,1234`).
     */
    fun sanitizeInput(raw: String): String {
        val parts = splitMainAndExtension(raw)
        return combineMainAndExtension(parts.mainNumber, parts.extension)
    }

    /**
     * Formats a raw or already-sanitized phone string for clean display
     * (e.g. `+7 999 123-45-67` or `+7 495 123-45-67 · доб. 1234`).
     */
    fun formatForDisplay(raw: String, extLabel: String = "доб."): String {
        val parts = splitMainAndExtension(raw)
        if (parts.mainNumber.isEmpty() && parts.extension.isEmpty()) return raw.trim()
        val formattedMain = if (parts.mainNumber.isNotEmpty()) {
            formatWithMapping(parts.mainNumber).formatted
        } else ""
        return when {
            parts.extension.isEmpty() -> formattedMain
            formattedMain.isEmpty() -> "$extLabel ${parts.extension}"
            else -> "$formattedMain · $extLabel ${parts.extension}"
        }
    }

    /**
     * Formats an already-sanitized phone string (`+` + digits, optionally followed by `,ext`)
     * and computes exact bidirectional cursor offset arrays for Compose `OffsetMapping`.
     */
    fun formatWithMapping(sanitized: String): FormattedPhoneResult {
        if (sanitized.isEmpty()) {
            return FormattedPhoneResult(
                formatted = "",
                originalToTransformed = intArrayOf(0),
                transformedToOriginal = intArrayOf(0)
            )
        }

        val commaIdx = sanitized.indexOf(',')
        val mainEnd = if (commaIdx >= 0) commaIdx else sanitized.length
        val mainSlice = sanitized.substring(0, mainEnd)

        val sb = StringBuilder(sanitized.length + 8)
        val origToTrans = IntArray(sanitized.length + 1)
        val transToOrig = ArrayList<Int>(sanitized.length + 9)

        for (i in 0 until mainEnd) {
            val sep = separatorBeforeIndex(mainSlice, i)
            if (sep != null) {
                sb.append(sep)
                transToOrig.add(i)
            }
            origToTrans[i] = sb.length
            sb.append(sanitized[i])
            transToOrig.add(i)
        }

        if (commaIdx >= 0) {
            // Render `,` directly followed by extension digits with monotonic cursor mapping
            origToTrans[commaIdx] = sb.length
            sb.append(',')
            transToOrig.add(commaIdx)
            for (i in (commaIdx + 1) until sanitized.length) {
                origToTrans[i] = sb.length
                sb.append(sanitized[i])
                transToOrig.add(i)
            }
        }

        origToTrans[sanitized.length] = sb.length
        transToOrig.add(sanitized.length)

        return FormattedPhoneResult(
            formatted = sb.toString(),
            originalToTransformed = origToTrans,
            transformedToOriginal = transToOrig.toIntArray()
        )
    }

    private fun separatorBeforeIndex(s: String, index: Int): Char? {
        if (index <= 0) return null

        // 1. +7 ... (Russia / Kazakhstan): +7 999 123-45-67
        if (s.startsWith("+7")) {
            return when (index) {
                2, 5 -> ' '
                8, 10 -> '-'
                12 -> ' '
                else -> null
            }
        }

        // 2. +1 ... (US / Canada): +1 202 555-0143
        if (s.startsWith("+1")) {
            return when (index) {
                2, 5 -> ' '
                8 -> '-'
                12 -> ' '
                else -> null
            }
        }

        // 3. 3-digit CIS / Baltic codes (+375, +380, +995, etc.): +375 29 123-45-67
        if (s.length >= 4 && s.substring(0, 4) in THREE_DIGIT_COUNTRY_PREFIXES) {
            return when (index) {
                4, 6 -> ' '
                9, 11 -> '-'
                13 -> ' '
                else -> null
            }
        }

        // 4. Generic international +XX ...: +49 170 123-45-67
        if (s.startsWith("+")) {
            return when (index) {
                3, 6 -> ' '
                9, 11 -> '-'
                13 -> ' '
                else -> null
            }
        }

        // 5. National 8 / 7 prefix (8 999 123-45-67 or 7 999 123-45-67)
        if (s.startsWith("8") || s.startsWith("7")) {
            return when (index) {
                1, 4 -> ' '
                7, 9 -> '-'
                11 -> ' '
                else -> null
            }
        }

        // 6. Local / 10-digit mobile without country code (999 123-45-67)
        return when (index) {
            3 -> ' '
            6, 8 -> '-'
            10 -> ' '
            else -> null
        }
    }
}
