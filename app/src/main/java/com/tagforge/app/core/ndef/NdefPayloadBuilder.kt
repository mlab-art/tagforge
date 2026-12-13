package com.tagforge.app.core.ndef

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.ScenarioTagCodec
import com.tagforge.app.core.contacts.ContactFieldItem
import com.tagforge.app.core.nfc.NdefParser
import com.tagforge.app.core.wifi.WifiSecurityType

sealed interface NdefDraft {
    data class Wifi(
        val ssid: String,
        val password: String,
        val security: WifiSecurityType
    ) : NdefDraft

    data class BluetoothPairing(
        val macAddress: String,
        val deviceName: String = ""
    ) : NdefDraft

    data class PhoneCall(
        val phoneNumber: String
    ) : NdefDraft

    data class SmsMessage(
        val phoneNumber: String,
        val message: String = ""
    ) : NdefDraft

    data class GeoLocation(
        val latitude: String,
        val longitude: String,
        val label: String = "",
        val format: GeoUriFormat = GeoUriFormat.GEO_STANDARD,
        val appendAarPackage: String? = null
    ) : NdefDraft

    data class VCard(
        val fields: List<ContactFieldItem>
    ) : NdefDraft

    data class Uri(
        val uri: String,
        val appendAarPackage: String? = null
    ) : NdefDraft

    data class Text(
        val text: String,
        val languageCode: String = "ru",
        val appendAarPackage: String? = null
    ) : NdefDraft

    data class AppLaunch(
        val packageName: String
    ) : NdefDraft

    data class ScenarioTag(
        val name: String,
        val actions: List<ActionStep>
    ) : NdefDraft
}

/**
 * Builds both pure-Kotlin byte estimates (unit-testable on JVM) and real Android NdefMessages.
 */
object NdefPayloadBuilder {

    private const val AAR_TYPE = "android.com:pkg"

    /**
     * Picks the optimal NDEF format for writing a TagForge scenario to a physical NFC tag:
     * - A single paired-Bluetooth step encodes as standard NFC Forum Bluetooth OOB
     *   (`application/vnd.bluetooth.ep.oob`) so Android natively connects the device on tap.
     * - All other scenarios encode as compact autonomous TagForge scenario records.
     */
    fun draftForScenario(name: String, actions: List<ActionStep>): NdefDraft {
        val singleBt = actions.singleOrNull() as? ActionStep.BluetoothToggle
        if (singleBt != null && singleBt.hasTargetDevice && BluetoothOobEncoder.isValidMac(singleBt.deviceMac)) {
            return NdefDraft.BluetoothPairing(
                macAddress = singleBt.deviceMac,
                deviceName = singleBt.deviceName
            )
        }
        return NdefDraft.ScenarioTag(
            name = name.trim().ifBlank { "Сценарий" },
            actions = actions
        )
    }

