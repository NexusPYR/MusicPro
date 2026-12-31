package com.nexuspyr.musicpro

import android.app.Application
import com.nexuspyr.musicpro.data.local.MusicDatabase
import com.nexuspyr.musicpro.data.local.UserPreferences
import com.nexuspyr.musicpro.data.repository.MediaStoreScanner
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MusicProApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: MusicRepository
        private set

    lateinit var playbackController: PlaybackController
        private set

    override fun onCreate() {
        super.onCreate()
        val database = MusicDatabase.getInstance(this)
        val scanner = MediaStoreScanner(this)
        val preferences = UserPreferences(this)
        repository = MusicRepository(
            songDao = database.songDao(),
            scanner = scanner,
            preferences = preferences,
        )
        playbackController = PlaybackController(
            context = this,
            onSongStarted = { songId ->
                appScope.launch { repository.recordPlayback(songId) }
            },
        )
        playbackController.connect()
    }
}
