package com.nexuspyr.musicpro.ui.viewmodel

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexuspyr.musicpro.cloud.NeteaseAccount
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.cloud.NeteasePlaylist
import com.nexuspyr.musicpro.cloud.NeteaseRepository
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.ScanSummary
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import com.nexuspyr.musicpro.player.PlaybackProgress
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class LibraryUiState(
    val allSongs: List<Song> = emptyList(),
    val visibleSongs: List<Song> = emptyList(),
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val showFavoritesOnly: Boolean = false,
    val isMultiSelectMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isScanning: Boolean = false,
    val lastScanSummary: ScanSummary? = null,
    val settings: AppSettings = AppSettings(),
    val playback: PlaybackUiState = PlaybackUiState(),
) {
    val currentSong: Song?
        get() = playback.currentSongId?.let { id -> allSongs.firstOrNull { it.id == id } }
}

@Immutable
data class CloudUiState(
    val account: NeteaseAccount? = null,
    val playlists: List<NeteasePlaylist> = emptyList(),
    val selectedPlaylist: NeteasePlaylist? = null,
    val playlistTracks: List<NeteaseTrack> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<NeteaseTrack> = emptyList(),
    val isLoading: Boolean = false,
    val resolvingTrackId: Long? = null,
)

private data class FilterControls(
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val showFavoritesOnly: Boolean = false,
    val isMultiSelectMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isScanning: Boolean = false,
    val lastScanSummary: ScanSummary? = null,
    val optimisticThemeMode: ThemeMode? = null,
)

