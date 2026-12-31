package com.nexuspyr.musicpro.data.local

import android.net.Uri
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nexuspyr.musicpro.data.model.Song

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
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
) {
    fun toDomain(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        uri = Uri.parse(uriString),
        durationMs = durationMs,
        fileSizeBytes = fileSizeBytes,
        filePath = filePath,
        dateAddedSec = dateAddedSec,
        isFavorite = isFavorite,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
    )

    companion object {
        fun fromDomain(song: Song): SongEntity = SongEntity(
            id = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            uriString = song.uri.toString(),
            durationMs = song.durationMs,
            fileSizeBytes = song.fileSizeBytes,
            filePath = song.filePath,
            dateAddedSec = song.dateAddedSec,
            isFavorite = song.isFavorite,
            playCount = song.playCount,
            lastPlayedAt = song.lastPlayedAt,
        )
    }
}
