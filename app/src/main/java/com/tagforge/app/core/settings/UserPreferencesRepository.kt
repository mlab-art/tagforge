package com.tagforge.app.core.settings

import android.content.Context
import com.tagforge.app.core.ndef.NtagTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val subtitleRu: String,
    val subtitleEn: String
) {
    RUSSIAN(
        code = "ru",
        nativeName = "Русский",
        subtitleRu = "Интерфейс на русском · визитка с отчеством",
        subtitleEn = "Russian UI · vCard includes middle name"
    ),
    ENGLISH(
        code = "en",
        nativeName = "English",
        subtitleRu = "Английский интерфейс · визитка без отчества",
        subtitleEn = "English UI · First & Last name format"
    );

    fun localizedSubtitle(lang: AppLanguage): String =
        if (lang == ENGLISH) subtitleEn else subtitleRu

    companion object {
        fun fromNameOrDefault(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: RUSSIAN
    }
}

enum class AppThemeMode(
    val displayName: String,
    val displayNameEn: String,
    val description: String,
    val descriptionEn: String,
    val badgeRu: String? = null,
    val badgeEn: String? = null
) {
    LIQUID_GLASS(
        displayName = "Северное стекло",
        displayNameEn = "Nordic Glass",
        description = "Спокойное ледяное стекло с GPU-размытием Haze (Android 12+)",
        descriptionEn = "Restrained Nordic frost glass with Haze GPU blur (Android 12+)",
        badgeRu = "Glass",
        badgeEn = "Glass"
    ),
    AMOLED_BLACK(
        displayName = "AMOLED Титан",
        displayNameEn = "AMOLED Titanium",
        description = "Чистый чёрный #000000, матовый графит и синий иконки — экономит батарею",
        descriptionEn = "Pure #000000 black, matte carbon & icon blue — saves OLED battery",
        badgeRu = "OLED",
        badgeEn = "OLED"
    ),
    INDUSTRIAL_LAB(
        displayName = "Индустриальный",
        displayNameEn = "Industrial Lab",
        description = "Матовый антрацит, микро-сетка, чёткая геометрия и сигнальный оранжевый",
        descriptionEn = "Matte anthracite, micro dot-matrix, crisp geometry & signal orange",
        badgeRu = "TE-1",
        badgeEn = "TE-1"
    ),
    CERAMIC_LIGHT(
        displayName = "Тёплая керамика",
        displayNameEn = "Warm Ceramic",
        description = "Уютный бежевый травертин, кремовые карточки и терракотовый акцент",
        descriptionEn = "Warm sand travertine, soft cream cards & terracotta accents",
        badgeRu = "Беж",
        badgeEn = "Sand"
    ),
    FOREST_ATELIER(
        displayName = "Изумруд и латунь",
        displayNameEn = "Atelier Forest",
        description = "Глубокий бархатный хвойный тон и акценты матовой латуни",
        descriptionEn = "Deep velvet racing green paired with brushed warm brass accents",
        badgeRu = "Хвоя",
        badgeEn = "Brass"
    );

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName

    fun localizedDescription(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) descriptionEn else description

    fun localizedBadge(lang: AppLanguage): String? =
        if (lang == AppLanguage.ENGLISH) badgeEn else badgeRu

    val isLight: Boolean
        get() = this == CERAMIC_LIGHT

    companion object {
        fun fromNameOrDefault(name: String?): AppThemeMode = when (name) {
            "DEEP_TWILIGHT" -> FOREST_ATELIER
            else -> entries.firstOrNull { it.name == name } ?: LIQUID_GLASS
        }
    }
}

enum class AppListFilter(
    val displayName: String,
    val displayNameEn: String
) {
    ALL("Все", "All"),
    USER("Пользовательские", "User"),
    SYSTEM("Системные", "System");

    fun localizedName(lang: AppLanguage): String =
        if (lang == AppLanguage.ENGLISH) displayNameEn else displayName

    companion object {
        fun fromNameOrDefault(name: String?): AppListFilter =
            entries.firstOrNull { it.name == name } ?: ALL
    }
}

data class UserPreferences(
    val language: AppLanguage = AppLanguage.RUSSIAN,
    val themeMode: AppThemeMode = AppThemeMode.LIQUID_GLASS,
    val appListFilter: AppListFilter = AppListFilter.ALL,
    val defaultNtagTarget: NtagTarget = NtagTarget.NTAG215,
    val verifyAfterWrite: Boolean = true,
    val wifiNearbyExpanded: Boolean = true,
    val hapticEnabled: Boolean = true,
    val silentBackgroundScenarios: Boolean = true,
    val scanHistoryEnabled: Boolean = false,
    val ntagPasswordEnabled: Boolean = false,
    val routinesBridgeEnabled: Boolean = false,
    val contactsDisconnected: Boolean = false
)

/**
 * Persists all user preferences, language, theme selection, and UI filters across app restarts.
 */
class UserPreferencesRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadInitial())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, language.name).apply()
        _preferences.update { it.copy(language = language) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _preferences.update { it.copy(themeMode = mode) }
    }

    fun setAppListFilter(filter: AppListFilter) {
        prefs.edit().putString(KEY_APP_FILTER, filter.name).apply()
        _preferences.update { it.copy(appListFilter = filter) }
    }

    fun setDefaultNtagTarget(target: NtagTarget) {
        prefs.edit().putString(KEY_NTAG_TARGET, target.name).apply()
        _preferences.update { it.copy(defaultNtagTarget = target) }
    }

    fun setVerifyAfterWrite(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VERIFY_AFTER_WRITE, enabled).apply()
        _preferences.update { it.copy(verifyAfterWrite = enabled) }
    }

    fun setWifiNearbyExpanded(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_NEARBY_EXPANDED, expanded).apply()
        _preferences.update { it.copy(wifiNearbyExpanded = expanded) }
    }

    fun setHapticEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
        _preferences.update { it.copy(hapticEnabled = enabled) }
    }

    fun setSilentBackgroundScenarios(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SILENT_BACKGROUND_SCENARIOS, enabled).apply()
        _preferences.update { it.copy(silentBackgroundScenarios = enabled) }
    }

    fun setScanHistoryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCAN_HISTORY_ENABLED, enabled).apply()
        _preferences.update { it.copy(scanHistoryEnabled = enabled) }
    }

    fun setNtagPasswordEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NTAG_PASSWORD_ENABLED, enabled).apply()
        _preferences.update { it.copy(ntagPasswordEnabled = enabled) }
    }

    fun setRoutinesBridgeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ROUTINES_BRIDGE_ENABLED, enabled).apply()
        _preferences.update { it.copy(routinesBridgeEnabled = enabled) }
    }

    fun setContactsDisconnected(disconnected: Boolean) {
        prefs.edit().putBoolean(KEY_CONTACTS_DISCONNECTED, disconnected).apply()
        _preferences.update { it.copy(contactsDisconnected = disconnected) }
    }

    private fun loadInitial(): UserPreferences {
        val targetName = prefs.getString(KEY_NTAG_TARGET, NtagTarget.NTAG215.name)
        val ntag = NtagTarget.entries.firstOrNull { it.name == targetName } ?: NtagTarget.NTAG215
        return UserPreferences(
            language = AppLanguage.fromNameOrDefault(prefs.getString(KEY_APP_LANGUAGE, null)),
            themeMode = AppThemeMode.fromNameOrDefault(prefs.getString(KEY_THEME_MODE, null)),
            appListFilter = AppListFilter.fromNameOrDefault(prefs.getString(KEY_APP_FILTER, null)),
            defaultNtagTarget = ntag,
            verifyAfterWrite = prefs.getBoolean(KEY_VERIFY_AFTER_WRITE, true),
            wifiNearbyExpanded = prefs.getBoolean(KEY_WIFI_NEARBY_EXPANDED, true),
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true),
            silentBackgroundScenarios = prefs.getBoolean(KEY_SILENT_BACKGROUND_SCENARIOS, true),
            scanHistoryEnabled = prefs.getBoolean(KEY_SCAN_HISTORY_ENABLED, false),
            ntagPasswordEnabled = prefs.getBoolean(KEY_NTAG_PASSWORD_ENABLED, false),
            routinesBridgeEnabled = prefs.getBoolean(KEY_ROUTINES_BRIDGE_ENABLED, false),
            contactsDisconnected = prefs.getBoolean(KEY_CONTACTS_DISCONNECTED, false)
        )
    }

    companion object {
        private const val PREFS_NAME = "tagforge_user_prefs"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_APP_FILTER = "app_list_filter"
        private const val KEY_NTAG_TARGET = "default_ntag_target"
        private const val KEY_VERIFY_AFTER_WRITE = "verify_after_write"
        private const val KEY_WIFI_NEARBY_EXPANDED = "wifi_nearby_expanded"
        private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        private const val KEY_SILENT_BACKGROUND_SCENARIOS = "silent_background_scenarios"
        private const val KEY_SCAN_HISTORY_ENABLED = "scan_history_enabled"
        private const val KEY_NTAG_PASSWORD_ENABLED = "ntag_password_enabled"
        private const val KEY_ROUTINES_BRIDGE_ENABLED = "routines_bridge_enabled"
        private const val KEY_CONTACTS_DISCONNECTED = "contacts_disconnected"
    }
}
