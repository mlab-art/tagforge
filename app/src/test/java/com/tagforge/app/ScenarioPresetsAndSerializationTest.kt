package com.tagforge.app

import com.tagforge.app.core.automation.ActionStep
import com.tagforge.app.core.automation.MediaControlCommand
import com.tagforge.app.core.automation.RingerTarget
import com.tagforge.app.core.automation.ScenarioHelpers
import com.tagforge.app.core.automation.ScenarioPresetKind
import com.tagforge.app.core.automation.ScenarioPresetsCatalog
import com.tagforge.app.core.automation.ScenarioTagCodec
import com.tagforge.app.core.ndef.NdefDraft
import com.tagforge.app.core.ndef.NdefPayloadBuilder
import com.tagforge.app.core.ndef.NtagTarget
import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.smarthome.YandexDeviceSummary
import com.tagforge.app.core.smarthome.YandexScenarioSummary
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioPresetsAndSerializationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun roundTripsAllNewActionStepsThroughJsonSerialization() {
        val steps: List<ActionStep> = listOf(
            ActionStep.BluetoothToggle(enable = true),
            ActionStep.BluetoothToggle(enable = false),
            ActionStep.WifiToggle(enable = true),
            ActionStep.SetMediaVolume(percent = 85),
            ActionStep.SetRingerMode(RingerTarget.NORMAL),
            ActionStep.SetRingerMode(RingerTarget.VIBRATE),
            ActionStep.SetRingerMode(RingerTarget.SILENT),
            ActionStep.StartTimer(minutes = 45, label = "Стирка"),
            ActionStep.LaunchApp(packageName = "ru.yandex.yandexnavi", appLabel = "Яндекс Навигатор")
        )

        val encoded = json.encodeToString(steps)
        val decoded = json.decodeFromString<List<ActionStep>>(encoded)
        assertEquals(steps, decoded)
    }

    @Test
    fun carAndHomePresetsContainExpectedStepsAndDetectInstalledNavigator() {
        val ruPresetsWith2Gis = ScenarioPresetsCatalog.buildPresets(
            installedPackages = setOf("ru.dublgis.dgismobile", "com.google.android.apps.maps"),
            lang = AppLanguage.RUSSIAN
        )
        val car = ruPresetsWith2Gis.first { it.kind == ScenarioPresetKind.CAR_MODE }
        assertEquals("В машине", car.localizedTitle(AppLanguage.RUSSIAN))
        assertTrue(car.defaultSteps.contains(ActionStep.BluetoothToggle(enable = true)))
        assertTrue(car.defaultSteps.contains(ActionStep.SetMediaVolume(percent = 85)))
        val navStep = car.defaultSteps.filterIsInstance<ActionStep.LaunchApp>().single()
        assertEquals("ru.dublgis.dgismobile", navStep.packageName)

        val home = ruPresetsWith2Gis.first { it.kind == ScenarioPresetKind.HOME_MODE }
        assertEquals("Дом", home.localizedTitle(AppLanguage.RUSSIAN))
        assertTrue(home.defaultSteps.contains(ActionStep.BluetoothToggle(enable = false)))
        assertTrue(home.defaultSteps.contains(ActionStep.WifiToggle(enable = true)))
        assertTrue(home.defaultSteps.contains(ActionStep.SetRingerMode(RingerTarget.NORMAL)))

        val ruDefault = ScenarioPresetsCatalog.buildPresets(emptySet(), AppLanguage.RUSSIAN)
            .first { it.kind == ScenarioPresetKind.CAR_MODE }
        val ruNav = ruDefault.defaultSteps.filterIsInstance<ActionStep.LaunchApp>().single()
        assertEquals("ru.yandex.yandexnavi", ruNav.packageName)
        assertTrue(ruDefault.suggestedApps.any { it.packageName == "ru.yandex.yandexnavi" })
        assertTrue(ruDefault.suggestedApps.any { it.packageName == "ru.yandex.music" })

        val enDefault = ScenarioPresetsCatalog.buildPresets(emptySet(), AppLanguage.ENGLISH)
            .first { it.kind == ScenarioPresetKind.CAR_MODE }
        val enNav = enDefault.defaultSteps.filterIsInstance<ActionStep.LaunchApp>().single()
        assertEquals("com.google.android.apps.maps", enNav.packageName)

        // Yandex Home preset appears in catalog and auto-populates synced Alice scenario / smart bulb
        val withYandex = ScenarioPresetsCatalog.buildPresets(
            installedPackages = emptySet(),
            lang = AppLanguage.RUSSIAN,
            yandexScenarios = listOf(YandexScenarioSummary("scn-1", "Свет и музыка")),
            yandexDevices = listOf(YandexDeviceSummary("dev-1", "Лампа", "devices.types.light"))
        )
        val yandexPreset = withYandex.first { it.kind == ScenarioPresetKind.YANDEX_HOME }
        assertEquals("Умные устройства", yandexPreset.localizedTitle(AppLanguage.RUSSIAN))
        assertEquals(
            listOf(ActionStep.YandexScenarioRun("scn-1", "Свет и музыка")),
            yandexPreset.defaultSteps
        )
    }

    @Test
    fun scenarioTagCodecRoundTripsCarModeAndFitsNtag213() {
        val steps = listOf(
            ActionStep.BluetoothToggle(enable = true),
            ActionStep.SetMediaVolume(percent = 85),
            ActionStep.LaunchApp(packageName = "ru.yandex.yandexnavi", appLabel = "Яндекс Навигатор"),
            ActionStep.LaunchApp(packageName = "ru.yandex.music", appLabel = "Яндекс Музыка")
        )

        val encoded = ScenarioTagCodec.encode("В машине", steps)
        val decoded = ScenarioTagCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("В машине", decoded!!.name)
        assertEquals(
            listOf(
                ActionStep.BluetoothToggle(enable = true),
                ActionStep.SetMediaVolume(percent = 85),
                ActionStep.LaunchApp(packageName = "ru.yandex.yandexnavi"),
                ActionStep.LaunchApp(packageName = "ru.yandex.music")
            ),
            decoded.actions
        )

        val estimate = NdefPayloadBuilder.estimateBytes(NdefDraft.ScenarioTag("В машине", steps))
        assertTrue(
            "Expected Car Mode scenario (${estimate.totalTagBytes}B) to fit NTAG213 (${NtagTarget.NTAG213.usableNdefBytes}B)",
            estimate.fits(NtagTarget.NTAG213)
        )
    }

    @Test
    fun scenarioTagCodecRoundTripsAllStepTypesAndEscaping() {
        val steps = listOf(
            ActionStep.BluetoothToggle(enable = false),
            ActionStep.WifiToggle(enable = true),
            ActionStep.SetMediaVolume(percent = 30),
            ActionStep.SetRingerMode(RingerTarget.NORMAL),
            ActionStep.SetRingerMode(RingerTarget.VIBRATE),
            ActionStep.SetRingerMode(RingerTarget.SILENT),
            ActionStep.StartTimer(minutes = 45, label = "Стирка | 40\\C"),
            ActionStep.OpenUrl("https://tagforge.dev/demo?a=1&b=2"),
            ActionStep.CopyText("Line 1\nLine 2 | ok"),
            ActionStep.WakeOnLan("AA:BB:CC:DD:EE:FF", "192.168.1.255", 9),
            ActionStep.HomeAssistantWebhook("http://homeassistant.local:8123", "car_arrived"),
            ActionStep.HomeAssistantServiceCall(
                baseUrl = "http://homeassistant.local:8123",
                domain = "light",
                service = "turn_on",
                entityId = "light.hallway"
            )
        )

        val encoded = ScenarioTagCodec.encode("Дом | Вечер", steps)
        val decoded = ScenarioTagCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals("Дом | Вечер", decoded!!.name)
        assertEquals(steps, decoded.actions)
    }

    @Test
    fun scenarioHelpersSupportMultiUidAutoSummaryAndUniqueNames() {
        val parsed = ScenarioHelpers.parseTriggerUids("04:a1:b2:c3, 04A1B2C3; 04-11-22-33\n04 44 55 66")
        assertEquals(listOf("04:A1:B2:C3", "04:11:22:33", "04:44:55:66"), parsed)
        assertEquals(
            "04:A1:B2:C3, 04:11:22:33",
            ScenarioHelpers.formatTriggerUids(listOf("04a1b2c3", "04:A1:B2:C3", "04112233"))
        )

        val summaryRu = ScenarioHelpers.summarizeActions(
            listOf(
                ActionStep.BluetoothToggle(true),
                ActionStep.SetMediaVolume(85),
                ActionStep.LaunchApp("ru.yandex.yandexnavi", "Навигатор")
            ),
            AppLanguage.RUSSIAN
        )
        assertEquals("BT вкл · 85% · Навигатор", summaryRu)

        val summaryEn = ScenarioHelpers.summarizeActions(
            listOf(
                ActionStep.BluetoothToggle(false),
                ActionStep.WifiToggle(true),
                ActionStep.SetRingerMode(RingerTarget.NORMAL)
            ),
            AppLanguage.ENGLISH
        )
        assertEquals("BT off · Wi-Fi on · Normal sound", summaryEn)

        assertEquals("В машине", ScenarioHelpers.uniqueScenarioName("В машине", listOf("Дом")))
        assertEquals("В машине (2)", ScenarioHelpers.uniqueScenarioName("В машине", listOf("в машине", "Дом")))
        assertEquals(
            "В машине (3)",
            ScenarioHelpers.uniqueScenarioName("В машине", listOf("В машине", "В машине (2)"))
        )
    }

    @Test
    fun stepReorderForegroundIndexAndMediaPlaybackCodecWorkTogether() {
        val initial = listOf<ActionStep>(
            ActionStep.BluetoothToggle(enable = true),
            ActionStep.SetMediaVolume(percent = 85),
            ActionStep.LaunchApp(packageName = "ru.yandex.yandexnavi", appLabel = "Яндекс Навигатор"),
            ActionStep.LaunchApp(packageName = "ru.yandex.music", appLabel = "Яндекс Музыка"),
            ActionStep.MediaPlayback(MediaControlCommand.PLAY)
        )

        // Initially Music is last launch step -> index 3 stays on foreground screen
        assertEquals(3, ScenarioHelpers.foregroundAppStepIndex(initial))

        // Move Navigator below Music so Navigator stays on foreground screen (index 3)
        val reordered = ScenarioHelpers.moveStep(initial, fromIndex = 2, toIndex = 3)
        assertEquals(
            "ru.yandex.music",
            (reordered[2] as ActionStep.LaunchApp).packageName
        )
        assertEquals(
            "ru.yandex.yandexnavi",
            (reordered[3] as ActionStep.LaunchApp).packageName
        )
        assertEquals(3, ScenarioHelpers.foregroundAppStepIndex(reordered))

        // Single-app scenario returns null (no background/foreground ambiguity badge needed)
        assertEquals(
            null,
            ScenarioHelpers.foregroundAppStepIndex(
                listOf(
                    ActionStep.BluetoothToggle(true),
                    ActionStep.LaunchApp("ru.yandex.yandexnavi"),
                    ActionStep.MediaPlayback(MediaControlCommand.PLAY)
                )
            )
        )

        // Play-only MediaPlayback round-trips through JSON & compact NDEF codec
        val mediaSteps: List<ActionStep> = listOf(ActionStep.MediaPlayback(MediaControlCommand.PLAY))
        assertEquals(mediaSteps, json.decodeFromString<List<ActionStep>>(json.encodeToString(mediaSteps)))
        val decodedMedia = ScenarioTagCodec.decode(ScenarioTagCodec.encode("Media", mediaSteps))
        assertNotNull(decodedMedia)
        assertEquals(mediaSteps, decodedMedia!!.actions)
        assertEquals(listOf(MediaControlCommand.PLAY), MediaControlCommand.entries)

        // Car Mode + Music + Navigator + Play STILL fits inside NTAG213 (137B)
        val estimate = NdefPayloadBuilder.estimateBytes(NdefDraft.ScenarioTag("В машине", reordered))
        assertTrue(
            "Expected Car Mode + Play (${estimate.totalTagBytes}B) to fit NTAG213 (${NtagTarget.NTAG213.usableNdefBytes}B)",
            estimate.fits(NtagTarget.NTAG213)
        )
    }

    @Test
    fun singletonStepsReplaceInPlaceInsteadOfDuplicating() {
        val start: List<ActionStep> = listOf(
            ActionStep.BluetoothToggle(true),
            ActionStep.SetMediaVolume(85),
            ActionStep.LaunchApp("ru.yandex.yandexnavi")
        )

        // Adding another Media Volume replaces index 1 in place — never creates two volumes
        val updatedVol = ScenarioHelpers.addOrReplaceStep(start, ActionStep.SetMediaVolume(60))
        assertEquals(3, updatedVol.size)
        assertEquals(ActionStep.SetMediaVolume(60), updatedVol[1])
        assertEquals(1, updatedVol.count { it is ActionStep.SetMediaVolume })

        // Adding a second distinct LaunchApp appends normally
        val withMusic = ScenarioHelpers.addOrReplaceStep(updatedVol, ActionStep.LaunchApp("ru.yandex.music"))
        assertEquals(4, withMusic.size)

        // Adding MediaPlayback twice keeps only one Play step
        val withPlay1 = ScenarioHelpers.addOrReplaceStep(withMusic, ActionStep.MediaPlayback())
        val withPlay2 = ScenarioHelpers.addOrReplaceStep(withPlay1, ActionStep.MediaPlayback())
        assertEquals(5, withPlay2.size)
        assertEquals(1, withPlay2.count { it is ActionStep.MediaPlayback })

        // Legacy duplicate volumes are collapsed keeping the latest value at the first volume slot
        val legacy = listOf<ActionStep>(
            ActionStep.BluetoothToggle(true),
            ActionStep.SetMediaVolume(40),
            ActionStep.LaunchApp("ru.yandex.yandexnavi"),
            ActionStep.SetMediaVolume(90)
        )
        val cleaned = ScenarioHelpers.deduplicateSteps(legacy)
        assertEquals(
            listOf(
                ActionStep.BluetoothToggle(true),
                ActionStep.SetMediaVolume(90),
                ActionStep.LaunchApp("ru.yandex.yandexnavi")
            ),
            cleaned
        )

        // Inline volume slider helper clamps and updates cleanly
        val slid = ScenarioHelpers.updateMediaVolume(cleaned, 120)
        assertEquals(ActionStep.SetMediaVolume(100), slid[1])

        // Inline ringer, Wi-Fi, and Bluetooth helpers update steps in place without duplicating
        val withRinger = ScenarioHelpers.addOrReplaceStep(slid, ActionStep.SetRingerMode(RingerTarget.NORMAL))
        val switchedToSilent = ScenarioHelpers.updateRingerMode(withRinger, RingerTarget.SILENT)
        assertEquals(ActionStep.SetRingerMode(RingerTarget.SILENT), switchedToSilent.last())
        assertEquals(1, switchedToSilent.count { it is ActionStep.SetRingerMode })

        val withWifi = ScenarioHelpers.addOrReplaceStep(switchedToSilent, ActionStep.WifiToggle(true))
        val wifiOff = ScenarioHelpers.updateWifiToggle(withWifi, false)
        assertEquals(ActionStep.WifiToggle(false), wifiOff.last())

        val btOff = ScenarioHelpers.updateBluetoothToggle(wifiOff, false)
        assertEquals(ActionStep.BluetoothToggle(false), btOff.first())

        // StartTimer is also a singleton and updates live in place without duplicating
        val withTimer = ScenarioHelpers.addOrReplaceStep(btOff, ActionStep.StartTimer(45, "Стирка"))
        val replacedTimer = ScenarioHelpers.addOrReplaceStep(withTimer, ActionStep.StartTimer(15, "Чай"))
        assertEquals(1, replacedTimer.count { it is ActionStep.StartTimer })
        assertEquals(ActionStep.StartTimer(15, "Чай"), replacedTimer.last())
        val updatedTimer = ScenarioHelpers.updateTimer(replacedTimer, 2000, "  Духовка  ")
        assertEquals(ActionStep.StartTimer(1440, "Духовка"), updatedTimer.last())
    }
}
