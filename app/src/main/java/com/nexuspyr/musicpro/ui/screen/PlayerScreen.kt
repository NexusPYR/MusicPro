package com.nexuspyr.musicpro.ui.screen

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexuspyr.musicpro.data.model.RepeatMode
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.player.PlaybackProgress
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.util.FormatUtils
import com.nexuspyr.musicpro.util.LyricsParser
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FullPlayerScreen(
    playback: PlaybackUiState,
    progressFlow: StateFlow<PlaybackProgress>,
    currentSong: Song?,
    isCurrentLiked: Boolean,
    getCachedLocalCover: (Long, Int) -> ImageBitmap?,
    loadLocalCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    getCachedRemoteCover: (String, Int) -> ImageBitmap?,
    loadRemoteCover: suspend (String, Int) -> ImageBitmap?,
    loadLyrics: suspend (Song?, Long?) -> ParsedLyrics,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val progress by progressFlow.collectAsStateWithLifecycle()

    var showLyrics by remember { mutableStateOf(false) }
    var lyrics by remember(playback.currentMediaId) { mutableStateOf(ParsedLyrics(emptyList(), false)) }
    var isLoadingLyrics by remember(playback.currentMediaId) { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var sliderDragMs by remember { mutableFloatStateOf(0f) }

    val vinylRotation = remember { Animatable(0f) }
    LaunchedEffect(playback.playWhenReady) {
        if (playback.playWhenReady) {
            val start = vinylRotation.value % 360f
            vinylRotation.snapTo(start)
            vinylRotation.animateTo(
                targetValue = start + 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 20_000, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Restart,
                ),
            )
        }
    }

    LaunchedEffect(playback.currentMediaId) {
        isLoadingLyrics = true
        lyrics = loadLyrics(currentSong, playback.currentCloudSongId)
        isLoadingLyrics = false
    }

    val activeLyricIndex = remember(lyrics, progress.positionMs) {
        LyricsParser.findActiveLineIndex(lyrics, progress.positionMs)
    }
    val previewLyric = if (activeLyricIndex in lyrics.lines.indices) {
        lyrics.lines[activeLyricIndex]
    } else {
        lyrics.lines.firstOrNull()
    }

    val scrimAlpha = (1f - (dragOffsetY.value / 700f)).coerceIn(0.20f, 1f)
    val toggleInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.sheetSurface.copy(alpha = 0.90f * scrimAlpha))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                        scope.launch { dragOffsetY.snapTo(next) }
                    },
                    onDragEnd = {
                        if (dragOffsetY.value > 220f) {
                            onDismiss()
                        } else {
                            scope.launch { dragOffsetY.animateTo(0f, tween(220)) }
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetY.animateTo(0f, tween(220)) }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "收起播放器",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Text(
                    text = if (showLyrics) "同步歌词" else if (playback.currentCloudSongId != null) "网易云正在播放" else "正在播放",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "切换歌词",
                        tint = if (showLyrics) palette.accent else palette.textPrimary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = null,
                    ) { showLyrics = !showLyrics },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(targetState = showLyrics, label = "vinylOrLyrics") { lyricsVisible ->
                    if (lyricsVisible) {
                        LyricsPane(
                            lyrics = lyrics,
                            isLoading = isLoadingLyrics,
                            activeIndex = activeLyricIndex,
                            onLineTap = { timeMs ->
                                if (lyrics.isSynced) onSeekTo(timeMs)
                            },
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            VinylArtwork(
                                songId = playback.currentSongId,
                                uri = playback.currentUri,
                                remoteUrl = playback.currentCoverUrl,
                                rotationDegrees = vinylRotation.value,
                                getCachedLocalCover = getCachedLocalCover,
                                loadLocalCover = loadLocalCover,
                                getCachedRemoteCover = getCachedRemoteCover,
                                loadRemoteCover = loadRemoteCover,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            // Live single-line lyric preview directly beneath the vinyl (tap to expand)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = when {
                                        isLoadingLyrics -> "正在从网易云加载同步歌词..."
                                        previewLyric != null -> previewLyric.text
                                        else -> "轻点查看歌词"
                                    },
                                    color = if (previewLyric != null) palette.textPrimary else palette.textSecondary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                                if (!previewLyric?.translation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = previewLyric?.translation.orEmpty(),
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playback.currentTitle,
                        color = palette.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = playback.currentArtist,
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (playback.currentCloudSongId != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = playback.currentQualityBadge ?: "音质",
                                color = palette.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentSoft)
                                    .clickable(onClick = onOpenQualitySheet)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                IconButton(onClick = onOpenComments) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = "网易云评论",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(23.dp),
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    enabled = currentSong != null || playback.currentCloudSongId != null,
                ) {
                    Icon(
                        imageVector = if (isCurrentLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (isCurrentLiked) palette.danger else palette.textPrimary,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val durationMs = progress.durationMs.coerceAtLeast(1L)
            val displayPosMs = if (isSeeking) sliderDragMs.toLong() else progress.positionMs
            Slider(
                value = displayPosMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                onValueChange = { value ->
                    isSeeking = true
                    sliderDragMs = value
                },
                onValueChangeFinished = {
                    isSeeking = false
                    onSeekTo(sliderDragMs.toLong())
                },
                valueRange = 0f..durationMs.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = palette.accent,
                    activeTrackColor = palette.accent,
                    inactiveTrackColor = palette.accent.copy(alpha = 0.22f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = FormatUtils.formatDuration(displayPosMs),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )
                Text(
                    text = FormatUtils.formatDuration(progress.durationMs),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = onCycleRepeatMode) {
                    val icon = when (playback.repeatMode) {
                        RepeatMode.ALL -> Icons.Rounded.Repeat
                        RepeatMode.ONE -> Icons.Rounded.RepeatOne
                        RepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
                    }
                    Icon(icon, contentDescription = playback.repeatMode.label, tint = palette.textPrimary)
                }

                IconButton(onClick = onSkipPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "播放或暂停",
                        tint = if (palette.isDark) Color(0xFF071320) else Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }

                IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }

                IconButton(onClick = onOpenQueue) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = palette.textPrimary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun VinylArtwork(
    songId: Long?,
    uri: Uri?,
    remoteUrl: String?,
    rotationDegrees: Float,
    getCachedLocalCover: (Long, Int) -> ImageBitmap?,
    loadLocalCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    getCachedRemoteCover: (String, Int) -> ImageBitmap?,
    loadRemoteCover: suspend (String, Int) -> ImageBitmap?,
) {
    val palette = LocalGlassPalette.current
    val vinylBrush = remember {
        Brush.radialGradient(
            colors = listOf(Color(0xFF2B2E36), Color(0xFF101218), Color(0xFF1D2028)),
        )
    }
    Box(
        modifier = Modifier
            .size(264.dp)
            .graphicsLayer { rotationZ = rotationDegrees }
            .clip(CircleShape)
            .background(vinylBrush)
            .border(2.dp, palette.borderTop, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        CoverArt(
            songId = songId,
            uri = uri,
            getCachedCover = getCachedLocalCover,
            loadCover = loadLocalCover,
            remoteUrl = remoteUrl,
            getCachedRemote = getCachedRemoteCover,
            loadRemote = loadRemoteCover,
            modifier = Modifier
                .size(180.dp)
                .border(3.dp, Color(0xFF0D0F14), CircleShape),
            shape = CircleShape,
            targetPx = 512,
            iconSize = 52.dp,
        )
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.sheetSurface)
                .border(1.dp, palette.borderTop, CircleShape),
        )
    }
}

@Composable
private fun LyricsPane(
    lyrics: ParsedLyrics,
    isLoading: Boolean,
    activeIndex: Int,
    onLineTap: (Long) -> Unit,
) {
    val palette = LocalGlassPalette.current
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "正在从网易云加载同步歌词...",
                color = palette.textSecondary,
                fontSize = 14.sp,
            )
        }
        return
    }
    if (lyrics.lines.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "暂无同步歌词\n点击返回黑胶封面",
                color = palette.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 48.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val isActive = index == activeIndex
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = lyrics.isSynced) { onLineTap(line.timeMs) }
                    .padding(vertical = 4.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = line.text,
                    color = if (isActive) palette.accent else palette.textSecondary.copy(alpha = 0.85f),
                    fontSize = if (isActive) 18.sp else 15.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
                if (!line.translation.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = line.translation,
                        color = if (isActive) palette.textPrimary.copy(alpha = 0.9f) else palette.textSecondary.copy(alpha = 0.65f),
                        fontSize = if (isActive) 14.sp else 12.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
