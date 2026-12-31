package com.nexuspyr.musicpro.ui.lyrics

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.nexuspyr.musicpro.cloud.NeteaseRepository
import com.nexuspyr.musicpro.data.model.FloatingLyricsConfig
import com.nexuspyr.musicpro.data.repository.MusicRepository
import com.nexuspyr.musicpro.player.PlaybackController
import com.nexuspyr.musicpro.util.LyricsParser
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Application-scoped status-bar / floating lyrics overlay controller.
 * - Automatically detects system status bar height (WindowInsets.Type.statusBars() + dimen fallback)
 *   and adapts to display cutouts (LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES).
 * - Immediately stops lyric marquee & lyric updates on pause, and automatically fades out and hides
 *   after 5 seconds of continuous pause; reappears smoothly upon resuming playback.
 * - Supports live WYSIWYG width, height, X/Y offset, text size, background alpha, touch-through lock,
 *   and direct finger dragging when unlocked.
 */
class FloatingLyricsOverlayManager(
    private val context: Context,
    private val repository: MusicRepository,
    private val neteaseRepository: NeteaseRepository,
    private val playbackController: PlaybackController,
) {
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var containerView: FrameLayout? = null
    private var lyricTextView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var currentConfig: FloatingLyricsConfig = FloatingLyricsConfig()

    private var activeMediaId: String? = null
    private var activeLyrics: ParsedLyrics = ParsedLyrics(emptyList(), false)
    private var lyricsFetchJob: Job? = null
    private var pauseHideJob: Job? = null
    private var lastDisplayedText: String = ""

    private var isPlayingNow: Boolean = false
    private var isPausedHidden: Boolean = false
    private var isDragging: Boolean = false
    private var configInitialized: Boolean = false

    fun start() {
        isPlayingNow = playbackController.state.value.isPlaying

        // Observe FloatingLyricsConfig changes and sync overlay immediately
        mainScope.launch {
            repository.settingsFlow
                .map { it.floatingLyrics }
                .distinctUntilChanged()
                .collect { config ->
                    val firstLoad = !configInitialized
                    configInitialized = true
                    currentConfig = config
                    if (firstLoad && !isPlayingNow) {
                        // On cold start while paused, stay hidden until playback starts or user edits config
                        isPausedHidden = true
                        detachOverlay()
                    } else {
                        // User explicitly toggled or adjusted settings -> show live preview (and auto-hide after 5s if paused)
                        isPausedHidden = false
                        syncOverlayVisibilityAndLayout()
                        if (!isPlayingNow && currentConfig.enabled) {
                            schedulePauseAutoHide()
                        }
                    }
                }
        }

        // Observe play/pause transitions: freeze immediately on pause, auto-hide after 5s
        mainScope.launch {
            playbackController.state
                .map { it.isPlaying }
                .distinctUntilChanged()
                .collect { playing ->
                    isPlayingNow = playing
                    if (playing) {
                        pauseHideJob?.cancel()
                        pauseHideJob = null
                        isPausedHidden = false
                        if (currentConfig.enabled && hasOverlayPermission()) {
                            syncOverlayVisibilityAndLayout()
                            applyMarqueeState(playing = true)
                            refreshDisplayedLyric(playbackController.progress.value.positionMs)
                        }
                    } else {
                        // Immediately freeze marquee so paused status-bar lyric stops moving right away
                        applyMarqueeState(playing = false)
                        if (currentConfig.enabled && containerView != null) {
                            schedulePauseAutoHide()
                        }
                    }
                }
        }

        // Observe track transitions to load lyrics automatically
        mainScope.launch {
            playbackController.state
                .map { Triple(it.currentMediaId, it.currentTitle, it.currentArtist) }
                .distinctUntilChanged()
                .collect { (mediaId, _, _) ->
                    if (mediaId != activeMediaId) {
                        activeMediaId = mediaId
                        activeLyrics = ParsedLyrics(emptyList(), false)
                        if (currentConfig.enabled) {
                            fetchLyricsForCurrentMedia()
                        }
                        if (containerView != null) {
                            refreshDisplayedLyric(playbackController.progress.value.positionMs)
                        }
                    }
                }
        }

        // Observe playback progress ONLY while actively playing so paused lyrics never move
        mainScope.launch {
            playbackController.progress.collect { prog ->
                if (containerView != null && isPlayingNow) {
                    refreshDisplayedLyric(prog.positionMs)
                }
            }
        }
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    /**
     * Reads the device's real status bar height in dp via Android 11+ WindowInsets or system dimen.
     * Returns 0 if unavailable so the UI can cleanly notify the user and use custom height.
     */
    fun detectStatusBarHeightDp(): Int {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val insetsPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                windowManager.currentWindowMetrics
                    .windowInsets
                    .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars())
                    .top
            }.getOrDefault(0)
        } else {
            0
        }
        val px = if (insetsPx > 0) {
            insetsPx
        } else {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId > 0) context.resources.getDimensionPixelSize(resId) else 0
        }
        return if (px > 0) (px / density).roundToInt() else 0
    }

    fun refreshAfterPermissionResult() {
        isPausedHidden = false
        syncOverlayVisibilityAndLayout()
        if (!isPlayingNow && currentConfig.enabled) {
            schedulePauseAutoHide()
        }
    }

    private fun schedulePauseAutoHide() {
        pauseHideJob?.cancel()
        if (isPlayingNow || isDragging || !currentConfig.enabled) return
        pauseHideJob = mainScope.launch {
            delay(PAUSE_AUTO_HIDE_MS)
            if (!isPlayingNow && !isDragging) {
                isPausedHidden = true
                fadeOutAndDetachOverlay()
            }
        }
    }

    private fun applyMarqueeState(playing: Boolean) {
        val textView = lyricTextView ?: return
        if (playing) {
            textView.ellipsize = TextUtils.TruncateAt.MARQUEE
            textView.marqueeRepeatLimit = -1
            textView.isSelected = true
        } else {
            // Stop running marquee immediately on all OEM ROMs (including ColorOS/OxygenOS)
            textView.isSelected = false
            textView.ellipsize = TextUtils.TruncateAt.END
        }
    }

    private fun syncOverlayVisibilityAndLayout() {
        if (!currentConfig.enabled || !hasOverlayPermission() || isPausedHidden) {
            pauseHideJob?.cancel()
            pauseHideJob = null
            detachOverlay()
            return
        }
        if (containerView == null) {
            attachOverlay()
            fetchLyricsForCurrentMedia()
        } else {
            containerView?.animate()?.cancel()
            containerView?.animate()?.alpha(1f)?.setDuration(180L)?.start()
            updateOverlayLayout()
        }
        applyMarqueeState(playing = isPlayingNow)
        refreshDisplayedLyric(playbackController.progress.value.positionMs)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay() {
        val textView = TextView(context).apply {
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            isSingleLine = true
            ellipsize = if (isPlayingNow) TextUtils.TruncateAt.MARQUEE else TextUtils.TruncateAt.END
            marqueeRepeatLimit = -1
            isSelected = isPlayingNow
            isHorizontalFadingEdgeEnabled = true
            setFadingEdgeLength(dpToPx(16))
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, 0xCC000000.toInt())
            setPadding(dpToPx(10), 0, dpToPx(10), 0)
        }

        val container = FrameLayout(context).apply {
            alpha = 0f
            addView(
                textView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER,
                ),
            )
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        container.setOnTouchListener { _, event ->
            if (currentConfig.touchThrough) return@setOnTouchListener false
            val lp = layoutParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isDragging = true
                    pauseHideJob?.cancel()
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (kotlin.math.abs(dx) > 4 || kotlin.math.abs(dy) > 4) moved = true
                    lp.x = (startX + dx).coerceIn(-dpToPx(180), dpToPx(180))
                    lp.y = (startY + dy).coerceIn(0, dpToPx(360))
                    runCatching { windowManager.updateViewLayout(container, lp) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    if (moved) {
                        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
                        val newX = (lp.x / density).roundToInt().coerceIn(-180, 180)
                        val newY = (lp.y / density).roundToInt().coerceIn(0, 360)
                        val updated = currentConfig.copy(offsetXDp = newX, offsetYDp = newY)
                        currentConfig = updated
                        mainScope.launch { repository.updateFloatingLyrics(updated) }
                    }
                    if (!isPlayingNow) {
                        schedulePauseAutoHide()
                    }
                    true
                }
                else -> false
            }
        }

        val lp = buildLayoutParams(currentConfig)
        applyVisualStyle(container, textView, currentConfig)

        val added = runCatching {
            windowManager.addView(container, lp)
            true
        }.getOrDefault(false)

        if (added) {
            containerView = container
            lyricTextView = textView
            layoutParams = lp
            lastDisplayedText = ""
            container.animate().alpha(1f).setDuration(220L).start()
        }
    }

    private fun updateOverlayLayout() {
        val container = containerView ?: return
        val textView = lyricTextView ?: return
        val lp = buildLayoutParams(currentConfig)
        layoutParams = lp
        applyVisualStyle(container, textView, currentConfig)
        runCatching { windowManager.updateViewLayout(container, lp) }
    }

    private fun fadeOutAndDetachOverlay() {
        val container = containerView ?: return
        container.animate().cancel()
        container.animate()
            .alpha(0f)
            .setDuration(280L)
            .withEndAction {
                if (isPausedHidden || !currentConfig.enabled) {
                    detachOverlay()
                }
            }
            .start()
    }

    private fun detachOverlay() {
        containerView?.let { view ->
            view.animate().cancel()
            runCatching { windowManager.removeViewImmediate(view) }
        }
        containerView = null
        lyricTextView = null
        layoutParams = null
        lastDisplayedText = ""
    }

    private fun buildLayoutParams(config: FloatingLyricsConfig): WindowManager.LayoutParams {
        val detectedHeight = detectStatusBarHeightDp()
        val finalHeightDp = config.resolveHeightDp(detectedHeight)
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (config.touchThrough) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return WindowManager.LayoutParams(
            dpToPx(config.widthDp),
            dpToPx(finalHeightDp),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = dpToPx(config.offsetXDp)
            y = dpToPx(config.offsetYDp)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun applyVisualStyle(
        container: FrameLayout,
        textView: TextView,
        config: FloatingLyricsConfig,
    ) {
        val detectedHeight = detectStatusBarHeightDp()
        val heightPx = dpToPx(config.resolveHeightDp(detectedHeight)).toFloat()
        val alphaInt = (config.bgAlpha.coerceIn(0f, 0.85f) * 255f).roundToInt()

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = heightPx / 2f
            setColor(Color.argb(alphaInt, 14, 19, 32))
            if (!config.touchThrough) {
                // Visual outline while unlocked so the user can see exact bounds & drag freely
                setStroke(dpToPx(1).coerceAtLeast(2), Color.argb(210, 76, 201, 240))
            }
        }
        container.background = bg
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, config.textSizeSp.toFloat())
    }

    private fun fetchLyricsForCurrentMedia() {
        lyricsFetchJob?.cancel()
        val playback = playbackController.state.value
        val cloudId = playback.currentCloudSongId
        val localId = playback.currentSongId
        val title = playback.currentTitle
        val artist = playback.currentArtist

        if (cloudId == null && localId == null) return

        lyricsFetchJob = mainScope.launch(Dispatchers.IO) {
            val parsed = when {
                cloudId != null -> runCatching { neteaseRepository.loadCloudLyrics(cloudId) }
                    .getOrDefault(ParsedLyrics(emptyList(), false))
                localId != null -> {
                    val localSong = repository.getSongById(localId)
                    val localLrc = if (localSong != null) repository.loadLyrics(localSong) else ParsedLyrics(emptyList(), false)
                    if (localLrc.lines.isNotEmpty()) {
                        localLrc
                    } else {
                        val cleanArtist = artist.takeIf { it.isNotBlank() && it != "未知艺术家" }.orEmpty()
                        val query = if (cleanArtist.isNotBlank()) "$title $cleanArtist" else title
                        val targetDur = localSong?.durationMs ?: 0L
                        val matchedId = runCatching {
                            val list = neteaseRepository.searchTracks(query).ifEmpty {
                                if (cleanArtist.isNotBlank()) neteaseRepository.searchTracks(title) else emptyList()
                            }
                            if (targetDur > 0L) {
                                list.minByOrNull { kotlin.math.abs(it.durationMs - targetDur) }?.id
                            } else {
                                list.firstOrNull()?.id
                            }
                        }.getOrNull()
                        if (matchedId != null) {
                            runCatching { neteaseRepository.loadCloudLyrics(matchedId) }
                                .getOrDefault(ParsedLyrics(emptyList(), false))
                        } else {
                            ParsedLyrics(emptyList(), false)
                        }
                    }
                }
                else -> ParsedLyrics(emptyList(), false)
            }
            mainScope.launch {
                if (playbackController.state.value.currentMediaId == playback.currentMediaId) {
                    activeLyrics = parsed
                    if (containerView != null) {
                        refreshDisplayedLyric(playbackController.progress.value.positionMs)
                    }
                }
            }
        }
    }

    private fun refreshDisplayedLyric(positionMs: Long) {
        val textView = lyricTextView ?: return
        val playback = playbackController.state.value
        val effectivePos = (positionMs + playback.lyricBaseOffsetMs).coerceAtLeast(0L)
        val idx = LyricsParser.findActiveLineIndex(activeLyrics, effectivePos)
        val nextText = when {
            idx in activeLyrics.lines.indices -> activeLyrics.lines[idx].text
            activeLyrics.lines.isNotEmpty() -> activeLyrics.lines.first().text
            playback.currentMediaId != null -> "♪ ${playback.currentTitle} - ${playback.currentArtist}"
            else -> "♪ Music Pro · 状态栏歌词预览"
        }
        if (nextText != lastDisplayedText) {
            lastDisplayedText = nextText
            textView.text = nextText
        }
    }

    private fun dpToPx(dp: Int): Int {
        val density = context.resources.displayMetrics.density
        return (dp * density).roundToInt()
    }

    companion object {
        private const val PAUSE_AUTO_HIDE_MS = 5_000L
    }
}
