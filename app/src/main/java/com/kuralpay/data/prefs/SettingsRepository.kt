package com.kuralpay.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.kuralpay.domain.Settings
import com.kuralpay.domain.SourceApp
import com.kuralpay.domain.VoiceLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for user preferences, backed by Preferences DataStore.
 *
 * Read-heavy consumers (the notification listener, the announcer) collect [settings];
 * the Settings screen writes through the typed setters below.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val settings: Flow<Settings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }

    suspend fun setOnboardingCompleted(value: Boolean) = edit { it[Keys.ONBOARDING_COMPLETED] = value }
    suspend fun setAnnouncementsEnabled(value: Boolean) = edit { it[Keys.ANNOUNCEMENTS_ENABLED] = value }
    suspend fun setLanguage(value: VoiceLanguage) = edit { it[Keys.LANGUAGE] = value.name }
    suspend fun setSpeechRate(value: Float) = edit { it[Keys.SPEECH_RATE] = value }
    suspend fun setPitch(value: Float) = edit { it[Keys.PITCH] = value }
    suspend fun setVolumeBoostPercent(value: Int) = edit { it[Keys.VOLUME_BOOST] = value.coerceIn(0, 100) }
    suspend fun setRepeatCount(value: Int) = edit { it[Keys.REPEAT_COUNT] = value.coerceIn(1, 2) }
    suspend fun setSayAppName(value: Boolean) = edit { it[Keys.SAY_APP_NAME] = value }
    suspend fun setPauseMedia(value: Boolean) = edit { it[Keys.PAUSE_MEDIA] = value }
    suspend fun setWakeBluetoothSpeaker(value: Boolean) = edit { it[Keys.WAKE_BLUETOOTH] = value }
    suspend fun setMinimumAmount(value: Int) = edit { it[Keys.MINIMUM_AMOUNT] = value.coerceAtLeast(0) }
    suspend fun setQuietHours(enabled: Boolean, startMinutes: Int, endMinutes: Int) = edit {
        it[Keys.QUIET_ENABLED] = enabled
        it[Keys.QUIET_START] = startMinutes
        it[Keys.QUIET_END] = endMinutes
    }
    suspend fun setAllowedPackages(value: Set<String>) = edit {
        it[Keys.ALLOWED_PACKAGES] = value
        it[Keys.SEEN_DEFAULT_PACKAGES] = SourceApp.defaultAllowlist
    }
    suspend fun setSmsBackupEnabled(value: Boolean) = edit { it[Keys.SMS_BACKUP] = value }
    suspend fun setStatusNotificationEnabled(value: Boolean) = edit { it[Keys.STATUS_NOTIFICATION] = value }

    private suspend fun edit(block: suspend (MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private fun Preferences.toSettings(): Settings {
        val defaults = Settings()
        return Settings(
            onboardingCompleted = this[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
            announcementsEnabled = this[Keys.ANNOUNCEMENTS_ENABLED] ?: defaults.announcementsEnabled,
            language = this[Keys.LANGUAGE]
                ?.let { name -> VoiceLanguage.entries.firstOrNull { it.name == name } }
                ?: defaults.language,
            speechRate = this[Keys.SPEECH_RATE] ?: defaults.speechRate,
            pitch = this[Keys.PITCH] ?: defaults.pitch,
            volumeBoostPercent = this[Keys.VOLUME_BOOST] ?: defaults.volumeBoostPercent,
            repeatCount = this[Keys.REPEAT_COUNT] ?: defaults.repeatCount,
            sayAppName = this[Keys.SAY_APP_NAME] ?: defaults.sayAppName,
            pauseMediaDuringAnnouncement = this[Keys.PAUSE_MEDIA] ?: defaults.pauseMediaDuringAnnouncement,
            wakeBluetoothSpeaker = this[Keys.WAKE_BLUETOOTH] ?: defaults.wakeBluetoothSpeaker,
            minimumAmount = this[Keys.MINIMUM_AMOUNT] ?: defaults.minimumAmount,
            quietHoursEnabled = this[Keys.QUIET_ENABLED] ?: defaults.quietHoursEnabled,
            quietStartMinutes = this[Keys.QUIET_START] ?: defaults.quietStartMinutes,
            quietEndMinutes = this[Keys.QUIET_END] ?: defaults.quietEndMinutes,
            allowedPackages = SourceApp.resolveAllowlist(
                saved = this[Keys.ALLOWED_PACKAGES],
                seenDefaults = this[Keys.SEEN_DEFAULT_PACKAGES],
            ),
            smsBackupEnabled = this[Keys.SMS_BACKUP] ?: defaults.smsBackupEnabled,
            statusNotificationEnabled = this[Keys.STATUS_NOTIFICATION] ?: defaults.statusNotificationEnabled,
            // Raw-sample recording had no switch outside the removed Debug screen, so it is
            // always off in the app, even if an earlier test build saved it as on.
            logOnlyMode = false,
        )
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ANNOUNCEMENTS_ENABLED = booleanPreferencesKey("announcements_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val PITCH = floatPreferencesKey("pitch")
        val VOLUME_BOOST = intPreferencesKey("volume_boost_percent")
        val REPEAT_COUNT = intPreferencesKey("repeat_count")
        val SAY_APP_NAME = booleanPreferencesKey("say_app_name")
        val PAUSE_MEDIA = booleanPreferencesKey("pause_media_during_announcement")
        val WAKE_BLUETOOTH = booleanPreferencesKey("wake_bluetooth_speaker")
        val MINIMUM_AMOUNT = intPreferencesKey("minimum_amount")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START = intPreferencesKey("quiet_start_minutes")
        val QUIET_END = intPreferencesKey("quiet_end_minutes")
        val ALLOWED_PACKAGES = stringSetPreferencesKey("allowed_packages")
        val SEEN_DEFAULT_PACKAGES = stringSetPreferencesKey("seen_default_packages")
        val SMS_BACKUP = booleanPreferencesKey("sms_backup_enabled")
        val STATUS_NOTIFICATION = booleanPreferencesKey("status_notification_enabled")
    }
}
