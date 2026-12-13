package com.tagforge.app.core.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.tagforge.app.core.automation.ScenarioTagCodec
import com.tagforge.app.core.ndef.BluetoothOobEncoder
import com.tagforge.app.core.ndef.NdefByteCalculator
import com.tagforge.app.core.ndef.NdefQuickUriEncoder
import com.tagforge.app.core.ndef.WifiWscEncoder
import java.nio.charset.Charset

/**
 * Rich NFC Forum NDEF record decoder supporting URI (all 36 standard prefixes),
 * Text (UTF-8 / UTF-16), Wi-Fi Simple Configuration (WSC), vCard, Android Application Record (AAR),
 * Smart Poster, MIME, and External records.
 */
object NdefParser {

    val URI_PREFIX_MAP: List<String> = listOf(
        "",                         // 0x00
        "http://www.",              // 0x01
        "https://www.",             // 0x02
        "http://",                  // 0x03
        "https://",                 // 0x04
        "tel:",                     // 0x05
        "mailto:",                  // 0x06
        "ftp://anonymous:anonymous@", // 0x07
        "ftp://ftp.",               // 0x08
        "ftps://",                  // 0x09
        "sftp://",                  // 0x0A
        "smb://",                   // 0x0B
        "nfs://",                   // 0x0C
        "ftp://",                   // 0x0D
        "dav://",                   // 0x0E
        "news:",                    // 0x0F
        "telnet://",                // 0x10
        "imap:",                    // 0x11
        "rtsp://",                  // 0x12
        "urn:",                     // 0x13
        "pop:",                     // 0x14
        "sip:",                     // 0x15
        "sips:",                    // 0x16
        "tftp:",                    // 0x17
        "btspp://",                 // 0x18
        "btl2cap://",               // 0x19
        "btgoep://",                // 0x1A
        "tcpobex://",               // 0x1B
        "irdaobex://",              // 0x1C
        "file://",                  // 0x1D
        "urn:epc:id:",              // 0x1E
        "urn:epc:tag:",             // 0x1F
        "urn:epc:pat:",             // 0x20
        "urn:epc:raw:",             // 0x21
        "urn:epc:",                 // 0x22
        "urn:nfc:"                  // 0x23
    )

    fun isEffectivelyEmpty(message: NdefMessage?): Boolean {
        if (message == null) return true
        val recs = message.records
        if (recs.isEmpty()) return true
        return recs.size == 1 &&
            recs[0].tnf == NdefRecord.TNF_EMPTY &&
            recs[0].type.isEmpty() &&
            recs[0].id.isEmpty() &&
            recs[0].payload.isEmpty()
    }

    fun parseMessage(message: NdefMessage?): List<ParsedNdefRecord> {
        if (isEffectivelyEmpty(message)) return emptyList()
        return message!!.records.mapIndexed { idx, record -> parseRecord(idx, record) }
    }

