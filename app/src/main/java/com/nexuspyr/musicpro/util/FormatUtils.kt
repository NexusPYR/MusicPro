package com.nexuspyr.musicpro.util

import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "00:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val group = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(group.toDouble())
        return if (group == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.2f %s", value, units[group])
        }
    }

    fun shouldExcludeAudio(
        filePath: String,
        title: String,
        durationMs: Long,
        minDurationSec: Int,
        excludeRecordings: Boolean,
    ): Boolean {
        if (durationMs < minDurationSec * 1000L) return true
        if (!excludeRecordings) return false
        val normalizedPath = filePath.replace('\\', '/')
        if (normalizedPath.contains("/Recordings/", ignoreCase = true) ||
            normalizedPath.contains("/CallRecord", ignoreCase = true)
        ) {
            return true
        }
        return title.contains("录音", ignoreCase = true) ||
            title.contains("通话", ignoreCase = true) ||
            title.contains("电话", ignoreCase = true)
    }
}