    /**
     * Pure Kotlin exact byte estimate without calling Android framework NdefRecord constructors,
     * making live byte calculations super fast and 100% unit-testable.
     */
    fun estimateBytes(draft: NdefDraft): NdefByteEstimate {
        val specs = mutableListOf<NdefByteCalculator.RawRecordSpec>()

        when (draft) {
            is NdefDraft.Wifi -> {
                if (draft.ssid.isBlank()) return NdefByteEstimate.EMPTY
                val payload = WifiWscEncoder.encode(draft.ssid.trim(), draft.password, draft.security)
                specs += NdefByteCalculator.RawRecordSpec(
                    typeLength = WifiWscEncoder.MIME_TYPE.length,
                    payloadLength = payload.size
                )
            }

            is NdefDraft.BluetoothPairing -> {
                val payload = BluetoothOobEncoder.encode(draft.macAddress, draft.deviceName)
                    ?: return NdefByteEstimate.EMPTY
                specs += NdefByteCalculator.RawRecordSpec(
                    typeLength = BluetoothOobEncoder.MIME_TYPE.length,
                    payloadLength = payload.size
                )
            }

            is NdefDraft.PhoneCall -> {
                val telUri = NdefQuickUriEncoder.buildTelUri(draft.phoneNumber)
                    ?: return NdefByteEstimate.EMPTY
                val payload = encodeUriPayload(telUri)
                specs += NdefByteCalculator.RawRecordSpec(typeLength = 1, payloadLength = payload.size)
            }

            is NdefDraft.SmsMessage -> {
                val smsUri = NdefQuickUriEncoder.buildSmsUri(draft.phoneNumber, draft.message)
                    ?: return NdefByteEstimate.EMPTY
                val payload = encodeUriPayload(smsUri)
                specs += NdefByteCalculator.RawRecordSpec(typeLength = 1, payloadLength = payload.size)
            }

            is NdefDraft.GeoLocation -> {
                val geoUri = NdefQuickUriEncoder.buildGeoUri(
                    latitudeRaw = draft.latitude,
                    longitudeRaw = draft.longitude,
                    label = draft.label,
                    format = draft.format,
                    preferredAppPackage = draft.appendAarPackage
                ) ?: return NdefByteEstimate.EMPTY
                val payload = encodeUriPayload(geoUri)
                specs += NdefByteCalculator.RawRecordSpec(typeLength = 1, payloadLength = payload.size)
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    specs += NdefByteCalculator.RawRecordSpec(
                        typeLength = AAR_TYPE.length,
                        payloadLength = aarPkg.toByteArray(Charsets.UTF_8).size
                    )
                }
            }

            is NdefDraft.VCard -> {
                val content = VCardEncoder.encode(draft.fields)
                if (content.isBlank()) return NdefByteEstimate.EMPTY
                val payload = content.toByteArray(Charsets.UTF_8)
                specs += NdefByteCalculator.RawRecordSpec(
                    typeLength = VCardEncoder.MIME_TYPE.length,
                    payloadLength = payload.size
                )
            }

            is NdefDraft.Uri -> {
                val trimmed = draft.uri.trim()
                if (trimmed.isBlank()) return NdefByteEstimate.EMPTY
                val payload = encodeUriPayload(trimmed)
                // RTD_URI type = "U" (1 byte)
                specs += NdefByteCalculator.RawRecordSpec(typeLength = 1, payloadLength = payload.size)
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    specs += NdefByteCalculator.RawRecordSpec(
                        typeLength = AAR_TYPE.length,
                        payloadLength = aarPkg.toByteArray(Charsets.UTF_8).size
                    )
                }
            }

