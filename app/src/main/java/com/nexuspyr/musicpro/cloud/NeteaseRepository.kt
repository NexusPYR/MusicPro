package com.nexuspyr.musicpro.cloud

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.nexuspyr.musicpro.util.LyricsParser
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * Coordinates encrypted NetEase session persistence, discovery/search/comments/lyrics APIs,
 * and bounded remote artwork caching.
 */
class NeteaseRepository(
    private val sessionStore: SecureSessionStore,
) {
    @Volatile
    private var cachedCookie: String = sessionStore.readCookie()

    private val client = NeteaseClient(cookieProvider = { cachedCookie })

    // Bounded 20 MB in-memory cache for remote covers and avatars
    private val remoteImageCache = object : LruCache<String, ImageBitmap>(20 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
    }
    private val failedImageUrls = ConcurrentHashMap.newKeySet<String>()
    private val imageSemaphore = Semaphore(permits = 4)

    fun hasSavedSession(): Boolean = cachedCookie.contains("MUSIC_U=")

    suspend fun saveAndVerifyCookie(rawCookie: String): NeteaseAccount? = withContext(Dispatchers.IO) {
        val cleaned = rawCookie.trim()
        if (!cleaned.contains("MUSIC_U=")) return@withContext null
        cachedCookie = cleaned
        val account = runCatching { client.fetchAccountStatus() }.getOrNull()
        if (account != null) {
            sessionStore.saveCookie(cleaned)
        } else {
            cachedCookie = sessionStore.readCookie()
        }
        account
    }

    suspend fun restoreAccount(): NeteaseAccount? = withContext(Dispatchers.IO) {
        if (!hasSavedSession()) return@withContext null
        runCatching { client.fetchAccountStatus() }.getOrNull()
    }

    suspend fun loadDailyRecommendSongs(): List<NeteaseTrack> = withContext(Dispatchers.IO) {
        client.fetchDailyRecommendSongs()
    }

    suspend fun loadRecommendedPlaylists(): List<NeteasePlaylist> = withContext(Dispatchers.IO) {
        client.fetchRecommendedPlaylists()
    }

    suspend fun loadUserPlaylists(userId: Long): List<NeteasePlaylist> = withContext(Dispatchers.IO) {
        client.fetchUserPlaylists(userId)
    }

    suspend fun loadPlaylistTracks(playlistId: Long): List<NeteaseTrack> = withContext(Dispatchers.IO) {
        client.fetchPlaylistTracks(playlistId)
    }

    suspend fun searchTracks(keywords: String): List<NeteaseTrack> = withContext(Dispatchers.IO) {
        client.searchSongs(keywords)
    }

    suspend fun searchPlaylists(keywords: String): List<NeteasePlaylist> = withContext(Dispatchers.IO) {
        client.searchPlaylists(keywords)
    }

    suspend fun loadHotSearch(): List<HotSearchWord> = withContext(Dispatchers.IO) {
        client.fetchHotSearch()
    }

    suspend fun resolveStream(
        songId: Long,
        quality: NeteaseAudioQuality = NeteaseAudioQuality.EXHIGH,
    ): NeteaseStreamInfo? = withContext(Dispatchers.IO) {
        client.fetchSongStream(songId, quality)
    }

    suspend fun loadCloudLyrics(songId: Long): ParsedLyrics = withContext(Dispatchers.IO) {
        val raw = client.fetchLyricsWithTranslation(songId)
        LyricsParser.parse(raw.lrc, raw.tlyric)
    }

    suspend fun loadSongComments(
        songId: Long,
        sortMode: CommentSortMode = CommentSortMode.HOT,
        pageNo: Int = 1,
        limit: Int = 25,
        cursor: String? = null,
        knownTotal: Long = 0L,
        reverseOffset: Int? = null,
    ): NeteaseCommentsPage =
        withContext(Dispatchers.IO) {
            client.fetchSongComments(
                songId = songId,
                sortMode = sortMode,
                pageNo = pageNo,
                limit = limit,
                cursor = cursor,
                knownTotal = knownTotal,
                reverseOffset = reverseOffset,
            )
        }

    suspend fun setCommentLike(songId: Long, commentId: Long, like: Boolean) = withContext(Dispatchers.IO) {
        client.setCommentLike(songId, commentId, like)
    }

    suspend fun postSongComment(
        songId: Long,
        content: String,
        replyToCommentId: Long? = null,
    ): NeteaseComment? = withContext(Dispatchers.IO) {
        client.postSongComment(songId, content, replyToCommentId)
    }

    suspend fun loadLikedSongIds(userId: Long): Set<Long> = withContext(Dispatchers.IO) {
        client.fetchLikedSongIds(userId)
    }

    suspend fun setSongLike(songId: Long, like: Boolean): Boolean = withContext(Dispatchers.IO) {
        client.setSongLike(songId, like)
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        client.logout()
        cachedCookie = ""
        sessionStore.clear()
    }

    fun getCachedRemoteImage(url: String, targetPx: Int): ImageBitmap? {
        if (url.isBlank()) return null
        return remoteImageCache.get("$url#$targetPx")
    }

    suspend fun loadRemoteImage(url: String, targetPx: Int = 256): ImageBitmap? {
        if (url.isBlank()) return null
        val cacheKey = "$url#$targetPx"
        remoteImageCache.get(cacheKey)?.let { return it }
        if (cacheKey in failedImageUrls) return null

        val sizedUrl = if (url.contains("music.126.net") && !url.contains("param=")) {
            val sep = if ('?' in url) '&' else '?'
            "$url${sep}param=${targetPx}y${targetPx}"
        } else {
            url
        }

        return imageSemaphore.withPermit {
            remoteImageCache.get(cacheKey)?.let { return@withPermit it }
            withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder().url(sizedUrl).build()
                    client.okHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val bytes = resp.body?.bytes() ?: return@use null
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                        var sample = 1
                        while (bounds.outWidth / (sample * 2) >= targetPx &&
                            bounds.outHeight / (sample * 2) >= targetPx
                        ) {
                            sample *= 2
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                    }
                }.getOrNull()?.also { img ->
                    remoteImageCache.put(cacheKey, img)
                } ?: run {
                    failedImageUrls.add(cacheKey)
                    null
                }
            }
        }
    }
}