class LibraryViewModel(
    private val repository: MusicRepository,
    private val neteaseRepository: NeteaseRepository,
    val playbackController: PlaybackController,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterControls())

    private var lastPlayedCloudTrack: NeteaseTrack? = null

    private val _cloudState = MutableStateFlow(CloudUiState())
    val cloudState: StateFlow<CloudUiState> = _cloudState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** High-frequency 250ms playback progress stream isolated from [uiState]. */
    val playbackProgress: StateFlow<PlaybackProgress> = playbackController.progress

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.songsFlow,
        repository.settingsFlow,
        playbackController.state,
        controls,
    ) { songs, settings, playback, ctrl ->
        val visible = songs.asSequence()
            .filter { !ctrl.showFavoritesOnly || it.isFavorite }
            .filter { song ->
                val q = ctrl.searchQuery.trim()
                q.isEmpty() ||
                    song.title.contains(q, ignoreCase = true) ||
                    song.artist.contains(q, ignoreCase = true) ||
                    song.album.contains(q, ignoreCase = true)
            }
            .toList()

        LibraryUiState(
            allSongs = songs,
            visibleSongs = visible,
            searchQuery = ctrl.searchQuery,
            isSearchExpanded = ctrl.isSearchExpanded,
            showFavoritesOnly = ctrl.showFavoritesOnly,
            isMultiSelectMode = ctrl.isMultiSelectMode,
            selectedIds = ctrl.selectedIds,
            isScanning = ctrl.isScanning,
            lastScanSummary = ctrl.lastScanSummary,
            settings = ctrl.optimisticThemeMode?.let { settings.copy(themeMode = it) } ?: settings,
            playback = playback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

    init {
        if (neteaseRepository.hasSavedSession()) {
            restoreNeteaseSession()
        }
    }

    // ================= LOCAL LIBRARY =================

    fun syncDeviceLibrary() {
        if (controls.value.isScanning) return
        viewModelScope.launch {
            controls.update { it.copy(isScanning = true) }
            runCatching { repository.syncDeviceLibrary() }
                .onSuccess { summary ->
                    controls.update { it.copy(isScanning = false, lastScanSummary = summary) }
                    _messages.tryEmit(
                        "同步完成：共 ${summary.totalCount} 首（新增 ${summary.addedCount}，移除 ${summary.removedCount}，耗时 ${summary.elapsedMs}ms）",
                    )
                }
                .onFailure { err ->
                    controls.update { it.copy(isScanning = false) }
                    _messages.tryEmit("扫描失败：${err.localizedMessage ?: "请检查音频读取权限"}")
                }
        }
    }

    fun importFolder(treeUri: Uri) {
        if (controls.value.isScanning) return
        viewModelScope.launch {
            controls.update { it.copy(isScanning = true) }
            runCatching { repository.importFolder(treeUri) }
                .onSuccess { summary ->
                    controls.update { it.copy(isScanning = false, lastScanSummary = summary) }
                    _messages.tryEmit(
                        if (summary.addedCount > 0) {
                            "已导入 ${summary.addedCount} 首歌曲（耗时 ${summary.elapsedMs}ms）"
                        } else {
                            "所选目录下未发现新增音频文件"
                        },
                    )
                }
                .onFailure { err ->
                    controls.update { it.copy(isScanning = false) }
                    _messages.tryEmit("目录导入失败：${err.localizedMessage ?: "未知错误"}")
                }
        }
    }

    fun playSong(song: Song) {
        val list = uiState.value.visibleSongs
        val idx = list.indexOfFirst { it.id == song.id }
        if (idx >= 0) {
            playbackController.playFromList(list, idx)
        } else {
            playbackController.playFromList(listOf(song), 0)
        }
    }

    fun togglePlayPause() {
        val songs = uiState.value.visibleSongs.ifEmpty { uiState.value.allSongs }
        if (uiState.value.playback.queue.isEmpty() && songs.isEmpty()) {
            _messages.tryEmit("曲库为空，请先点击扫描本地音乐")
            return
        }
        playbackController.togglePlayPause(songs)
    }

    fun addSongToQueue(song: Song) {
        playbackController.addToQueue(listOf(song))
        _messages.tryEmit("已将《${song.title}》加入播放队列")
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            repository.toggleFavorite(song)
            _messages.tryEmit(if (!song.isFavorite) "已收藏《${song.title}》" else "已取消收藏")
        }
    }

    fun removeSong(song: Song) {
        viewModelScope.launch {
            playbackController.removeSongIdsFromQueue(setOf(song.id))
            repository.removeSongs(listOf(song.id))
            _messages.tryEmit("已从曲库移除《${song.title}》")
        }
    }

    fun toggleSearchExpanded(expanded: Boolean) {
        controls.update {
            it.copy(
                isSearchExpanded = expanded,
                searchQuery = if (expanded) it.searchQuery else "",
            )
        }
    }

    fun updateSearchQuery(query: String) {
        controls.update { it.copy(searchQuery = query) }
    }

    fun toggleFavoritesFilter() {
        controls.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
    }

    fun enterMultiSelect(initialSongId: Long? = null) {
        controls.update {
            it.copy(
                isMultiSelectMode = true,
                selectedIds = initialSongId?.let(::setOf) ?: emptySet(),
            )
        }
    }

    fun exitMultiSelect() {
        controls.update { it.copy(isMultiSelectMode = false, selectedIds = emptySet()) }
    }

    fun toggleSelection(songId: Long) {
        controls.update { ctrl ->
            val next = ctrl.selectedIds.toMutableSet()
            if (!next.add(songId)) next.remove(songId)
            ctrl.copy(selectedIds = next)
        }
    }

    fun toggleSelectAll() {
        val visibleIds = uiState.value.visibleSongs.map { it.id }.toSet()
        controls.update { ctrl ->
            val allSelected = visibleIds.isNotEmpty() && ctrl.selectedIds.containsAll(visibleIds)
            ctrl.copy(selectedIds = if (allSelected) emptySet() else visibleIds)
        }
    }

    fun batchFavoriteSelected() {
        val selectedSongs = uiState.value.allSongs.filter { it.id in controls.value.selectedIds }
        if (selectedSongs.isEmpty()) return
        val targetFavorite = selectedSongs.any { !it.isFavorite }
        viewModelScope.launch {
            repository.setFavorites(selectedSongs.map { it.id }, targetFavorite)
            _messages.tryEmit(if (targetFavorite) "已批量收藏 ${selectedSongs.size} 首" else "已取消批量收藏")
            exitMultiSelect()
        }
    }

    fun batchAddSelectedToQueue() {
        val selectedSongs = uiState.value.visibleSongs.filter { it.id in controls.value.selectedIds }
        if (selectedSongs.isEmpty()) return
        playbackController.addToQueue(selectedSongs)
        _messages.tryEmit("已将 ${selectedSongs.size} 首歌曲加入播放队列")
        exitMultiSelect()
    }

    fun batchDeleteSelected() {
        val ids = controls.value.selectedIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            playbackController.removeSongIdsFromQueue(ids)
            repository.removeSongs(ids.toList())
            _messages.tryEmit("已从曲库移除 ${ids.size} 首歌曲")
            exitMultiSelect()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        controls.update { it.copy(optimisticThemeMode = mode) }
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setPauseOnUnplug(enabled: Boolean) {
        viewModelScope.launch { repository.setPauseOnUnplug(enabled) }
    }

    fun setAutoResumeOnFocus(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoResumeOnFocus(enabled) }
    }

    fun setExcludeRecordings(enabled: Boolean) {
        viewModelScope.launch { repository.setExcludeRecordings(enabled) }
    }

    fun setNeteaseQuality(quality: NeteaseAudioQuality) {
        viewModelScope.launch {
            repository.setNeteaseQuality(quality)
            val activeCloudId = uiState.value.playback.currentCloudSongId
            val activeTrack = lastPlayedCloudTrack?.takeIf { it.id == activeCloudId }
            if (activeTrack != null) {
                val resumePos = playbackProgress.value.positionMs
                _messages.tryEmit("正在切换至「${quality.label}」音质...")
                playCloudTrackInternal(activeTrack, quality, startPositionMs = resumePos)
            } else {
                _messages.tryEmit("网易云默认音质已设为：${quality.label}（${quality.badge}）")
            }
        }
    }

    // ================= NETEASE CLOUD MUSIC =================

    fun onNeteaseCookieCaptured(rawCookie: String) {
        viewModelScope.launch {
            _cloudState.update { it.copy(isLoading = true) }
            val account = neteaseRepository.saveAndVerifyCookie(rawCookie)
            if (account != null) {
                _cloudState.update { it.copy(account = account) }
                _messages.tryEmit("网易云登录成功：${account.nickname}")
                loadPlaylistsForAccount(account)
            } else {
                _cloudState.update { it.copy(isLoading = false) }
                _messages.tryEmit("登录校验失败，请重试")
            }
        }
    }

    fun restoreNeteaseSession() {
        viewModelScope.launch {
            _cloudState.update { it.copy(isLoading = true) }
            val account = neteaseRepository.restoreAccount()
            if (account != null) {
                _cloudState.update { it.copy(account = account) }
                loadPlaylistsForAccount(account)
            } else {
                _cloudState.update { it.copy(isLoading = false, account = null, playlists = emptyList()) }
            }
        }
    }

    private suspend fun loadPlaylistsForAccount(account: NeteaseAccount) {
        runCatching { neteaseRepository.loadUserPlaylists(account.userId) }
            .onSuccess { list ->
                _cloudState.update { it.copy(playlists = list, isLoading = false) }
            }
            .onFailure { err ->
                _cloudState.update { it.copy(isLoading = false) }
                _messages.tryEmit("歌单加载失败：${err.localizedMessage ?: "网络异常"}")
            }
    }

    fun openCloudPlaylist(playlist: NeteasePlaylist) {
        viewModelScope.launch {
            _cloudState.update {
                it.copy(
                    selectedPlaylist = playlist,
                    playlistTracks = emptyList(),
                    isLoading = true,
                )
            }
            runCatching { neteaseRepository.loadPlaylistTracks(playlist.id) }
                .onSuccess { tracks ->
                    _cloudState.update { it.copy(playlistTracks = tracks, isLoading = false) }
                }
                .onFailure { err ->
                    _cloudState.update { it.copy(isLoading = false) }
                    _messages.tryEmit("加载歌单曲目失败：${err.localizedMessage ?: "网络异常"}")
                }
        }
    }

    fun closeCloudPlaylist() {
        _cloudState.update { it.copy(selectedPlaylist = null, playlistTracks = emptyList()) }
    }

    fun updateCloudSearchQuery(query: String) {
        _cloudState.update { it.copy(searchQuery = query) }
        if (query.isBlank()) {
            _cloudState.update { it.copy(searchResults = emptyList()) }
        }
    }

    fun executeCloudSearch() {
        val q = _cloudState.value.searchQuery.trim()
        if (q.isEmpty()) return
        viewModelScope.launch {
            _cloudState.update { it.copy(isLoading = true) }
            runCatching { neteaseRepository.searchTracks(q) }
                .onSuccess { results ->
                    _cloudState.update { it.copy(searchResults = results, isLoading = false) }
                    if (results.isEmpty()) _messages.tryEmit("未找到相关云端曲目")
                }
                .onFailure { err ->
                    _cloudState.update { it.copy(isLoading = false) }
                    _messages.tryEmit("云端搜索失败：${err.localizedMessage ?: "网络异常"}")
                }
        }
    }

    fun playCloudTrack(track: NeteaseTrack) {
        if (_cloudState.value.resolvingTrackId != null) return
        val selectedQuality = uiState.value.settings.neteaseQuality
        viewModelScope.launch {
            playCloudTrackInternal(track, selectedQuality, startPositionMs = 0L)
        }
    }

    private suspend fun playCloudTrackInternal(
        track: NeteaseTrack,
        quality: NeteaseAudioQuality,
        startPositionMs: Long,
    ) {
        _cloudState.update { it.copy(resolvingTrackId = track.id) }
        runCatching { neteaseRepository.resolveStream(track.id, quality) }
            .onSuccess { stream ->
                _cloudState.update { it.copy(resolvingTrackId = null) }
                if (stream == null || stream.url.isBlank()) {
                    _messages.tryEmit("该曲目在「${quality.label}」档位暂无可用音源，可切换其他音质重试")
                } else {
                    lastPlayedCloudTrack = track
                    val badge = stream.displayBadge
                    playbackController.playCloudTrack(
                        track = track,
                        streamUrl = stream.url,
                        qualityBadge = badge,
                        startPositionMs = startPositionMs,
                    )
                    if (stream.isTrial) {
                        _messages.tryEmit("正在试听《${track.title}》（官方试听 · $badge）")
                    } else if (startPositionMs > 0L) {
                        _messages.tryEmit("已切换音质：$badge")
                    }
                }
            }
            .onFailure { err ->
                _cloudState.update { it.copy(resolvingTrackId = null) }
                _messages.tryEmit("获取播放地址失败：${err.localizedMessage ?: "网络异常"}")
            }
    }

    fun logoutNetease() {
        viewModelScope.launch {
            neteaseRepository.logout()
            _cloudState.value = CloudUiState()
            _messages.tryEmit("已退出网易云账号并清除加密凭证")
        }
    }

    // ================= ARTWORK & LYRICS =================

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun getCachedLocalCover(songId: Long, targetPx: Int): ImageBitmap? =
        repository.getCachedCover(songId, targetPx)

    suspend fun loadLocalCover(songId: Long, uri: Uri, targetPx: Int = 192): ImageBitmap? =
        repository.loadCover(songId, uri, targetPx)

    fun getCachedRemoteCover(url: String, targetPx: Int): ImageBitmap? =
        neteaseRepository.getCachedRemoteImage(url, targetPx)

    suspend fun loadRemoteCover(url: String, targetPx: Int = 256): ImageBitmap? =
        neteaseRepository.loadRemoteImage(url, targetPx)

    suspend fun loadCurrentLyrics(localSong: Song?, cloudSongId: Long?): ParsedLyrics = when {
        cloudSongId != null -> neteaseRepository.loadCloudLyrics(cloudSongId)
        localSong != null -> repository.loadLyrics(localSong)
        else -> ParsedLyrics(emptyList(), false)
    }

    class Factory(
        private val repository: MusicRepository,
        private val neteaseRepository: NeteaseRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository, neteaseRepository, playbackController) as T
        }
    }
}
