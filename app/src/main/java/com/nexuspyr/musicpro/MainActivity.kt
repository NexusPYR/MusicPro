package com.nexuspyr.musicpro

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.glass.LocalCrystalBackdrop
import com.nexuspyr.musicpro.ui.screen.AudioQualitySheet
import com.nexuspyr.musicpro.ui.screen.CommentsOverlaySheet
import com.nexuspyr.musicpro.ui.screen.ConfirmBatchDeleteDialog
import com.nexuspyr.musicpro.ui.screen.FloatingLyricsSettingsSheet
import com.nexuspyr.musicpro.ui.screen.FullPlayerScreen
import com.nexuspyr.musicpro.ui.screen.HomeTab
import com.nexuspyr.musicpro.ui.screen.LibraryScreen
import com.nexuspyr.musicpro.ui.screen.NeteaseLoginActivity
import com.nexuspyr.musicpro.ui.screen.PerformanceSchedulerSheet
import com.nexuspyr.musicpro.ui.screen.QueueOverlaySheet
import com.nexuspyr.musicpro.ui.screen.ScanOptionsDialog
import com.nexuspyr.musicpro.ui.screen.SettingsOverlaySheet
import com.nexuspyr.musicpro.ui.screen.SongDetailsDialog
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.theme.MusicProTheme
import com.nexuspyr.musicpro.ui.theme.ThemeRevealHost
import com.nexuspyr.musicpro.ui.theme.rememberThemeRevealController
import com.nexuspyr.musicpro.ui.theme.resolvesToDark
import com.nexuspyr.musicpro.ui.viewmodel.LibraryViewModel
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.shape.MochiRoundedRectangle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class PendingScanAction { NONE, SHOW_DIALOG, FULL_SCAN }

class MainActivity : ComponentActivity() {

    private val viewModel: LibraryViewModel by viewModels {
        val app = application as MusicProApplication
        LibraryViewModel.Factory(app.repository, app.neteaseRepository, app.playbackController)
    }

