package com.nexuspyr.musicpro.data.repository

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.data.local.SongDao
import com.nexuspyr.musicpro.data.local.SongEntity
import com.nexuspyr.musicpro.data.local.UserPreferences
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.FloatingLyricsConfig
import com.nexuspyr.musicpro.data.model.ScanSummary
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.util.LyricsParser
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val songDao: SongDao,
    private val scanner: MediaStoreScanner,
    private val preferences: UserPreferences,
) {

    val songsFlow: Flow<List<Song>> = songDao.observeAllSongs().map { entities ->
        entities.map { it.toDomain() }
    }

    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow

    suspend fun syncDeviceLibrary(): ScanSummary {
        val start = System.currentTimeMillis()
        val settings = preferences.settingsFlow.first()
        val scanned = scanner.scanDeviceAudio(
            minDurationSec = settings.minDurationSec,
            excludeRecordings = settings.excludeRecordings,
        )
        val existing = songDao.getAllSongsSnapshot().map { it.toCachedState() }
        val existingMediaStore = existing.filter { it.id > 0L }
        val diff = MusicSyncDiff.compute(
            existing = existingMediaStore,
            scanned = scanned,
            removeMissing = true,
        )
        if (diff.toUpsert.isNotEmpty()) {
            songDao.upsertAll(diff.toUpsert.map { it.toEntity() })
        }
        if (diff.toDeleteIds.isNotEmpty()) {
            songDao.deleteByIds(diff.toDeleteIds)
        }
        val elapsed = System.currentTimeMillis() - start
        val total = songDao.getAllSongsSnapshot().size
        return ScanSummary(
            totalCount = total,
            addedCount = diff.addedCount,
            removedCount = diff.removedCount,
            elapsedMs = elapsed,
            source = "全盘曲库同步",
        )
    }

    suspend fun importFolder(treeUri: Uri): ScanSummary {
        val start = System.currentTimeMillis()
        val settings = preferences.settingsFlow.first()
        val scanned = scanner.scanFolderTree(
            treeUri = treeUri,
            minDurationSec = settings.minDurationSec,
            excludeRecordings = settings.excludeRecordings,
        )
        val existing = songDao.getAllSongsSnapshot().map { it.toCachedState() }
        val diff = MusicSyncDiff.compute(
            existing = existing,
            scanned = scanned,
            removeMissing = false,
        )
        if (diff.toUpsert.isNotEmpty()) {
            songDao.upsertAll(diff.toUpsert.map { it.toEntity() })
        }
        val elapsed = System.currentTimeMillis() - start
        val total = songDao.getAllSongsSnapshot().size
        return ScanSummary(
            totalCount = total,
            addedCount = diff.addedCount,
            removedCount = 0,
            elapsedMs = elapsed,
            source = "指定目录导入",
        )
    }

    suspend fun toggleFavorite(song: Song) {
        songDao.updateFavorite(song.id, !song.isFavorite)
    }

    suspend fun setFavorites(songIds: List<Long>, isFavorite: Boolean) {
        if (songIds.isNotEmpty()) {
            songDao.updateFavorites(songIds, isFavorite)
        }
    }

    suspend fun removeSongs(songIds: List<Long>) {
        if (songIds.isNotEmpty()) {
            songDao.deleteByIds(songIds)
        }
    }

    suspend fun recordPlayback(songId: Long) {
        songDao.recordPlayback(songId, System.currentTimeMillis())
    }

    suspend fun getSongById(songId: Long): Song? = songDao.getSongById(songId)?.toDomain()

    fun getCachedCover(songId: Long, targetPx: Int): ImageBitmap? =
        scanner.getCachedCover(songId, targetPx)

    suspend fun loadCover(songId: Long, uri: Uri, targetPx: Int = 256): ImageBitmap? =
        scanner.loadCoverImage(songId, uri, targetPx)

    suspend fun loadLyrics(song: Song): ParsedLyrics {
        val raw = scanner.loadRawLyrics(song.filePath)
        return LyricsParser.parse(raw)
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun setGlassIntensity(intensity: Float) = preferences.setGlassIntensity(intensity)
    suspend fun setGlassBlur(blur: Float) = preferences.setGlassBlur(blur)
    suspend fun setPauseOnUnplug(enabled: Boolean) = preferences.setPauseOnUnplug(enabled)
    suspend fun setAutoResumeOnFocus(enabled: Boolean) = preferences.setAutoResumeOnFocus(enabled)
    suspend fun setExcludeRecordings(enabled: Boolean) = preferences.setExcludeRecordings(enabled)
    suspend fun setMinDurationSec(seconds: Int) = preferences.setMinDurationSec(seconds)
    suspend fun setNeteaseQuality(quality: NeteaseAudioQuality) = preferences.setNeteaseQuality(quality)
    suspend fun updateFloatingLyrics(config: FloatingLyricsConfig) = preferences.updateFloatingLyrics(config)

    private fun SongEntity.toCachedState(): CachedTrackState = CachedTrackState(
        id = id,
        title = title,
        artist = artist,
        album = album,
        uriString = uriString,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        filePath = filePath,
        dateAddedSec = dateAddedSec,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
    )

    private fun CachedTrackState.toEntity(): SongEntity = SongEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        uriString = uriString,
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        filePath = filePath,
        dateAddedSec = dateAddedSec,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
    )
}
