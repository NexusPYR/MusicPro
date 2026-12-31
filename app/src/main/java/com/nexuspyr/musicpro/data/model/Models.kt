package com.nexuspyr.musicpro.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String = "未知艺术家",
    val album: String = "未知专辑",
    val uri: Uri,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val filePath: String = "",
    val dateAddedSec: Long = 0L,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
)

enum class ThemeMode(val storageValue: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    LIGHT(1, "浅色模式"),
    DARK(2, "深色模式");

    companion object {
        fun fromStorage(value: Int): ThemeMode =
            entries.firstOrNull { it.storageValue == value } ?: SYSTEM
    }
}

enum class RepeatMode(val label: String) {
    ALL("列表循环"),
    ONE("单曲循环"),
    SHUFFLE("随机播放");

    fun next(): RepeatMode = when (this) {
        ALL -> ONE
        ONE -> SHUFFLE
        SHUFFLE -> ALL
    }
}

@Immutable
data class FloatingLyricsConfig(
    val enabled: Boolean = false,
    val autoMatchStatusBarHeight: Boolean = true,
    val widthDp: Int = 180,
    val customHeightDp: Int = 34,
    val offsetXDp: Int = 0,
    val offsetYDp: Int = 0,
    val textSizeSp: Int = 12,
    val bgAlpha: Float = 0.55f,
    val touchThrough: Boolean = true,
) {
    fun resolveHeightDp(detectedStatusBarHeightDp: Int): Int {
        return if (autoMatchStatusBarHeight && detectedStatusBarHeightDp in 18..80) {
            detectedStatusBarHeightDp
        } else {
            customHeightDp.coerceIn(18, 72)
        }
    }
}

@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val glassIntensity: Float = 0.80f,
    val glassBlur: Float = 0.12f,
    val pauseOnUnplug: Boolean = true,
    val autoResumeOnFocus: Boolean = true,
    val minDurationSec: Int = 60,
    val excludeRecordings: Boolean = true,
    val neteaseQuality: NeteaseAudioQuality = NeteaseAudioQuality.EXHIGH,
    val floatingLyrics: FloatingLyricsConfig = FloatingLyricsConfig(),
)

@Immutable
data class ScanSummary(
    val totalCount: Int,
    val addedCount: Int,
    val removedCount: Int,
    val elapsedMs: Long,
    val source: String,
)
