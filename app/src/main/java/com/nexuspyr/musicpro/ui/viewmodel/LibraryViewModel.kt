package com.nexuspyr.musicpro.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.ScanSummary
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

private data class FilterControls(
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val showFavoritesOnly: Boolean = false,
    val isMultiSelectMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isScanning: Boolean = false,
    val lastScanSummary: ScanSummary? = null,
)

class LibraryViewModel(
    private val repository: MusicRepository,
    val playbackController: PlaybackController,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterControls())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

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
            settings = settings,
            playback = playback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState(),
    )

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

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    suspend fun loadCover(songId: Long, uri: Uri, targetPx: Int = 512): Bitmap? =
        repository.loadCover(songId, uri, targetPx)

    suspend fun loadLyrics(song: Song): ParsedLyrics = repository.loadLyrics(song)

    class Factory(
        private val repository: MusicRepository,
        private val playbackController: PlaybackController,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository, playbackController) as T
        }
    }
}
