package com.tagforge.app.core.automation

import com.tagforge.app.core.settings.AppLanguage
import com.tagforge.app.core.smarthome.YandexDeviceSummary
import com.tagforge.app.core.smarthome.YandexScenarioSummary

data class SuggestedAppOption(
    val packageName: String,
    val labelRu: String,
    val labelEn: String
) {
    fun localizedLabel(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) labelEn else labelRu
}

enum class ScenarioPresetKind {
    CAR_MODE,
    HOME_MODE,
    YANDEX_HOME,
    DESK_PC,
    NIGHT_SLEEP,
    LAUNDRY_TIMER
}

data class ScenarioPreset(
    val kind: ScenarioPresetKind,
    val titleRu: String,
    val titleEn: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val descriptionRu: String,
    val descriptionEn: String,
    val defaultSteps: List<ActionStep>,
    val suggestedApps: List<SuggestedAppOption> = emptyList()
) {
    fun localizedTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) titleEn else titleRu

    fun localizedSubtitle(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) subtitleEn else subtitleRu

    fun localizedDescription(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) descriptionEn else descriptionRu
}

/**
 * Curated ready-to-use non-root NFC automation presets & contextual app examples.
 * Automatically picks the first actually installed navigation/auto app when constructing the Car preset.
 */
object ScenarioPresetsCatalog {

    val carSuggestedApps: List<SuggestedAppOption> = listOf(
        SuggestedAppOption("ru.yandex.yandexnavi", "Яндекс Навигатор", "Yandex Navigator"),
        SuggestedAppOption("ru.dublgis.dgismobile", "2ГИС", "2GIS"),
        SuggestedAppOption("com.google.android.apps.maps", "Google Карты", "Google Maps"),
        SuggestedAppOption("com.google.android.projection.gearhead", "Android Auto", "Android Auto"),
        SuggestedAppOption("ru.yandex.music", "Яндекс Музыка", "Yandex Music"),
        SuggestedAppOption("com.spotify.music", "Spotify", "Spotify")
    )

    val homeSuggestedApps: List<SuggestedAppOption> = listOf(
        SuggestedAppOption("io.homeassistant.companion.android", "Home Assistant", "Home Assistant"),
        SuggestedAppOption("com.samsung.android.oneconnect", "SmartThings", "SmartThings"),
        SuggestedAppOption("com.xiaomi.smarthome", "Mi Home", "Mi Home"),
        SuggestedAppOption("ru.yandex.music", "Яндекс Музыка", "Yandex Music")
    )

    val generalSuggestedApps: List<SuggestedAppOption> = listOf(
        SuggestedAppOption("ru.yandex.yandexnavi", "Яндекс Навигатор", "Yandex Navigator"),
        SuggestedAppOption("ru.dublgis.dgismobile", "2ГИС", "2GIS"),
        SuggestedAppOption("com.google.android.apps.maps", "Google Карты", "Google Maps"),
        SuggestedAppOption("ru.yandex.music", "Яндекс Музыка", "Yandex Music"),
        SuggestedAppOption("com.spotify.music", "Spotify", "Spotify"),
        SuggestedAppOption("org.telegram.messenger", "Telegram", "Telegram"),
        SuggestedAppOption("io.homeassistant.companion.android", "Home Assistant", "Home Assistant")
    )

