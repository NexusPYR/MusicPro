package com.nexuspyr.musicpro.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    @Test
    fun `parses multi-timestamp LRC lines in chronological order and finds active line`() {
        val raw = """
            [ti:Demo Song]
            [ar:Tester]
            [00:12.50][01:02.00]Chorus Line
            [00:05.00]Intro Line
            [00:30.250]Verse Line
        """.trimIndent()

        val parsed = LyricsParser.parse(raw)
        assertTrue(parsed.isSynced)
        assertEquals(4, parsed.lines.size)
        assertEquals(5_000L, parsed.lines[0].timeMs)
        assertEquals("Intro Line", parsed.lines[0].text)
        assertEquals(12_500L, parsed.lines[1].timeMs)
        assertEquals(30_250L, parsed.lines[2].timeMs)
        assertEquals(62_000L, parsed.lines[3].timeMs)

        assertEquals(-1, LyricsParser.findActiveLineIndex(parsed, 1_000L))
        assertEquals(0, LyricsParser.findActiveLineIndex(parsed, 5_000L))
        assertEquals(1, LyricsParser.findActiveLineIndex(parsed, 20_000L))
        assertEquals(2, LyricsParser.findActiveLineIndex(parsed, 35_000L))
        assertEquals(3, LyricsParser.findActiveLineIndex(parsed, 90_000L))
    }

    @Test
    fun `falls back to unsynced lines for plain lyrics text`() {
        val parsed = LyricsParser.parse("First line\n\nSecond line")
        assertFalse(parsed.isSynced)
        assertEquals(2, parsed.lines.size)
        assertEquals(-1, LyricsParser.findActiveLineIndex(parsed, 10_000L))
    }

    @Test
    fun `aligns bilingual translation lines within timestamp tolerance`() {
        val lrc = "[00:10.00]Hello world\n[00:20.50]Second line"
        val tlyric = "[00:10.08]你好世界\n[00:20.50]第二行"
        val parsed = LyricsParser.parse(lrc, tlyric)
        assertTrue(parsed.isSynced)
        assertEquals("你好世界", parsed.lines[0].translation)
        assertEquals("第二行", parsed.lines[1].translation)
    }

    @Test
    fun `applies standard LRC global offset tag to synced timestamps`() {
        val lrc = """
            [offset:1500]
            [00:10.00]Line One
            [00:01.00]Early Clamped
        """.trimIndent()
        val parsed = LyricsParser.parse(lrc)
        assertTrue(parsed.isSynced)
        assertEquals(0L, parsed.lines[0].timeMs)
        assertEquals(8_500L, parsed.lines[1].timeMs)
    }
}
