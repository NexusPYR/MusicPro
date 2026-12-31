package com.nexuspyr.musicpro

import android.app.Application
import com.nexuspyr.musicpro.cloud.NeteaseRepository
import com.nexuspyr.musicpro.cloud.SecureSessionStore
import com.nexuspyr.musicpro.data.local.MusicDatabase
import com.nexuspyr.musicpro.data.local.UserPreferences
import com.nexuspyr.musicpro.data.repository.MediaStoreScanner
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import com.nexuspyr.musicpro.ui.lyrics.FloatingLyricsOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MusicProApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: MusicRepository
        private set

    lateinit var neteaseRepository: NeteaseRepository
        private set

    lateinit var playbackController: PlaybackController
        private set

    lateinit var floatingLyricsManager: FloatingLyricsOverlayManager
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
        neteaseRepository = NeteaseRepository(
            sessionStore = SecureSessionStore(this),
        )
        playbackController = PlaybackController(
            context = this,
            onLocalSongStarted = { songId ->
                appScope.launch { repository.recordPlayback(songId) }
            },
        )
        playbackController.connect()

        floatingLyricsManager = FloatingLyricsOverlayManager(
            context = this,
            repository = repository,
            neteaseRepository = neteaseRepository,
            playbackController = playbackController,
        )
        floatingLyricsManager.start()
    }
}
