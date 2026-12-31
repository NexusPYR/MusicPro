package com.nexuspyr.musicpro.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSyncDiffTest {

    @Test
    fun `incremental sync preserves favorite and playCount while removing deleted tracks`() {
        val existing = listOf(
            CachedTrackState(
                id = 1L,
                title = "Old Title",
                artist = "Artist A",
                album = "Album A",
                uriString = "content://media/1",
                durationMs = 200_000L,
                fileSizeBytes = 4_000_000L,
                filePath = "/music/1.mp3",
                dateAddedSec = 100L,
                isFavorite = true,
                playCount = 7,
                lastPlayedAt = 9999L,
            ),
            CachedTrackState(
                id = 2L,
                title = "Unchanged",
                artist = "Artist B",
                album = "Album B",
                uriString = "content://media/2",
                durationMs = 180_000L,
                fileSizeBytes = 3_000_000L,
                filePath = "/music/2.mp3",
                dateAddedSec = 101L,
                isFavorite = false,
                playCount = 2,
                lastPlayedAt = 8888L,
            ),
            CachedTrackState(
                id = 3L,
                title = "Deleted Song",
                artist = "Artist C",
                album = "Album C",
                uriString = "content://media/3",
                durationMs = 190_000L,
                fileSizeBytes = 3_500_000L,
                filePath = "/music/3.mp3",
                dateAddedSec = 102L,
                isFavorite = false,
                playCount = 0,
                lastPlayedAt = 0L,
            ),
        )

        val scanned = listOf(
            // Track 1 metadata updated
            ScannedTrackRecord(
                id = 1L,
                title = "Renamed Title",
                artist = "Artist A",
                album = "Album A",
                uriString = "content://media/1",
                durationMs = 200_000L,
                fileSizeBytes = 4_000_000L,
                filePath = "/music/1.mp3",
                dateAddedSec = 100L,
            ),
            // Track 2 completely unchanged -> should NOT be written back
            ScannedTrackRecord(
                id = 2L,
                title = "Unchanged",
                artist = "Artist B",
                album = "Album B",
                uriString = "content://media/2",
                durationMs = 180_000L,
                fileSizeBytes = 3_000_000L,
                filePath = "/music/2.mp3",
                dateAddedSec = 101L,
            ),
            // Track 4 is brand new
            ScannedTrackRecord(
                id = 4L,
                title = "New Track",
                artist = "Artist D",
                album = "Album D",
                uriString = "content://media/4",
                durationMs = 240_000L,
                fileSizeBytes = 8_000_000L,
                filePath = "/music/4.flac",
                dateAddedSec = 200L,
            ),
        )

        val diff = MusicSyncDiff.compute(existing = existing, scanned = scanned, removeMissing = true)

        assertEquals(1, diff.addedCount)
        assertEquals(1, diff.removedCount)
        assertEquals(listOf(3L), diff.toDeleteIds)
        assertEquals(2, diff.toUpsert.size)

        val updatedOne = diff.toUpsert.first { it.id == 1L }
        assertEquals("Renamed Title", updatedOne.title)
        assertTrue(updatedOne.isFavorite)
        assertEquals(7, updatedOne.playCount)
        assertEquals(9999L, updatedOne.lastPlayedAt)

        val insertedFour = diff.toUpsert.first { it.id == 4L }
        assertEquals("New Track", insertedFour.title)
        assertEquals(false, insertedFour.isFavorite)
    }

    @Test
    fun `folder import with removeMissing false keeps existing tracks`() {
        val existing = listOf(
            CachedTrackState(
                id = 10L,
                title = "Device Track",
                artist = "A",
                album = "B",
                uriString = "content://media/10",
                durationMs = 120_000L,
                fileSizeBytes = 2_000_000L,
                filePath = "/music/10.mp3",
                dateAddedSec = 50L,
                isFavorite = true,
                playCount = 1,
                lastPlayedAt = 500L,
            ),
        )
        val folderTracks = listOf(
            ScannedTrackRecord(
                id = -100L,
                title = "SAF Track",
                artist = "C",
                album = "D",
                uriString = "content://saf/100",
                durationMs = 210_000L,
                fileSizeBytes = 5_000_000L,
                filePath = "/saf/100.flac",
                dateAddedSec = 60L,
            ),
        )

        val diff = MusicSyncDiff.compute(existing = existing, scanned = folderTracks, removeMissing = false)
        assertEquals(1, diff.addedCount)
        assertEquals(0, diff.removedCount)
        assertTrue(diff.toDeleteIds.isEmpty())
    }
}
