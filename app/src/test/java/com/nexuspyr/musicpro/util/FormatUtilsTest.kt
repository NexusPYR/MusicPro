package com.nexuspyr.musicpro.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun `formats durations for zero, mm-ss, and h-mm-ss`() {
        assertEquals("00:00", FormatUtils.formatDuration(-500L))
        assertEquals("00:00", FormatUtils.formatDuration(0L))
        assertEquals("03:45", FormatUtils.formatDuration(225_000L))
        assertEquals("1:05:09", FormatUtils.formatDuration(3_909_000L))
    }

    @Test
    fun `formats file sizes accurately`() {
        assertEquals("0 B", FormatUtils.formatFileSize(0L))
        assertEquals("512 B", FormatUtils.formatFileSize(512L))
        assertEquals("1.50 KB", FormatUtils.formatFileSize(1536L))
        assertEquals("4.00 MB", FormatUtils.formatFileSize(4L * 1024L * 1024L))
    }

    @Test
    fun `filters short clips and recording folders when enabled`() {
        assertTrue(
            FormatUtils.shouldExcludeAudio(
                filePath = "/storage/emulated/0/Music/Recordings/voice.mp3",
                title = "Note",
                durationMs = 120_000L,
                minDurationSec = 60,
                excludeRecordings = true,
            ),
        )
        assertTrue(
            FormatUtils.shouldExcludeAudio(
                filePath = "/storage/emulated/0/Music/ringtone.mp3",
                title = "Short Clip",
                durationMs = 15_000L,
                minDurationSec = 60,
                excludeRecordings = true,
            ),
        )
        assertFalse(
            FormatUtils.shouldExcludeAudio(
                filePath = "/storage/emulated/0/Music/Albums/song.flac",
                title = "Nocturne",
                durationMs = 245_000L,
                minDurationSec = 60,
                excludeRecordings = true,
            ),
        )
    }
}
