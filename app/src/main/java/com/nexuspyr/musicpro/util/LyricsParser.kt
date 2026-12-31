package com.nexuspyr.musicpro.util

import androidx.compose.runtime.Immutable
import kotlin.math.abs

@Immutable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null,
)

@Immutable
data class ParsedLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
)

/**
 * Pure Kotlin LRC lyrics parser with:
 * - `[offset:±ms]` global timeline offset support
 * - multi-timestamp line expansion & chronological sorting
 * - bilingual translation (`tlyric`) alignment
 * - plain-text fallback
 */
object LyricsParser {

    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG_REGEX = Regex("""^\[offset\s*:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)

    fun parse(rawText: String?, rawTranslation: String? = null): ParsedLyrics {
        val main = parseSingle(rawText)
        if (!main.isSynced || rawTranslation.isNullOrBlank()) return main

        val trans = parseSingle(rawTranslation)
        if (!trans.isSynced || trans.lines.isEmpty()) return main

        val merged = main.lines.map { line ->
            val matched = trans.lines.minByOrNull { abs(it.timeMs - line.timeMs) }
                ?.takeIf { abs(it.timeMs - line.timeMs) <= 300L && it.text != line.text }
            if (matched != null) line.copy(translation = matched.text) else line
        }
        return ParsedLyrics(lines = merged, isSynced = true)
    }

    private fun parseSingle(rawText: String?): ParsedLyrics {
        if (rawText.isNullOrBlank()) {
            return ParsedLyrics(emptyList(), isSynced = false)
        }

        // Standard LRC `[offset:ms]`: positive means lyrics appear earlier (subtract from timestamp)
        var globalOffsetMs = 0L
        for (rawLine in rawText.lineSequence()) {
            val m = OFFSET_TAG_REGEX.matchEntire(rawLine.trim())
            if (m != null) {
                globalOffsetMs = m.groupValues[1].toLongOrNull() ?: 0L
                break
            }
        }

        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        for (rawLine in rawText.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val matches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = TIME_TAG_REGEX.replace(trimmed, "").trim()
                if (lyricText.isEmpty()) continue
                for (match in matches) {
                    val minutes = match.groupValues[1].toLongOrNull() ?: continue
                    val seconds = match.groupValues[2].toLongOrNull() ?: continue
                    val fractionRaw = match.groupValues[3]
                    val millis = when (fractionRaw.length) {
                        0 -> 0L
                        1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                        2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                        else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                    }
                    val adjustedMs = (minutes * 60_000L + seconds * 1_000L + millis - globalOffsetMs)
                        .coerceAtLeast(0L)
                    syncedLines.add(LyricLine(timeMs = adjustedMs, text = lyricText))
                }
            } else if (!isMetadataTag(trimmed)) {
                plainLines.add(LyricLine(timeMs = 0L, text = trimmed))
            }
        }

        return if (syncedLines.isNotEmpty()) {
            ParsedLyrics(syncedLines.sortedBy { it.timeMs }, isSynced = true)
        } else {
            ParsedLyrics(plainLines, isSynced = false)
        }
    }

    /**
     * Binary search for the active lyric line index at [positionMs].
     * Returns -1 when playback is before the first timestamp or lyrics are unsynced/empty.
     */
    fun findActiveLineIndex(lyrics: ParsedLyrics, positionMs: Long): Int {
        if (!lyrics.isSynced || lyrics.lines.isEmpty()) return -1
        if (positionMs < lyrics.lines.first().timeMs) return -1

        var low = 0
        var high = lyrics.lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lyrics.lines[mid].timeMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    private fun isMetadataTag(line: String): Boolean {
        return line.startsWith("[") && line.endsWith("]") && line.contains(":")
    }
}
