package com.nexuspyr.musicpro

import android.Manifest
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
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.ui.glass.AgslAmbientBackdrop
import com.nexuspyr.musicpro.ui.glass.blurSubtreeWhen
import com.nexuspyr.musicpro.ui.screen.ConfirmBatchDeleteDialog
import com.nexuspyr.musicpro.ui.screen.FullPlayerScreen
import com.nexuspyr.musicpro.ui.screen.LibraryScreen
import com.nexuspyr.musicpro.ui.screen.QueueBottomSheet
import com.nexuspyr.musicpro.ui.screen.ScanOptionsDialog
import com.nexuspyr.musicpro.ui.screen.SettingsBottomSheet
import com.nexuspyr.musicpro.ui.screen.SongDetailsDialog
import com.nexuspyr.musicpro.ui.screen.SongOptionsBottomSheet
import com.nexuspyr.musicpro.ui.theme.MusicProTheme
import com.nexuspyr.musicpro.ui.viewmodel.LibraryViewModel
import com.nexuspyr.musicpro.util.NcmUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: LibraryViewModel by viewModels {
        val app = application as MusicProApplication
        LibraryViewModel.Factory(app.repository, app.playbackController)
    }

    private var showScanDialogState = mutableStateOf(false)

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
        if (grants[audioPerm] == true) {
            showScanDialogState.value = true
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

    private val ncmPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) convertSelectedNcm(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            MusicProTheme(themeMode = state.settings.themeMode) {
                MusicProRoot(
                    viewModel = viewModel,
                    showScanDialog = showScanDialogState.value,
                    onRequestScan = { requestAudioPermissionsOrShowDialog() },
                    onDismissScanDialog = { showScanDialogState.value = false },
                    onPickFolder = { folderPickerLauncher.launch(null) },
                    onPickNcm = { ncmPickerLauncher.launch(arrayOf("*/*")) },
                    onCopyPath = { copyPathToClipboard(it) },
                )
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisyReceiver) }
        super.onDestroy()
    }

    private fun requestAudioPermissionsOrShowDialog() {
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
            showScanDialogState.value = true
        } else {
            permissionLauncher.launch(required.toTypedArray())
        }
    }

    private fun convertSelectedNcm(uri: Uri) {
        lifecycleScope.launch {
            val message = withContext(Dispatchers.IO) {
                val outDir = File(getExternalFilesDir(null) ?: filesDir, "converted").apply { mkdirs() }
                val outFile = File(outDir, "track_${System.currentTimeMillis()}.mp3")
                val success = runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output ->
                            NcmUtils.convertNcm(input, output)
                        }
                    } ?: false
                }.getOrDefault(false)

                if (success) {
                    "NCM 解析成功，已导出至：${outFile.name}"
                } else {
                    outFile.delete()
                    "所选文件不是标准 NCM 格式或加密版本暂不支持"
                }
            }
            viewModel.emitMessage(message)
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
    onRequestScan: () -> Unit,
    onDismissScanDialog: () -> Unit,
    onPickFolder: () -> Unit,
    onPickNcm: () -> Unit,
    onCopyPath: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showFullPlayer by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var optionTargetSong by remember { mutableStateOf<Song?>(null) }
    var detailTargetSong by remember { mutableStateOf<Song?>(null) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Predictive back gesture priority chain
    BackHandler(enabled = showFullPlayer || state.isMultiSelectMode || state.isSearchExpanded) {
        when {
            showFullPlayer -> showFullPlayer = false
            state.isMultiSelectMode -> viewModel.exitMultiSelect()
            state.isSearchExpanded -> viewModel.toggleSearchExpanded(false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AgslAmbientBackdrop(
            modifier = Modifier
                .fillMaxSize()
                .blurSubtreeWhen(active = showFullPlayer),
            animate = !showFullPlayer,
        )

        LibraryScreen(
            state = state,
            loadCover = { id, uri, px -> viewModel.loadCover(id, uri, px) },
            onScanClick = onRequestScan,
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
            onSongOptionsClick = { optionTargetSong = it },
            onToggleSongFavorite = { viewModel.toggleFavorite(it) },
            onMiniPlayerClick = { showFullPlayer = true },
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onSkipNext = { viewModel.playbackController.skipNext() },
            onOpenQueue = { showQueueSheet = true },
            modifier = Modifier.blurSubtreeWhen(active = showFullPlayer),
        )

        AnimatedVisibility(
            visible = showFullPlayer,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            FullPlayerScreen(
                playback = state.playback,
                currentSong = state.currentSong,
                loadCover = { id, uri, px -> viewModel.loadCover(id, uri, px) },
                loadLyrics = { song -> viewModel.loadLyrics(song) },
                onDismiss = { showFullPlayer = false },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSkipPrevious = { viewModel.playbackController.skipPrevious() },
                onSkipNext = { viewModel.playbackController.skipNext() },
                onSeekTo = { viewModel.playbackController.seekTo(it) },
                onCycleRepeatMode = { viewModel.playbackController.cycleRepeatMode() },
                onToggleFavorite = { state.currentSong?.let(viewModel::toggleFavorite) },
                onOpenQueue = { showQueueSheet = true },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (showFullPlayer) 16.dp else 96.dp),
        )
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            queue = state.playback.queue,
            currentIndex = state.playback.currentIndex,
            onSelectIndex = { viewModel.playbackController.skipToQueueIndex(it) },
            onRemoveIndex = { viewModel.playbackController.removeFromQueue(it) },
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            settings = state.settings,
            lastScan = state.lastScanSummary,
            onThemeChange = { viewModel.setThemeMode(it) },
            onPauseOnUnplugChange = { viewModel.setPauseOnUnplug(it) },
            onAutoResumeChange = { viewModel.setAutoResumeOnFocus(it) },
            onExcludeRecordingsChange = { viewModel.setExcludeRecordings(it) },
            onConvertNcmClick = {
                showSettingsSheet = false
                onPickNcm()
            },
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showScanDialog) {
        ScanOptionsDialog(
            onFullScan = { viewModel.syncDeviceLibrary() },
            onPickFolder = onPickFolder,
            onDismiss = onDismissScanDialog,
        )
    }

    optionTargetSong?.let { target ->
        SongOptionsBottomSheet(
            song = target,
            onToggleFavorite = { viewModel.toggleFavorite(target) },
            onAddToQueue = { viewModel.addSongToQueue(target) },
            onShowDetails = { detailTargetSong = target },
            onEnterMultiSelect = { viewModel.enterMultiSelect(target.id) },
            onRemove = { viewModel.removeSong(target) },
            onDismiss = { optionTargetSong = null },
        )
    }

    detailTargetSong?.let { target ->
        SongDetailsDialog(
            song = target,
            onCopyPath = onCopyPath,
            onDismiss = { detailTargetSong = null },
        )
    }

    if (showBatchDeleteConfirm) {
        ConfirmBatchDeleteDialog(
            count = state.selectedIds.size,
            onConfirm = {
                showBatchDeleteConfirm = false
                viewModel.batchDeleteSelected()
            },
            onDismiss = { showBatchDeleteConfirm = false },
        )
    }
}
