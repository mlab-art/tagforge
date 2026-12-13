package com.tagforge.app

import com.tagforge.app.core.contacts.ContactFieldType
import com.tagforge.app.core.contacts.ParsedContactQr
import com.tagforge.app.core.contacts.SocialPlatform
import com.tagforge.app.core.contacts.VCardQrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardQrParserTest {

    @Test
    fun parsesVCard3WithStructuredNameAndSocialUrls() {
        val raw = """
            BEGIN:VCARD
            VERSION:3.0
            N:Ivanov;Artur;Sergeevich;;
            FN:Artur Ivanov
            ORG:TagForge Lab
            TITLE:Lead Dev
            TEL;TYPE=CELL:+79991112233
            EMAIL:artur@tagforge.app
            URL:https://t.me/artur_dev
            URL:https://tagforge.app
            END:VCARD
        """.trimIndent()

        val parsed = VCardQrParser.parse(raw) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertEquals("Artur Ivanov", parsed!!.displayName)
        assertTrue(parsed.fields.any { it.type == ContactFieldType.FIRST_NAME && it.value == "Artur" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.LAST_NAME && it.value == "Ivanov" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.MIDDLE_NAME && it.value == "Sergeevich" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.ORGANIZATION && it.value == "TagForge Lab" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.SOCIAL && it.vCardSubType == SocialPlatform.TELEGRAM.name && it.value == "artur_dev" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.WEBSITE && it.value == "https://tagforge.app" })
    }

    @Test
    fun decodesSamsungVCard21QuotedPrintableCyrillic() {
        // "Артур" in UTF-8 QP = =D0=90=D1=80=D1=82=D1=83=D1=80
        val raw = """
            BEGIN:VCARD
            VERSION:2.1
            N;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:;=D0=90=D1=80=D1=82=D1=83=D1=80;;;
            FN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D0=90=D1=80=D1=82=D1=83=D1=80
            TEL;CELL:+79990001122
            END:VCARD
        """.trimIndent()

        val parsed = VCardQrParser.parse(raw) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertEquals("Артур", parsed!!.displayName)
        assertTrue(parsed.fields.any { it.type == ContactFieldType.FIRST_NAME && it.value == "Артур" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.PHONE && it.value == "+79990001122" })
    }

    @Test
    fun parsesMeCardQrFormat() {
        val raw = "MECARD:N:Petrov,Alex;ORG:Acme;TEL:+79995554433;EMAIL:alex@acme.io;URL:https://vk.com/alexp;;"
        val parsed = VCardQrParser.parse(raw) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertTrue(parsed!!.fields.any { it.type == ContactFieldType.FIRST_NAME && it.value == "Alex" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.LAST_NAME && it.value == "Petrov" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.SOCIAL && it.vCardSubType == SocialPlatform.VK.name && it.value == "alexp" })
    }

    @Test
    fun parsesStandaloneSocialProfileAndTelQr() {
        val tg = VCardQrParser.parse("https://t.me/my_channel") as? ParsedContactQr.SingleField
        assertNotNull(tg)
        assertEquals(ContactFieldType.SOCIAL, tg!!.field.type)
        assertEquals(SocialPlatform.TELEGRAM.name, tg.field.vCardSubType)
        assertEquals("my_channel", tg.field.value)

        val tel = VCardQrParser.parse("tel:+79998887766") as? ParsedContactQr.SingleField
        assertNotNull(tel)
        assertEquals(ContactFieldType.PHONE, tel!!.field.type)
        assertEquals("+79998887766", tel.field.value)
    }

    @Test
    fun parsesSharedVcfWithBase64PhotoAndMultiVCardStopsAtFirst() {
        val raw = """
            BEGIN:VCARD
            VERSION:2.1
            N:Петров;Иван;;;
            FN:Иван Петров
            PHOTO;ENCODING=BASE64;JPEG:/9j/4AAQSkZJRg==
            TEL;PREF;WORK:+74951112233
            EMAIL;HOME:ivan@example.com
            END:VCARD
            BEGIN:VCARD
            VERSION:2.1
            FN:Второй Контакт
            TEL;CELL:+79990000000
            END:VCARD
        """.trimIndent()

        assertEquals(2, VCardQrParser.countVCards(raw))
        val parsed = VCardQrParser.parseSharedContact(raw) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertEquals("Иван Петров", parsed!!.displayName)
        assertTrue(parsed.fields.any { it.type == ContactFieldType.PHONE && it.vCardSubType == "WORK" && it.value == "+74951112233" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.EMAIL && it.value == "ivan@example.com" })
        assertTrue(parsed.fields.none { it.value == "+79990000000" })
    }

    @Test
    fun parsesSamsungOneUiSharedContactText() {
        val samsungText = """
            [Имя] Артур Иванов
            [Мобильный] +7 999 123-45-67
            [Рабочий] +7 495 111-22-33
            [Эл. почта] artur@tagforge.app
            [Компания] TagForge Lab
            [Веб-сайт] https://t.me/artur_nfc
        """.trimIndent()

        val parsed = VCardQrParser.parseSharedContact(samsungText) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertEquals("Артур Иванов", parsed!!.displayName)
        assertTrue(parsed.fields.any { it.type == ContactFieldType.FIRST_NAME && it.value == "Артур" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.LAST_NAME && it.value == "Иванов" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.PHONE && it.vCardSubType == "CELL" && it.value == "+7 999 123-45-67" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.PHONE && it.vCardSubType == "WORK" && it.value == "+7 495 111-22-33" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.EMAIL && it.value == "artur@tagforge.app" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.ORGANIZATION && it.value == "TagForge Lab" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.SOCIAL && it.vCardSubType == SocialPlatform.TELEGRAM.name && it.value == "artur_nfc" })
    }

    @Test
    fun parsesUnstructuredMultilineContactAndRejectsPlainNote() {
        val snippet = """
            Мария Соколова
            +7 (999) 777-88-99
            maria@mail.ru
        """.trimIndent()

        val parsed = VCardQrParser.parseSharedContact(snippet) as? ParsedContactQr.FullCard
        assertNotNull(parsed)
        assertEquals("Мария Соколова", parsed!!.displayName)
        assertTrue(parsed.fields.any { it.type == ContactFieldType.PHONE && it.value == "+7 (999) 777-88-99" })
        assertTrue(parsed.fields.any { it.type == ContactFieldType.EMAIL && it.value == "maria@mail.ru" })

        assertNull(VCardQrParser.parseSharedContact("Купить молоко и хлеб"))
    }

    @Test
    fun parsesWeChatQrUrlDeepLinkAndVCardExtension() {
        val qrLink = VCardQrParser.parse("https://u.wechat.com/kSampleQrToken") as? ParsedContactQr.SingleField
        assertNotNull(qrLink)
        assertEquals(ContactFieldType.SOCIAL, qrLink!!.field.type)
        assertEquals(SocialPlatform.WECHAT.name, qrLink.field.vCardSubType)
        assertEquals("https://u.wechat.com/kSampleQrToken", qrLink.field.value)

        val deepLink = VCardQrParser.parse("weixin://dl/chat?artur_cn") as? ParsedContactQr.SingleField
        assertNotNull(deepLink)
        assertEquals(SocialPlatform.WECHAT.name, deepLink!!.field.vCardSubType)
        assertEquals("artur_cn", deepLink.field.value)

        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Li Wei
            X-WECHAT:liwei_88
            END:VCARD
        """.trimIndent()
        val card = VCardQrParser.parse(vcard) as? ParsedContactQr.FullCard
        assertNotNull(card)
        assertTrue(card!!.fields.any { it.type == ContactFieldType.SOCIAL && it.vCardSubType == SocialPlatform.WECHAT.name && it.value == "liwei_88" })
    }

    @Test
    fun parsesWorkPhoneWithDtmfExtensionFromVCardAndSharedText() {
        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Ivan Office
            TEL;TYPE=WORK:+74951234567,1234
            END:VCARD
        """.trimIndent()
        val parsedCard = VCardQrParser.parse(vcard) as? ParsedContactQr.FullCard
        assertNotNull(parsedCard)
        assertTrue(
            parsedCard!!.fields.any {
                it.type == ContactFieldType.PHONE &&
                    it.vCardSubType == "WORK" &&
                    it.value == "+74951234567,1234"
            }
        )

        val shared = """
            [Имя] Елена Смирнова
            [Рабочий] +7 495 123-45-67,402
        """.trimIndent()
        val parsedShared = VCardQrParser.parseSharedContact(shared) as? ParsedContactQr.FullCard
        assertNotNull(parsedShared)
        assertTrue(
            parsedShared!!.fields.any {
                it.type == ContactFieldType.PHONE &&
                    it.vCardSubType == "WORK" &&
                    it.value == "+7 495 123-45-67,402"
            }
        )
    }
}
