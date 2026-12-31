package com.nexuspyr.musicpro.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.cloud.NeteasePlaylist
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.viewmodel.CloudUiState
import com.nexuspyr.musicpro.util.FormatUtils

@Composable
fun CloudMusicContent(
    cloudState: CloudUiState,
    selectedQuality: NeteaseAudioQuality,
    currentCloudSongId: Long?,
    isPlaying: Boolean,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onLoginClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onQualityClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onOpenPlaylist: (NeteasePlaylist) -> Unit,
    onClosePlaylist: () -> Unit,
    onPlayTrack: (NeteaseTrack) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val playlist = cloudState.selectedPlaylist

    Column(modifier = modifier.fillMaxSize()) {
        if (cloudState.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                color = palette.accent,
                trackColor = palette.accentSoft,
            )
        }

        if (playlist != null) {
            // Playlist detail header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClosePlaylist, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回歌单", tint = palette.textPrimary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "共 ${cloudState.playlistTracks.size.takeIf { it > 0 } ?: playlist.trackCount} 首",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = cloudState.playlistTracks,
                    key = { it.id },
                    contentType = { "cloud_track" },
                ) { track ->
                    CloudTrackRow(
                        track = track,
                        isCurrent = currentCloudSongId == track.id,
                        isPlaying = currentCloudSongId == track.id && isPlaying,
                        isResolving = cloudState.resolvingTrackId == track.id,
                        getCachedRemote = getCachedRemote,
                        loadRemote = loadRemote,
                        onClick = { onPlayTrack(track) },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "account_card", contentType = "account_card") {
                    CloudAccountCard(
                        cloudState = cloudState,
                        getCachedRemote = getCachedRemote,
                        loadRemote = loadRemote,
                        onLoginClick = onLoginClick,
                        onRefreshClick = onRefreshClick,
                        onLogoutClick = onLogoutClick,
                    )
                }

                item(key = "cloud_search", contentType = "cloud_search") {
                    CloudSearchBox(
                        query = cloudState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        onSearchSubmit = onSearchSubmit,
                    )
                }

                item(key = "cloud_quality_bar", contentType = "cloud_quality_bar") {
                    val qShape = remember { RoundedCornerShape(14.dp) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(qShape)
                            .background(palette.surface)
                            .border(0.8.dp, palette.borderTop, qShape)
                            .clickable(onClick = onQualityClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "网易云播放音质",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${selectedQuality.label} · ${selectedQuality.badge}",
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (cloudState.searchResults.isNotEmpty()) {
                    item(key = "search_header", contentType = "section_header") {
                        Text(
                            text = "云端搜索结果（${cloudState.searchResults.size}）",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                        )
                    }
                    items(
                        items = cloudState.searchResults,
                        key = { "search_${it.id}" },
                        contentType = { "cloud_track" },
                    ) { track ->
                        CloudTrackRow(
                            track = track,
                            isCurrent = currentCloudSongId == track.id,
                            isPlaying = currentCloudSongId == track.id && isPlaying,
                            isResolving = cloudState.resolvingTrackId == track.id,
                            getCachedRemote = getCachedRemote,
                            loadRemote = loadRemote,
                            onClick = { onPlayTrack(track) },
                        )
                    }
                } else if (cloudState.playlists.isNotEmpty()) {
                    item(key = "playlists_header", contentType = "section_header") {
                        Text(
                            text = "我的云端歌单（${cloudState.playlists.size}）",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                        )
                    }
                    items(
                        items = cloudState.playlists,
                        key = { it.id },
                        contentType = { "cloud_playlist" },
                    ) { item ->
                        CloudPlaylistRow(
                            playlist = item,
                            getCachedRemote = getCachedRemote,
                            loadRemote = loadRemote,
                            onClick = { onOpenPlaylist(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudAccountCard(
    cloudState: CloudUiState,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onLoginClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val account = cloudState.account

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevated = true,
    ) {
        if (account == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "网易云音乐 · 官方直连",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "无需自建后端 · Android Keystore AES-GCM 加密保存会话",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onLoginClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("官方网页登录网易云账号")
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    songId = null,
                    uri = null,
                    getCachedCover = { _, _ -> null },
                    loadCover = { _, _, _ -> null },
                    remoteUrl = account.avatarUrl,
                    getCachedRemote = getCachedRemote,
                    loadRemote = loadRemote,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    targetPx = 128,
                    iconSize = 22.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = account.nickname,
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (account.isVip) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "VIP",
                                color = palette.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = "已同步 ${cloudState.playlists.size} 个歌单 · Keystore 加密会话",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                    )
                }
                IconButton(onClick = onRefreshClick, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新歌单", tint = palette.textPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onLogoutClick, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "退出登录", tint = palette.danger, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun CloudSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val shape = remember { RoundedCornerShape(16.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.borderTop, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("搜索网易云歌曲、歌手...", color = palette.textSecondary, fontSize = 14.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "清空", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
        IconButton(onClick = onSearchSubmit, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "搜索", tint = palette.accent, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun CloudPlaylistRow(
    playlist: NeteasePlaylist,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val shape = remember { RoundedCornerShape(16.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surface)
            .border(0.8.dp, palette.borderTop, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            songId = null,
            uri = null,
            getCachedCover = { _, _ -> null },
            loadCover = { _, _, _ -> null },
            remoteUrl = playlist.coverUrl,
            getCachedRemote = getCachedRemote,
            loadRemote = loadRemote,
            modifier = Modifier.size(50.dp),
            shape = RoundedCornerShape(12.dp),
            targetPx = 160,
            iconSize = 22.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${playlist.trackCount} 首 · ${playlist.creatorName.ifBlank { "网易云歌单" }}",
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CloudTrackRow(
    track: NeteaseTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isResolving: Boolean,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val shape = remember { RoundedCornerShape(16.dp) }
    val rowBg = if (isCurrent) palette.accentSoft.copy(alpha = 0.28f) else palette.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(rowBg)
            .border(0.8.dp, palette.borderTop, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            songId = null,
            uri = null,
            getCachedCover = { _, _ -> null },
            loadCover = { _, _, _ -> null },
            remoteUrl = track.coverUrl,
            getCachedRemote = getCachedRemote,
            loadRemote = loadRemote,
            modifier = Modifier.size(46.dp),
            shape = RoundedCornerShape(10.dp),
            targetPx = 160,
            iconSize = 20.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    color = if (isCurrent) palette.accent else palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (track.isVipOnly) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "VIP",
                        color = palette.accent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.accentSoft)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(track.artist)
                    if (track.durationMs > 0L) {
                        append(" · ")
                        append(FormatUtils.formatDuration(track.durationMs))
                    }
                    if (isPlaying) append(" · 播放中")
                },
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isResolving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = palette.accent,
            )
        }
    }
}
