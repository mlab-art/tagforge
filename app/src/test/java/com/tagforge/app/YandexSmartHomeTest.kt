package com.tagforge.app

import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.ScenarioExecutionResult
import com.tagforge.app.core.automation.ScenarioHelpers
import com.tagforge.app.core.automation.ScenarioTagCodec
import com.tagforge.app.core.automation.StepExecutionResult
import com.tagforge.app.core.automation.YandexDeviceCommand
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.smarthome.NativeYandexAppMatch
import com.tagforge.app.core.smarthome.NativeYandexLoginResult
import com.tagforge.app.core.smarthome.YandexNativeAuthBridge
import com.tagforge.app.core.smarthome.YandexOAuthHelper
import com.tagforge.app.core.smarthome.YandexSmartHomeParser
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YandexSmartHomeTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun oauthHelperBuildsCallbackUrlAndExtractsTokensFromCallbacksAndPastedUrls() {
        val url = YandexOAuthHelper.buildAuthorizeUrl("abc12345")
        assertTrue(url.startsWith("https://oauth.yandex.ru/authorize?"))
        assertTrue(url.contains("client_id=abc12345"))
        assertTrue(url.contains("redirect_uri=tagforge%3A%2F%2Fyandex-oauth"))

        assertEquals(
            "y0_AgAAAABtestToken",
            YandexOAuthHelper.extractAccessTokenFromCallback(
                "tagforge://yandex-oauth#access_token=y0_AgAAAABtestToken&token_type=bearer&expires_in=31536000"
            )
        )
        assertEquals(
            "access_denied",
            YandexOAuthHelper.extractErrorFromCallback("tagforge://yandex-oauth#error=access_denied")
        )
        assertNull(YandexOAuthHelper.extractAccessTokenFromCallback("tagforge://yandex-oauth#error=access_denied"))

        // Smart paste handles raw tokens, Bearer prefix, and full verification URLs
        assertEquals("y0_cleanToken", YandexOAuthHelper.extractTokenFromUserPaste("  Bearer y0_cleanToken  "))
        assertEquals(
            "y0_fromUrl123",
            YandexOAuthHelper.extractTokenFromUserPaste(
                "https://oauth.yandex.ru/verification_code#access_token=y0_fromUrl123&expires_in=31536000"
            )
        )
    }

    @Test
    fun parsesYandexUserInfoDevicesRoomsAndScenarios() {
        val sampleResponse = """
            {
              "status": "ok",
              "rooms": [
                { "id": "room-1", "name": "Гостиная" },
                { "id": "room-2", "name": "Спальня" }
              ],
              "devices": [
                {
                  "id": "dev-socket-1",
                  "name": "Умная розетка",
                  "type": "devices.types.socket",
                  "room": "room-1",
                  "capabilities": [
                    { "type": "devices.capabilities.on_off", "state": { "instance": "on", "value": false } }
                  ]
                },
                {
                  "id": "dev-bulb-1",
                  "name": "Лампа у кровати",
                  "type": "devices.types.light",
                  "room": "room-2",
                  "capabilities": [
                    { "type": "devices.capabilities.on_off", "state": { "instance": "on", "value": true } },
                    { "type": "devices.capabilities.range", "parameters": { "instance": "brightness" }, "state": { "instance": "brightness", "value": 75 } }
                  ]
                },
                {
                  "id": "dev-speaker-1",
                  "name": "Яндекс Станция Лайт",
                  "type": "devices.types.smart_speaker.yandex.station.lite",
                  "room": "room-1",
                  "capabilities": []
                }
              ],
              "scenarios": [
                { "id": "scn-1", "name": "Я дома (свет + музыка)", "is_active": true },
                { "id": "scn-2", "name": "Отключённый сценарий", "is_active": false }
              ]
            }
        """.trimIndent()

        val snapshot = YandexSmartHomeParser.parseUserInfo(sampleResponse, nowEpochMs = 123456L)
        assertEquals(3, snapshot.devices.size)
        // Controllable lights sort first, then sockets, then speakers/other devices
        val bulb = snapshot.devices[0]
        assertEquals("dev-bulb-1", bulb.id)
        assertEquals("Спальня", bulb.roomName)
        assertTrue(bulb.isLight)
        assertTrue(bulb.isDirectControllable)
        assertTrue(bulb.supportsBrightness)
        assertEquals(true, bulb.isOn)
        assertEquals(75, bulb.brightness)

        val socket = snapshot.devices[1]
        assertEquals("dev-socket-1", socket.id)
        assertEquals("Гостиная", socket.roomName)
        assertTrue(socket.isDirectControllable)
        assertEquals(false, socket.isOn)

        val speaker = snapshot.devices[2]
        assertEquals("dev-speaker-1", speaker.id)
        assertEquals("Гостиная", speaker.roomName)
        assertTrue(speaker.isSpeaker)
        assertEquals(false, speaker.isDirectControllable)

        // Only active scenarios are included
        assertEquals(1, snapshot.scenarios.size)
        assertEquals("scn-1", snapshot.scenarios[0].id)
        assertEquals("Я дома (свет + музыка)", snapshot.scenarios[0].name)
    }

    @Test
    fun buildsOfficialDeviceActionsJsonAndRoundTripsThroughNdefTagCodecWithinNtag213() {
        val payload = YandexSmartHomeParser.buildDeviceActionPayload(
            deviceId = "d9c1f0a4-1111-2222-3333-444455556666",
            turnOn = true,
            brightnessPercent = 80
        )
        val obj = json.parseToJsonElement(payload).jsonObject
        val device = obj["devices"]!!.jsonArray[0].jsonObject
        assertEquals("d9c1f0a4-1111-2222-3333-444455556666", device["id"]!!.jsonPrimitive.content)
        val actions = device["actions"]!!.jsonArray
        assertEquals(2, actions.size)
        assertEquals(true, actions[0].jsonObject["state"]!!.jsonObject["value"]!!.jsonPrimitive.boolean)
        assertEquals(80, actions[1].jsonObject["state"]!!.jsonObject["value"]!!.jsonPrimitive.int)

        val steps: List<ActionStep> = listOf(
            ActionStep.YandexDeviceControl(
                deviceId = "d9c1f0a4-1111-2222-3333-444455556666",
                deviceName = "Лампа",
                command = YandexDeviceCommand.ON,
                brightnessPercent = 80
            ),
            ActionStep.YandexScenarioRun(
                scenarioId = "a1b2c3d4-9999-8888-7777-666655554444",
                scenarioName = "Свет и музыка"
            )
        )

        // JSON persistence round-trip
        assertEquals(steps, json.decodeFromString<List<ActionStep>>(json.encodeToString(steps)))

        // Compact NDEF ScenarioTag round-trip (only IDs, never OAuth tokens!)
        val encoded = ScenarioTagCodec.encode("Дом", steps)
        val decoded = ScenarioTagCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(
            listOf(
                ActionStep.YandexDeviceControl(
                    deviceId = "d9c1f0a4-1111-2222-3333-444455556666",
                    command = YandexDeviceCommand.ON,
                    brightnessPercent = 80
                ),
                ActionStep.YandexScenarioRun(
                    scenarioId = "a1b2c3d4-9999-8888-7777-666655554444"
                )
            ),
            decoded!!.actions
        )

        // Single Yandex Alice scenario or light toggle fits comfortably inside NTAG213 (137B)
        val singleScnEstimate = NdefPayloadBuilder.estimateBytes(
            NdefDraft.ScenarioTag("Свет", listOf(steps[1]))
        )
        assertTrue(
            "Expected Yandex scenario tag (${singleScnEstimate.totalTagBytes}B) to fit NTAG213",
            singleScnEstimate.fits(NtagTarget.NTAG213)
        )
    }

    @Test
    fun nativeAuthBridgeSelectsLatestVerifiedAppAndParsesResult() {
        val older = NativeYandexAppMatch(
            packageName = "ru.yandex.music",
            appLabel = "Яндекс Музыка",
            loginSdkVersion = 2,
            amVersion = 5.1f,
            amInternalVersion = 10
        )
        val newer = NativeYandexAppMatch(
            packageName = "ru.yandex.searchplugin",
            appLabel = "Яндекс",
            loginSdkVersion = 3,
            amVersion = 7.2f,
            amInternalVersion = 20
        )
        assertEquals(newer, YandexNativeAuthBridge.selectBestYandexApp(listOf(older, newer)))
        assertNull(YandexNativeAuthBridge.selectBestYandexApp(emptyList()))

        assertEquals(
            NativeYandexLoginResult.Success("y0_nativeToken"),
            YandexNativeAuthBridge.parseNativeResultFields(false, null, "  y0_nativeToken  ")
        )
        assertEquals(
            NativeYandexLoginResult.Cancelled,
            YandexNativeAuthBridge.parseNativeResultFields(false, null, "   ")
        )
        assertEquals(
            NativeYandexLoginResult.Failure("invalid_client; unknown package"),
            YandexNativeAuthBridge.parseNativeResultFields(true, arrayOf("invalid_client", "", "unknown package"), null)
        )
        assertEquals(
            "A94A8FE5CCB19BA61C4C0873D391E987982FBBD3",
            YandexNativeAuthBridge.sha1Hex("test".toByteArray())
        )
        assertEquals(
            "A9:4A:8F:E5:CC:B1:9B:A6:1C:4C:08:73:D3:91:E9:87:98:2F:BB:D3",
            YandexNativeAuthBridge.formatFingerprint("test".toByteArray(), "SHA-1")
        )
        assertEquals(
            "9F:86:D0:81:88:4C:7D:65:9A:2F:EA:A0:C5:5A:D0:15:A3:BF:4F:1B:2B:0B:82:2C:D1:5D:6C:15:B0:F0:0A:08",
            YandexNativeAuthBridge.formatFingerprint("test".toByteArray(), "SHA-256")
        )
        val tokenUrl = YandexOAuthHelper.buildTokenBrowserUrl("abc12345")
        assertTrue(tokenUrl.startsWith("https://oauth.yandex.ru/authorize?response_type=token&client_id=abc12345"))
        assertFalse(tokenUrl.contains("redirect_uri="))
    }

    @Test
    fun replaceStepAtUpdatesSpecificYandexStepWithoutAffectingSiblings() {
        val step0 = ActionStep.WifiToggle(enable = true)
        val step1 = ActionStep.YandexScenarioRun("scn-1", "Музыка")
        val step2 = ActionStep.YandexDeviceControl("dev-1", "Лампа", YandexDeviceCommand.ON, 80)
        val initial = listOf(step0, step1, step2)

        val replacedScenario = ActionStep.YandexScenarioRun("scn-2", "Вечер")
        val updated = ScenarioHelpers.replaceStepAt(initial, 1, replacedScenario)
        assertEquals(listOf(step0, replacedScenario, step2), updated)

        // Switching a Yandex scenario step inline to a device control step preserves order
        val switchedToDevice = ActionStep.YandexDeviceControl("dev-2", "Торшер", YandexDeviceCommand.TOGGLE)
        val switched = ScenarioHelpers.replaceStepAt(updated, 1, switchedToDevice)
        assertEquals(listOf(step0, switchedToDevice, step2), switched)

        // Out-of-bounds index safely returns original list unchanged
        assertEquals(initial, ScenarioHelpers.replaceStepAt(initial, 5, replacedScenario))
    }

    @Test
    fun silentToastFormatterReportsSuccessAndErrorsConcisely() {
        val okResult = ScenarioExecutionResult(
            scenarioId = 1L,
            scenarioName = "Музыка",
            stepResults = listOf(
                StepExecutionResult("Умные устройства · Сценарий", true, "Запущено: «Музыка»")
            )
        )
        assertEquals(
            "✓ Музыка: Запущено: «Музыка»",
            SilentScenarioToastFormatter.format(listOf(okResult), AppLanguage.RUSSIAN)
        )

        val errResult = ScenarioExecutionResult(
            scenarioId = 2L,
            scenarioName = "Свет",
            stepResults = listOf(
                StepExecutionResult("Умное устройство", false, "Сеть недоступна")
            )
        )
        assertEquals(
            "⚠ Свет: Сеть недоступна",
            SilentScenarioToastFormatter.format(listOf(errResult), AppLanguage.RUSSIAN)
        )
        assertEquals("", SilentScenarioToastFormatter.format(emptyList(), AppLanguage.ENGLISH))
    }
}
