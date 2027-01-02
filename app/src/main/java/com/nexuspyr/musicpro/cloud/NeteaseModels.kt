package com.nexuspyr.musicpro.cloud

import androidx.compose.runtime.Immutable

/**
 * Official NetEase Cloud Music audio quality tiers aligned 1:1 with NetEase API `level` values.
 */
enum class NeteaseAudioQuality(
    val level: String,
    val label: String,
    val badge: String,
    val description: String,
    val isLosslessOrHigher: Boolean,
) {
    STANDARD("standard", "标准", "标准", "128 kbps · 省流量流畅播放", false),
    HIGHER("higher", "较高", "较高", "192 kbps · 均衡清晰音质", false),
    EXHIGH("exhigh", "极高", "HQ", "320 kbps · 高品质音频", false),
    LOSSLESS("lossless", "无损", "SQ", "FLAC 无损 · CD 级音质", true),
    HIRES("hires", "Hi-Res", "Hi-Res", "24bit/96kHz 高解析度无损", true),
    JYEFFECT("jyeffect", "高清环绕声", "环绕声", "鲸云空间高清环绕音效", true),
    SKY("sky", "沉浸环绕声", "沉浸声", "5.1 声道空间沉浸音频", true),
    JYMASTER("jymaster", "超清母带", "母带", "192kHz/24bit 录音室母带级", true);

    companion object {
        fun fromLevel(level: String?): NeteaseAudioQuality =
            entries.firstOrNull { it.level.equals(level, ignoreCase = true) } ?: EXHIGH
    }
}

enum class CloudSearchTab(val label: String, val apiType: Int) {
    SONGS("单曲", 1),
    PLAYLISTS("歌单", 1000),
}

enum class CommentSortMode(val label: String, val description: String) {
    HOT("按热度", "按点赞热度排序"),
    TIME_DESC("时间 ↓", "最新发表在前"),
    TIME_ASC("时间 ↑", "最早发表在前"),
}

@Immutable
data class NeteaseAccount(
    val userId: Long,
    val nickname: String,
    val avatarUrl: String,
    val vipType: Int,
) {
    val isVip: Boolean get() = vipType > 0
}

@Immutable
data class NeteasePlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String,
    val trackCount: Int,
    val creatorName: String,
    val playCount: Long = 0L,
)

@Immutable
data class NeteaseTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val coverUrl: String,
    val durationMs: Long,
    val fee: Int = 0,
) {
    val isVipOnly: Boolean get() = fee == 1
}

@Immutable
data class NeteaseStreamInfo(
    val url: String,
    val actualLevel: String,
    val bitrate: Int,
    val type: String,
    val sizeBytes: Long,
    val isTrial: Boolean,
    val trialStartMs: Long = 0L,
) {
    val displayBadge: String
        get() {
            val quality = NeteaseAudioQuality.fromLevel(actualLevel)
            val kbps = if (bitrate > 0) "${bitrate / 1000}kbps" else ""
            val fmt = type.uppercase().takeIf { it.isNotBlank() } ?: ""
            return listOf(quality.badge, fmt, kbps)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
        }
}

@Immutable
data class NeteaseLyricsRaw(
    val lrc: String?,
    val tlyric: String?,
)

@Immutable
data class NeteaseComment(
    val commentId: Long,
    val userName: String,
    val avatarUrl: String,
    val content: String,
    val timeStr: String,
    val likedCount: Long,
    val liked: Boolean = false,
    val timeMs: Long = 0L,
    val ipLocation: String = "",
    val repliedUser: String? = null,
    val repliedContent: String? = null,
)

@Immutable
data class NeteaseCommentsPage(
    val totalCount: Long,
    val hotComments: List<NeteaseComment>,
    val latestComments: List<NeteaseComment>,
    val hasMore: Boolean,
    val nextCursor: String? = null,
    val nextReverseOffset: Int? = null,
)

@Immutable
data class HotSearchWord(
    val word: String,
    val content: String = "",
)

class NeteaseApiException(val code: Int, message: String) : java.io.IOException(message)
