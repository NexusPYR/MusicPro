package com.nexuspyr.musicpro.ui.viewmodel

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexuspyr.musicpro.cloud.CloudSearchTab
import com.nexuspyr.musicpro.cloud.CommentSortMode
import com.nexuspyr.musicpro.cloud.HotSearchWord
import com.nexuspyr.musicpro.cloud.NeteaseAccount
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.cloud.NeteaseComment
import com.nexuspyr.musicpro.cloud.NeteasePlaylist
import com.nexuspyr.musicpro.cloud.NeteaseRepository
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.FloatingLyricsConfig
import com.nexuspyr.musicpro.data.model.RepeatMode
import com.nexuspyr.musicpro.data.model.ScanSummary
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import com.nexuspyr.musicpro.player.PlaybackProgress
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.async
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
import kotlin.random.Random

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
    val likedIds: Set<Long> = emptySet(),
    val dailyRecommend: List<NeteaseTrack> = emptyList(),
    val recommendedPlaylists: List<NeteasePlaylist> = emptyList(),
    val userPlaylists: List<NeteasePlaylist> = emptyList(),
    val hotSearch: List<HotSearchWord> = emptyList(),
    val selectedCollectionTitle: String? = null,
    val selectedCollectionSubtitle: String = "",
    val selectedCollectionTracks: List<NeteaseTrack> = emptyList(),
    val searchQuery: String = "",
    val searchTab: CloudSearchTab = CloudSearchTab.SONGS,
    val searchSongs: List<NeteaseTrack> = emptyList(),
    val searchPlaylists: List<NeteasePlaylist> = emptyList(),
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val resolvingTrackId: Long? = null,
)

@Immutable
data class CommentsUiState(
    val songId: Long? = null,
    val songTitle: String = "",
    val totalCount: Long = 0L,
    val sortMode: CommentSortMode = CommentSortMode.HOT,
    val hotComments: List<NeteaseComment> = emptyList(),
    val latestComments: List<NeteaseComment> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val pageNo: Int = 1,
    val nextCursor: String? = null,
    val nextReverseOffset: Int? = null,
    val isSubmitting: Boolean = false,
    val likingCommentIds: Set<Long> = emptySet(),
    val replyTarget: NeteaseComment? = null,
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
    val optimisticGlassIntensity: Float? = null,
    val optimisticGlassBlur: Float? = null,
)