    fun parseRecord(index: Int, record: NdefRecord): ParsedNdefRecord {
        val typeStr = String(record.type, Charsets.US_ASCII)
        val recordSize = NdefByteCalculator.calculateRecordWireSize(
            NdefByteCalculator.RawRecordSpec(
                typeLength = record.type.size,
                payloadLength = record.payload.size,
                idLength = record.id.size
            )
        )

        return when (record.tnf) {
            NdefRecord.TNF_WELL_KNOWN -> when {
                record.type.contentEquals(NdefRecord.RTD_URI) -> {
                    val uri = decodeUriPayload(record.payload)
                    val tel = NdefQuickUriEncoder.parseTelUri(uri)
                    val sms = NdefQuickUriEncoder.parseSmsUri(uri)
                    val geo = NdefQuickUriEncoder.parseGeoOrMapUri(uri)
                    when {
                        tel != null -> ParsedNdefRecord(
                            index = index,
                            kind = "PHONE",
                            title = "Звонок",
                            summary = tel,
                            details = mapOf("Номер" to tel, "URI" to uri),
                            sizeBytes = recordSize
                        )

                        sms != null -> {
                            val details = linkedMapOf("Получатель" to sms.phone)
                            if (sms.message.isNotBlank()) {
                                details["Текст"] = sms.message
                            }
                            ParsedNdefRecord(
                                index = index,
                                kind = "SMS",
                                title = "SMS-сообщение",
                                summary = if (sms.message.isNotBlank()) "${sms.phone} · ${sms.message}" else sms.phone,
                                details = details,
                                sizeBytes = recordSize
                            )
                        }

                        geo != null -> {
                            val latStr = NdefQuickUriEncoder.formatCoord(geo.latitude)
                            val lonStr = NdefQuickUriEncoder.formatCoord(geo.longitude)
                            val details = linkedMapOf(
                                "Широта" to latStr,
                                "Долгота" to lonStr,
                                "_uri" to uri
                            )
                            if (geo.label.isNotBlank()) {
                                details["Метка"] = geo.label
                            }
                            val summary = if (geo.label.isNotBlank()) {
                                "${geo.label} ($latStr, $lonStr)"
                            } else {
                                "$latStr, $lonStr"
                            }
                            ParsedNdefRecord(
                                index = index,
                                kind = "GEO",
                                title = "Геолокация",
                                summary = summary,
                                details = details,
                                sizeBytes = recordSize
                            )
                        }

                        else -> ParsedNdefRecord(
                            index = index,
                            kind = "URI",
                            title = if (uri.startsWith("http")) "URL-ссылка" else "Deep Link / URI",
                            summary = uri,
                            details = mapOf("URI" to uri),
                            sizeBytes = recordSize
                        )
                    }
                }

                record.type.contentEquals(NdefRecord.RTD_TEXT) -> {
                    val (lang, text) = decodeTextPayload(record.payload)
                    ParsedNdefRecord(
                        index = index,
                        kind = "TEXT",
                        title = "Текст ($lang)",
                        summary = text,
                        details = mapOf("Язык" to lang, "Текст" to text),
                        sizeBytes = recordSize
                    )
                }

                record.type.contentEquals(NdefRecord.RTD_SMART_POSTER) -> {
                    val nested = runCatching { parseMessage(NdefMessage(record.payload)) }.getOrDefault(emptyList())
                    val summary = nested.joinToString(" • ") { it.summary }.ifBlank { "Smart Poster" }
                    ParsedNdefRecord(
                        index = index,
                        kind = "SMART_POSTER",
                        title = "Smart Poster",
                        summary = summary,
                        details = nested.associate { it.title to it.summary },
                        sizeBytes = recordSize
                    )
                }

                else -> ParsedNdefRecord(
                    index = index,
                    kind = "WELL_KNOWN",
                    title = "Well-Known ($typeStr)",
                    summary = safeTextOrHex(record.payload),
                    sizeBytes = recordSize
                )
            }

            NdefRecord.TNF_MIME_MEDIA -> when (typeStr.lowercase()) {
                WifiWscEncoder.MIME_TYPE -> {
                    val wsc = WifiWscEncoder.decode(record.payload)
                    if (wsc != null) {
                        val details = linkedMapOf(
                            "SSID" to wsc.ssid,
                            "Защита" to wsc.security.displayName,
                            "Шифрование" to wsc.encryptionLabel
                        )
                        ParsedNdefRecord(
                            index = index,
                            kind = "WIFI",
                            title = "Wi-Fi (WSC)",
                            summary = "${wsc.ssid} (${wsc.security.displayName})",
                            details = details,
                            secretValue = wsc.password.takeIf { it.isNotEmpty() },
                            sizeBytes = recordSize
                        )
                    } else {
                        ParsedNdefRecord(
                            index = index,
                            kind = "WIFI",
                            title = "Wi-Fi (WSC)",
                            summary = "Двоичный WSC-пакет (${record.payload.size} Б)",
                            sizeBytes = recordSize
                        )
                    }
                }

                BluetoothOobEncoder.MIME_TYPE -> {
                    val bt = BluetoothOobEncoder.decode(record.payload)
                    if (bt != null) {
                        val details = linkedMapOf("MAC-адрес" to bt.macAddress)
                        if (bt.deviceName.isNotBlank()) {
                            details["Устройство"] = bt.deviceName
                        }
                        val summary = if (bt.deviceName.isNotBlank()) {
                            "${bt.deviceName} (${bt.macAddress})"
                        } else {
                            bt.macAddress
                        }
                        ParsedNdefRecord(
                            index = index,
                            kind = "BLUETOOTH",
                            title = "Bluetooth (OOB)",
                            summary = summary,
                            details = details,
                            sizeBytes = recordSize
                        )
                    } else {
                        ParsedNdefRecord(
                            index = index,
                            kind = "BLUETOOTH",
                            title = "Bluetooth (OOB)",
                            summary = "Двоичный OOB-пакет (${record.payload.size} Б)",
                            sizeBytes = recordSize
                        )
                    }
                }

                ScenarioTagCodec.MIME_TYPE -> {
                    val raw = String(record.payload, Charsets.UTF_8)
                    val decoded = ScenarioTagCodec.decodeString(raw)
                    if (decoded != null) {
                        val details = linkedMapOf(
                            "Сценарий" to decoded.name,
                            "Шагов" to "${decoded.actions.size}",
                            "Действия" to decoded.actions.joinToString(" · ") { it.displaySubtitle },
                            ScenarioTagCodec.DETAIL_RAW_KEY to raw
                        )
                        ParsedNdefRecord(
                            index = index,
                            kind = "TAGFORGE_SCENARIO",
                            title = "Сценарий TagForge",
                            summary = decoded.name,
                            details = details,
                            sizeBytes = recordSize
                        )
                    } else {
                        ParsedNdefRecord(
                            index = index,
                            kind = "MIME",
                            title = "MIME: $typeStr",
                            summary = safeTextOrHex(record.payload),
                            details = mapOf("MIME-тип" to typeStr),
                            sizeBytes = recordSize
                        )
                    }
                }

                "text/vcard", "text/x-vcard" -> {
                    val raw = String(record.payload, Charsets.UTF_8)
                    val parsedFields = parseVCardPreview(raw)
                    val name = parsedFields["Имя"] ?: parsedFields["Организация"] ?: "Контакт vCard"
                    ParsedNdefRecord(
                        index = index,
                        kind = "VCARD",
                        title = "Визитка vCard",
                        summary = name,
                        details = parsedFields,
                        sizeBytes = recordSize
                    )
                }

                else -> ParsedNdefRecord(
                    index = index,
                    kind = "MIME",
                    title = "MIME: $typeStr",
                    summary = safeTextOrHex(record.payload),
                    details = mapOf("MIME-тип" to typeStr),
                    sizeBytes = recordSize
                )
            }

            NdefRecord.TNF_EXTERNAL_TYPE -> {
                if (typeStr == "android.com:pkg") {
                    val pkg = String(record.payload, Charsets.UTF_8)
                    ParsedNdefRecord(
                        index = index,
                        kind = "AAR",
                        title = "Запуск приложения (AAR)",
                        summary = pkg,
                        details = mapOf("Пакет" to pkg),
                        sizeBytes = recordSize
                    )
                } else {
                    ParsedNdefRecord(
                        index = index,
                        kind = "EXTERNAL",
                        title = "External: $typeStr",
                        summary = safeTextOrHex(record.payload),
                        details = mapOf("Тип" to typeStr),
                        sizeBytes = recordSize
                    )
                }
            }

            NdefRecord.TNF_ABSOLUTE_URI -> {
                val uri = String(record.type, Charsets.UTF_8)
                ParsedNdefRecord(
                    index = index,
                    kind = "URI",
                    title = "Absolute URI",
                    summary = uri,
                    details = mapOf("URI" to uri),
                    sizeBytes = recordSize
                )
            }

            NdefRecord.TNF_EMPTY -> ParsedNdefRecord(
                index = index,
                kind = "EMPTY",
                title = "Пустая запись",
                summary = "TNF_EMPTY",
                sizeBytes = recordSize
            )

            else -> ParsedNdefRecord(
                index = index,
                kind = "RAW",
                title = "Запись TNF ${record.tnf}",
                summary = safeTextOrHex(record.payload),
                sizeBytes = recordSize
            )
        }
    }

