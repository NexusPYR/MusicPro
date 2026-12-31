package com.nexuspyr.musicpro.cloud

import androidx.compose.runtime.Immutable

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
    val bitrate: Int,
    val type: String,
    val isTrial: Boolean,
)

class NeteaseApiException(val code: Int, message: String) : java.io.IOException(message)
