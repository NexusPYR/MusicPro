package com.nexuspyr.musicpro.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.data.model.RepeatMode
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.service.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class QueueEntry(
    val mediaId: String,
    val title: String,
    val artist: String,
    val uri: Uri,
    val coverUrl: String? = null,
)

/**
 * High-frequency playback clock separated from [PlaybackUiState] so 250ms progress ticks
 * NEVER trigger LazyColumn / library screen recompositions during scrolling.
 */
@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

@Immutable
data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentMediaId: String? = null,
    val currentSongId: Long? = null,
    val currentCloudSongId: Long? = null,
    val currentTitle: String = "准备播放",
    val currentArtist: String = "点击曲库任意歌曲开始播放",
    val currentUri: Uri? = null,
    val currentCoverUrl: String? = null,
    val currentQualityBadge: String? = null,
    val lyricBaseOffsetMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val queue: List<QueueEntry> = emptyList(),
    val currentIndex: Int = -1,
)

class PlaybackController(
    private val context: Context,
    private val onLocalSongStarted: (Long) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    var onCloudTrackEnded: (() -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromPlayer()
            updateTicker()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            syncFromPlayer()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromPlayer()
            if (playbackState == Player.STATE_ENDED && _state.value.currentCloudSongId != null) {
                onCloudTrackEnded?.invoke()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromPlayer()
            val mediaId = mediaItem?.mediaId ?: return
            if (!mediaId.startsWith(CLOUD_ID_PREFIX)) {
                mediaId.toLongOrNull()?.let(onLocalSongStarted)
            }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromPlayer()
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    syncFromPlayer()
                    updateTicker()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun playFromList(songs: List<Song>, startIndex: Int) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, songs.lastIndex)
        if (_state.value.repeatMode == RepeatMode.ALL) {
            c.repeatMode = Player.REPEAT_MODE_ALL
        }
        c.setMediaItems(songs.map { it.toMediaItem() }, safeIndex, 0L)
        c.prepare()
        c.play()
        syncFromPlayer()
    }

    fun playCloudTrack(
        track: NeteaseTrack,
        streamUrl: String,
        qualityBadge: String? = null,
        startPositionMs: Long = 0L,
        lyricBaseOffsetMs: Long = 0L,
    ) {
        val c = controller ?: return
        val extras = Bundle().apply {
            putString(EXTRA_COVER_URL, track.coverUrl)
            if (!qualityBadge.isNullOrBlank()) {
                putString(EXTRA_QUALITY_BADGE, qualityBadge)
            }
            if (lyricBaseOffsetMs > 0L) {
                putLong(EXTRA_LYRIC_BASE_OFFSET_MS, lyricBaseOffsetMs)
            }
        }
        val item = MediaItem.Builder()
            .setUri(Uri.parse(streamUrl))
            .setMediaId("$CLOUD_ID_PREFIX${track.id}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(track.coverUrl.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .setExtras(extras)
                    .build(),
            )
            .build()
        c.setMediaItems(listOf(item), 0, startPositionMs.coerceAtLeast(0L))
        // Let cloud playlists advance via onCloudTrackEnded unless RepeatMode.ONE is selected
        if (_state.value.repeatMode != RepeatMode.ONE) {
            c.repeatMode = Player.REPEAT_MODE_OFF
        }
        c.prepare()
        c.play()
        syncFromPlayer()
    }

    fun addToQueue(songs: List<Song>) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        c.addMediaItems(songs.map { it.toMediaItem() })
        if (c.playbackState == Player.STATE_IDLE) {
            c.prepare()
        }
        syncFromPlayer()
    }

    fun togglePlayPause(fallbackLibrary: List<Song>) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            if (fallbackLibrary.isNotEmpty()) {
                playFromList(fallbackLibrary, 0)
            }
            return
        }
        if (c.isPlaying) c.pause() else c.play()
        syncFromPlayer()
    }

    fun pause() {
        controller?.pause()
        syncFromPlayer()
    }

    fun skipNext() {
        controller?.seekToNext()
    }

    fun skipPrevious() {
        controller?.seekToPrevious()
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        val clamped = positionMs.coerceIn(0L, c.duration.coerceAtLeast(0L))
        c.seekTo(clamped)
        _progress.update { it.copy(positionMs = clamped) }
    }

    fun skipToQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.seekTo(index, 0L)
            c.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.removeMediaItem(index)
            if (c.mediaItemCount == 0) c.stop()
            syncFromPlayer()
        }
    }

    fun removeSongIdsFromQueue(songIds: Set<Long>) {
        val c = controller ?: return
        for (i in c.mediaItemCount - 1 downTo 0) {
            val id = c.getMediaItemAt(i).mediaId.toLongOrNull()
            if (id != null && id in songIds) {
                c.removeMediaItem(i)
            }
        }
        if (c.mediaItemCount == 0) c.stop()
        syncFromPlayer()
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        val next = _state.value.repeatMode.next()
        when (next) {
            RepeatMode.ALL -> {
                c.shuffleModeEnabled = false
                c.repeatMode = Player.REPEAT_MODE_ALL
            }
            RepeatMode.ONE -> {
                c.shuffleModeEnabled = false
                c.repeatMode = Player.REPEAT_MODE_ONE
            }
            RepeatMode.SHUFFLE -> {
                c.repeatMode = Player.REPEAT_MODE_ALL
                c.shuffleModeEnabled = true
            }
        }
        syncFromPlayer()
    }

    fun release() {
        progressJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
    }

    private fun updateTicker() {
        progressJob?.cancel()
        val c = controller ?: return
        if (!c.isPlaying) return
        progressJob = scope.launch {
            while (isActive && c.isPlaying) {
                _progress.value = PlaybackProgress(
                    positionMs = c.currentPosition.coerceAtLeast(0L),
                    durationMs = c.duration.coerceAtLeast(0L),
                )
                delay(120L)
            }
        }
    }

    private fun syncFromPlayer() {
        val c = controller ?: return
        val currentItem = c.currentMediaItem
        val mediaId = currentItem?.mediaId
        val isCloud = mediaId?.startsWith(CLOUD_ID_PREFIX) == true
        val localId = if (!isCloud) mediaId?.toLongOrNull() else null
        val cloudId = if (isCloud) mediaId?.removePrefix(CLOUD_ID_PREFIX)?.toLongOrNull() else null
        val coverUrl = currentItem?.mediaMetadata?.extras?.getString(EXTRA_COVER_URL)
            ?: currentItem?.mediaMetadata?.artworkUri?.toString()
        val qualityBadge = currentItem?.mediaMetadata?.extras?.getString(EXTRA_QUALITY_BADGE)
        val lyricBaseOffsetMs = currentItem?.mediaMetadata?.extras?.getLong(EXTRA_LYRIC_BASE_OFFSET_MS, 0L) ?: 0L

        val mode = when {
            c.shuffleModeEnabled -> RepeatMode.SHUFFLE
            c.repeatMode == Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.ALL
        }

        val queue = buildList(c.mediaItemCount) {
            for (i in 0 until c.mediaItemCount) {
                val item = c.getMediaItemAt(i)
                add(
                    QueueEntry(
                        mediaId = item.mediaId.ifBlank { i.toString() },
                        title = item.mediaMetadata.title?.toString() ?: "未知歌曲",
                        artist = item.mediaMetadata.artist?.toString() ?: "未知艺术家",
                        uri = item.localConfiguration?.uri ?: Uri.EMPTY,
                        coverUrl = item.mediaMetadata.extras?.getString(EXTRA_COVER_URL)
                            ?: item.mediaMetadata.artworkUri?.toString(),
                    ),
                )
            }
        }

        _progress.value = PlaybackProgress(
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.coerceAtLeast(0L),
        )

        _state.update {
            it.copy(
                isConnected = true,
                currentMediaId = mediaId,
                currentSongId = localId,
                currentCloudSongId = cloudId,
                currentTitle = currentItem?.mediaMetadata?.title?.toString() ?: "准备播放",
                currentArtist = currentItem?.mediaMetadata?.artist?.toString() ?: "点击曲库任意歌曲开始播放",
                currentUri = currentItem?.localConfiguration?.uri,
                currentCoverUrl = coverUrl,
                currentQualityBadge = qualityBadge,
                lyricBaseOffsetMs = lyricBaseOffsetMs,
                isPlaying = c.isPlaying,
                playWhenReady = c.playWhenReady,
                repeatMode = mode,
                queue = queue,
                currentIndex = if (c.mediaItemCount > 0) c.currentMediaItemIndex else -1,
            )
        }
    }

    private fun Song.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .build(),
            )
            .build()

    companion object {
        const val CLOUD_ID_PREFIX = "cloud:"
        private const val EXTRA_COVER_URL = "cover_url"
        private const val EXTRA_QUALITY_BADGE = "quality_badge"
        private const val EXTRA_LYRIC_BASE_OFFSET_MS = "lyric_base_offset_ms"
    }
}
