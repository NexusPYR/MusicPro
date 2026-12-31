package com.nexuspyr.musicpro.data.repository

/**
 * Pure Kotlin metadata snapshot decoupled from Android Uri for deterministic unit testing.
 */
data class ScannedTrackRecord(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val uriString: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val filePath: String,
    val dateAddedSec: Long,
)

data class CachedTrackState(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val uriString: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val filePath: String,
    val dateAddedSec: Long,
    val isFavorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class SyncDiffResult(
    val toUpsert: List<CachedTrackState>,
    val toDeleteIds: List<Long>,
    val addedCount: Int,
    val removedCount: Int,
)

/**
 * Computes an incremental diff between existing Room rows and a fresh MediaStore/SAF scan.
 * Preserves user-owned fields ([CachedTrackState.isFavorite], [CachedTrackState.playCount],
 * [CachedTrackState.lastPlayedAt]) across rescans and only writes changed or new rows.
 */
object MusicSyncDiff {

    fun compute(
        existing: List<CachedTrackState>,
        scanned: List<ScannedTrackRecord>,
        removeMissing: Boolean = true,
    ): SyncDiffResult {
        val existingById = existing.associateBy { it.id }
        val scannedIds = HashSet<Long>(scanned.size)
        val toUpsert = mutableListOf<CachedTrackState>()
        var addedCount = 0

        for (track in scanned) {
            if (!scannedIds.add(track.id)) continue
            val old = existingById[track.id]
            if (old == null) {
                addedCount++
                toUpsert.add(
                    CachedTrackState(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        uriString = track.uriString,
                        durationMs = track.durationMs,
                        fileSizeBytes = track.fileSizeBytes,
                        filePath = track.filePath,
                        dateAddedSec = track.dateAddedSec,
                        isFavorite = false,
                        playCount = 0,
                        lastPlayedAt = 0L,
                    ),
                )
            } else {
                val merged = old.copy(
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    uriString = track.uriString,
                    durationMs = track.durationMs,
                    fileSizeBytes = track.fileSizeBytes,
                    filePath = track.filePath,
                    dateAddedSec = track.dateAddedSec,
                )
                if (merged != old) {
                    toUpsert.add(merged)
                }
            }
        }

        val toDeleteIds = if (removeMissing) {
            existing.asSequence()
                .map { it.id }
                .filter { it !in scannedIds }
                .toList()
        } else {
            emptyList()
        }

        return SyncDiffResult(
            toUpsert = toUpsert,
            toDeleteIds = toDeleteIds,
            addedCount = addedCount,
            removedCount = toDeleteIds.size,
        )
    }
}
