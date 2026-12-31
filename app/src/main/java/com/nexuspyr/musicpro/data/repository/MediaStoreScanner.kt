package com.nexuspyr.musicpro.data.repository

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.documentfile.provider.DocumentFile
import com.nexuspyr.musicpro.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class MediaStoreScanner(private val context: Context) {

    // Bounded 20 MB in-memory LRU cache storing Compose ImageBitmap directly (avoids repeated wrapping)
    private val coverCache = object : LruCache<String, ImageBitmap>(20 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
    }

    // Negative cache prevents repeatedly opening MediaMetadataRetriever on tracks without covers
    private val missingCoverIds = ConcurrentHashMap.newKeySet<Long>()

    // Limits parallel native thumbnail / retriever IO during 120Hz LazyColumn fling
    private val decodeSemaphore = Semaphore(permits = 3)

    suspend fun scanDeviceAudio(
        minDurationSec: Int,
        excludeRecordings: Boolean,
    ): List<ScannedTrackRecord> = withContext(Dispatchers.IO) {
        missingCoverIds.clear()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED,
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val tracks = mutableListOf<ScannedTrackRecord>()

        context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val title = cursor.getString(titleIdx)?.takeIf { it.isNotBlank() } ?: "未知歌曲"
                val artist = cursor.getString(artistIdx)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知艺术家"
                val album = cursor.getString(albumIdx)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知专辑"
                val durationMs = cursor.getLong(durationIdx)
                val sizeBytes = cursor.getLong(sizeIdx)
                val filePath = cursor.getString(dataIdx) ?: ""
                val dateAddedSec = cursor.getLong(dateIdx)

                if (FormatUtils.shouldExcludeAudio(
                        filePath = filePath,
                        title = title,
                        durationMs = durationMs,
                        minDurationSec = minDurationSec,
                        excludeRecordings = excludeRecordings,
                    )
                ) {
                    continue
                }

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                )
                tracks.add(
                    ScannedTrackRecord(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        uriString = contentUri.toString(),
                        durationMs = durationMs,
                        fileSizeBytes = sizeBytes,
                        filePath = filePath,
                        dateAddedSec = dateAddedSec,
                    ),
                )
            }
        }
        tracks
    }

    suspend fun scanFolderTree(
        treeUri: Uri,
        minDurationSec: Int,
        excludeRecordings: Boolean,
    ): List<ScannedTrackRecord> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val results = mutableListOf<ScannedTrackRecord>()
        traverseDocumentTree(root, results, minDurationSec, excludeRecordings)
        results
    }

    private fun traverseDocumentTree(
        dir: DocumentFile,
        out: MutableList<ScannedTrackRecord>,
        minDurationSec: Int,
        excludeRecordings: Boolean,
    ) {
        if (excludeRecordings && dir.name.equals("Recordings", ignoreCase = true)) return
        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                traverseDocumentTree(child, out, minDurationSec, excludeRecordings)
            } else {
                val name = child.name ?: continue
                if (!SUPPORTED_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) }) continue
                extractMetadataFromUri(child, minDurationSec, excludeRecordings)?.let(out::add)
            }
        }
    }

    private fun extractMetadataFromUri(
        file: DocumentFile,
        minDurationSec: Int,
        excludeRecordings: Boolean,
    ): ScannedTrackRecord? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, file.uri)
            val fallbackTitle = file.name?.substringBeforeLast('.') ?: "未知歌曲"
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "未知艺术家"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "未知专辑"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val path = file.uri.path ?: file.uri.toString()

            if (FormatUtils.shouldExcludeAudio(
                    filePath = path,
                    title = title,
                    durationMs = durationMs,
                    minDurationSec = minDurationSec,
                    excludeRecordings = excludeRecordings,
                )
            ) {
                return null
            }

            val stableId = -(file.uri.toString().hashCode().toLong().and(0x7FFFFFFFL) + 1L)
            ScannedTrackRecord(
                id = stableId,
                title = title,
                artist = artist,
                album = album,
                uriString = file.uri.toString(),
                durationMs = durationMs,
                fileSizeBytes = file.length().coerceAtLeast(0L),
                filePath = path,
                dateAddedSec = System.currentTimeMillis() / 1000L,
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun getCachedCover(songId: Long, targetPx: Int): ImageBitmap? {
        return coverCache.get("$songId:$targetPx")
    }

    suspend fun loadCoverImage(songId: Long, uri: Uri, targetPx: Int = 256): ImageBitmap? {
        val key = "$songId:$targetPx"
        coverCache.get(key)?.let { return it }
        if (songId in missingCoverIds) return null

        return decodeSemaphore.withPermit {
            coverCache.get(key)?.let { return@withPermit it }
            if (songId in missingCoverIds) return@withPermit null

            withContext(Dispatchers.IO) {
                val bitmap = loadViaSystemThumbnail(uri, targetPx)
                    ?: loadViaMetadataRetriever(uri, targetPx)
                if (bitmap != null) {
                    val img = bitmap.asImageBitmap()
                    coverCache.put(key, img)
                    img
                } else {
                    missingCoverIds.add(songId)
                    null
                }
            }
        }
    }

    private fun loadViaSystemThumbnail(uri: Uri, targetPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (uri.scheme != "content") return null
        return runCatching {
            context.contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)
        }.getOrNull()
    }

    private fun loadViaMetadataRetriever(uri: Uri, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val embedded = retriever.embeddedPicture ?: return null
            decodeSampledBitmap(embedded, targetPx)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadRawLyrics(filePath: String): String? = withContext(Dispatchers.IO) {
        if (filePath.isBlank()) return@withContext null
        runCatching {
            val audioFile = File(filePath)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.isFile && lrcFile.canRead()) {
                lrcFile.readText(Charsets.UTF_8)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun decodeSampledBitmap(bytes: ByteArray, reqSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= reqSize &&
            bounds.outHeight / (sampleSize * 2) >= reqSize
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    companion object {
        private val SUPPORTED_EXTENSIONS = listOf(".mp3", ".flac", ".wav", ".m4a", ".ogg", ".aac")
    }
}