class LibraryViewModel(
    private val repository: MusicRepository,
    private val neteaseRepository: NeteaseRepository,
    val playbackController: PlaybackController,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterControls())

    // Cloud playback queue managed in ViewModel so next/prev/auto-advance work seamlessly across cloud lists
    private var cloudQueue: List<NeteaseTrack> = emptyList()
    private var cloudQueueIndex: Int = -1
    private var lastPlayedCloudTrack: NeteaseTrack? = null

    private val _cloudState = MutableStateFlow(CloudUiState())
    val cloudState: StateFlow<CloudUiState> = _cloudState.asStateFlow()

    private val _commentsState = MutableStateFlow(CommentsUiState())
    val commentsState: StateFlow<CommentsUiState> = _commentsState.asStateFlow()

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
            settings = settings.copy(
                themeMode = ctrl.optimisticThemeMode ?: settings.themeMode,
                glassIntensity = ctrl.optimisticGlassIntensity ?: settings.glassIntensity,
                glassBlur = ctrl.optimisticGlassBlur ?: settings.glassBlur,
            ),
            playback = playback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

    init {
        playbackController.onCloudTrackEnded = {
            skipNextTrack()
        }
        loadPublicDiscovery()
        if (neteaseRepository.hasSavedSession()) {
            restoreNeteaseSession()
        }
    }

    override fun onCleared() {
        playbackController.onCloudTrackEnded = null
        super.onCleared()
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
        cloudQueue = emptyList()
        cloudQueueIndex = -1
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
            _messages.tryEmit("曲库为空，请先扫描本地音乐或在网易云页搜索播放")
            return
        }
        playbackController.togglePlayPause(songs)
    }

    fun skipNextTrack() {
        val playback = uiState.value.playback
        if (playback.currentCloudSongId != null && cloudQueue.size > 1) {
            val nextIdx = if (playback.repeatMode == RepeatMode.SHUFFLE) {
                Random.nextInt(cloudQueue.size)
            } else {
                (cloudQueueIndex + 1) % cloudQueue.size
            }
            cloudQueueIndex = nextIdx
            playCloudTrackFromQueue(cloudQueue[nextIdx])
        } else {
            playbackController.skipNext()
        }
    }

    fun skipPreviousTrack() {
        val playback = uiState.value.playback
        if (playback.currentCloudSongId != null && cloudQueue.size > 1) {
            val prevIdx = if (cloudQueueIndex - 1 < 0) cloudQueue.lastIndex else cloudQueueIndex - 1
            cloudQueueIndex = prevIdx
            playCloudTrackFromQueue(cloudQueue[prevIdx])
        } else {
            playbackController.skipPrevious()
        }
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

    fun toggleCurrentTrackFavorite() {
        val playback = uiState.value.playback
        val cloudId = playback.currentCloudSongId
        if (cloudId != null) {
            if (_cloudState.value.account == null) {
                _messages.tryEmit("请先登录网易云账号后再同步红心收藏")
                return
            }
            val currentlyLiked = cloudId in _cloudState.value.likedIds
            val targetLike = !currentlyLiked
            viewModelScope.launch {
                val ok = neteaseRepository.setSongLike(cloudId, targetLike)
                if (ok) {
                    _cloudState.update { st ->
                        val next = st.likedIds.toMutableSet()
                        if (targetLike) next.add(cloudId) else next.remove(cloudId)
                        st.copy(likedIds = next)
                    }
                    _messages.tryEmit(if (targetLike) "已同步红心到网易云" else "已取消网易云红心")
                } else {
                    _messages.tryEmit("同步红心失败，请稍后重试")
                }
            }
        } else {
            uiState.value.currentSong?.let(::toggleFavorite)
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

    fun setGlassIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        controls.update { it.copy(optimisticGlassIntensity = clamped) }
        viewModelScope.launch { repository.setGlassIntensity(clamped) }
    }

    fun setGlassBlur(blur: Float) {
        val clamped = blur.coerceIn(0f, 1f)
        controls.update { it.copy(optimisticGlassBlur = clamped) }
        viewModelScope.launch { repository.setGlassBlur(clamped) }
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

    fun updateFloatingLyrics(config: FloatingLyricsConfig) {
        viewModelScope.launch { repository.updateFloatingLyrics(config) }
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

    // ================= NETEASE CLOUD DISCOVERY, SEARCH & COMMENTS =================

    private fun loadPublicDiscovery() {
        viewModelScope.launch {
            val recJob = async { runCatching { neteaseRepository.loadRecommendedPlaylists() }.getOrDefault(emptyList()) }
            val hotJob = async { runCatching { neteaseRepository.loadHotSearch() }.getOrDefault(emptyList()) }
            _cloudState.update {
                it.copy(
                    recommendedPlaylists = recJob.await(),
                    hotSearch = hotJob.await(),
                )
            }
        }
    }

    fun onNeteaseCookieCaptured(rawCookie: String) {
        viewModelScope.launch {
            _cloudState.update { it.copy(isLoading = true) }
            val account = neteaseRepository.saveAndVerifyCookie(rawCookie)
            if (account != null) {
                _cloudState.update { it.copy(account = account) }
                _messages.tryEmit("网易云登录成功：${account.nickname}")
                loadAuthenticatedHome(account)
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
                loadAuthenticatedHome(account)
            } else {
                _cloudState.update {
                    it.copy(
                        isLoading = false,
                        account = null,
                        dailyRecommend = emptyList(),
                        userPlaylists = emptyList(),
                        likedIds = emptySet(),
                    )
                }
            }
            if (_cloudState.value.recommendedPlaylists.isEmpty()) {
                loadPublicDiscovery()
            }
        }
    }

    private suspend fun loadAuthenticatedHome(account: NeteaseAccount) {
        viewModelScope.launch {
            val playlistsJob = async { runCatching { neteaseRepository.loadUserPlaylists(account.userId) }.getOrDefault(emptyList()) }
            val dailyJob = async { runCatching { neteaseRepository.loadDailyRecommendSongs() }.getOrDefault(emptyList()) }
            val likesJob = async { runCatching { neteaseRepository.loadLikedSongIds(account.userId) }.getOrDefault(emptySet()) }
            val recJob = async {
                if (_cloudState.value.recommendedPlaylists.isEmpty()) {
                    runCatching { neteaseRepository.loadRecommendedPlaylists() }.getOrDefault(emptyList())
                } else {
                    _cloudState.value.recommendedPlaylists
                }
            }
            _cloudState.update {
                it.copy(
                    userPlaylists = playlistsJob.await(),
                    dailyRecommend = dailyJob.await(),
                    likedIds = likesJob.await(),
                    recommendedPlaylists = recJob.await(),
                    isLoading = false,
                )
            }
        }
    }

    fun openDailyRecommend() {
        val tracks = _cloudState.value.dailyRecommend
        if (tracks.isEmpty()) {
            if (_cloudState.value.account == null) {
                _messages.tryEmit("请先登录网易云账号查看每日推荐")
            } else {
                viewModelScope.launch {
                    _cloudState.update { it.copy(isLoading = true) }
                    val fresh = runCatching { neteaseRepository.loadDailyRecommendSongs() }.getOrDefault(emptyList())
                    _cloudState.update {
                        it.copy(
                            dailyRecommend = fresh,
                            selectedCollectionTitle = "每日推荐",
                            selectedCollectionSubtitle = "根据你的听歌口味每日更新 · ${fresh.size} 首",
                            selectedCollectionTracks = fresh,
                            isLoading = false,
                        )
                    }
                }
            }
            return
        }
        _cloudState.update {
            it.copy(
                selectedCollectionTitle = "每日推荐",
                selectedCollectionSubtitle = "根据你的听歌口味每日更新 · ${tracks.size} 首",
                selectedCollectionTracks = tracks,
            )
        }
    }

    fun openCloudPlaylist(playlist: NeteasePlaylist) {
        viewModelScope.launch {
            _cloudState.update {
                it.copy(
                    selectedCollectionTitle = playlist.name,
                    selectedCollectionSubtitle = "${playlist.creatorName.ifBlank { "网易云歌单" }} · ${playlist.trackCount} 首",
                    selectedCollectionTracks = emptyList(),
                    isLoading = true,
                )
            }
            runCatching { neteaseRepository.loadPlaylistTracks(playlist.id) }
                .onSuccess { tracks ->
                    _cloudState.update {
                        it.copy(
                            selectedCollectionTracks = tracks,
                            selectedCollectionSubtitle = "${playlist.creatorName.ifBlank { "网易云歌单" }} · ${tracks.size} 首",
                            isLoading = false,
                        )
                    }
                }
                .onFailure { err ->
                    _cloudState.update { it.copy(isLoading = false) }
                    _messages.tryEmit("加载歌单曲目失败：${err.localizedMessage ?: "网络异常"}")
                }
        }
    }

    fun closeCloudCollection() {
        _cloudState.update {
            it.copy(
                selectedCollectionTitle = null,
                selectedCollectionSubtitle = "",
                selectedCollectionTracks = emptyList(),
            )
        }
    }

    fun updateCloudSearchQuery(query: String) {
        _cloudState.update {
            if (query.isBlank()) {
                it.copy(
                    searchQuery = "",
                    searchSongs = emptyList(),
                    searchPlaylists = emptyList(),
                    hasSearched = false,
                )
            } else {
                it.copy(searchQuery = query)
            }
        }
    }

    fun setCloudSearchTab(tab: CloudSearchTab) {
        _cloudState.update { it.copy(searchTab = tab) }
        if (_cloudState.value.searchQuery.isNotBlank()) {
            executeCloudSearch()
        }
    }

    fun searchWithHotWord(word: String) {
        _cloudState.update { it.copy(searchQuery = word) }
        executeCloudSearch()
    }

    fun executeCloudSearch() {
        val q = _cloudState.value.searchQuery.trim()
        if (q.isEmpty()) return
        val tab = _cloudState.value.searchTab
        viewModelScope.launch {
            _cloudState.update { it.copy(isLoading = true, hasSearched = true) }
            when (tab) {
                CloudSearchTab.SONGS -> {
                    runCatching { neteaseRepository.searchTracks(q) }
                        .onSuccess { songs ->
                            _cloudState.update { it.copy(searchSongs = songs, isLoading = false) }
                            if (songs.isEmpty()) _messages.tryEmit("未找到相关单曲")
                        }
                        .onFailure { err ->
                            _cloudState.update { it.copy(isLoading = false) }
                            _messages.tryEmit("联网搜歌失败：${err.localizedMessage ?: "网络异常"}")
                        }
                }
                CloudSearchTab.PLAYLISTS -> {
                    runCatching { neteaseRepository.searchPlaylists(q) }
                        .onSuccess { playlists ->
                            _cloudState.update { it.copy(searchPlaylists = playlists, isLoading = false) }
                            if (playlists.isEmpty()) _messages.tryEmit("未找到相关歌单")
                        }
                        .onFailure { err ->
                            _cloudState.update { it.copy(isLoading = false) }
                            _messages.tryEmit("联网搜歌单失败：${err.localizedMessage ?: "网络异常"}")
                        }
                }
            }
        }
    }

    fun playCloudTrack(track: NeteaseTrack, contextList: List<NeteaseTrack> = listOf(track)) {
        if (_cloudState.value.resolvingTrackId != null) return
        cloudQueue = contextList.ifEmpty { listOf(track) }
        cloudQueueIndex = cloudQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playCloudTrackFromQueue(track)
    }

    private fun playCloudTrackFromQueue(track: NeteaseTrack) {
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
                        lyricBaseOffsetMs = stream.trialStartMs,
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

    fun openCommentsForCurrentTrack() {
        val playback = uiState.value.playback
        val title = playback.currentTitle
        val directCloudId = playback.currentCloudSongId
        val activeSort = _commentsState.value.sortMode

        viewModelScope.launch {
            _commentsState.value = CommentsUiState(
                songId = directCloudId,
                songTitle = title,
                sortMode = activeSort,
                isLoading = true,
            )
            val resolvedId = directCloudId ?: matchNeteaseSongId(
                title = title,
                artist = playback.currentArtist,
                targetDurationMs = uiState.value.currentSong?.durationMs ?: playbackProgress.value.durationMs,
            )
            if (resolvedId == null) {
                _commentsState.update { it.copy(isLoading = false) }
                _messages.tryEmit("未在网易云匹配到该曲目的评论")
                return@launch
            }
            runCatching {
                neteaseRepository.loadSongComments(
                    songId = resolvedId,
                    sortMode = activeSort,
                    pageNo = 1,
                    limit = 25,
                )
            }
                .onSuccess { page ->
                    _commentsState.value = CommentsUiState(
                        songId = resolvedId,
                        songTitle = title,
                        totalCount = page.totalCount,
                        sortMode = activeSort,
                        hotComments = page.hotComments,
                        latestComments = page.latestComments,
                        isLoading = false,
                        hasMore = page.hasMore,
                        pageNo = 1,
                        nextCursor = page.nextCursor,
                        nextReverseOffset = page.nextReverseOffset,
                    )
                }
                .onFailure { err ->
                    _commentsState.update { it.copy(isLoading = false) }
                    _messages.tryEmit("评论加载失败：${err.localizedMessage ?: "网络异常"}")
                }
        }
    }

    fun setCommentSortMode(mode: CommentSortMode) {
        val st = _commentsState.value
        if (st.sortMode == mode) return
        val sid = st.songId
        if (sid == null) {
            _commentsState.update { it.copy(sortMode = mode) }
            return
        }
        val knownTotal = st.totalCount
        viewModelScope.launch {
            _commentsState.update {
                it.copy(
                    sortMode = mode,
                    hotComments = emptyList(),
                    latestComments = emptyList(),
                    isLoading = true,
                    isLoadingMore = false,
                    hasMore = false,
                    pageNo = 1,
                    nextCursor = null,
                    nextReverseOffset = null,
                )
            }
            runCatching {
                neteaseRepository.loadSongComments(
                    songId = sid,
                    sortMode = mode,
                    pageNo = 1,
                    limit = 25,
                    knownTotal = knownTotal,
                )
            }
                .onSuccess { page ->
                    if (_commentsState.value.sortMode != mode || _commentsState.value.songId != sid) return@onSuccess
                    _commentsState.update { cur ->
                        cur.copy(
                            totalCount = page.totalCount.takeIf { it > 0L } ?: cur.totalCount,
                            hotComments = page.hotComments,
                            latestComments = page.latestComments,
                            isLoading = false,
                            hasMore = page.hasMore,
                            pageNo = 1,
                            nextCursor = page.nextCursor,
                            nextReverseOffset = page.nextReverseOffset,
                        )
                    }
                }
                .onFailure { err ->
                    if (_commentsState.value.sortMode != mode) return@onFailure
                    _commentsState.update { it.copy(isLoading = false) }
                    _messages.tryEmit("切换排序失败：${err.localizedMessage ?: "网络异常"}")
                }
        }
    }

    fun loadMoreComments() {
        val st = _commentsState.value
        val sid = st.songId ?: return
        if (st.isLoading || st.isLoadingMore || !st.hasMore) return
        val targetMode = st.sortMode
        val nextPage = st.pageNo + 1
        viewModelScope.launch {
            _commentsState.update { it.copy(isLoadingMore = true) }
            runCatching {
                neteaseRepository.loadSongComments(
                    songId = sid,
                    sortMode = targetMode,
                    pageNo = nextPage,
                    limit = 25,
                    cursor = st.nextCursor,
                    knownTotal = st.totalCount,
                    reverseOffset = st.nextReverseOffset,
                )
            }
                .onSuccess { page ->
                    _commentsState.update { cur ->
                        if (cur.sortMode != targetMode || cur.songId != sid) return@update cur
                        val existingIds = cur.latestComments.mapTo(HashSet()) { it.commentId }
                        val fresh = page.latestComments.filter { it.commentId <= 0L || it.commentId !in existingIds }
                        cur.copy(
                            latestComments = cur.latestComments + fresh,
                            hasMore = page.hasMore && fresh.isNotEmpty(),
                            isLoadingMore = false,
                            pageNo = nextPage,
                            nextCursor = page.nextCursor,
                            nextReverseOffset = page.nextReverseOffset,
                        )
                    }
                }
                .onFailure {
                    _commentsState.update { it.copy(isLoadingMore = false) }
                }
        }
    }

    fun selectReplyTarget(comment: NeteaseComment?) {
        _commentsState.update { it.copy(replyTarget = comment) }
    }

    fun toggleCommentLike(comment: NeteaseComment) {
        val st = _commentsState.value
        val sid = st.songId ?: return
        if (comment.commentId <= 0L) return
        if (!neteaseRepository.hasSavedSession() || _cloudState.value.account == null) {
            _messages.tryEmit("请先登录网易云音乐账号后再点赞")
            return
        }
        if (comment.commentId in st.likingCommentIds) return

        val targetLike = !comment.liked
        val delta = if (targetLike) 1L else -1L

        fun applyToggle(list: List<NeteaseComment>, liked: Boolean, diff: Long): List<NeteaseComment> =
            list.map { item ->
                if (item.commentId == comment.commentId) {
                    item.copy(
                        liked = liked,
                        likedCount = (item.likedCount + diff).coerceAtLeast(0L),
                    )
                } else {
                    item
                }
            }

        _commentsState.update { cur ->
            cur.copy(
                hotComments = applyToggle(cur.hotComments, targetLike, delta),
                latestComments = applyToggle(cur.latestComments, targetLike, delta),
                likingCommentIds = cur.likingCommentIds + comment.commentId,
            )
        }

        viewModelScope.launch {
            runCatching { neteaseRepository.setCommentLike(sid, comment.commentId, targetLike) }
                .onSuccess {
                    _commentsState.update { cur ->
                        cur.copy(likingCommentIds = cur.likingCommentIds - comment.commentId)
                    }
                }
                .onFailure { err ->
                    _commentsState.update { cur ->
                        cur.copy(
                            hotComments = applyToggle(cur.hotComments, !targetLike, -delta),
                            latestComments = applyToggle(cur.latestComments, !targetLike, -delta),
                            likingCommentIds = cur.likingCommentIds - comment.commentId,
                        )
                    }
                    val reason = if (err is com.nexuspyr.musicpro.cloud.NeteaseApiException && err.code == 301) {
                        "请先登录网易云音乐账号"
                    } else {
                        err.localizedMessage ?: "网络异常"
                    }
                    _messages.tryEmit("点赞失败：$reason")
                }
        }
    }

    fun submitComment(rawText: String, onSuccess: () -> Unit = {}) {
        val content = rawText.trim()
        if (content.isEmpty()) return
        val st = _commentsState.value
        if (st.isSubmitting) return
        val sid = st.songId
        if (sid == null) {
            _messages.tryEmit("未匹配到网易云歌曲，暂无法评论")
            return
        }
        val account = _cloudState.value.account
        if (!neteaseRepository.hasSavedSession() || account == null) {
            _messages.tryEmit("请先登录网易云音乐账号后再发表评论")
            return
        }
        val replyTarget = st.replyTarget

        viewModelScope.launch {
            _commentsState.update { it.copy(isSubmitting = true) }
            runCatching {
                neteaseRepository.postSongComment(
                    songId = sid,
                    content = content,
                    replyToCommentId = replyTarget?.commentId,
                )
            }
                .onSuccess { serverComment ->
                    val newComment = (serverComment ?: NeteaseComment(
                        commentId = System.currentTimeMillis(),
                        userName = account.nickname,
                        avatarUrl = account.avatarUrl,
                        content = content,
                        timeStr = "刚刚",
                        likedCount = 0L,
                        liked = false,
                    )).let { c ->
                        c.copy(
                            userName = c.userName.takeUnless { it == "云村乐迷" } ?: account.nickname,
                            avatarUrl = c.avatarUrl.ifBlank { account.avatarUrl },
                            timeStr = c.timeStr.ifBlank { "刚刚" },
                            repliedUser = c.repliedUser ?: replyTarget?.userName,
                            repliedContent = c.repliedContent ?: replyTarget?.content,
                        )
                    }
                    _commentsState.update { cur ->
                        cur.copy(
                            totalCount = cur.totalCount + 1L,
                            latestComments = listOf(newComment) + cur.latestComments,
                            isSubmitting = false,
                            replyTarget = null,
                        )
                    }
                    _messages.tryEmit(if (replyTarget != null) "回复已发布" else "评论已发布")
                    onSuccess()
                }
                .onFailure { err ->
                    _commentsState.update { it.copy(isSubmitting = false) }
                    val reason = if (err is com.nexuspyr.musicpro.cloud.NeteaseApiException && err.code == 301) {
                        "请先登录网易云音乐账号"
                    } else {
                        err.localizedMessage ?: "网络异常"
                    }
                    _messages.tryEmit("发布失败：$reason")
                }
        }
    }

    fun logoutNetease() {
        viewModelScope.launch {
            neteaseRepository.logout()
            _cloudState.update {
                it.copy(
                    account = null,
                    likedIds = emptySet(),
                    dailyRecommend = emptyList(),
                    userPlaylists = emptyList(),
                    selectedCollectionTitle = null,
                    selectedCollectionTracks = emptyList(),
                )
            }
            _messages.tryEmit("已退出网易云账号并清除加密凭证")
        }
    }

    // ================= ARTWORK & NETEASE-POWERED LYRICS =================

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

    /**
     * Loads bilingual synced lyrics directly from NetEase Cloud Music.
     * For local tracks without a sidecar `.lrc`, automatically matches the track on NetEase.
     */
    suspend fun loadCurrentLyrics(localSong: Song?, cloudSongId: Long?): ParsedLyrics {
        if (cloudSongId != null) {
            return runCatching { neteaseRepository.loadCloudLyrics(cloudSongId) }
                .getOrDefault(ParsedLyrics(emptyList(), false))
        }
        if (localSong != null) {
            val localLyrics = repository.loadLyrics(localSong)
            if (localLyrics.lines.isNotEmpty()) return localLyrics
            val matchedId = matchNeteaseSongId(localSong.title, localSong.artist, localSong.durationMs)
            if (matchedId != null) {
                return runCatching { neteaseRepository.loadCloudLyrics(matchedId) }
                    .getOrDefault(ParsedLyrics(emptyList(), false))
            }
        }
        return ParsedLyrics(emptyList(), false)
    }

    private suspend fun matchNeteaseSongId(
        title: String,
        artist: String,
        targetDurationMs: Long = 0L,
    ): Long? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || cleanTitle == "准备播放" || cleanTitle == "未知歌曲") return null
        val cleanArtist = artist.takeIf {
            it.isNotBlank() && it != "未知艺术家" && !it.startsWith("点击曲库")
        }.orEmpty()
        val query = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
        return runCatching {
            val candidates = neteaseRepository.searchTracks(query).ifEmpty {
                if (cleanArtist.isNotBlank()) neteaseRepository.searchTracks(cleanTitle) else emptyList()
            }
            pickBestTrackMatch(candidates, cleanTitle, cleanArtist, targetDurationMs)?.id
        }.getOrNull()
    }

    private fun pickBestTrackMatch(
        candidates: List<NeteaseTrack>,
        title: String,
        artist: String,
        targetDurationMs: Long,
    ): NeteaseTrack? {
        if (candidates.isEmpty()) return null
        if (targetDurationMs <= 0L) return candidates.first()

        // Prefer candidates whose duration is closest to the local audio file to avoid Live/Remix/Cover desync
        val normTitle = title.lowercase()
        val normArtist = artist.lowercase()
        return candidates.minByOrNull { c ->
            val durationDiffMs = kotlin.math.abs(c.durationMs - targetDurationMs)
            var penalty = durationDiffMs
            if (!c.title.lowercase().contains(normTitle) && !normTitle.contains(c.title.lowercase())) {
                penalty += 30_000L
            }
            if (normArtist.isNotBlank() &&
                !c.artist.lowercase().contains(normArtist) &&
                !normArtist.contains(c.artist.lowercase())
            ) {
                penalty += 15_000L
            }
            penalty
        }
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