            is NdefDraft.Text -> {
                if (draft.text.isBlank()) return NdefByteEstimate.EMPTY
                val payload = encodeTextPayload(draft.text, draft.languageCode)
                // RTD_TEXT type = "T" (1 byte)
                specs += NdefByteCalculator.RawRecordSpec(typeLength = 1, payloadLength = payload.size)
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    specs += NdefByteCalculator.RawRecordSpec(
                        typeLength = AAR_TYPE.length,
                        payloadLength = aarPkg.toByteArray(Charsets.UTF_8).size
                    )
                }
            }

            is NdefDraft.AppLaunch -> {
                val pkg = draft.packageName.trim()
                if (pkg.isBlank()) return NdefByteEstimate.EMPTY
                specs += NdefByteCalculator.RawRecordSpec(
                    typeLength = AAR_TYPE.length,
                    payloadLength = pkg.toByteArray(Charsets.UTF_8).size
                )
            }

            is NdefDraft.ScenarioTag -> {
                if (draft.actions.isEmpty()) return NdefByteEstimate.EMPTY
                val payload = ScenarioTagCodec.encode(draft.name, draft.actions)
                specs += NdefByteCalculator.RawRecordSpec(
                    typeLength = ScenarioTagCodec.MIME_TYPE.length,
                    payloadLength = payload.size
                )
            }
        }

        return NdefByteCalculator.estimate(specs)
    }

    /**
     * Builds the real Android NdefMessage ready for NfcTagWriter.
     */
    fun buildMessage(draft: NdefDraft): NdefMessage? {
        val records = mutableListOf<NdefRecord>()

        when (draft) {
            is NdefDraft.Wifi -> {
                if (draft.ssid.isBlank()) return null
                val payload = WifiWscEncoder.encode(draft.ssid.trim(), draft.password, draft.security)
                records += NdefRecord.createMime(WifiWscEncoder.MIME_TYPE, payload)
            }

            is NdefDraft.BluetoothPairing -> {
                val payload = BluetoothOobEncoder.encode(draft.macAddress, draft.deviceName) ?: return null
                records += NdefRecord.createMime(BluetoothOobEncoder.MIME_TYPE, payload)
            }

            is NdefDraft.PhoneCall -> {
                val telUri = NdefQuickUriEncoder.buildTelUri(draft.phoneNumber) ?: return null
                records += NdefRecord(
                    NdefRecord.TNF_WELL_KNOWN,
                    NdefRecord.RTD_URI,
                    ByteArray(0),
                    encodeUriPayload(telUri)
                )
            }

            is NdefDraft.SmsMessage -> {
                val smsUri = NdefQuickUriEncoder.buildSmsUri(draft.phoneNumber, draft.message) ?: return null
                records += NdefRecord(
                    NdefRecord.TNF_WELL_KNOWN,
                    NdefRecord.RTD_URI,
                    ByteArray(0),
                    encodeUriPayload(smsUri)
                )
            }

            is NdefDraft.GeoLocation -> {
                val geoUri = NdefQuickUriEncoder.buildGeoUri(
                    latitudeRaw = draft.latitude,
                    longitudeRaw = draft.longitude,
                    label = draft.label,
                    format = draft.format,
                    preferredAppPackage = draft.appendAarPackage
                ) ?: return null
                records += NdefRecord(
                    NdefRecord.TNF_WELL_KNOWN,
                    NdefRecord.RTD_URI,
                    ByteArray(0),
                    encodeUriPayload(geoUri)
                )
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    records += NdefRecord.createApplicationRecord(aarPkg)
                }
            }

            is NdefDraft.VCard -> {
                val content = VCardEncoder.encode(draft.fields)
                if (content.isBlank()) return null
                records += NdefRecord.createMime(VCardEncoder.MIME_TYPE, content.toByteArray(Charsets.UTF_8))
            }

            is NdefDraft.Uri -> {
                val trimmed = draft.uri.trim()
                if (trimmed.isBlank()) return null
                records += NdefRecord(
                    NdefRecord.TNF_WELL_KNOWN,
                    NdefRecord.RTD_URI,
                    ByteArray(0),
                    encodeUriPayload(trimmed)
                )
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    records += NdefRecord.createApplicationRecord(aarPkg)
                }
            }

            is NdefDraft.Text -> {
                if (draft.text.isBlank()) return null
                records += NdefRecord(
                    NdefRecord.TNF_WELL_KNOWN,
                    NdefRecord.RTD_TEXT,
                    ByteArray(0),
                    encodeTextPayload(draft.text, draft.languageCode)
                )
                val aarPkg = draft.appendAarPackage?.trim().orEmpty()
                if (aarPkg.isNotEmpty()) {
                    records += NdefRecord.createApplicationRecord(aarPkg)
                }
            }

            is NdefDraft.AppLaunch -> {
                val pkg = draft.packageName.trim()
                if (pkg.isBlank()) return null
                records += NdefRecord.createApplicationRecord(pkg)
            }

            is NdefDraft.ScenarioTag -> {
                if (draft.actions.isEmpty()) return null
                val payload = ScenarioTagCodec.encode(draft.name, draft.actions)
                records += NdefRecord.createMime(ScenarioTagCodec.MIME_TYPE, payload)
            }
        }

        return if (records.isEmpty()) null else NdefMessage(records.toTypedArray())
    }

    /**
     * Compresses URI using the longest matching NFC Forum RTD_URI prefix code (0x01..0x23).
     */
    fun encodeUriPayload(uri: String): ByteArray {
        var bestCode = 0
        var bestPrefixLen = 0
        for (i in 1 until NdefParser.URI_PREFIX_MAP.size) {
            val prefix = NdefParser.URI_PREFIX_MAP[i]
            if (uri.startsWith(prefix) && prefix.length > bestPrefixLen) {
                bestCode = i
                bestPrefixLen = prefix.length
            }
        }
        val bodyBytes = uri.substring(bestPrefixLen).toByteArray(Charsets.UTF_8)
        return ByteArray(1 + bodyBytes.size).apply {
            this[0] = bestCode.toByte()
            bodyBytes.copyInto(this, destinationOffset = 1)
        }
    }

    fun encodeTextPayload(text: String, languageCode: String = "ru"): ByteArray {
        val langBytes = languageCode.trim().ifBlank { "en" }.take(63).toByteArray(Charsets.US_ASCII)
        val textBytes = text.toByteArray(Charsets.UTF_8)
        // Status byte: bit 7 = 0 (UTF-8), bits 5..0 = lang length
        val status = (langBytes.size and 0x3F).toByte()
        return ByteArray(1 + langBytes.size + textBytes.size).apply {
            this[0] = status
            langBytes.copyInto(this, destinationOffset = 1)
            textBytes.copyInto(this, destinationOffset = 1 + langBytes.size)
        }
    }
}
