package com.nexuspyr.musicpro.cloud

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit

/**
 * Direct HTTPS client for NetEase Cloud Music official endpoints.
 * Supports both authenticated sessions (daily recommendations, personal playlists, likes, VIP quality)
 * and unauthenticated discovery (online search, recommended playlists, lyrics, comments).
 */
class NeteaseClient(
    private val cookieProvider: () -> String,
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
) {
    private val deviceId: String = UUID.randomUUID().toString().replace("-", "").uppercase()

    fun fetchAccountStatus(): NeteaseAccount? {
        val json = post("/api/w/nuser/account/get", JSONObject(), authenticated = true)
        val profile = json.optJSONObject("profile") ?: return null
        val userId = profile.optLong("userId", 0L)
        if (userId <= 0L) return null
        return NeteaseAccount(
            userId = userId,
            nickname = profile.optString("nickname", "网易云用户"),
            avatarUrl = normalizeHttps(profile.optString("avatarUrl")),
            vipType = profile.optInt("vipType", json.optJSONObject("account")?.optInt("vipType", 0) ?: 0),
        )
    }

    fun fetchDailyRecommendSongs(): List<NeteaseTrack> {
        val json = post("/api/v3/discovery/recommend/songs", JSONObject(), authenticated = true)
        val data = json.optJSONObject("data")
        val dailySongs = data?.optJSONArray("dailySongs") ?: json.optJSONArray("recommend")
        return parseTrackList(dailySongs)
    }

    fun fetchRecommendedPlaylists(limit: Int = 12): List<NeteasePlaylist> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("offset", 0)
            .put("total", true)
            .put("n", 1000)
        val json = post("/api/personalized/playlist", payload, authenticated = false)
        val arr = json.optJSONArray("result") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id <= 0L) continue
                add(
                    NeteasePlaylist(
                        id = id,
                        name = obj.optString("name", "推荐歌单"),
                        coverUrl = normalizeHttps(obj.optString("picUrl")),
                        trackCount = obj.optInt("trackCount", 0),
                        creatorName = obj.optString("copywriter").ifBlank { "网易云推荐" },
                        playCount = obj.optLong("playCount", 0L),
                    ),
                )
            }
        }
    }

    fun fetchUserPlaylists(userId: Long, limit: Int = 60): List<NeteasePlaylist> {
        val payload = JSONObject()
            .put("uid", userId.toString())
            .put("limit", limit.toString())
            .put("offset", "0")
            .put("includeVideo", false)
        val json = post("/api/user/playlist", payload, authenticated = true)
        val arr = json.optJSONArray("playlist") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id <= 0L) continue
                add(
                    NeteasePlaylist(
                        id = id,
                        name = obj.optString("name", "未命名歌单"),
                        coverUrl = normalizeHttps(obj.optString("coverImgUrl")),
                        trackCount = obj.optInt("trackCount", 0),
                        creatorName = obj.optJSONObject("creator")?.optString("nickname").orEmpty(),
                        playCount = obj.optLong("playCount", 0L),
                    ),
                )
            }
        }
    }

    fun fetchPlaylistTracks(playlistId: Long, limit: Int = 100): List<NeteaseTrack> {
        val detailPayload = JSONObject()
            .put("id", playlistId.toString())
            .put("n", 0)
            .put("s", 0)
        val detail = post("/api/v6/playlist/detail", detailPayload, authenticated = true)
        val trackIds = detail.optJSONObject("playlist")?.optJSONArray("trackIds") ?: return emptyList()
        val count = minOf(trackIds.length(), limit)
        if (count == 0) return emptyList()

        val idObjects = JSONArray()
        for (i in 0 until count) {
            val tid = trackIds.optJSONObject(i)?.optLong("id", 0L) ?: 0L
            if (tid > 0L) idObjects.put(JSONObject().put("id", tid))
        }
        val songsResp = post(
            "/api/v3/song/detail",
            JSONObject().put("c", idObjects.toString()),
            authenticated = true,
        )
        return parseTrackList(songsResp.optJSONArray("songs"))
    }

    fun searchSongs(keywords: String, limit: Int = 30, offset: Int = 0): List<NeteaseTrack> {
        val query = keywords.trim()
        if (query.isEmpty()) return emptyList()
        val payload = JSONObject()
            .put("s", query)
            .put("type", 1)
            .put("limit", limit)
            .put("offset", offset)
            .put("total", true)
        val json = post("/api/cloudsearch/pc", payload, authenticated = true)
        val songs = json.optJSONObject("result")?.optJSONArray("songs")
        return parseTrackList(songs)
    }

    fun searchPlaylists(keywords: String, limit: Int = 25, offset: Int = 0): List<NeteasePlaylist> {
        val query = keywords.trim()
        if (query.isEmpty()) return emptyList()
        val payload = JSONObject()
            .put("s", query)
            .put("type", 1000)
            .put("limit", limit)
            .put("offset", offset)
            .put("total", true)
        val json = post("/api/cloudsearch/pc", payload, authenticated = true)
        val arr = json.optJSONObject("result")?.optJSONArray("playlists") ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id <= 0L) continue
                add(
                    NeteasePlaylist(
                        id = id,
                        name = obj.optString("name", "未命名歌单"),
                        coverUrl = normalizeHttps(obj.optString("coverImgUrl")),
                        trackCount = obj.optInt("trackCount", 0),
                        creatorName = obj.optJSONObject("creator")?.optString("nickname").orEmpty(),
                        playCount = obj.optLong("playCount", 0L),
                    ),
                )
            }
        }
    }

    fun fetchHotSearch(): List<HotSearchWord> {
        val json = runCatching {
            post("/api/hotsearchlist/get", JSONObject(), authenticated = false)
        }.getOrNull() ?: return emptyList()
        val arr = json.optJSONArray("data") ?: return emptyList()
        return buildList(minOf(arr.length(), 12)) {
            for (i in 0 until minOf(arr.length(), 12)) {
                val obj = arr.optJSONObject(i) ?: continue
                val word = obj.optString("searchWord").trim()
                if (word.isNotBlank()) {
                    add(HotSearchWord(word = word, content = obj.optString("content")))
                }
            }
        }
    }

    fun fetchSongStream(songId: Long, quality: NeteaseAudioQuality = NeteaseAudioQuality.EXHIGH): NeteaseStreamInfo? {
        val payload = JSONObject()
            .put("ids", "[$songId]")
            .put("level", quality.level)
            .put("encodeType", if (quality.isLosslessOrHigher) "flac" else "mp3")
            .apply {
                if (quality == NeteaseAudioQuality.SKY) put("immerseType", "c51")
            }

        val eapiResp = runCatching {
            post("/api/song/enhance/player/url/v1", JSONObject(payload.toString()), authenticated = true, useEapi = true)
        }.getOrNull()
        extractStream(eapiResp, quality.level)?.let { info ->
            if (!info.isTrial) return info
        }

        val weapiResp = runCatching {
            post("/api/song/enhance/player/url/v1", payload, authenticated = true, useEapi = false)
        }.getOrNull()
        return extractStream(weapiResp, quality.level) ?: extractStream(eapiResp, quality.level)
    }

    fun fetchLyricsWithTranslation(songId: Long): NeteaseLyricsRaw {
        val payload = JSONObject()
            .put("id", songId.toString())
            .put("lv", -1)
            .put("kv", -1)
            .put("tv", -1)
        val json = runCatching {
            post("/api/song/lyric", payload, authenticated = true, useEapi = false)
        }.getOrNull() ?: return NeteaseLyricsRaw(null, null)
        val lrc = json.optJSONObject("lrc")?.optString("lyric")?.takeIf { it.isNotBlank() }
        val tlyric = json.optJSONObject("tlyric")?.optString("lyric")?.takeIf { it.isNotBlank() }
        return NeteaseLyricsRaw(lrc = lrc, tlyric = tlyric)
    }

    fun fetchSongComments(songId: Long, limit: Int = 25, offset: Int = 0): NeteaseCommentsPage {
        val rid = "R_SO_4_$songId"
        val payload = JSONObject()
            .put("rid", rid)
            .put("limit", limit)
            .put("offset", offset)
            .put("beforeTime", 0)
        val json = post("/api/v1/resource/comments/$rid", payload, authenticated = true, useEapi = false)
        return NeteaseCommentsPage(
            totalCount = json.optLong("total", 0L),
            hotComments = if (offset == 0) parseCommentList(json.optJSONArray("hotComments")) else emptyList(),
            latestComments = parseCommentList(json.optJSONArray("comments")),
            hasMore = json.optBoolean("more", false),
        )
    }

    fun fetchLikedSongIds(userId: Long): Set<Long> {
        val json = runCatching {
            post("/api/song/like/get", JSONObject().put("uid", userId.toString()), authenticated = true)
        }.getOrNull() ?: return emptySet()
        val ids = json.optJSONArray("ids") ?: return emptySet()
        return buildSet(ids.length()) {
            for (i in 0 until ids.length()) {
                val id = ids.optLong(i, 0L)
                if (id > 0L) add(id)
            }
        }
    }

    fun setSongLike(songId: Long, like: Boolean): Boolean {
        val payload = JSONObject()
            .put("trackId", songId.toString())
            .put("like", like)
            .put("alg", "itembased")
            .put("time", "3")
        return runCatching {
            post("/api/radio/like", payload, authenticated = true)
            true
        }.getOrDefault(false)
    }

    fun logout() {
        runCatching { post("/api/logout", JSONObject(), authenticated = true) }
    }

    private fun parseCommentList(arr: JSONArray?): List<NeteaseComment> {
        if (arr == null) return emptyList()
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cid = obj.optLong("commentId", 0L)
                val user = obj.optJSONObject("user")
                val timeMs = obj.optLong("time", 0L)
                val timeStr = obj.optString("timeStr").takeIf { it.isNotBlank() }
                    ?: if (timeMs > 0L) formatter.format(Date(timeMs)) else ""
                val ip = obj.optJSONObject("ipLocation")?.optString("location").orEmpty()
                val replied = obj.optJSONArray("beReplied")?.optJSONObject(0)
                val repliedUser = replied?.optJSONObject("user")?.optString("nickname")?.takeIf { it.isNotBlank() }
                val repliedContent = replied?.optString("content")?.takeIf { it.isNotBlank() && it != "null" }
                add(
                    NeteaseComment(
                        commentId = cid,
                        userName = user?.optString("nickname")?.takeIf { it.isNotBlank() } ?: "云村乐迷",
                        avatarUrl = normalizeHttps(user?.optString("avatarUrl").orEmpty()),
                        content = obj.optString("content").trim(),
                        timeStr = timeStr,
                        likedCount = obj.optLong("likedCount", 0L),
                        ipLocation = ip,
                        repliedUser = repliedUser,
                        repliedContent = repliedContent,
                    ),
                )
            }
        }
    }

    private fun extractStream(resp: JSONObject?, requestedLevel: String): NeteaseStreamInfo? {
        val item = resp?.optJSONArray("data")?.optJSONObject(0) ?: return null
        val url = normalizeHttps(item.optString("url"))
        if (url.isBlank() || url == "null") return null
        val trialObj = item.optJSONObject("freeTrialInfo")
        val isTrial = trialObj != null
        val trialStartSec = trialObj?.optLong("start", 0L)?.coerceAtLeast(0L) ?: 0L
        return NeteaseStreamInfo(
            url = url,
            actualLevel = item.optString("level").ifBlank { requestedLevel },
            bitrate = item.optInt("br", 0),
            type = item.optString("type", "mp3"),
            sizeBytes = item.optLong("size", 0L),
            isTrial = isTrial,
            trialStartMs = trialStartSec * 1000L,
        )
    }

    private fun parseTrackList(arr: JSONArray?): List<NeteaseTrack> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                if (id <= 0L) continue
                val arArr = obj.optJSONArray("ar") ?: obj.optJSONArray("artists")
                val artistNames = buildList {
                    if (arArr != null) {
                        for (j in 0 until arArr.length()) {
                            arArr.optJSONObject(j)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }.joinToString(" / ").ifBlank { "未知艺术家" }
                val al = obj.optJSONObject("al") ?: obj.optJSONObject("album")
                add(
                    NeteaseTrack(
                        id = id,
                        title = obj.optString("name", "未知歌曲"),
                        artist = artistNames,
                        album = al?.optString("name")?.takeIf { it.isNotBlank() } ?: "未知专辑",
                        coverUrl = normalizeHttps(al?.optString("picUrl").orEmpty()),
                        durationMs = obj.optLong("dt", obj.optLong("duration", 0L)),
                        fee = obj.optInt("fee", 0),
                    ),
                )
            }
        }
    }

    private fun parseCookies(rawCookie: String): Map<String, String> {
        if (rawCookie.isBlank()) return emptyMap()
        val parsed = rawCookie.split(';')
            .map { it.trim() }
            .filter { '=' in it }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
            .filterValues { it.isNotBlank() }
        return if (!parsed["MUSIC_U"].isNullOrBlank()) {
            parsed.filterKeys { it != "MUSIC_A" }
        } else {
            parsed
        }
    }

    private fun post(
        apiPath: String,
        data: JSONObject,
        authenticated: Boolean,
        useEapi: Boolean = false,
    ): JSONObject {
        val cookies = if (authenticated) parseCookies(cookieProvider()) else emptyMap()
        val csrf = cookies["__csrf"].orEmpty()
        data.put("csrf_token", csrf).put("e_r", false)

        val formParams = if (useEapi) {
            val reqCounter = ThreadLocalRandom.current().nextInt(1000, 9999)
            data.put(
                "header",
                JSONObject()
                    .put("osver", "Microsoft-Windows-10-Professional-build-19045-64bit")
                    .put("deviceId", deviceId)
                    .put("os", "pc")
                    .put("appver", "3.1.17.204416")
                    .put("versioncode", "140")
                    .put("buildver", (System.currentTimeMillis() / 1000L).toString())
                    .put("resolution", "1920x1080")
                    .put("__csrf", csrf)
                    .put("channel", "netease")
                    .put("requestId", "${System.currentTimeMillis()}_$reqCounter")
                    .apply {
                        cookies["MUSIC_U"]?.let { put("MUSIC_U", it) }
                        cookies["NMTID"]?.let { put("NMTID", it) }
                    },
            )
            NeteaseCrypto.encryptEapi(apiPath, data.toString())
        } else {
            NeteaseCrypto.encryptWeapi(data.toString())
        }

        val origin = if (useEapi) EAPI_ORIGIN else WEB_ORIGIN
        val endpointUrl = origin + apiPath.replaceFirst("/api/", if (useEapi) "/eapi/" else "/weapi/")
        val cookieHeader = cookies.toMutableMap().apply {
            put("__remember_me", "true")
            put("os", "pc")
            put("appver", "3.1.17.204416")
            put("deviceId", deviceId)
        }.entries.joinToString("; ") { "${it.key}=${it.value}" }

        val formBody = FormBody.Builder().apply {
            formParams.forEach { (k, v) -> add(k, v) }
        }.build()

        val request = Request.Builder()
            .url(endpointUrl)
            .header("Referer", "https://music.163.com/")
            .header("User-Agent", DESKTOP_UA)
            .header("Cookie", cookieHeader)
            .post(formBody)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw NeteaseApiException(response.code, "HTTP ${response.code}")
            }
            val bodyStr = response.body?.string().orEmpty()
            val json = try {
                JSONObject(bodyStr)
            } catch (e: Exception) {
                throw IOException("服务器返回格式异常", e)
            }
            val code = json.optInt("code", 200)
            if (code != 200) {
                val msg = json.optString("message").ifBlank { json.optString("msg", "接口错误 $code") }
                throw NeteaseApiException(code, msg)
            }
            return json
        }
    }

    private fun normalizeHttps(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.startsWith("http://")) {
            "https://${trimmed.removePrefix("http://")}"
        } else {
            trimmed
        }
    }

    companion object {
        private const val WEB_ORIGIN = "https://music.163.com"
        private const val EAPI_ORIGIN = "https://interfacepc.music.163.com"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
