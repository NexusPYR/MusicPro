package com.nexuspyr.musicpro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.musicProDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "music_pro_settings",
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = intPreferencesKey("theme_mode")
        val PAUSE_ON_UNPLUG = booleanPreferencesKey("pause_on_unplug")
        val AUTO_RESUME_ON_FOCUS = booleanPreferencesKey("auto_resume_on_focus")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val EXCLUDE_RECORDINGS = booleanPreferencesKey("exclude_recordings")
        val NETEASE_QUALITY = stringPreferencesKey("netease_quality")
    }

    private val servicePrefs by lazy {
        context.getSharedPreferences(SERVICE_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val settingsFlow: Flow<AppSettings> = context.musicProDataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromStorage(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.storageValue),
            pauseOnUnplug = prefs[Keys.PAUSE_ON_UNPLUG] ?: true,
            autoResumeOnFocus = prefs[Keys.AUTO_RESUME_ON_FOCUS] ?: true,
            minDurationSec = prefs[Keys.MIN_DURATION_SEC] ?: 60,
            excludeRecordings = prefs[Keys.EXCLUDE_RECORDINGS] ?: true,
            neteaseQuality = NeteaseAudioQuality.fromLevel(prefs[Keys.NETEASE_QUALITY]),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.musicProDataStore.edit { it[Keys.THEME_MODE] = mode.storageValue }
    }

    suspend fun setPauseOnUnplug(enabled: Boolean) {
        servicePrefs.edit().putBoolean(KEY_PAUSE_ON_UNPLUG, enabled).apply()
        context.musicProDataStore.edit { it[Keys.PAUSE_ON_UNPLUG] = enabled }
    }

    suspend fun setAutoResumeOnFocus(enabled: Boolean) {
        servicePrefs.edit().putBoolean(KEY_AUTO_RESUME_FOCUS, enabled).apply()
        context.musicProDataStore.edit { it[Keys.AUTO_RESUME_ON_FOCUS] = enabled }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        context.musicProDataStore.edit { it[Keys.MIN_DURATION_SEC] = seconds.coerceIn(0, 300) }
    }

    suspend fun setExcludeRecordings(enabled: Boolean) {
        context.musicProDataStore.edit { it[Keys.EXCLUDE_RECORDINGS] = enabled }
    }

    suspend fun setNeteaseQuality(quality: NeteaseAudioQuality) {
        context.musicProDataStore.edit { it[Keys.NETEASE_QUALITY] = quality.level }
    }

    companion object {
        const val SERVICE_PREFS_NAME = "music_pro_service_flags"
        const val KEY_PAUSE_ON_UNPLUG = "pause_on_unplug"
        const val KEY_AUTO_RESUME_FOCUS = "auto_resume_focus"
    }
}
