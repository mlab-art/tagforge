package com.tagforge.app

import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.ScenarioHelpers
import com.tagforge.app.core.automation.ScenarioTagCodec
import com.tagforge.app.core.ndef.GeoUriFormat
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NdefQuickUriEncoder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.feature.writer.WriterTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickFormatsNdefTest {

    @Test
    fun telUriNormalizesAndCompressesWithPrefix0x05() {
        val uri = NdefQuickUriEncoder.buildTelUri("+7 (999) 123-45-67")
        assertEquals("tel:+79991234567", uri)
        assertEquals("+79991234567", NdefQuickUriEncoder.parseTelUri(uri!!))

        val payload = NdefPayloadBuilder.encodeUriPayload(uri)
        assertEquals(0x05.toByte(), payload[0]) // NFC Forum RTD_URI prefix for "tel:"

        val estimate = NdefPayloadBuilder.estimateBytes(NdefDraft.PhoneCall("+7 999 123-45-67"))
        assertTrue("Phone call NDEF should fit NTAG213", estimate.fits(NtagTarget.NTAG213))
        assertTrue(estimate.totalTagBytes in 15..30)

        assertNull(NdefQuickUriEncoder.buildTelUri("12"))
    }

    @Test
    fun smsUriRoundTripHandlesUtf8CyrillicAndSpacesWithPercent20() {
        val simple = NdefQuickUriEncoder.buildSmsUri("+7 999 111-22-33", "")
        assertEquals("sms:+79991112233", simple)

        val withBody = NdefQuickUriEncoder.buildSmsUri("+7 999 111-22-33", "Привет, я у входа!")
        assertNotNull(withBody)
        assertTrue("Spaces should use %20 (not +) for iOS/Android SMS compatibility", withBody!!.contains("%20"))
        assertTrue(withBody.startsWith("sms:+79991112233?body="))

        val parsed = NdefQuickUriEncoder.parseSmsUri(withBody)
        assertNotNull(parsed)
        assertEquals("+79991112233", parsed!!.phone)
        assertEquals("Привет, я у входа!", parsed.message)

        val estimate = NdefPayloadBuilder.estimateBytes(
            NdefDraft.SmsMessage(phoneNumber = "+7 999 111-22-33", message = "Я приехал")
        )
        assertTrue("Short SMS should fit NTAG213", estimate.fits(NtagTarget.NTAG213))
    }

    @Test
    fun geoUriBuildsStandardAndUniversalLinksAndParsesClipboardMapsUrls() {
        val geoPlain = NdefQuickUriEncoder.buildGeoUri("55,755826", "37,617300")
        assertEquals("geo:55.755826,37.6173", geoPlain)

        val geoLabeled = NdefQuickUriEncoder.buildGeoUri("55.7558", "37.6173", "Кремль", GeoUriFormat.GEO_STANDARD)
        assertNotNull(geoLabeled)
        val parsed = NdefQuickUriEncoder.parseGeoUri(geoLabeled!!)
        assertNotNull(parsed)
        assertEquals(55.7558, parsed!!.latitude, 0.0001)
        assertEquals(37.6173, parsed.longitude, 0.0001)
        assertEquals("Кремль", parsed.label)

        val webLink = NdefQuickUriEncoder.buildGeoUri("55.7558", "37.6173", "", GeoUriFormat.UNIVERSAL_MAPS_LINK)
        assertEquals("https://maps.google.com/?q=55.7558,37.6173", webLink)

        // Clipboard extraction across Yandex Maps (ll=lon,lat), 2GIS (m=lon,lat), Google Maps (@lat,lon), and plain text
        assertEquals("55.7558" to "37.6173", NdefQuickUriEncoder.extractCoordinatesFromText("55.7558, 37.6173"))
        assertEquals(
            "55.7558" to "37.6173",
            NdefQuickUriEncoder.extractCoordinatesFromText("https://yandex.ru/maps/?ll=37.617300%2C55.755800&z=16")
        )
        assertEquals(
            "55.7558" to "37.6173",
            NdefQuickUriEncoder.extractCoordinatesFromText("https://2gis.ru/moscow/geo/123?m=37.6173%2C55.7558%2F16")
        )
        assertEquals(
            "55.7558" to "37.6173",
            NdefQuickUriEncoder.extractCoordinatesFromText("https://www.google.com/maps/@55.7558,37.6173,15z")
        )

        // Out-of-range coordinates rejected
        assertNull(NdefQuickUriEncoder.buildGeoUri("99.0", "37.6"))
        assertNull(NdefQuickUriEncoder.buildGeoUri("55.7", "200.0"))

        val estimate = NdefPayloadBuilder.estimateBytes(
            NdefDraft.GeoLocation("55.755826", "37.617300", "Дом", GeoUriFormat.GEO_STANDARD)
        )
        assertTrue("Geo tag should fit NTAG213", estimate.fits(NtagTarget.NTAG213))

        // Optional AAR map app increases byte estimate and adapts web links for Yandex Maps
        val estimateWithAar = NdefPayloadBuilder.estimateBytes(
            NdefDraft.GeoLocation(
                latitude = "55.755826",
                longitude = "37.617300",
                label = "Дом",
                format = GeoUriFormat.GEO_STANDARD,
                appendAarPackage = NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE
            )
        )
        assertTrue("Geo + AAR should be larger than Geo alone", estimateWithAar.totalTagBytes > estimate.totalTagBytes)
        assertTrue("Geo + Yandex Maps AAR should still fit NTAG213", estimateWithAar.fits(NtagTarget.NTAG213))

        val yandexWebLink = NdefQuickUriEncoder.buildGeoUri(
            latitudeRaw = "55.7558",
            longitudeRaw = "37.6173",
            format = GeoUriFormat.UNIVERSAL_MAPS_LINK,
            preferredAppPackage = NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE
        )
        assertEquals("https://yandex.ru/maps/?pt=37.6173,55.7558&z=16", yandexWebLink)

        val parsedYandexWeb = NdefQuickUriEncoder.parseGeoOrMapUri(yandexWebLink!!)
        assertNotNull(parsedYandexWeb)
        assertEquals(55.7558, parsedYandexWeb!!.latitude, 0.0001)
        assertEquals(37.6173, parsedYandexWeb.longitude, 0.0001)
        assertNotNull(NdefQuickUriEncoder.parseGeoOrMapUri(webLink!!))
        assertNull(NdefQuickUriEncoder.parseGeoOrMapUri("https://example.com/?q=55.75,37.61"))

        val shareYandex = NdefQuickUriEncoder.buildShareableGeoText(
            latitudeRaw = "55.7558",
            longitudeRaw = "37.6173",
            label = "Офис",
            preferredAppPackage = NdefQuickUriEncoder.YANDEX_MAPS_PACKAGE
        )
        assertNotNull(shareYandex)
        assertTrue(shareYandex!!.contains("Офис"))
        assertTrue(shareYandex.contains("https://yandex.ru/maps/?pt=37.6173,55.7558&z=16"))
    }

    @Test
    fun writerTabOrderPreservesOriginalFiveAndAppendsQuickFormats() {
        assertEquals(
            listOf(
                WriterTab.WIFI,
                WriterTab.VCARD,
                WriterTab.URI,
                WriterTab.TEXT,
                WriterTab.AAR,
                WriterTab.SMS,
                WriterTab.PHONE,
                WriterTab.GEO
            ),
            WriterTab.entries
        )
    }

    @Test
    fun bluetoothScenarioStepSupportsPairedDeviceCodecAndSmartNdefDraft() {
        val pairedStep = ActionStep.BluetoothToggle(
            enable = true,
            deviceMac = "AA:BB:CC:DD:EE:FF",
            deviceName = "JBL Flip 6"
        )
        assertTrue(pairedStep.hasTargetDevice)
        assertEquals("BT → JBL Flip 6", ScenarioHelpers.summarizeActions(listOf(pairedStep), AppLanguage.RUSSIAN))

        // ScenarioTagCodec round-trip for paired Bluetooth device
        val encoded = ScenarioTagCodec.encode("Колонка", listOf(pairedStep, ActionStep.SetMediaVolume(80)))
        val decoded = ScenarioTagCodec.decode(encoded)
        assertNotNull(decoded)
        val decodedBt = decoded!!.actions.first() as ActionStep.BluetoothToggle
        assertTrue(decodedBt.enable)
        assertEquals("AA:BB:CC:DD:EE:FF", decodedBt.deviceMac)
        assertEquals("JBL Flip 6", decodedBt.deviceName)

        // Single paired BT step selects native Bluetooth OOB NDEF draft for 1-tap Android handover
        val singleDraft = NdefPayloadBuilder.draftForScenario("Колонка", listOf(pairedStep))
        assertTrue(singleDraft is NdefDraft.BluetoothPairing)

        // Multi-step scenario keeps ScenarioTag draft so all actions execute
        val multiDraft = NdefPayloadBuilder.draftForScenario(
            "Колонка",
            listOf(pairedStep, ActionStep.SetMediaVolume(80))
        )
        assertTrue(multiDraft is NdefDraft.ScenarioTag)

        // Switching back to toggle-off clears paired device fields
        val toggledOff = ScenarioHelpers.updateBluetoothToggle(listOf(pairedStep), enable = false)
        val offBt = toggledOff.single() as ActionStep.BluetoothToggle
        assertEquals(false, offBt.enable)
        assertEquals("", offBt.deviceMac)
        assertEquals("", offBt.deviceName)
    }
}