    fun decodeUriPayload(payload: ByteArray): String {
        if (payload.isEmpty()) return ""
        val prefixCode = payload[0].toInt() and 0xFF
        val prefix = URI_PREFIX_MAP.getOrElse(prefixCode) { "" }
        val remainder = String(payload, 1, payload.size - 1, Charsets.UTF_8)
        return prefix + remainder
    }

    fun decodeTextPayload(payload: ByteArray): Pair<String, String> {
        if (payload.isEmpty()) return "und" to ""
        val status = payload[0].toInt() and 0xFF
        val isUtf16 = (status and 0x80) != 0
        val langLen = status and 0x3F
        if (1 + langLen > payload.size) return "und" to String(payload, Charsets.UTF_8)
        val lang = String(payload, 1, langLen, Charsets.US_ASCII).ifBlank { "und" }
        val charset: Charset = if (isUtf16) Charsets.UTF_16 else Charsets.UTF_8
        val text = String(payload, 1 + langLen, payload.size - 1 - langLen, charset)
        return lang to text
    }

    fun parseVCardPreview(raw: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var phoneIdx = 1
        var emailIdx = 1
        raw.lines().forEach { line ->
            val trimmed = line.trim()
            val colon = trimmed.indexOf(':')
            if (colon <= 0) return@forEach
            val keyPart = trimmed.substring(0, colon).uppercase()
            val value = trimmed.substring(colon + 1)
                .replace("\\n", "\n")
                .replace("\\,", ",")
                .replace("\\;", ";")
                .trim()
            if (value.isEmpty()) return@forEach

            when {
                keyPart == "FN" || keyPart.startsWith("FN;") -> result["Имя"] = value
                keyPart == "TEL" || keyPart.startsWith("TEL;") -> {
                    val label = if (phoneIdx == 1) "Телефон" else "Телефон $phoneIdx"
                    result[label] = value
                    phoneIdx++
                }
                keyPart == "EMAIL" || keyPart.startsWith("EMAIL;") -> {
                    val label = if (emailIdx == 1) "Email" else "Email $emailIdx"
                    result[label] = value
                    emailIdx++
                }
                keyPart == "ORG" || keyPart.startsWith("ORG;") -> result["Организация"] = value.trimEnd(';')
                keyPart == "TITLE" || keyPart.startsWith("TITLE;") -> result["Должность"] = value
                keyPart == "URL" || keyPart.startsWith("URL;") -> result["Сайт"] = value
                keyPart == "ADR" || keyPart.startsWith("ADR;") -> {
                    val cleanAdr = value.split(";").filter { it.isNotBlank() }.joinToString(", ")
                    if (cleanAdr.isNotBlank()) result["Адрес"] = cleanAdr
                }
                keyPart == "NOTE" || keyPart.startsWith("NOTE;") -> result["Заметка"] = value
            }
        }
        return result
    }

    private fun safeTextOrHex(bytes: ByteArray): String {
        if (bytes.isEmpty()) return "(пусто)"
        val text = String(bytes, Charsets.UTF_8)
        val printableRatio = text.count { it == '\n' || it == '\r' || it == '\t' || it.code >= 0x20 }.toFloat() / text.length
        return if (printableRatio > 0.85f) {
            text.take(180)
        } else {
            bytes.take(32).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) } +
                if (bytes.size > 32) " … (${bytes.size} Б)" else ""
        }
    }
}