    private var showScanDialogState = mutableStateOf(false)
    private var hasOverlayPermissionState = mutableStateOf(false)
    private var pendingEnableFloatingLyrics = false
    private var pendingScanAction = PendingScanAction.NONE

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (viewModel.uiState.value.settings.pauseOnUnplug) {
                    viewModel.playbackController.pause()
                    viewModel.emitMessage("耳机已断开，播放已暂停")
                }
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val action = pendingScanAction
        pendingScanAction = PendingScanAction.NONE
        if (grants[audioPerm] == true) {
            when (action) {
                PendingScanAction.FULL_SCAN -> viewModel.syncDeviceLibrary()
                else -> showScanDialogState.value = true
            }
        } else {
            viewModel.emitMessage("需要音频读取权限才能扫描本地音乐")
        }
    }

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.importFolder(uri)
        }
    }

    private val neteaseLoginLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val cookie = result.data?.getStringExtra(NeteaseLoginActivity.EXTRA_COOKIE).orEmpty()
            if (cookie.isNotBlank()) {
                viewModel.onNeteaseCookieCaptured(cookie)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hasOverlayPermissionState.value = Settings.canDrawOverlays(this)
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val revealController = rememberThemeRevealController()
            val systemDark = isSystemInDarkTheme()
            val app = application as MusicProApplication
            val detectedStatusBarHeightDp = remember {
                app.floatingLyricsManager.detectStatusBarHeightDp()
            }

            ThemeRevealHost(controller = revealController) {
                MusicProTheme(
                    themeMode = state.settings.themeMode,
                    glassIntensity = state.settings.glassIntensity,
                    glassBlur = state.settings.glassBlur,
                    instantSwitch = revealController.isRevealing,
                ) {
                    MusicProRoot(
                        viewModel = viewModel,
                        showScanDialog = showScanDialogState.value,
                        hasOverlayPermission = hasOverlayPermissionState.value,
                        detectedStatusBarHeightDp = detectedStatusBarHeightDp,
                        onRequestScan = { requestAudioPermissions(PendingScanAction.SHOW_DIALOG) },
                        onRequestFullScan = { requestAudioPermissions(PendingScanAction.FULL_SCAN) },
                        onDismissScanDialog = { showScanDialogState.value = false },
                        onPickFolder = { folderPickerLauncher.launch(null) },
                        onRequestOverlayPermission = { openOverlayPermissionSettings() },
                        onLaunchNeteaseLogin = {
                            neteaseLoginLauncher.launch(
                                NeteaseLoginActivity.createIntent(this, clearCookies = false),
                            )
                        },
                        onAnimatedThemeChange = { newMode, origin ->
                            val oldDark = state.settings.themeMode.resolvesToDark(systemDark)
                            val newDark = newMode.resolvesToDark(systemDark)
                            revealController.animateThemeSwitch(
                                originInRoot = origin,
                                willVisualDarkChange = oldDark != newDark,
                                commitTheme = { viewModel.setThemeMode(newMode) },
                            )
                        },
                        onCopyPath = { copyPathToClipboard(it) },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        hasOverlayPermissionState.value = granted
        val app = application as MusicProApplication
        if (granted && pendingEnableFloatingLyrics) {
            pendingEnableFloatingLyrics = false
            val cur = viewModel.uiState.value.settings.floatingLyrics
            viewModel.updateFloatingLyrics(cur.copy(enabled = true))
        }
        app.floatingLyricsManager.refreshAfterPermissionResult()
    }

    private fun openOverlayPermissionSettings() {
        pendingEnableFloatingLyrics = true
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        runCatching { startActivity(intent) }.onFailure {
            viewModel.emitMessage("请在系统设置中手动开启「显示在其他应用上层」权限")
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        super.onDestroy()
    }

    private fun requestAudioPermissions(action: PendingScanAction) {
        val required = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        val audioPerm = required.first()
        if (ContextCompat.checkSelfPermission(this, audioPerm) == PackageManager.PERMISSION_GRANTED) {
            when (action) {
                PendingScanAction.FULL_SCAN -> viewModel.syncDeviceLibrary()
                else -> showScanDialogState.value = true
            }
        } else {
            pendingScanAction = action
            permissionLauncher.launch(required.toTypedArray())
        }
    }

    private fun copyPathToClipboard(path: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("音频路径", path))
        viewModel.emitMessage("路径已复制到剪贴板")
    }
}

@Composable
private fun MusicProRoot(
    viewModel: LibraryViewModel,
    showScanDialog: Boolean,
    hasOverlayPermission: Boolean,
    detectedStatusBarHeightDp: Int,
    onRequestScan: () -> Unit,
    onRequestFullScan: () -> Unit,
    onDismissScanDialog: () -> Unit,
    onPickFolder: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onLaunchNeteaseLogin: () -> Unit,
    onAnimatedThemeChange: (ThemeMode, Offset) -> Unit,
    onCopyPath: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(HomeTab.LOCAL) }
    var showFullPlayer by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showFloatingLyricsSheet by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showPerformanceSheet by remember { mutableStateOf(false) }
    var returnToSettingsOnSubMenuBack by remember { mutableStateOf(false) }
    var detailTargetSong by remember { mutableStateOf<Song?>(null) }
    var lastDetailSong by remember { mutableStateOf<Song?>(null) }
    if (detailTargetSong != null) lastDetailSong = detailTargetSong

    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var lastBatchDeleteCount by remember { mutableIntStateOf(0) }
    if (showBatchDeleteConfirm) lastBatchDeleteCount = state.selectedIds.size

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val palette = LocalGlassPalette.current
    // Single non-nested Kyant LayerBackdrop shared by all Crystal Liquid Glass bars & overlay sheets
    val sharedBackdrop = rememberLayerBackdrop {
        drawRect(palette.bgBottom)
        drawContent()
    }

    // Non-state ref for MiniPlayerPill rect + GPU Animatable for MiniPlayer -> FullPlayer card morph
    val miniPlayerBoundsRef = remember { object { var rect: Rect? = null } }
    val playerExpand = remember { Animatable(0f) }
    var showPlayerLayer by remember { mutableStateOf(false) }
    val playerMorphShape = remember { MochiRoundedRectangle(32.dp) }

    // Real-time Android Predictive Back Gesture state (pure GPU graphicsLayer — zero recomposition)
    val backScope = rememberCoroutineScope()
    val predictiveProgress = remember { Animatable(0f) }
    var predictiveEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var predictiveTarget by remember { mutableStateOf<BackOverlayTarget?>(null) }

    val activeBackTarget: BackOverlayTarget? = when {
        showBatchDeleteConfirm -> BackOverlayTarget.BATCH_DELETE
        detailTargetSong != null -> BackOverlayTarget.SONG_DETAIL
        showScanDialog -> BackOverlayTarget.SCAN_DIALOG
        showQueueSheet -> BackOverlayTarget.QUEUE
        showPerformanceSheet -> BackOverlayTarget.PERFORMANCE
        showFloatingLyricsSheet -> BackOverlayTarget.FLOATING_LYRICS
        showCommentsSheet -> BackOverlayTarget.COMMENTS
        showQualitySheet -> BackOverlayTarget.QUALITY
        showSettingsSheet -> BackOverlayTarget.SETTINGS
        showFullPlayer -> BackOverlayTarget.FULL_PLAYER
        activeTab == HomeTab.CLOUD && cloudState.selectedCollectionTitle != null -> BackOverlayTarget.CLOUD_COLLECTION
        state.isMultiSelectMode -> BackOverlayTarget.MULTI_SELECT
        state.isSearchExpanded -> BackOverlayTarget.SEARCH
        else -> null
    }

    fun dismissBackTarget(target: BackOverlayTarget) {
        when (target) {
            BackOverlayTarget.BATCH_DELETE -> showBatchDeleteConfirm = false
            BackOverlayTarget.SONG_DETAIL -> detailTargetSong = null
            BackOverlayTarget.SCAN_DIALOG -> onDismissScanDialog()
            BackOverlayTarget.QUEUE -> showQueueSheet = false
            BackOverlayTarget.PERFORMANCE -> {
                showPerformanceSheet = false
                if (returnToSettingsOnSubMenuBack) {
                    returnToSettingsOnSubMenuBack = false
                    showSettingsSheet = true
                }
            }
            BackOverlayTarget.FLOATING_LYRICS -> {
                showFloatingLyricsSheet = false
                if (returnToSettingsOnSubMenuBack) {
                    returnToSettingsOnSubMenuBack = false
                    showSettingsSheet = true
                }
            }
            BackOverlayTarget.COMMENTS -> showCommentsSheet = false
            BackOverlayTarget.QUALITY -> {
                showQualitySheet = false
                if (returnToSettingsOnSubMenuBack) {
                    returnToSettingsOnSubMenuBack = false
                    showSettingsSheet = true
                }
            }
            BackOverlayTarget.SETTINGS -> showSettingsSheet = false
            BackOverlayTarget.FULL_PLAYER -> showFullPlayer = false
            BackOverlayTarget.CLOUD_COLLECTION -> viewModel.closeCloudCollection()
            BackOverlayTarget.MULTI_SELECT -> viewModel.exitMultiSelect()
            BackOverlayTarget.SEARCH -> viewModel.toggleSearchExpanded(false)
        }
    }

    PredictiveBackHandler(enabled = activeBackTarget != null) { progressFlow ->
        val target = activeBackTarget ?: return@PredictiveBackHandler
        predictiveTarget = target
        try {
            progressFlow.collect { backEvent ->
                predictiveEdge = backEvent.swipeEdge
                val p = backEvent.progress.coerceIn(0f, 1f)
                if (target == BackOverlayTarget.FULL_PLAYER) {
                    playerExpand.snapTo(lerp(1f, 0.78f, p))
                } else {
                    predictiveProgress.snapTo(p)
                }
            }
            dismissBackTarget(target)
            if (target != BackOverlayTarget.FULL_PLAYER) {
                backScope.launch {
                    delay(320L)
                    if (predictiveTarget == target) {
                        predictiveProgress.snapTo(0f)
                        predictiveTarget = null
                    }
                }
            } else {
                predictiveTarget = null
            }
        } catch (e: CancellationException) {
            if (target == BackOverlayTarget.FULL_PLAYER) {
                backScope.launch {
                    if (showFullPlayer) {
                        playerExpand.animateTo(1f, MochiSprings.crisp(420))
                    }
                    if (predictiveTarget == target) predictiveTarget = null
                }
            } else {
                backScope.launch {
                    predictiveProgress.animateTo(0f, MochiSprings.bouncy(420))
                    if (predictiveTarget == target) predictiveTarget = null
                }
            }
            throw e
        }
    }

    LaunchedEffect(showFullPlayer) {
        if (showFullPlayer) {
            showPlayerLayer = true
            playerExpand.animateTo(1f, MochiSprings.crisp(460))
        } else if (showPlayerLayer) {
            playerExpand.animateTo(0f, MochiSprings.smooth(360))
            showPlayerLayer = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LibraryScreen(
            contentBackdrop = sharedBackdrop,
            activeTab = activeTab,
            onTabChange = { activeTab = it },
            state = state,
            cloudState = cloudState,
            progressFlow = viewModel.playbackProgress,
            getCachedLocalCover = viewModel::getCachedLocalCover,
            loadLocalCover = viewModel::loadLocalCover,
            getCachedRemoteCover = viewModel::getCachedRemoteCover,
            loadRemoteCover = viewModel::loadRemoteCover,
            onScanClick = onRequestScan,
            onFullScanClick = onRequestFullScan,
            onPickFolderClick = onPickFolder,
            onSettingsClick = { showSettingsSheet = true },
            onSearchExpand = { viewModel.toggleSearchExpanded(it) },
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onToggleFavoritesFilter = { viewModel.toggleFavoritesFilter() },
            onEnterMultiSelect = { viewModel.enterMultiSelect() },
            onExitMultiSelect = { viewModel.exitMultiSelect() },
            onToggleSelectAll = { viewModel.toggleSelectAll() },
            onToggleSongSelect = { viewModel.toggleSelection(it) },
            onBatchFavorite = { viewModel.batchFavoriteSelected() },
            onBatchAddQueue = { viewModel.batchAddSelectedToQueue() },
            onBatchDeleteRequest = { showBatchDeleteConfirm = true },
            onSongClick = { song ->
                if (state.playback.currentSongId == song.id) {
                    showFullPlayer = true
                } else {
                    viewModel.playSong(song)
                }
            },
            onToggleSongFavorite = { viewModel.toggleFavorite(it) },
            onAddSongToQueue = { viewModel.addSongToQueue(it) },
            onShowSongDetails = { detailTargetSong = it },
            onEnterMultiSelectSong = { viewModel.enterMultiSelect(it) },
            onRemoveSong = { viewModel.removeSong(it) },
            onMiniPlayerClick = { showFullPlayer = true },
            onMiniPlayerBoundsChanged = { miniPlayerBoundsRef.rect = it },
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onSkipNext = { viewModel.skipNextTrack() },
            onOpenQueue = { showQueueSheet = true },
            onCloudLoginClick = onLaunchNeteaseLogin,
            onCloudRefreshClick = { viewModel.restoreNeteaseSession() },
            onCloudLogoutClick = { viewModel.logoutNetease() },
            onOpenQualitySheet = {
                returnToSettingsOnSubMenuBack = false
                showQualitySheet = true
            },
            onOpenDailyRecommend = { viewModel.openDailyRecommend() },
            onCloudSearchQueryChange = { viewModel.updateCloudSearchQuery(it) },
            onCloudSearchTabChange = { viewModel.setCloudSearchTab(it) },
            onCloudSearchSubmit = { viewModel.executeCloudSearch() },
            onHotWordClick = { viewModel.searchWithHotWord(it) },
            onOpenCloudPlaylist = { viewModel.openCloudPlaylist(it) },
            onCloseCloudCollection = { viewModel.closeCloudCollection() },
            onPlayCloudTrack = { track, list -> viewModel.playCloudTrack(track, list) },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = playerExpand.value.coerceIn(0f, 1f)
                    if (p > 0.001f) {
                        val s = lerp(1f, 0.94f, p)
                        scaleX = s
                        scaleY = s
                        alpha = lerp(1f, 0.62f, p)
                    }
                },
        )

        if (showPlayerLayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = 0.45f * playerExpand.value.coerceIn(0f, 1f) }
                    .background(Color.Black),
            )

            val isCurrentLiked = if (state.playback.currentCloudSongId != null) {
                state.playback.currentCloudSongId in cloudState.likedIds
            } else {
                state.currentSong?.isFavorite == true
            }
            FullPlayerScreen(
                playback = state.playback,
                progressFlow = viewModel.playbackProgress,
                currentSong = state.currentSong,
                isCurrentLiked = isCurrentLiked,
                getCachedLocalCover = viewModel::getCachedLocalCover,
                loadLocalCover = viewModel::loadLocalCover,
                getCachedRemoteCover = viewModel::getCachedRemoteCover,
                loadRemoteCover = viewModel::loadRemoteCover,
                loadLyrics = viewModel::loadCurrentLyrics,
                onDismiss = { showFullPlayer = false },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSkipPrevious = { viewModel.skipPreviousTrack() },
                onSkipNext = { viewModel.skipNextTrack() },
                onSeekTo = { viewModel.playbackController.seekTo(it) },
                onCycleRepeatMode = { viewModel.playbackController.cycleRepeatMode() },
                onToggleFavorite = { viewModel.toggleCurrentTrackFavorite() },
                onOpenComments = {
                    showCommentsSheet = true
                    viewModel.openCommentsForCurrentTrack()
                },
                onOpenQueue = { showQueueSheet = true },
                onOpenQualitySheet = {
                    returnToSettingsOnSubMenuBack = false
                    showQualitySheet = true
                },
                expandProgress = { playerExpand.value },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = playerExpand.value.coerceIn(0f, 1f)
                        val rootW = size.width.coerceAtLeast(1f)
                        val rootH = size.height.coerceAtLeast(1f)
                        val origin = miniPlayerBoundsRef.rect
                            ?: Rect(rootW * 0.04f, rootH * 0.86f, rootW * 0.96f, rootH * 0.95f)
                        val startScaleX = (origin.width / rootW).coerceIn(0.65f, 1f)
                        val startScaleY = (origin.height / rootH).coerceIn(0.06f, 0.25f)
                        scaleX = lerp(startScaleX, 1f, p)
                        scaleY = lerp(startScaleY, 1f, p)
                        translationX = lerp(origin.center.x - rootW / 2f, 0f, p)
                        translationY = lerp(origin.center.y - rootH / 2f, 0f, p)
                        alpha = (p * 3.0f).coerceIn(0f, 1f)
                        clip = p < 0.995f
                        shape = if (p < 0.995f) playerMorphShape else RectangleShape
                    },
            )
        }

        // Unified Crystal Liquid Glass overlay sheets & dialogs — adjustable 0dp..24dp blur + elastic MochiSprings
        CompositionLocalProvider(LocalCrystalBackdrop provides sharedBackdrop) {
            val sheetEnter = slideInVertically(MochiSprings.crisp<IntOffset>(400)) { it } +
                scaleIn(MochiSprings.crisp(400), initialScale = 0.95f)
            val sheetExit = slideOutVertically(MochiSprings.smooth<IntOffset>(280)) { it } +
                scaleOut(MochiSprings.smooth(280), targetScale = 0.97f)

            val dialogEnter = scaleIn(MochiSprings.crisp(360), initialScale = 0.90f)
            val dialogExit = scaleOut(MochiSprings.smooth(240), targetScale = 0.92f)

            AnimatedVisibility(
                visible = showQueueSheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                QueueOverlaySheet(
                    queue = state.playback.queue,
                    currentIndex = state.playback.currentIndex,
                    onSelectIndex = { viewModel.playbackController.skipToQueueIndex(it) },
                    onRemoveIndex = { viewModel.playbackController.removeFromQueue(it) },
                    onDismiss = { showQueueSheet = false },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.QUEUE },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showSettingsSheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                SettingsOverlaySheet(
                    settings = state.settings,
                    lastScan = state.lastScanSummary,
                    neteaseAccount = cloudState.account,
                    onThemeChange = onAnimatedThemeChange,
                    onGlassIntensityChange = { viewModel.setGlassIntensity(it) },
                    onGlassBlurChange = { viewModel.setGlassBlur(it) },
                    onPauseOnUnplugChange = { viewModel.setPauseOnUnplug(it) },
                    onAutoResumeChange = { viewModel.setAutoResumeOnFocus(it) },
                    onExcludeRecordingsChange = { viewModel.setExcludeRecordings(it) },
                    onQualityClick = {
                        showSettingsSheet = false
                        returnToSettingsOnSubMenuBack = true
                        showQualitySheet = true
                    },
                    onFloatingLyricsClick = {
                        showSettingsSheet = false
                        returnToSettingsOnSubMenuBack = true
                        showFloatingLyricsSheet = true
                    },
                    onPerformanceClick = {
                        showSettingsSheet = false
                        returnToSettingsOnSubMenuBack = true
                        showPerformanceSheet = true
                    },
                    onNeteaseLoginClick = {
                        showSettingsSheet = false
                        activeTab = HomeTab.CLOUD
                        onLaunchNeteaseLogin()
                    },
                    onNeteaseLogoutClick = {
                        showSettingsSheet = false
                        viewModel.logoutNetease()
                    },
                    onDismiss = { showSettingsSheet = false },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.SETTINGS },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showQualitySheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                AudioQualitySheet(
                    selectedQuality = state.settings.neteaseQuality,
                    onSelectQuality = { viewModel.setNeteaseQuality(it) },
                    onDismiss = {
                        showQualitySheet = false
                        returnToSettingsOnSubMenuBack = false
                    },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.QUALITY },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showCommentsSheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                CommentsOverlaySheet(
                    commentsState = commentsState,
                    isLoggedIn = cloudState.account != null,
                    getCachedRemote = viewModel::getCachedRemoteCover,
                    loadRemote = viewModel::loadRemoteCover,
                    onSortModeChange = { viewModel.setCommentSortMode(it) },
                    onLoadMore = { viewModel.loadMoreComments() },
                    onToggleLike = { viewModel.toggleCommentLike(it) },
                    onSelectReply = { viewModel.selectReplyTarget(it) },
                    onSubmitComment = { text, onDone -> viewModel.submitComment(text, onDone) },
                    onLoginClick = {
                        showCommentsSheet = false
                        onLaunchNeteaseLogin()
                    },
                    onDismiss = { showCommentsSheet = false },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.COMMENTS },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showFloatingLyricsSheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                FloatingLyricsSettingsSheet(
                    config = state.settings.floatingLyrics,
                    detectedStatusBarHeightDp = detectedStatusBarHeightDp,
                    hasOverlayPermission = hasOverlayPermission,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onConfigChange = { viewModel.updateFloatingLyrics(it) },
                    onDismiss = {
                        showFloatingLyricsSheet = false
                        returnToSettingsOnSubMenuBack = false
                    },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.FLOATING_LYRICS },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showPerformanceSheet,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                PerformanceSchedulerSheet(
                    settings = state.settings,
                    playback = state.playback,
                    libraryCount = state.allSongs.size,
                    onApplyGlassProfile = { targetIntensity, targetBlur ->
                        viewModel.setGlassIntensity(targetIntensity)
                        viewModel.setGlassBlur(targetBlur)
                    },
                    onBackToSettings = {
                        showPerformanceSheet = false
                        returnToSettingsOnSubMenuBack = false
                        showSettingsSheet = true
                    },
                    onDismiss = {
                        showPerformanceSheet = false
                        returnToSettingsOnSubMenuBack = false
                    },
                    cardModifier = Modifier
                        .animateEnterExit(enter = sheetEnter, exit = sheetExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.PERFORMANCE },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = true,
                        ),
                )
            }

            AnimatedVisibility(
                visible = showScanDialog,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                ScanOptionsDialog(
                    onFullScan = { viewModel.syncDeviceLibrary() },
                    onPickFolder = onPickFolder,
                    onDismiss = onDismissScanDialog,
                    cardModifier = Modifier
                        .animateEnterExit(enter = dialogEnter, exit = dialogExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.SCAN_DIALOG },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = false,
                        ),
                )
            }

            AnimatedVisibility(
                visible = detailTargetSong != null,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                lastDetailSong?.let { target ->
                    SongDetailsDialog(
                        song = target,
                        onCopyPath = onCopyPath,
                        onDismiss = { detailTargetSong = null },
                        cardModifier = Modifier
                            .animateEnterExit(enter = dialogEnter, exit = dialogExit)
                            .predictiveBackCard(
                                isActive = { predictiveTarget == BackOverlayTarget.SONG_DETAIL },
                                progress = { predictiveProgress.value },
                                swipeEdge = { predictiveEdge },
                                isBottomSheet = false,
                            ),
                    )
                }
            }

            AnimatedVisibility(
                visible = showBatchDeleteConfirm,
                enter = fadeIn(MochiMotionTokens.Fade),
                exit = fadeOut(MochiMotionTokens.FadeOut),
            ) {
                ConfirmBatchDeleteDialog(
                    count = lastBatchDeleteCount,
                    onConfirm = {
                        showBatchDeleteConfirm = false
                        viewModel.batchDeleteSelected()
                    },
                    onDismiss = { showBatchDeleteConfirm = false },
                    cardModifier = Modifier
                        .animateEnterExit(enter = dialogEnter, exit = dialogExit)
                        .predictiveBackCard(
                            isActive = { predictiveTarget == BackOverlayTarget.BATCH_DELETE },
                            progress = { predictiveProgress.value },
                            swipeEdge = { predictiveEdge },
                            isBottomSheet = false,
                        ),
                )
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = if (showFullPlayer) 18.dp else 98.dp),
            ) { data ->
                GlassSurface(
                    cornerRadius = null,
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

private enum class BackOverlayTarget {
    BATCH_DELETE,
    SONG_DETAIL,
    SCAN_DIALOG,
    QUEUE,
    PERFORMANCE,
    FLOATING_LYRICS,
    COMMENTS,
    QUALITY,
    SETTINGS,
    FULL_PLAYER,
    CLOUD_COLLECTION,
    MULTI_SELECT,
    SEARCH,
}

private fun Modifier.predictiveBackCard(
    isActive: () -> Boolean,
    progress: () -> Float,
    swipeEdge: () -> Int,
    isBottomSheet: Boolean,
): Modifier = this.graphicsLayer {
    if (!isActive()) return@graphicsLayer
    val p = progress().coerceIn(0f, 1f)
    if (p <= 0.001f) return@graphicsLayer
    val dir = if (swipeEdge() == BackEventCompat.EDGE_RIGHT) -1f else 1f
    val s = lerp(1f, if (isBottomSheet) 0.90f else 0.86f, p)
    scaleX = s
    scaleY = s
    translationX = dir * (if (isBottomSheet) 18.dp else 20.dp).toPx() * p
    if (isBottomSheet) {
        translationY = 56.dp.toPx() * p
        transformOrigin = TransformOrigin(0.5f, 0.85f)
    }
    alpha = lerp(1f, if (isBottomSheet) 0.82f else 0.72f, p)
}
