package com.cardpulse.app.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cardpulse_prefs")

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Serializable
data class UserPreferences(
    val useDynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledPureBlack: Boolean = false,
    val requireAppBiometricLock: Boolean = false,
    val enableScreenshotProtection: Boolean = true,
    val maskIdentifiersInList: Boolean = true,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 30,
    val warningDays: Int = 30,
    val urgentDays: Int = 7,
    val batchWindowDays: Int = 45,
    val calendarSyncEnabled: Boolean = false,
    val maskCalendarTitles: Boolean = true,
    val notificationSniffEnabled: Boolean = false,
    val exchangeRatesToCny: Map<String, Double> = DEFAULT_RATES
) {
    companion object {
        val DEFAULT_RATES = mapOf(
            "CNY" to 1.0,
            "HKD" to 0.93,
            "USD" to 7.25,
            "GBP" to 9.20,
            "SGD" to 5.40,
            "NZD" to 4.30,
            "EUR" to 7.70,
            "THB" to 0.21
        )
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val ratesJson = prefs[KEY_EXCHANGE_RATES]
        val parsedRates = if (ratesJson != null) {
            runCatching { json.decodeFromString<Map<String, Double>>(ratesJson) }
                .getOrDefault(UserPreferences.DEFAULT_RATES)
        } else {
            UserPreferences.DEFAULT_RATES
        }
        UserPreferences(
            useDynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: true,
            themeMode = runCatching { ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: "SYSTEM") }
                .getOrDefault(ThemeMode.SYSTEM),
            amoledPureBlack = prefs[KEY_AMOLED_BLACK] ?: false,
            requireAppBiometricLock = prefs[KEY_APP_BIOMETRIC_LOCK] ?: false,
            enableScreenshotProtection = prefs[KEY_SCREENSHOT_PROTECTION] ?: true,
            maskIdentifiersInList = prefs[KEY_MASK_IDENTIFIERS] ?: true,
            reminderHour = prefs[KEY_REMINDER_HOUR] ?: 20,
            reminderMinute = prefs[KEY_REMINDER_MINUTE] ?: 30,
            warningDays = prefs[KEY_WARNING_DAYS] ?: 30,
            urgentDays = prefs[KEY_URGENT_DAYS] ?: 7,
            batchWindowDays = prefs[KEY_BATCH_WINDOW] ?: 45,
            calendarSyncEnabled = prefs[KEY_CALENDAR_SYNC] ?: false,
            maskCalendarTitles = prefs[KEY_MASK_CALENDAR_TITLES] ?: true,
            notificationSniffEnabled = prefs[KEY_SNIFF_ENABLED] ?: false,
            exchangeRatesToCny = parsedRates
        )
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun updateAmoledPureBlack(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AMOLED_BLACK] = enabled }
    }

    suspend fun updateAppBiometricLock(enabled: Boolean) {
        context.dataStore.edit { it[KEY_APP_BIOMETRIC_LOCK] = enabled }
    }

    suspend fun updateScreenshotProtection(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SCREENSHOT_PROTECTION] = enabled }
    }

    suspend fun updateMaskIdentifiers(enabled: Boolean) {
        context.dataStore.edit { it[KEY_MASK_IDENTIFIERS] = enabled }
    }

    suspend fun updateReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[KEY_REMINDER_HOUR] = hour
            it[KEY_REMINDER_MINUTE] = minute
        }
    }

    suspend fun updateCalendarSync(enabled: Boolean, maskTitles: Boolean = true) {
        context.dataStore.edit {
            it[KEY_CALENDAR_SYNC] = enabled
            it[KEY_MASK_CALENDAR_TITLES] = maskTitles
        }
    }

    suspend fun updateMaskCalendarTitles(masked: Boolean) {
        context.dataStore.edit { it[KEY_MASK_CALENDAR_TITLES] = masked }
    }

    suspend fun updateNotificationSniff(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SNIFF_ENABLED] = enabled }
    }

    suspend fun updateExchangeRates(rates: Map<String, Double>) {
        context.dataStore.edit { it[KEY_EXCHANGE_RATES] = json.encodeToString(rates) }
    }

    companion object {
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_AMOLED_BLACK = booleanPreferencesKey("amoled_pure_black")
        private val KEY_APP_BIOMETRIC_LOCK = booleanPreferencesKey("app_biometric_lock")
        private val KEY_SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        private val KEY_MASK_IDENTIFIERS = booleanPreferencesKey("mask_identifiers")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        private val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        private val KEY_WARNING_DAYS = intPreferencesKey("warning_days")
        private val KEY_URGENT_DAYS = intPreferencesKey("urgent_days")
        private val KEY_BATCH_WINDOW = intPreferencesKey("batch_window_days")
        private val KEY_CALENDAR_SYNC = booleanPreferencesKey("calendar_sync_enabled")
        private val KEY_MASK_CALENDAR_TITLES = booleanPreferencesKey("mask_calendar_titles")
        private val KEY_SNIFF_ENABLED = booleanPreferencesKey("notification_sniff_enabled")
        private val KEY_EXCHANGE_RATES = stringPreferencesKey("exchange_rates_json")
    }
}