    fun buildPresets(
        installedPackages: Set<String>,
        lang: AppLanguage,
        yandexScenarios: List<YandexScenarioSummary> = emptyList(),
        yandexDevices: List<YandexDeviceSummary> = emptyList()
    ): List<ScenarioPreset> {
        val navCandidates = carSuggestedApps.take(4)
        val preferredNav = navCandidates.firstOrNull { it.packageName in installedPackages }
            ?: if (lang == AppLanguage.ENGLISH) {
                SuggestedAppOption("com.google.android.apps.maps", "Google Карты", "Google Maps")
            } else {
                SuggestedAppOption("ru.yandex.yandexnavi", "Яндекс Навигатор", "Yandex Navigator")
            }

        val yandexDefaultSteps: List<ActionStep> = buildList {
            val firstScenario = yandexScenarios.firstOrNull()
            val firstDevice = yandexDevices.firstOrNull()
            when {
                firstScenario != null -> add(
                    ActionStep.YandexScenarioRun(
                        scenarioId = firstScenario.id,
                        scenarioName = firstScenario.name
                    )
                )
                firstDevice != null -> add(
                    ActionStep.YandexDeviceControl(
                        deviceId = firstDevice.id,
                        deviceName = firstDevice.name,
                        command = YandexDeviceCommand.TOGGLE
                    )
                )
            }
        }

        return listOf(
            ScenarioPreset(
                kind = ScenarioPresetKind.CAR_MODE,
                titleRu = "В машине",
                titleEn = "Car Mode",
                subtitleRu = "Bluetooth · 85% · Навигатор",
                subtitleEn = "Bluetooth · 85% · Navigation",
                descriptionRu = "Проверить/включить Bluetooth, медиа 85% и открыть навигатор",
                descriptionEn = "Check/enable Bluetooth, media volume 85% & launch navigation",
                defaultSteps = listOf(
                    ActionStep.BluetoothToggle(enable = true),
                    ActionStep.SetMediaVolume(percent = 85),
                    ActionStep.LaunchApp(
                        packageName = preferredNav.packageName,
                        appLabel = preferredNav.localizedLabel(lang)
                    )
                ),
                suggestedApps = carSuggestedApps
            ),
            ScenarioPreset(
                kind = ScenarioPresetKind.HOME_MODE,
                titleRu = "Дом",
                titleEn = "Home Mode",
                subtitleRu = "BT выкл · Wi-Fi вкл · Звук",
                subtitleEn = "BT off · Wi-Fi on · Sound",
                descriptionRu = "Проверить/выключить Bluetooth, включить Wi-Fi и вернуть обычный звук",
                descriptionEn = "Check/disable Bluetooth, enable Wi-Fi & restore normal sound",
                defaultSteps = listOf(
                    ActionStep.BluetoothToggle(enable = false),
                    ActionStep.WifiToggle(enable = true),
                    ActionStep.SetRingerMode(RingerTarget.NORMAL)
                ),
                suggestedApps = homeSuggestedApps
            ),
            ScenarioPreset(
                kind = ScenarioPresetKind.YANDEX_HOME,
                titleRu = "Умные устройства",
                titleEn = "Smart Devices",
                subtitleRu = "Свет · Розетки · Техника",
                subtitleEn = "Lights · Outlets · Devices",
                descriptionRu = "Запуск ваших сценариев и управление умной техникой по NFC (свет, розетки, колонка, климат, пылесос)",
                descriptionEn = "Run your scenarios and control smart devices via NFC (lights, outlets, speaker, climate, vacuum)",
                defaultSteps = yandexDefaultSteps,
                suggestedApps = homeSuggestedApps
            ),
            ScenarioPreset(
                kind = ScenarioPresetKind.DESK_PC,
                titleRu = "Рабочий стол",
                titleEn = "Desk & PC",
                subtitleRu = "Wake-on-LAN · Вибрация",
                subtitleEn = "Wake-on-LAN · Vibrate",
                descriptionRu = "Разбудить ПК по сети и перевести телефон на вибрацию",
                descriptionEn = "Wake PC via Wake-on-LAN and switch ringer to vibrate",
                defaultSteps = listOf(
                    ActionStep.SetRingerMode(RingerTarget.VIBRATE),
                    ActionStep.SetMediaVolume(percent = 25)
                ),
                suggestedApps = generalSuggestedApps
            ),
            ScenarioPreset(
                kind = ScenarioPresetKind.NIGHT_SLEEP,
                titleRu = "Ночь / Сон",
                titleEn = "Night / Sleep",
                subtitleRu = "Вибрация · Медиа 0%",
                subtitleEn = "Vibrate · Media 0%",
                descriptionRu = "Тихий профиль на тумбочке и громкость медиа на 0%",
                descriptionEn = "Bedside vibrate mode and mute media volume to 0%",
                defaultSteps = listOf(
                    ActionStep.SetRingerMode(RingerTarget.VIBRATE),
                    ActionStep.SetMediaVolume(percent = 0)
                ),
                suggestedApps = generalSuggestedApps
            ),
            ScenarioPreset(
                kind = ScenarioPresetKind.LAUNDRY_TIMER,
                titleRu = "Таймер 45 мин",
                titleEn = "45 min Timer",
                subtitleRu = "Стирка / Кухня / Фокус",
                subtitleEn = "Laundry / Kitchen / Focus",
                descriptionRu = "Запуск системного таймера в одно касание метки",
                descriptionEn = "Starts system countdown timer on a single NFC tap",
                defaultSteps = listOf(
                    ActionStep.StartTimer(
                        minutes = 45,
                        label = if (lang == AppLanguage.ENGLISH) "Laundry" else "Стирка"
                    )
                ),
                suggestedApps = generalSuggestedApps
            )
        )
    }
}
