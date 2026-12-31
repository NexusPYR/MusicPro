package com.nexuspyr.musicpro.ui.screen

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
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
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.viewmodel.CloudUiState
import com.nexuspyr.musicpro.ui.viewmodel.LibraryUiState
import com.nexuspyr.musicpro.util.FormatUtils
import kotlinx.coroutines.flow.StateFlow

enum class HomeTab(val label: String) {
    LOCAL("本地曲库"),
    CLOUD("网易云音乐"),
}

@Composable
fun LibraryScreen(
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
    onSongOptionsClick: (Song) -> Unit,
    onToggleSongFavorite: (Song) -> Unit,
    onMiniPlayerClick: () -> Unit,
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            LibraryTopBar(
                activeTab = activeTab,
                state = state,
                cloudAccountName = cloudState.account?.nickname,
                onScanClick = onScanClick,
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

            if (!state.isMultiSelectMode && !state.isSearchExpanded) {
                SourceTabRow(
                    activeTab = activeTab,
                    onTabChange = onTabChange,
                    localCount = state.allSongs.size,
                    isCloudSignedIn = cloudState.account != null,
                )
            }

            if (activeTab == HomeTab.CLOUD) {
                CloudMusicContent(
                    cloudState = cloudState,
                    selectedQuality = state.settings.neteaseQuality,
                    currentCloudSongId = state.playback.currentCloudSongId,
                    isPlaying = state.playback.isPlaying,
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
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                if (state.isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        color = palette.accent,
                        trackColor = palette.accentSoft,
                    )
                }

                if (state.visibleSongs.isEmpty()) {
                    EmptyLibraryView(
                        isFiltered = state.searchQuery.isNotBlank() || state.showFavoritesOnly,
                        isScanning = state.isScanning,
                        onScanClick = onScanClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 6.dp,
                            bottom = if (state.isMultiSelectMode) 28.dp else 116.dp,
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
                                onLongClick = {
                                    if (state.isMultiSelectMode) {
                                        onToggleSongSelect(song.id)
                                    } else {
                                        onSongOptionsClick(song)
                                    }
                                },
                                onFavoriteClick = { onToggleSongFavorite(song) },
                                onMoreClick = { onSongOptionsClick(song) },
                            )
                        }
                    }
                }
            }
        }

        if (!state.isMultiSelectMode) {
            val bottomScrim = remember(palette.bgBottom) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.bgBottom.copy(alpha = 0.86f),
                        palette.bgBottom.copy(alpha = 0.96f),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(bottomScrim)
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
                )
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
    val palette = LocalGlassPalette.current
    val pillShape = remember { RoundedCornerShape(14.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HomeTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val bg = if (selected) palette.accent else palette.surface
            val fg = if (selected) {
                if (palette.isDark) Color(0xFF071320) else Color.White
            } else {
                palette.textPrimary
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(pillShape)
                    .background(bg)
                    .border(0.8.dp, if (selected) Color.Transparent else palette.borderTop, pillShape)
                    .clickable { onTabChange(tab) }
                    .padding(vertical = 8.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = if (tab == HomeTab.LOCAL) Icons.Rounded.LibraryMusic else Icons.Rounded.CloudQueue,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (tab) {
                        HomeTab.LOCAL -> "本地曲库 ($localCount)"
                        HomeTab.CLOUD -> if (isCloudSignedIn) "网易云 · 已登录" else "网易云音乐"
                    },
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LibraryTopBar(
    activeTab: HomeTab,
    state: LibraryUiState,
    cloudAccountName: String?,
    onScanClick: () -> Unit,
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
            .padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(22.dp),
        elevated = true,
    ) {
        AnimatedContent(
            targetState = modeKey,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "topBarMode",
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
                            Text(
                                text = when {
                                    activeTab == HomeTab.CLOUD && !cloudAccountName.isNullOrBlank() ->
                                        "网易云 · $cloudAccountName"
                                    activeTab == HomeTab.CLOUD -> "网易云官方直连"
                                    state.showFavoritesOnly -> "我的收藏 · ${state.visibleSongs.size} 首"
                                    else -> "本地曲库 · ${state.allSongs.size} 首"
                                },
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (activeTab == HomeTab.LOCAL) {
                            IconButton(onClick = { onSearchExpand(true) }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                            }
                            IconButton(onClick = onToggleFavoritesFilter, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = if (state.showFavoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "收藏筛选",
                                    tint = if (state.showFavoritesOnly) palette.danger else palette.textPrimary,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                            IconButton(onClick = onScanClick, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = "扫描本地音乐", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                            }
                            IconButton(onClick = onEnterMultiSelect, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Checklist, contentDescription = "批量管理", tint = palette.textPrimary, modifier = Modifier.size(21.dp))
                            }
                        }
                        IconButton(onClick = onSettingsClick, modifier = Modifier.size(36.dp)) {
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
    onLongClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val shape = remember { RoundedCornerShape(16.dp) }
    val rowBg = when {
        isSelected -> palette.accentSoft
        isCurrent -> palette.accentSoft.copy(alpha = 0.24f)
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(0.8.dp, palette.borderTop, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
            shape = RoundedCornerShape(11.dp),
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
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onMoreClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多操作",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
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
                        shape = RoundedCornerShape(20.dp),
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

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(28.dp), clip = false)
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        elevated = true,
        backgroundColor = palette.miniPlayerSurface,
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
                    Text(
                        text = playback.currentTitle,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = playback.currentArtist,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "播放或暂停",
                        tint = palette.accent,
                    )
                }
                IconButton(onClick = onSkipNext) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = palette.textPrimary)
                }
                IconButton(onClick = onOpenQueue) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = palette.textPrimary)
                }
            }

            // Isolated 250ms progress scope — only this 2dp bar recomposes on playback ticks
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
                .height(2.dp),
            color = palette.accent,
            trackColor = palette.borderBottom,
        )
    }
}
