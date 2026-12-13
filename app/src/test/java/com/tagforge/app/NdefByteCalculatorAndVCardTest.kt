package com.tagforge.app

import com.tagforge.app.core.contacts.ContactFieldItem
import com.tagforge.app.core.contacts.ContactFieldOrdering
import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.SocialPlatform
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.ndef.VCardEncoder
import com.tagforge.app.core.nfc.NdefParser
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.feature.writer.defaultManualVCardFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NdefByteCalculatorAndVCardTest {

    @Test
    fun uriPrefixCompressionSavesBytesAndDecodesIdentically() {
        val url = "https://github.com/tagforge"
        val encodedPayload = NdefPayloadBuilder.encodeUriPayload(url)
        assertEquals(0x04.toByte(), encodedPayload[0])
        assertEquals(20, encodedPayload.size)
        assertEquals(url, NdefParser.decodeUriPayload(encodedPayload))
    }

    @Test
    fun vCardEncodesStructuredFirstLastMiddleNameAndSocialHandles() {
        val fields = listOf(
            ContactFieldItem("1", ContactFieldType.FIRST_NAME, "Имя", "Artur", selected = true),
            ContactFieldItem("2", ContactFieldType.LAST_NAME, "Фамилия", "Ivanov", selected = true),
            ContactFieldItem("3", ContactFieldType.MIDDLE_NAME, "Отчество", "Petrovich", selected = true),
            ContactFieldItem("4", ContactFieldType.ORGANIZATION, "Организация", "TagForge", selected = true),
            ContactFieldItem("5", ContactFieldType.TITLE, "Должность", "Engineer", selected = true),
            ContactFieldItem("6", ContactFieldType.PHONE, "Номер мобильного", "+79991112233", "CELL", selected = true),
            ContactFieldItem("7", ContactFieldType.SOCIAL, "Telegram", "@artur_dev", SocialPlatform.TELEGRAM.name, selected = true),
            ContactFieldItem("8", ContactFieldType.SOCIAL, "WhatsApp", "+7 999 111-22-33", SocialPlatform.WHATSAPP.name, selected = true)
        )

        val vcard = VCardEncoder.encode(fields)
        assertTrue(vcard.contains("FN:Artur Petrovich Ivanov"))
        assertTrue(vcard.contains("N:Ivanov;Artur;Petrovich;;"))
        assertTrue(vcard.contains("ORG:TagForge"))
        assertTrue(vcard.contains("TITLE:Engineer"))
        assertTrue(vcard.contains("URL;TYPE=Telegram:https://t.me/artur_dev"))
        assertTrue(vcard.contains("URL;TYPE=WhatsApp:https://wa.me/79991112233"))
    }

    @Test
    fun vCardPerFieldToggleDirectlyChangesByteEstimate() {
        val fields = listOf(
            ContactFieldItem("1", ContactFieldType.FIRST_NAME, "Имя", "Artur", selected = true),
            ContactFieldItem("2", ContactFieldType.PHONE, "Номер мобильного", "+79991112233", "CELL", selected = true),
            ContactFieldItem("3", ContactFieldType.EMAIL, "Email", "artur@gmail.com", "WORK", selected = true),
            ContactFieldItem(
                "4",
                ContactFieldType.ADDRESS,
                "Адрес",
                "Moscow, Presnenskaya Embankment 12, Tower Federation West, Floor 45",
                selected = false
            )
        )

        val compactEstimate = NdefPayloadBuilder.estimateBytes(NdefDraft.VCard(fields))
        assertTrue("Compact vCard should fit NTAG213", compactEstimate.fits(NtagTarget.NTAG213))

        val expandedFields = fields.map { it.copy(selected = true) }
        val expandedEstimate = NdefPayloadBuilder.estimateBytes(NdefDraft.VCard(expandedFields))
        val addressCost = VCardEncoder.exactFieldToggleByteDelta(expandedFields, fields[3])

        assertEquals(compactEstimate.ndefRawBytes + addressCost, expandedEstimate.ndefRawBytes)
        assertFalse("Long vCard with address should overflow NTAG213", expandedEstimate.fits(NtagTarget.NTAG213))
        assertTrue("Long vCard with address should fit NTAG215", expandedEstimate.fits(NtagTarget.NTAG215))
    }

    @Test
    fun textPayloadRoundTripPreservesLanguageAndUtf8() {
        val encoded = NdefPayloadBuilder.encodeTextPayload("Привет, TagForge!", "ru")
        val (lang, text) = NdefParser.decodeTextPayload(encoded)
        assertEquals("ru", lang)
        assertEquals("Привет, TagForge!", text)
    }

    @Test
    fun manualVCardFieldsAdaptToLanguageAndOmitMiddleNameInEnglish() {
        val ruFields = defaultManualVCardFields(AppLanguage.RUSSIAN)
        val enFields = defaultManualVCardFields(AppLanguage.ENGLISH)

        assertTrue("Russian vCard defaults should include middle name", ruFields.any { it.type == ContactFieldType.MIDDLE_NAME })
        assertFalse("English vCard defaults should omit middle name", enFields.any { it.type == ContactFieldType.MIDDLE_NAME })
        assertEquals(ruFields.size - 1, enFields.size)
        assertEquals("First name", enFields.first { it.type == ContactFieldType.FIRST_NAME }.label)
        assertEquals("Last name", enFields.first { it.type == ContactFieldType.LAST_NAME }.label)
        assertEquals("Mobile phone", enFields.first { it.type == ContactFieldType.PHONE }.label)
    }

    @Test
    fun vCardEncodesWeChatIdAndQrUrl() {
        val idFields = listOf(
            ContactFieldItem("1", ContactFieldType.FIRST_NAME, "Artur", "Artur", selected = true),
            ContactFieldItem("2", ContactFieldType.SOCIAL, "WeChat", "artur_cn", SocialPlatform.WECHAT.name, selected = true)
        )
        val encodedId = VCardEncoder.encode(idFields)
        assertTrue(encodedId.contains("URL;TYPE=WeChat:weixin://dl/chat?artur_cn"))

        val qrFields = listOf(
            ContactFieldItem("1", ContactFieldType.FIRST_NAME, "Artur", "Artur", selected = true),
            ContactFieldItem("2", ContactFieldType.SOCIAL, "WeChat", "https://u.wechat.com/kExample123", SocialPlatform.WECHAT.name, selected = true)
        )
        val encodedQr = VCardEncoder.encode(qrFields)
        assertTrue(encodedQr.contains("URL;TYPE=WeChat:https://u.wechat.com/kExample123"))
    }

    @Test
    fun vCardEncodesWorkPhoneWithUnescapedDtmfExtensionPause() {
        val fields = listOf(
            ContactFieldItem("1", ContactFieldType.FIRST_NAME, "Имя", "Артур", selected = true),
            ContactFieldItem("2", ContactFieldType.PHONE, "Рабочий тел.", "+74951234567,1234", "WORK", selected = true),
            ContactFieldItem("3", ContactFieldType.PHONE, "Рабочий тел.", "+7 (495) 999-00-11 доб. 205", "WORK", selected = true),
            ContactFieldItem("4", ContactFieldType.PHONE, "Рабочий тел.", ",888", "WORK", selected = true)
        )

        val encoded = VCardEncoder.encode(fields)
        assertTrue("First of multiple phones should carry PREF and unescaped comma", encoded.contains("TEL;TYPE=WORK,PREF:+74951234567,1234"))
        assertFalse("Must not contain escaped comma in TEL", encoded.contains("\\,1234"))
        assertTrue("Imported 'доб.' text should normalize to compact DTMF comma", encoded.contains("TEL;TYPE=WORK:+74959990011,205"))
        assertFalse("Extension-only phone without main number must be omitted", encoded.contains(",888"))
    }

    @Test
    fun groupedInsertAndMoveUpWithinTypePreserveOrderAndUpdatePref() {
        val base = defaultManualVCardFields(AppLanguage.RUSSIAN).map { field ->
            when (field.id) {
                "m_first" -> field.copy(value = "Артур", selected = true)
                "m_tel" -> field.copy(value = "+79991112233", selected = true)
                else -> field
            }
        }
        val workPhone = ContactFieldItem(
            id = "work_1",
            type = ContactFieldType.PHONE,
            label = "Рабочий тел.",
            value = "+74951234567,105",
            vCardSubType = "WORK",
            selected = true
        )
        val withWork = ContactFieldOrdering.insertGrouped(base, workPhone)
        val mobileIdx = withWork.indexOfFirst { it.id == "m_tel" }
        val workIdx = withWork.indexOfFirst { it.id == "work_1" }
        val emailIdx = withWork.indexOfFirst { it.id == "m_email" }
        assertEquals("Work phone should be inserted directly after existing mobile phone", mobileIdx + 1, workIdx)
        assertTrue("Work phone should stay before email section", workIdx < emailIdx)

        // Promote work phone above mobile phone
        val promoted = ContactFieldOrdering.moveUpWithinType(withWork, "work_1")
        assertEquals(mobileIdx, promoted.indexOfFirst { it.id == "work_1" })
        assertEquals(mobileIdx + 1, promoted.indexOfFirst { it.id == "m_tel" })

        val encoded = VCardEncoder.encode(promoted)
        val workLine = "TEL;TYPE=WORK,PREF:+74951234567,105"
        val cellLine = "TEL;TYPE=CELL:+79991112233"
        assertTrue(encoded.contains(workLine))
        assertTrue(encoded.contains(cellLine))
        assertTrue("Promoted work phone must appear before mobile phone in vCard", encoded.indexOf(workLine) < encoded.indexOf(cellLine))
    }

    @Test
    fun restoreMissingDefaultManualFieldsPreservesTypedValuesAndOrder() {
        val defaults = defaultManualVCardFields(AppLanguage.RUSSIAN)
        val edited = defaults
            .map { field ->
                when (field.id) {
                    "m_first" -> field.copy(value = "Артур", selected = true)
                    "m_tel" -> field.copy(value = "+79991112233", selected = true)
                    else -> field
                }
            }
            .filterNot { it.id in setOf("m_last", "m_org", "m_email", "m_tg") }

        val restored = ContactFieldOrdering.restoreMissingDefaults(edited, defaults)
        assertEquals(defaults.size, restored.size)
        assertEquals(defaults.map { it.id }, restored.map { it.id })
        assertEquals("Артур", restored.first { it.id == "m_first" }.value)
        assertEquals("+79991112233", restored.first { it.id == "m_tel" }.value)

        // Restoring after deleting ALL fields brings back the full standard set
        val fromEmpty = ContactFieldOrdering.restoreMissingDefaults(emptyList(), defaults)
        assertEquals(defaults, fromEmpty)
    }
}
