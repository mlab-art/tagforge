package com.tagforge.app.core.nfc

/**
 * Analyzes NFC tag UIDs per ISO/IEC 14443-3A, NXP AN10927, and ISO/IEC 7816-6.
 * Detects Random UIDs (0x08 prefix on 4-byte single-size ISO 14443-3A UIDs — typical of
 * Android HCE, Google Pay / Apple Pay, EMV contactless cards, and DESFire Random ID mode).
 */
object UidAnalyzer {

    private val iso7816Manufacturers: Map<Int, String> = mapOf(
        0x01 to "Motorola",
        0x02 to "STMicroelectronics",
        0x03 to "Hitachi",
        0x04 to "NXP Semiconductors",
        0x05 to "Infineon Technologies",
        0x06 to "Cylink",
        0x07 to "Texas Instruments",
        0x08 to "Fujitsu / Random ID",
        0x09 to "Matsushita / Panasonic",
        0x0A to "NEC",
        0x0B to "Oki Electric",
        0x0C to "Toshiba",
        0x0D to "Mitsubishi Electric",
        0x0E to "Samsung Electronics",
        0x0F to "Hynix",
        0x16 to "EM Microelectronic",
        0x1D to "Shanghai Fudan Microelectronics",
        0x2B to "Maxim Integrated",
        0x37 to "Broadcom",
        0x48 to "Qualcomm",
        0x52 to "Sony"
    )

    fun formatUidHex(uid: ByteArray): String {
        if (uid.isEmpty()) return "N/A"
        return uid.joinToString(":") { byte -> "%02X".format(byte.toInt() and 0xFF) }
    }

    fun normalizeUidHex(input: String): String {
        val clean = input.uppercase().replace(Regex("[^0-9A-F]"), "")
        if (clean.isEmpty()) return ""
        return clean.chunked(2).joinToString(":")
    }

    fun analyze(uid: ByteArray, isIso14443A: Boolean = true, isIso15693: Boolean = false, isFeliCa: Boolean = false): UidAnalysis {
        val hex = formatUidHex(uid)
        if (uid.isEmpty()) {
            return UidAnalysis(
                uidHex = "N/A",
                rawByteLength = 0,
                isRandomUid = true,
                isStableForTriggers = false,
                manufacturer = "Неизвестно",
                explanation = "Метка не передала UID."
            )
        }

        val firstByte = uid[0].toInt() and 0xFF
        val allZero = uid.all { it == 0x00.toByte() }
        val allFf = uid.all { it == 0xFF.toByte() }

        // ISO/IEC 14443-3A Random UID: 4-byte single-size UID whose UID0 == 0x08 (NXP AN10927)
        val isIso14443Random = isIso14443A && uid.size == 4 && firstByte == 0x08

        // ISO 15693 (NfcV): 8-byte UID where MSB (in standard display) is 0xE0, manufacturer is byte 1
        val manufacturer = when {
            isFeliCa && uid.size == 8 -> "Sony FeliCa"
            isIso15693 && uid.size == 8 -> {
                val mfgByte = if (firstByte == 0xE0) uid[1].toInt() and 0xFF else uid[6].toInt() and 0xFF
                iso7816Manufacturers[mfgByte] ?: "ISO 15693 (0x%02X)".format(mfgByte)
            }
            isIso14443Random -> "Эмуляция / Random ID"
            uid.size == 7 || uid.size == 10 -> iso7816Manufacturers[firstByte] ?: "Неизвестно (0x%02X)".format(firstByte)
            uid.size == 4 -> "4-байт NUID / Classic"
            else -> "Неизвестно"
        }

        val isRandom = isIso14443Random || allZero || allFf
        val explanation = when {
            isIso14443Random ->
                "Случайный Random UID (4 байта, префикс 0x08) — меняется при каждом касании (смартфон HCE, банковская карта или DESFire Random ID). Не подходит для UID-триггеров."
            allZero || allFf ->
                "Некорректный UID (нули/0xFF) — невозможно использовать для идентификации."
            uid.size == 7 ->
                "Статический 7-байтный заводской UID ($manufacturer). Надёжен для UID-триггеров."
            uid.size == 4 ->
                "4-байтный неслучайный UID (NUID). Стабилен на физической метке, пригоден для UID-триггеров."
            uid.size == 8 && isFeliCa ->
                "8-байтный IDm FeliCa. Стабилен на физических картах/метках."
            uid.size == 8 && isIso15693 ->
                "8-байтный заводской UID ISO 15693 ($manufacturer). Надёжен для UID-триггеров."
            else ->
                "${uid.size}-байтный UID. Пригоден для идентификации метки."
        }

        return UidAnalysis(
            uidHex = hex,
            rawByteLength = uid.size,
            isRandomUid = isRandom,
            isStableForTriggers = !isRandom,
            manufacturer = manufacturer,
            explanation = explanation
        )
    }
}
