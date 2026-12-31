package com.nexuspyr.musicpro.ui.screen

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexuspyr.musicpro.cloud.CloudSearchTab
import com.nexuspyr.musicpro.cloud.NeteasePlaylist
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.player.PlaybackProgress
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.AgslAmbientBackdrop
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.glass.LocalCrystalBackdrop
import com.nexuspyr.musicpro.ui.glass.liquidGlassCard
import com.nexuspyr.musicpro.ui.glass.rememberGlassSegmentedColors
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.viewmodel.CloudUiState
import com.nexuspyr.musicpro.ui.viewmodel.LibraryUiState
import com.nexuspyr.musicpro.util.FormatUtils
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.StateFlow
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.mochiSpring
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlassDefaults

enum class HomeTab(val label: String) {
    LOCAL("本地曲库"),
    CLOUD("网易云音乐"),
}

@Composable
fun LibraryScreen(
    contentBackdrop: LayerBackdrop,
    activeTab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    state: LibraryUiState,
    cloudState: CloudUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    getCachedLocalCover: (Long, Int) -> ImageBitmap?,
    loadLocalCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    getCachedRemoteCover: (String, Int) -> ImageBitmap?,
    loadRemoteCover: suspend (String, Int) -> ImageBitmap?,
    onScanClick: () -> Unit,
    onFullScanClick: () -> Unit,
    onPickFolderClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearchExpand: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onEnterMultiSelect: () -> Unit,
    onExitMultiSelect: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onToggleSongSelect: (Long) -> Unit,
    onBatchFavorite: () -> Unit,
    onBatchAddQueue: () -> Unit,
    onBatchDeleteRequest: () -> Unit,
    onSongClick: (Song) -> Unit,
    onToggleSongFavorite: (Song) -> Unit,
    onAddSongToQueue: (Song) -> Unit,
    onShowSongDetails: (Song) -> Unit,
    onEnterMultiSelectSong: (Long) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onMiniPlayerClick: () -> Unit,
    onMiniPlayerBoundsChanged: (Rect) -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit,
    onCloudLoginClick: () -> Unit,
    onCloudRefreshClick: () -> Unit,
    onCloudLogoutClick: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onOpenDailyRecommend: () -> Unit,
    onCloudSearchQueryChange: (String) -> Unit,
    onCloudSearchTabChange: (CloudSearchTab) -> Unit,
    onCloudSearchSubmit: () -> Unit,
    onHotWordClick: (String) -> Unit,
    onOpenCloudPlaylist: (NeteasePlaylist) -> Unit,
    onCloseCloudCollection: () -> Unit,
    onPlayCloudTrack: (NeteaseTrack, List<NeteaseTrack>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showTabs = !state.isMultiSelectMode && !state.isSearchExpanded
    val topReserved = statusTop + if (showTabs) 128.dp else 80.dp
    val bottomReserved = navBottom + if (state.isMultiSelectMode) 24.dp else 108.dp
    val fling = MochiScrollDefaults.flingBehavior()

    Box(modifier = modifier.fillMaxSize()) {
        // LAYER 1: Single Kyant LayerBackdrop source — background + scrollable lists slide UNDERNEATH Crystal Liquid Glass bars
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop),
        ) {
            AgslAmbientBackdrop(modifier = Modifier.fillMaxSize())

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val toRight = targetState.ordinal > initialState.ordinal
                    val slideSpec = MochiSprings.smooth<androidx.compose.ui.unit.IntOffset>(400)
                    val scaleSpec = MochiSprings.smooth<Float>(400)
                    val enter = slideInHorizontally(slideSpec) { if (toRight) it / 3 else -it / 3 } +
                        fadeIn(MochiMotionTokens.Fade) +
                        scaleIn(scaleSpec, initialScale = 0.97f)
                    val exit = slideOutHorizontally(slideSpec) { if (toRight) -it / 4 else it / 4 } +
                        fadeOut(MochiMotionTokens.FadeOut) +
                        scaleOut(scaleSpec, targetScale = 0.97f)
                    enter togetherWith exit
                },
                label = "mainTabPageTransition",
                modifier = Modifier.fillMaxSize(),
            ) { tab ->
                if (tab == HomeTab.CLOUD) {
                    CloudMusicContent(
                        cloudState = cloudState,
                        selectedQuality = state.settings.neteaseQuality,
                        currentCloudSongId = state.playback.currentCloudSongId,
                        isPlaying = state.playback.isPlaying,
                        topContentPadding = topReserved,
                        bottomContentPadding = bottomReserved,
                        getCachedRemote = getCachedRemoteCover,
                        loadRemote = loadRemoteCover,
                        onLoginClick = onCloudLoginClick,
                        onRefreshClick = onCloudRefreshClick,
                        onLogoutClick = onCloudLogoutClick,
                        onQualityClick = onOpenQualitySheet,
                        onOpenDailyRecommend = onOpenDailyRecommend,
                        onSearchQueryChange = onCloudSearchQueryChange,
                        onSearchTabChange = onCloudSearchTabChange,
                        onSearchSubmit = onCloudSearchSubmit,
                        onHotWordClick = onHotWordClick,
                        onOpenPlaylist = onOpenCloudPlaylist,
                        onCloseCollection = onCloseCloudCollection,
                        onPlayTrack = onPlayCloudTrack,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (state.visibleSongs.isEmpty()) {
                    EmptyLibraryView(
                        isFiltered = state.searchQuery.isNotBlank() || state.showFavoritesOnly,
                        isScanning = state.isScanning,
                        onScanClick = onScanClick,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topReserved, bottom = bottomReserved),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        flingBehavior = fling,
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = topReserved,
                            bottom = bottomReserved,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = state.visibleSongs,
                            key = { it.id },
                            contentType = { "local_song" },
                        ) { song ->
                            SongListItem(
                                song = song,
                                isCurrent = state.playback.currentSongId == song.id,
                                isPlaying = state.playback.currentSongId == song.id && state.playback.isPlaying,
                                isMultiSelect = state.isMultiSelectMode,
                                isSelected = song.id in state.selectedIds,
                                getCachedCover = getCachedLocalCover,
                                loadCover = loadLocalCover,
                                onClick = {
                                    if (state.isMultiSelectMode) {
                                        onToggleSongSelect(song.id)
                                    } else {
                                        onSongClick(song)
                                    }
                                },
                                onToggleSelect = { onToggleSongSelect(song.id) },
                                onFavoriteClick = { onToggleSongFavorite(song) },
                                onAddToQueue = { onAddSongToQueue(song) },
                                onShowDetails = { onShowSongDetails(song) },
                                onEnterMultiSelect = { onEnterMultiSelectSong(song.id) },
                                onRemove = { onRemoveSong(song) },
                            )
                        }
                    }
                }
            }
        }

        // LAYER 2: Floating Crystal Liquid Glass siblings — refract Layer 1 with adjustable 0dp..24dp blur
        CompositionLocalProvider(LocalCrystalBackdrop provides contentBackdrop) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding(),
            ) {
                LibraryTopBar(
                    activeTab = activeTab,
                    state = state,
                    cloudAccountName = cloudState.account?.nickname,
                    onFullScanClick = onFullScanClick,
                    onPickFolderClick = onPickFolderClick,
                    onSettingsClick = onSettingsClick,
                    onSearchExpand = onSearchExpand,
                    onSearchQueryChange = onSearchQueryChange,
                    onToggleFavoritesFilter = onToggleFavoritesFilter,
                    onEnterMultiSelect = onEnterMultiSelect,
                    onExitMultiSelect = onExitMultiSelect,
                    onToggleSelectAll = onToggleSelectAll,
                    onBatchFavorite = onBatchFavorite,
                    onBatchAddQueue = onBatchAddQueue,
                    onBatchDeleteRequest = onBatchDeleteRequest,
                )

                if (showTabs) {
                    SourceTabRow(
                        activeTab = activeTab,
                        onTabChange = onTabChange,
                        localCount = state.allSongs.size,
                        isCloudSignedIn = cloudState.account != null,
                    )
                }

                if (state.isScanning && activeTab == HomeTab.LOCAL) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 2.dp),
                        color = palette.accent,
                        trackColor = palette.accentSoft,
                    )
                }
            }

            if (!state.isMultiSelectMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    MiniPlayerPill(
                        playback = state.playback,
                        progressFlow = progressFlow,
                        getCachedLocalCover = getCachedLocalCover,
                        loadLocalCover = loadLocalCover,
                        getCachedRemoteCover = getCachedRemoteCover,
                        loadRemoteCover = loadRemoteCover,
                        onClick = onMiniPlayerClick,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onOpenQueue = onOpenQueue,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            onMiniPlayerBoundsChanged(coords.boundsInRoot())
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceTabRow(
    activeTab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    localCount: Int,
    isCloudSignedIn: Boolean,
) {
    val items = remember(localCount, isCloudSignedIn) {
        persistentListOf(
            "本地曲库 ($localCount)",
            if (isCloudSignedIn) "网易云 · 已登录" else "网易云音乐",
        )
    }
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(bottom = 4.dp),
        cornerRadius = null,
        material = MochiGlassDefaults.Regular,
    ) {
        MochiSegmentedControl(
            selectedIndex = activeTab.ordinal,
            onSelect = { index ->
                HomeTab.entries.getOrNull(index)?.let(onTabChange)
            },
            items = items,
            colors = rememberGlassSegmentedColors(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
        )
    }
}

@Composable
private fun LibraryTopBar(
    activeTab: HomeTab,
    state: LibraryUiState,
    cloudAccountName: String?,
    onFullScanClick: () -> Unit,
    onPickFolderClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearchExpand: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onEnterMultiSelect: () -> Unit,
    onExitMultiSelect: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBatchFavorite: () -> Unit,
    onBatchAddQueue: () -> Unit,
    onBatchDeleteRequest: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val modeKey = when {
        state.isMultiSelectMode -> "multi"
        state.isSearchExpanded && activeTab == HomeTab.LOCAL -> "search"
        else -> "normal"
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .mochiAnimateHeight(),
        cornerRadius = 24.dp,
        material = MochiGlassDefaults.Regular,
    ) {
        MochiBlurCrossfade(
            targetState = modeKey,
            transition = MochiBlurTransitions.Replace,
            modifier = Modifier.fillMaxWidth(),
        ) { mode ->
            when (mode) {
                "multi" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onExitMultiSelect) {
                            Icon(Icons.Rounded.Close, contentDescription = "退出多选", tint = palette.textPrimary)
                        }
                        Text(
                            text = "已选 ${state.selectedIds.size} 首",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        val allSelected = state.visibleSongs.isNotEmpty() &&
                            state.selectedIds.size >= state.visibleSongs.size
                        TextButton(onClick = onToggleSelectAll) {
                            Text(
                                text = if (allSelected) "取消全选" else "全选",
                                color = palette.accent,
                                fontSize = 13.sp,
                            )
                        }
                        IconButton(onClick = onBatchFavorite, enabled = state.selectedIds.isNotEmpty()) {
                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = "批量收藏", tint = palette.textPrimary)
                        }
                        IconButton(onClick = onBatchAddQueue, enabled = state.selectedIds.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "加入队列", tint = palette.textPrimary)
                        }
                        IconButton(onClick = onBatchDeleteRequest, enabled = state.selectedIds.isNotEmpty()) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "批量移除", tint = palette.danger)
                        }
                    }
                }

                "search" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { onSearchExpand(false) }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索本地歌名、歌手或专辑...",
                                    color = palette.textSecondary,
                                    fontSize = 15.sp,
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", tint = palette.textSecondary)
                            }
                        }
                    }
                }

                else -> {
                    val isLocal = activeTab == HomeTab.LOCAL
                    // 0.5x slow stroke-by-stroke draw / erase animation on tab switch
                    val iconDrawSpec = remember { mochiSpring<Float>(durationMillis = 760, bounce = 0.0) }
                    val localSlotWidth by animateDpAsState(
                        targetValue = if (isLocal) 36.dp else 0.dp,
                        animationSpec = tween(
                            durationMillis = 380,
                            delayMillis = if (isLocal) 0 else 420,
                            easing = FastOutSlowInEasing,
                        ),
                        label = "localTopBarIconsWidth",
                    )
                    var scanMenuExpanded by remember { mutableStateOf(false) }
                    LaunchedEffect(isLocal) {
                        if (!isLocal) scanMenuExpanded = false
                    }
                    val scanMenuItems = remember {
                        persistentListOf(
                            MochiItem(
                                label = "全盘增量同步",
                                icon = { tint ->
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ),
                            MochiItem(
                                label = "导入指定目录",
                                icon = { tint ->
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Music Pro",
                                color = palette.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MochiBlurText(
                                text = when {
                                    activeTab == HomeTab.CLOUD && !cloudAccountName.isNullOrBlank() ->
                                        "网易云 · $cloudAccountName"
                                    activeTab == HomeTab.CLOUD -> "网易云官方直连"
                                    state.showFavoritesOnly -> "我的收藏 · ${state.visibleSongs.size} 首"
                                    else -> "本地曲库 · ${state.allSongs.size} 首"
                                },
                                color = palette.textSecondary,
                                style = TextStyle(fontSize = 11.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                transition = MochiBlurTransitions.Subtle,
                            )
                        }

                        // Local-only action buttons: draw/erase stroke-by-stroke at 0.5x when switching tabs
                        Box(
                            modifier = Modifier
                                .width(localSlotWidth)
                                .height(36.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = { onSearchExpand(true) },
                                enabled = isLocal,
                                modifier = Modifier.size(36.dp).mochiPressDeform(scale = 0.90f, follow = 2.dp),
                            ) {
                                MochiDrawIcon(
                                    icon = Icons.Rounded.Search,
                                    drawn = isLocal,
                                    tint = palette.textPrimary,
                                    size = 21.dp,
                                    spec = iconDrawSpec,
                                    stagger = 0.16f,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(localSlotWidth)
                                .height(36.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = onToggleFavoritesFilter,
                                enabled = isLocal,
                                modifier = Modifier.size(36.dp).mochiPressDeform(scale = 0.90f, follow = 2.dp),
                            ) {
                                MochiDrawIcon(
                                    icon = if (state.showFavoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    drawn = isLocal,
                                    tint = if (state.showFavoritesOnly) palette.danger else palette.textPrimary,
                                    size = 21.dp,
                                    spec = iconDrawSpec,
                                    stagger = 0.16f,
                                    modifier = Modifier.mochiBounce(trigger = state.showFavoritesOnly),
                                )
                            }
                        }

                        // Scan button with Liquid Glass menu growing directly out of the icon button
                        Box(
                            modifier = Modifier
                                .width(localSlotWidth)
                                .height(36.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            MochiIconDropdown(
                                expanded = scanMenuExpanded && isLocal,
                                onExpandedChange = { scanMenuExpanded = it },
                                items = scanMenuItems,
                                onItemClick = { index ->
                                    when (index) {
                                        0 -> onFullScanClick()
                                        1 -> onPickFolderClick()
                                    }
                                },
                                enabled = isLocal,
                                behavior = MochiDropdownDefaults.iconBehavior(align = MochiAlign.End),
                                menuWidth = 188.dp,
                                size = 36.dp,
                                icon = {
                                    MochiDrawIcon(
                                        icon = Icons.Rounded.FolderOpen,
                                        drawn = isLocal,
                                        tint = palette.textPrimary,
                                        size = 21.dp,
                                        spec = iconDrawSpec,
                                        stagger = 0.16f,
                                    )
                                },
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(localSlotWidth)
                                .height(36.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.Center,
                        ) {
                            IconButton(
                                onClick = onEnterMultiSelect,
                                enabled = isLocal,
                                modifier = Modifier.size(36.dp).mochiPressDeform(scale = 0.90f, follow = 2.dp),
                            ) {
                                MochiDrawIcon(
                                    icon = Icons.Rounded.Checklist,
                                    drawn = isLocal,
                                    tint = palette.textPrimary,
                                    size = 21.dp,
                                    spec = iconDrawSpec,
                                    stagger = 0.16f,
                                )
                            }
                        }

                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier.size(36.dp).mochiPressDeform(scale = 0.90f, follow = 2.dp),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongListItem(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isMultiSelect: Boolean,
    isSelected: Boolean,
    getCachedCover: (Long, Int) -> ImageBitmap?,
    loadCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onFavoriteClick: () -> Unit,
    onAddToQueue: () -> Unit,
    onShowDetails: () -> Unit,
    onEnterMultiSelect: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val shape = remember { MochiRoundedRectangle(18.dp) }
    var menuExpanded by remember(song.id) { mutableStateOf(false) }

    val rowBg = when {
        isSelected -> palette.accentSoft
        isCurrent -> palette.accentSoft.copy(alpha = 0.28f)
        else -> palette.surface
    }
    val subtitle = remember(song.artist, song.durationMs, isPlaying) {
        buildString {
            append(song.artist)
            if (song.durationMs > 0L) {
                append(" · ")
                append(FormatUtils.formatDuration(song.durationMs))
            }
            if (isPlaying) append(" · 播放中")
        }
    }
    val menuItems = remember(song.isFavorite) {
        persistentListOf(
            MochiItem(
                label = if (song.isFavorite) "取消收藏" else "加入收藏",
                icon = { tint ->
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ),
            MochiItem(
                label = "加入播放队列",
                icon = { tint ->
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ),
            MochiItem(
                label = "歌曲详情",
                icon = { tint ->
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ),
            MochiItem(
                label = "多选管理",
                icon = { tint ->
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ),
            MochiItem(
                label = "从曲库移除",
                destructive = true,
                icon = { tint ->
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            ),
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mochiPressDeform(scale = 0.985f, follow = 2.dp)
            .liquidGlassCard(cornerRadius = 18.dp, highlighted = isCurrent, selected = isSelected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (isMultiSelect) {
                        onToggleSelect()
                    } else {
                        menuExpanded = true
                    }
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isMultiSelect) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (isSelected) palette.accent else palette.textSecondary,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp),
            )
        }

        CoverArt(
            songId = song.id,
            uri = song.uri,
            getCachedCover = getCachedCover,
            loadCover = loadCover,
            modifier = Modifier.size(46.dp),
            shape = MochiRoundedRectangle(12.dp),
            targetPx = 160,
            iconSize = 21.dp,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) palette.accent else palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!isMultiSelect) {
            IconButton(onClick = onFavoriteClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "收藏",
                    tint = if (song.isFavorite) palette.danger else palette.textSecondary,
                    modifier = Modifier
                        .size(19.dp)
                        .mochiBounce(trigger = song.isFavorite),
                )
            }
            // Morphing menu growing right out of the More button
            MochiIconDropdown(
                expanded = menuExpanded,
                onExpandedChange = { menuExpanded = it },
                items = menuItems,
                onItemClick = { index ->
                    when (index) {
                        0 -> onFavoriteClick()
                        1 -> onAddToQueue()
                        2 -> onShowDetails()
                        3 -> onEnterMultiSelect()
                        4 -> onRemove()
                    }
                },
                behavior = MochiDropdownDefaults.iconBehavior(align = MochiAlign.End),
                menuWidth = 176.dp,
                size = 36.dp,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "更多操作",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun EmptyLibraryView(
    isFiltered: Boolean,
    isScanning: Boolean,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            if (isScanning) {
                CircularProgressIndicator(color = palette.accent)
                Spacer(modifier = Modifier.height(14.dp))
                Text("正在后台扫描本地曲库...", color = palette.textSecondary, fontSize = 14.sp)
            } else {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = palette.accent.copy(alpha = 0.75f),
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isFiltered) "没有匹配的歌曲" else "曲库还是空的",
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isFiltered) "试试更换关键词或关闭收藏筛选" else "点击下方按钮扫描设备音频或导入指定目录",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                )
                if (!isFiltered) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onScanClick,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = MochiCapsule,
                        modifier = Modifier.mochiPressDeform(),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("扫描本地音乐")
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerPill(
    playback: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    getCachedLocalCover: (Long, Int) -> ImageBitmap?,
    loadLocalCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    getCachedRemoteCover: (String, Int) -> ImageBitmap?,
    loadRemoteCover: suspend (String, Int) -> ImageBitmap?,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val pillInteraction = remember { MutableInteractionSource() }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .mochiPressDeform(scale = 0.975f, follow = 3.dp)
            .clickable(interactionSource = pillInteraction, indication = null, onClick = onClick),
        cornerRadius = null, // Full iOS 26 G2 Liquid Glass capsule
        material = MochiGlassDefaults.Regular,
        interactionSource = pillInteraction,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    songId = playback.currentSongId,
                    uri = playback.currentUri,
                    getCachedCover = getCachedLocalCover,
                    loadCover = loadLocalCover,
                    remoteUrl = playback.currentCoverUrl,
                    getCachedRemote = getCachedRemoteCover,
                    loadRemote = loadRemoteCover,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    targetPx = 160,
                    iconSize = 20.dp,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    MochiBlurText(
                        text = playback.currentTitle,
                        color = palette.textPrimary,
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        transition = MochiBlurTransitions.Replace,
                    )
                    MochiBlurText(
                        text = playback.currentArtist,
                        color = palette.textSecondary,
                        style = TextStyle(fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        transition = MochiBlurTransitions.Subtle,
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(40.dp)
                        .mochiPressDeform(scale = 0.88f, follow = 2.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "播放或暂停",
                        tint = palette.accent,
                        modifier = Modifier.mochiBounce(trigger = playback.isPlaying),
                    )
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp),
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = palette.textPrimary)
                }
                IconButton(
                    onClick = onOpenQueue,
                    modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = palette.textPrimary)
                }
            }

            MiniProgressLine(progressFlow = progressFlow)
        }
    }
}

@Composable
private fun MiniProgressLine(progressFlow: StateFlow<PlaybackProgress>) {
    val palette = LocalGlassPalette.current
    val progressState by progressFlow.collectAsStateWithLifecycle()
    if (progressState.durationMs > 0L) {
        val ratio = (progressState.positionMs.toFloat() / progressState.durationMs.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(2.dp),
            color = palette.accent,
            trackColor = palette.borderBottom,
        )
    }
}
