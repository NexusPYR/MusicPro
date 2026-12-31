package com.nexuspyr.musicpro.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.nexuspyr.musicpro.cloud.CloudSearchTab
import com.nexuspyr.musicpro.cloud.HotSearchWord
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.cloud.NeteasePlaylist
import com.nexuspyr.musicpro.cloud.NeteaseTrack
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.liquidGlassCard
import com.nexuspyr.musicpro.ui.glass.rememberGlassSegmentedColors
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.viewmodel.CloudUiState
import com.nexuspyr.musicpro.util.FormatUtils
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle

/** Plain non-state holder so onGloballyPositioned NEVER triggers recomposition during scrolling. */
private class BoundsRef(var rect: Rect? = null)

@Composable
fun CloudMusicContent(
    cloudState: CloudUiState,
    selectedQuality: NeteaseAudioQuality,
    currentCloudSongId: Long?,
    isPlaying: Boolean,
    topContentPadding: Dp = 0.dp,
    bottomContentPadding: Dp = 118.dp,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onLoginClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onQualityClick: () -> Unit,
    onOpenDailyRecommend: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchTabChange: (CloudSearchTab) -> Unit,
    onSearchSubmit: () -> Unit,
    onHotWordClick: (String) -> Unit,
    onOpenPlaylist: (NeteasePlaylist) -> Unit,
    onCloseCollection: () -> Unit,
    onPlayTrack: (NeteaseTrack, List<NeteaseTrack>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val fling = MochiScrollDefaults.flingBehavior()
    val inDetail = cloudState.selectedCollectionTitle != null
    val isSearchMode = cloudState.hasSearched || cloudState.searchQuery.isNotBlank()

    // Non-state refs eliminate recomposition storms on scroll & card morph
    val rootBoundsRef = remember { BoundsRef() }
    val originRectRef = remember { BoundsRef() }
    var originCoverUrl by remember { mutableStateOf<String?>(null) }

    var cachedTitle by remember { mutableStateOf("") }
    var cachedSubtitle by remember { mutableStateOf("") }
    var cachedTracks by remember { mutableStateOf<List<NeteaseTrack>>(emptyList()) }
    if (inDetail) {
        cachedTitle = cloudState.selectedCollectionTitle.orEmpty()
        cachedSubtitle = cloudState.selectedCollectionSubtitle
        cachedTracks = cloudState.selectedCollectionTracks
    }

    val expandProgress = remember { Animatable(if (inDetail) 1f else 0f) }
    var showMorphOverlay by remember { mutableStateOf(inDetail) }

    LaunchedEffect(inDetail) {
        if (inDetail) {
            showMorphOverlay = true
            expandProgress.animateTo(
                targetValue = 1f,
                animationSpec = MochiSprings.crisp(420),
            )
        } else if (showMorphOverlay) {
            expandProgress.animateTo(
                targetValue = 0f,
                animationSpec = MochiSprings.smooth(320),
            )
            showMorphOverlay = false
        }
    }

    val morphShape = remember { MochiRoundedRectangle(24.dp) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootBoundsRef.rect = coords.boundsInRoot()
            },
    ) {
        // LAYER A: Cloud Home + Search (reads expandProgress ONLY in graphicsLayer -> zero recomposition)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    if (p > 0.001f) {
                        val s = lerp(1f, 0.94f, p)
                        scaleX = s
                        scaleY = s
                        alpha = lerp(1f, 0.50f, p)
                    }
                },
        ) {
            // Persistent Glass Search Bar at top so Discovery <-> Search transitions never jump
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topContentPadding, start = 14.dp, end = 14.dp, bottom = 8.dp),
            ) {
                CloudSearchBox(
                    query = cloudState.searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onSearchSubmit = onSearchSubmit,
                )
            }

            if (cloudState.isLoading && !inDetail) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
                    color = palette.accent,
                    trackColor = palette.accentSoft,
                )
            }

            // Smooth Mochi spring + fade + scale transition between Search Results and Discovery Home
            AnimatedContent(
                targetState = isSearchMode,
                transitionSpec = {
                    val slideSpec = MochiSprings.smooth<IntOffset>(380)
                    val scaleSpec = MochiSprings.smooth<Float>(380)
                    if (targetState) {
                        // Entering Search Results
                        (slideInVertically(slideSpec) { it / 10 } +
                            fadeIn(MochiMotionTokens.Fade) +
                            scaleIn(scaleSpec, initialScale = 0.97f)) togetherWith
                            (slideOutVertically(slideSpec) { -it / 16 } +
                                fadeOut(MochiMotionTokens.FadeOut) +
                                scaleOut(scaleSpec, targetScale = 0.97f))
                    } else {
                        // Returning to Discovery ("返回发现") smoothly without flash
                        (slideInVertically(slideSpec) { -it / 14 } +
                            fadeIn(MochiMotionTokens.Fade) +
                            scaleIn(scaleSpec, initialScale = 0.97f)) togetherWith
                            (slideOutVertically(slideSpec) { it / 10 } +
                                fadeOut(MochiMotionTokens.FadeOut) +
                                scaleOut(scaleSpec, targetScale = 0.97f))
                    }
                },
                label = "cloudSearchDiscoverTransition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { searching ->
                if (searching) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        flingBehavior = fling,
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 2.dp,
                            bottom = bottomContentPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "search_tabs", contentType = "search_tabs") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val searchTabLabels = remember { persistentListOf("单曲", "歌单") }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlassCard(cornerRadius = null),
                                ) {
                                    MochiSegmentedControl(
                                        selectedIndex = cloudState.searchTab.ordinal,
                                        onSelect = { idx ->
                                            CloudSearchTab.entries.getOrNull(idx)?.let(onSearchTabChange)
                                        },
                                        items = searchTabLabels,
                                        colors = rememberGlassSegmentedColors(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(3.dp),
                                    )
                                }
                                TextButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier
                                        .liquidGlassCard(cornerRadius = null)
                                        .mochiPressDeform(scale = 0.93f),
                                ) {
                                    Text("返回发现", fontSize = 12.sp, color = palette.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (cloudState.searchTab == CloudSearchTab.SONGS) {
                            if (cloudState.searchSongs.isNotEmpty()) {
                                items(
                                    items = cloudState.searchSongs,
                                    key = { "search_song_${it.id}" },
                                    contentType = { "cloud_track" },
                                ) { track ->
                                    CloudTrackRow(
                                        track = track,
                                        isCurrent = currentCloudSongId == track.id,
                                        isPlaying = currentCloudSongId == track.id && isPlaying,
                                        isResolving = cloudState.resolvingTrackId == track.id,
                                        getCachedRemote = getCachedRemote,
                                        loadRemote = loadRemote,
                                        onClick = { onPlayTrack(track, cloudState.searchSongs) },
                                    )
                                }
                            } else if (cloudState.hasSearched && !cloudState.isLoading) {
                                item(key = "empty_search") {
                                    Text(
                                        text = "没有找到匹配的单曲，试试换个关键词",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                                    )
                                }
                            }
                        } else {
                            if (cloudState.searchPlaylists.isNotEmpty()) {
                                items(
                                    items = cloudState.searchPlaylists,
                                    key = { "search_pl_${it.id}" },
                                    contentType = { "cloud_playlist" },
                                ) { item ->
                                    CloudPlaylistRow(
                                        playlist = item,
                                        getCachedRemote = getCachedRemote,
                                        loadRemote = loadRemote,
                                        onClickWithBounds = { rect ->
                                            originRectRef.rect = rect
                                            originCoverUrl = item.coverUrl
                                            onOpenPlaylist(item)
                                        },
                                    )
                                }
                            } else if (cloudState.hasSearched && !cloudState.isLoading) {
                                item(key = "empty_search_pl") {
                                    Text(
                                        text = "没有找到匹配的歌单",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        flingBehavior = fling,
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 2.dp,
                            bottom = bottomContentPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (cloudState.hotSearch.isNotEmpty()) {
                            item(key = "hot_search", contentType = "hot_search") {
                                HotSearchRow(
                                    words = cloudState.hotSearch,
                                    onWordClick = onHotWordClick,
                                )
                            }
                        }

                        item(key = "account_card", contentType = "account_card") {
                            CloudAccountCard(
                                cloudState = cloudState,
                                selectedQuality = selectedQuality,
                                getCachedRemote = getCachedRemote,
                                loadRemote = loadRemote,
                                onLoginClick = onLoginClick,
                                onRefreshClick = onRefreshClick,
                                onLogoutClick = onLogoutClick,
                                onQualityClick = onQualityClick,
                            )
                        }

                        if (cloudState.account != null) {
                            item(key = "daily_recommend_banner", contentType = "daily_banner") {
                                DailyRecommendBanner(
                                    count = cloudState.dailyRecommend.size,
                                    previewTitle = cloudState.dailyRecommend.firstOrNull()?.title,
                                    onClickWithBounds = { rect ->
                                        originRectRef.rect = rect
                                        originCoverUrl = cloudState.dailyRecommend.firstOrNull()?.coverUrl
                                        onOpenDailyRecommend()
                                    },
                                )
                            }
                        }

                        if (cloudState.recommendedPlaylists.isNotEmpty()) {
                            item(key = "rec_playlists_header", contentType = "section_header") {
                                Text(
                                    text = "发现 · 推荐歌单",
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                                )
                            }
                            item(key = "rec_playlists_row", contentType = "rec_playlists_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp),
                                ) {
                                    items(
                                        items = cloudState.recommendedPlaylists,
                                        key = { "rec_${it.id}" },
                                    ) { playlist ->
                                        RecommendedPlaylistCard(
                                            playlist = playlist,
                                            getCachedRemote = getCachedRemote,
                                            loadRemote = loadRemote,
                                            onClickWithBounds = { rect ->
                                                originRectRef.rect = rect
                                                originCoverUrl = playlist.coverUrl
                                                onOpenPlaylist(playlist)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        if (cloudState.userPlaylists.isNotEmpty()) {
                            item(key = "user_playlists_header", contentType = "section_header") {
                                Text(
                                    text = "我的歌单（${cloudState.userPlaylists.size}）",
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                                )
                            }
                            items(
                                items = cloudState.userPlaylists,
                                key = { "user_pl_${it.id}" },
                                contentType = { "cloud_playlist" },
                            ) { item ->
                                CloudPlaylistRow(
                                    playlist = item,
                                    getCachedRemote = getCachedRemote,
                                    loadRemote = loadRemote,
                                    onClickWithBounds = { rect ->
                                        originRectRef.rect = rect
                                        originCoverUrl = item.coverUrl
                                        onOpenPlaylist(item)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // LAYER B + C: Pure GPU graphicsLayer Card-Expand-to-Page (ZERO recomposition / ZERO relayout per frame)
        if (showMorphOverlay) {
            val scrimInteraction = remember { MutableInteractionSource() }
            val maxScrimAlpha = if (palette.isDark) 0.44f else 0.18f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = maxScrimAlpha * expandProgress.value.coerceIn(0f, 1f) }
                    .background(Color.Black)
                    .clickable(interactionSource = scrimInteraction, indication = null, onClick = {}),
            )

            val detailGradient = remember(palette.bgTop, palette.bgBottom) {
                Brush.verticalGradient(colors = listOf(palette.bgTop, palette.bgBottom))
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = expandProgress.value.coerceIn(0f, 1f)
                        val rootW = size.width.coerceAtLeast(1f)
                        val rootH = size.height.coerceAtLeast(1f)
                        val rootRect = rootBoundsRef.rect
                        val origin = originRectRef.rect

                        val startRect = if (rootRect != null && origin != null) {
                            Rect(
                                left = (origin.left - rootRect.left).coerceIn(0f, rootW),
                                top = (origin.top - rootRect.top).coerceIn(0f, rootH),
                                right = (origin.right - rootRect.left).coerceIn(0f, rootW),
                                bottom = (origin.bottom - rootRect.top).coerceIn(0f, rootH),
                            )
                        } else {
                            Rect(rootW * 0.08f, rootH * 0.25f, rootW * 0.92f, rootH * 0.45f)
                        }

                        val startScaleX = (startRect.width / rootW).coerceIn(0.22f, 1f)
                        val startScaleY = (startRect.height / rootH).coerceIn(0.10f, 1f)
                        scaleX = lerp(startScaleX, 1f, p)
                        scaleY = lerp(startScaleY, 1f, p)
                        translationX = lerp(startRect.center.x - rootW / 2f, 0f, p)
                        translationY = lerp(startRect.center.y - rootH / 2f, 0f, p)
                        alpha = (p * 3.2f).coerceIn(0f, 1f)
                        clip = p < 0.995f
                        shape = if (p < 0.995f) morphShape else RectangleShape
                    }
                    .background(detailGradient),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = topContentPadding)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .liquidGlassCard(cornerRadius = 20.dp, elevated = true)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onCloseCollection,
                            modifier = Modifier
                                .size(36.dp)
                                .mochiPressDeform(scale = 0.9f),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = palette.textPrimary,
                            )
                        }
                        if (!originCoverUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(4.dp))
                            CoverArt(
                                songId = null,
                                uri = null,
                                getCachedCover = { _, _ -> null },
                                loadCover = { _, _, _ -> null },
                                remoteUrl = originCoverUrl,
                                getCachedRemote = getCachedRemote,
                                loadRemote = loadRemote,
                                modifier = Modifier.size(36.dp),
                                shape = MochiRoundedRectangle(10.dp),
                                targetPx = 120,
                                iconSize = 18.dp,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cachedTitle,
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = cachedSubtitle,
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (cachedTracks.isNotEmpty()) {
                            TextButton(
                                onClick = { onPlayTrack(cachedTracks.first(), cachedTracks) },
                                modifier = Modifier.mochiPressDeform(scale = 0.94f),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("播放全部", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (cloudState.isLoading && inDetail) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            color = palette.accent,
                            trackColor = palette.accentSoft,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        flingBehavior = fling,
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 4.dp,
                            bottom = bottomContentPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = cachedTracks,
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
                                onClick = { onPlayTrack(track, cachedTracks) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HotSearchRow(
    words: List<HotSearchWord>,
    onWordClick: (String) -> Unit,
) {
    val palette = LocalGlassPalette.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "hot_icon") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = palette.danger,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text("热搜", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        items(words, key = { it.word }) { item ->
            Text(
                text = item.word,
                color = palette.textPrimary,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .mochiPressDeform(scale = 0.94f, follow = 1.dp)
                    .liquidGlassCard(cornerRadius = null)
                    .clickable { onWordClick(item.word) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun DailyRecommendBanner(
    count: Int,
    previewTitle: String?,
    onClickWithBounds: (Rect?) -> Unit,
) {
    val palette = LocalGlassPalette.current
    val boundsRef = remember { BoundsRef() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { boundsRef.rect = it.boundsInRoot() }
            .mochiPressDeform(scale = 0.975f, follow = 3.dp)
            .liquidGlassCard(cornerRadius = 18.dp, highlighted = true)
            .clickable { onClickWithBounds(boundsRef.rect) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MochiRoundedRectangle(13.dp))
                .background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (palette.isDark) Color(0xFF071320) else Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "每日歌曲推荐${if (count > 0) " · $count 首" else ""}",
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (!previewTitle.isNullOrBlank()) "今日主打：《$previewTitle》等" else "根据你的网易云听歌偏好实时生成",
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.Rounded.PlayArrow, contentDescription = "打开日推", tint = palette.accent, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun RecommendedPlaylistCard(
    playlist: NeteasePlaylist,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onClickWithBounds: (Rect?) -> Unit,
) {
    val palette = LocalGlassPalette.current
    val boundsRef = remember { BoundsRef() }
    Column(
        modifier = Modifier
            .width(124.dp)
            .onGloballyPositioned { boundsRef.rect = it.boundsInRoot() }
            .mochiPressDeform(scale = 0.95f, follow = 2.dp)
            .liquidGlassCard(cornerRadius = 16.dp)
            .clickable { onClickWithBounds(boundsRef.rect) }
            .padding(8.dp),
    ) {
        CoverArt(
            songId = null,
            uri = null,
            getCachedCover = { _, _ -> null },
            loadCover = { _, _, _ -> null },
            remoteUrl = playlist.coverUrl,
            getCachedRemote = getCachedRemote,
            loadRemote = loadRemote,
            modifier = Modifier.size(108.dp),
            shape = MochiRoundedRectangle(11.dp),
            targetPx = 220,
            iconSize = 28.dp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = playlist.name,
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            lineHeight = 16.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CloudAccountCard(
    cloudState: CloudUiState,
    selectedQuality: NeteaseAudioQuality,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onLoginClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onQualityClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val account = cloudState.account

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassCard(cornerRadius = 18.dp, elevated = true),
    ) {
        if (account == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "网易云账号 · 官方直连",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "登录解锁每日推荐、个人歌单、红心同步与无损/母带音质",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier.weight(1f).mochiPressDeform(),
                        shape = MochiCapsule,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("登录网易云", fontSize = 13.sp)
                    }
                    TextButton(onClick = onQualityClick) {
                        Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(selectedQuality.badge, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    targetPx = 128,
                    iconSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = account.nickname,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (account.isVip) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "VIP",
                                color = palette.accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(MochiCapsule)
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = "音质：${selectedQuality.label} (${selectedQuality.badge}) · 点击切换",
                        color = palette.accent,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable(onClick = onQualityClick),
                    )
                }
                IconButton(onClick = onQualityClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.HighQuality, contentDescription = "音质设置", tint = palette.accent, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRefreshClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = palette.textPrimary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onLogoutClick, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "退出登录", tint = palette.danger, modifier = Modifier.size(19.dp))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassCard(cornerRadius = null)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("联网搜索网易云全曲库（单曲 / 歌单）...", color = palette.textSecondary, fontSize = 13.sp)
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
    onClickWithBounds: (Rect?) -> Unit,
) {
    val palette = LocalGlassPalette.current
    val boundsRef = remember { BoundsRef() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { boundsRef.rect = it.boundsInRoot() }
            .mochiPressDeform(scale = 0.985f, follow = 2.dp)
            .liquidGlassCard(cornerRadius = 18.dp)
            .clickable { onClickWithBounds(boundsRef.rect) }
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
            modifier = Modifier.size(48.dp),
            shape = MochiRoundedRectangle(12.dp),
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mochiPressDeform(scale = 0.985f, follow = 2.dp)
            .liquidGlassCard(cornerRadius = 18.dp, highlighted = isCurrent)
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
            shape = MochiRoundedRectangle(12.dp),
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
                            .clip(MochiCapsule)
                            .background(palette.accentSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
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
