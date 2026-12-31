package com.nexuspyr.musicpro.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.FloatingLyricsConfig
import com.nexuspyr.musicpro.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.musicProDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "music_pro_settings",
)

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = intPreferencesKey("theme_mode")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val GLASS_BLUR = floatPreferencesKey("glass_blur")
        val PAUSE_ON_UNPLUG = booleanPreferencesKey("pause_on_unplug")
        val AUTO_RESUME_ON_FOCUS = booleanPreferencesKey("auto_resume_on_focus")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val EXCLUDE_RECORDINGS = booleanPreferencesKey("exclude_recordings")
        val NETEASE_QUALITY = stringPreferencesKey("netease_quality")

        // Floating / Status-bar lyrics preferences
        val FL_ENABLED = booleanPreferencesKey("fl_enabled")
        val FL_AUTO_HEIGHT = booleanPreferencesKey("fl_auto_height")
        val FL_WIDTH_DP = intPreferencesKey("fl_width_dp")
        val FL_HEIGHT_DP = intPreferencesKey("fl_height_dp")
        val FL_OFFSET_X_DP = intPreferencesKey("fl_offset_x_dp")
        val FL_OFFSET_Y_DP = intPreferencesKey("fl_offset_y_dp")
        val FL_TEXT_SIZE_SP = intPreferencesKey("fl_text_size_sp")
        val FL_BG_ALPHA = floatPreferencesKey("fl_bg_alpha")
        val FL_TOUCH_THROUGH = booleanPreferencesKey("fl_touch_through")
    }

    private val servicePrefs by lazy {
        context.getSharedPreferences(SERVICE_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val settingsFlow: Flow<AppSettings> = context.musicProDataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromStorage(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.storageValue),
            glassIntensity = (prefs[Keys.GLASS_INTENSITY] ?: 0.80f).coerceIn(0f, 1f),
            glassBlur = (prefs[Keys.GLASS_BLUR] ?: 0.12f).coerceIn(0f, 1f),
            pauseOnUnplug = prefs[Keys.PAUSE_ON_UNPLUG] ?: true,
            autoResumeOnFocus = prefs[Keys.AUTO_RESUME_ON_FOCUS] ?: true,
            minDurationSec = prefs[Keys.MIN_DURATION_SEC] ?: 60,
            excludeRecordings = prefs[Keys.EXCLUDE_RECORDINGS] ?: true,
            neteaseQuality = NeteaseAudioQuality.fromLevel(prefs[Keys.NETEASE_QUALITY]),
            floatingLyrics = FloatingLyricsConfig(
                enabled = prefs[Keys.FL_ENABLED] ?: false,
                autoMatchStatusBarHeight = prefs[Keys.FL_AUTO_HEIGHT] ?: true,
                widthDp = (prefs[Keys.FL_WIDTH_DP] ?: 180).coerceIn(80, 360),
                customHeightDp = (prefs[Keys.FL_HEIGHT_DP] ?: 34).coerceIn(18, 72),
                offsetXDp = (prefs[Keys.FL_OFFSET_X_DP] ?: 0).coerceIn(-180, 180),
                offsetYDp = (prefs[Keys.FL_OFFSET_Y_DP] ?: 0).coerceIn(0, 360),
                textSizeSp = (prefs[Keys.FL_TEXT_SIZE_SP] ?: 12).coerceIn(10, 20),
                bgAlpha = (prefs[Keys.FL_BG_ALPHA] ?: 0.55f).coerceIn(0f, 0.85f),
                touchThrough = prefs[Keys.FL_TOUCH_THROUGH] ?: true,
            ),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.musicProDataStore.edit { it[Keys.THEME_MODE] = mode.storageValue }
    }

    suspend fun setGlassIntensity(intensity: Float) {
        context.musicProDataStore.edit { it[Keys.GLASS_INTENSITY] = intensity.coerceIn(0f, 1f) }
    }

    suspend fun setGlassBlur(blur: Float) {
        context.musicProDataStore.edit { it[Keys.GLASS_BLUR] = blur.coerceIn(0f, 1f) }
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

    suspend fun updateFloatingLyrics(config: FloatingLyricsConfig) {
        context.musicProDataStore.edit {
            it[Keys.FL_ENABLED] = config.enabled
            it[Keys.FL_AUTO_HEIGHT] = config.autoMatchStatusBarHeight
            it[Keys.FL_WIDTH_DP] = config.widthDp.coerceIn(80, 360)
            it[Keys.FL_HEIGHT_DP] = config.customHeightDp.coerceIn(18, 72)
            it[Keys.FL_OFFSET_X_DP] = config.offsetXDp.coerceIn(-180, 180)
            it[Keys.FL_OFFSET_Y_DP] = config.offsetYDp.coerceIn(0, 360)
            it[Keys.FL_TEXT_SIZE_SP] = config.textSizeSp.coerceIn(10, 20)
            it[Keys.FL_BG_ALPHA] = config.bgAlpha.coerceIn(0f, 0.85f)
            it[Keys.FL_TOUCH_THROUGH] = config.touchThrough
        }
    }

    companion object {
        const val SERVICE_PREFS_NAME = "music_pro_service_flags"
        const val KEY_PAUSE_ON_UNPLUG = "pause_on_unplug"
        const val KEY_AUTO_RESUME_FOCUS = "auto_resume_focus"
    }
}
