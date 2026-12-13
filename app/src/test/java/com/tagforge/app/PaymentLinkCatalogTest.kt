package com.tagforge.app

import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.ndef.PaymentLinkCatalog
import com.tagforge.app.core.ndef.PaymentProvider
import com.tagforge.app.core.settings.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentLinkCatalogTest {

    @Test
    fun detectsPaymentProvidersAndDistinguishesBareTemplatesFromCompleteLinks() {
        val sbp = PaymentLinkCatalog.detect("https://qr.nspk.ru/AD1000670K89ABCD?type=01&bank=100000000004")
        assertNotNull(sbp)
        assertEquals(PaymentProvider.SBP, sbp!!.provider)
        assertTrue(sbp.isComplete)

        val bareSbp = PaymentLinkCatalog.detect(PaymentProvider.SBP.urlPrefix)
        assertNotNull(bareSbp)
        assertFalse("Bare SBP prefix must not report isComplete", bareSbp!!.isComplete)

        val tbank = PaymentLinkCatalog.detect("https://www.tinkoff.ru/rm/ivanov.ivan1/AbCdEf123")
        assertEquals(PaymentProvider.T_BANK, tbank?.provider)
        assertTrue(tbank!!.isComplete)

        val sberBare = PaymentLinkCatalog.detect(PaymentProvider.SBER.urlPrefix)
        assertEquals(PaymentProvider.SBER, sberBare?.provider)
        assertFalse(sberBare!!.isComplete)

        val sberFull = PaymentLinkCatalog.detect("https://www.sberbank.com/sms/pbpn?requisiteNumber=79991234567")
        assertEquals(PaymentProvider.SBER, sberFull?.provider)
        assertTrue(sberFull!!.isComplete)

        val netmonet = PaymentLinkCatalog.detect("https://netmonet.co/tip/123456")
        assertEquals(PaymentProvider.NETMONET, netmonet?.provider)
        assertTrue(netmonet!!.isComplete)

        val cloudTips = PaymentLinkCatalog.detect("https://pay.cloudtips.ru/p/abc123")
        assertEquals(PaymentProvider.CLOUDTIPS, cloudTips?.provider)
        assertTrue(cloudTips!!.isComplete)

        val ton = PaymentLinkCatalog.detect("ton://transfer/EQBvW8Z5huBkMJYdnfAEM5JqTNkuWX3diqYENkWsIL0XggGG")
        assertEquals(PaymentProvider.TON, ton?.provider)
        assertTrue(ton!!.isComplete)

        val paypal = PaymentLinkCatalog.detect("https://paypal.me/tagforge")
        assertEquals(PaymentProvider.PAYPAL, paypal?.provider)
        assertTrue(paypal!!.isComplete)

        assertNull(PaymentLinkCatalog.detect("https://example.com/blog"))
    }

    @Test
    fun parsesPaymentQrUrlsAndRejectsNonUrlPayloads() {
        val sbpUrl = "https://qr.nspk.ru/AD1000670K89ABCD?type=02&bank=100000000111&sum=50000&cur=RUB"
        assertEquals(sbpUrl, PaymentLinkCatalog.parseQrUrl("  $sbpUrl  "))
        assertEquals("ton://transfer/EQ123", PaymentLinkCatalog.parseQrUrl("ton://transfer/EQ123"))

        assertNull(PaymentLinkCatalog.parseQrUrl("WIFI:T:WPA;S:Home;P:12345678;;"))
        assertNull(PaymentLinkCatalog.parseQrUrl("BEGIN:VCARD\nFN:Artur\nEND:VCARD"))
        assertNull(PaymentLinkCatalog.parseQrUrl("MECARD:N:Artur;;"))

        val gost = "ST00012|Name=ООО Ромашка|PersonalAcc=40702810900000000001"
        assertTrue(PaymentLinkCatalog.isGostRequisitesQr(gost))
        assertNull(PaymentLinkCatalog.parseQrUrl(gost))

        // Typical SBP payment link fits easily inside NTAG213 (137B)
        val estimate = NdefPayloadBuilder.estimateBytes(NdefDraft.Uri(sbpUrl))
        assertTrue(
            "Expected SBP URI (${estimate.totalTagBytes}B) to fit NTAG213",
            estimate.fits(NtagTarget.NTAG213)
        )

        assertTrue(PaymentLinkCatalog.presetsForLanguage(AppLanguage.RUSSIAN).contains(PaymentProvider.SBP))
        assertTrue(PaymentLinkCatalog.presetsForLanguage(AppLanguage.ENGLISH).contains(PaymentProvider.PAYPAL))
    }
}
