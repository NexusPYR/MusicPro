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
import androidx.compose.runtime.mutableLongStateOf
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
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
    var manualOffsetMs by remember(playback.currentMediaId) { mutableLongStateOf(0L) }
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

    val effectiveLyricPosMs = (progress.positionMs + playback.lyricBaseOffsetMs + manualOffsetMs).coerceAtLeast(0L)
    val activeLyricIndex = remember(lyrics, effectiveLyricPosMs) {
        LyricsParser.findActiveLineIndex(lyrics, effectiveLyricPosMs)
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
                            scope.launch { dragOffsetY.animateTo(0f, MochiSprings.bouncy(380)) }
                        }
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetY.animateTo(0f, MochiSprings.bouncy(380)) }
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
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                MochiBlurCrossfade(
                    targetState = showLyrics,
                    transition = MochiBlurTransitions.Appear,
                    modifier = Modifier.fillMaxSize(),
                ) { lyricsVisible ->
                    if (lyricsVisible) {
                        LyricsPane(
                            lyrics = lyrics,
                            isLoading = isLoadingLyrics,
                            activeIndex = activeLyricIndex,
                            manualOffsetMs = manualOffsetMs,
                            onAdjustOffset = { delta -> manualOffsetMs += delta },
                            onResetOffset = { manualOffsetMs = 0L },
                            onConfirmSeek = { lyricTimeMs ->
                                if (lyrics.isSynced) {
                                    val targetPlayerPos = (lyricTimeMs - playback.lyricBaseOffsetMs - manualOffsetMs)
                                        .coerceAtLeast(0L)
                                    onSeekTo(targetPlayerPos)
                                }
                            },
                            onBackToVinyl = { showLyrics = false },
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = toggleInteraction,
                                    indication = null,
                                ) { showLyrics = true },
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
                            // Live single-line lyric preview with Mochi blur-dissolve per lyric line
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                MochiBlurText(
                                    text = when {
                                        isLoadingLyrics -> "正在从网易云加载同步歌词..."
                                        previewLyric != null -> previewLyric.text
                                        else -> "轻点查看歌词"
                                    },
                                    color = if (previewLyric != null) palette.textPrimary else palette.textSecondary,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    transition = MochiBlurTransitions.Replace,
                                    contentAlignment = Alignment.Center,
                                )
                                if (!previewLyric?.translation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    MochiBlurText(
                                        text = previewLyric.translation.orEmpty(),
                                        color = palette.textSecondary,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 12.sp,
                                            textAlign = TextAlign.Center,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        transition = MochiBlurTransitions.Subtle,
                                        contentAlignment = Alignment.Center,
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
                IconButton(onClick = onOpenComments, modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp)) {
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
                    modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp),
                ) {
                    Icon(
                        imageVector = if (isCurrentLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (isCurrentLiked) palette.danger else palette.textPrimary,
                        modifier = Modifier
                            .size(25.dp)
                            .mochiBounce(trigger = isCurrentLiked),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val durationMs = progress.durationMs.coerceAtLeast(1L)
            val displayPosMs = if (isSeeking) sliderDragMs.toLong() else progress.positionMs
            MochiSlider(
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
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
                IconButton(onClick = onCycleRepeatMode, modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp)) {
                    val icon = when (playback.repeatMode) {
                        RepeatMode.ALL -> Icons.Rounded.Repeat
                        RepeatMode.ONE -> Icons.Rounded.RepeatOne
                        RepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
                    }
                    Icon(
                        icon,
                        contentDescription = playback.repeatMode.label,
                        tint = palette.textPrimary,
                        modifier = Modifier.mochiBounce(trigger = playback.repeatMode),
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(48.dp).mochiPressDeform(scale = 0.88f, follow = 2.dp),
                ) {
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
                        .mochiPressDeform(scale = 0.90f, follow = 3.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "播放或暂停",
                        tint = if (palette.isDark) Color(0xFF071320) else Color.White,
                        modifier = Modifier
                            .size(36.dp)
                            .mochiBounce(trigger = playback.isPlaying),
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(48.dp).mochiPressDeform(scale = 0.88f, follow = 2.dp),
                ) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(34.dp),
                    )
                }

                IconButton(onClick = onOpenQueue, modifier = Modifier.mochiPressDeform(scale = 0.88f, follow = 2.dp)) {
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
    manualOffsetMs: Long,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onConfirmSeek: (Long) -> Unit,
    onBackToVinyl: () -> Unit,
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
        val emptyTap = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = emptyTap, indication = null, onClick = onBackToVinyl),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "暂无同步歌词\n轻点返回黑胶封面",
                color = palette.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    var pendingSeekIndex by remember(lyrics) { mutableStateOf<Int?>(null) }
    var userBrowsing by remember { mutableStateOf(false) }

    // Pause auto-scroll briefly while user manually scrolls lyrics
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userBrowsing = true
        } else if (userBrowsing) {
            delay(3_000L)
            userBrowsing = false
        }
    }

    // Auto-dismiss pending seek confirmation if user doesn't confirm within 4.5s
    LaunchedEffect(pendingSeekIndex) {
        if (pendingSeekIndex != null) {
            delay(4_500L)
            pendingSeekIndex = null
        }
    }

    LaunchedEffect(activeIndex, userBrowsing, pendingSeekIndex) {
        if (activeIndex >= 0 && !userBrowsing && pendingSeekIndex == null) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    val selectedLine = pendingSeekIndex?.let { idx -> lyrics.lines.getOrNull(idx) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Explicit 2-step seek confirmation pill with MochiBlurVisibility pop-in/out
        MochiBlurVisibility(
            visible = selectedLine != null && lyrics.isSynced,
            transition = MochiBlurTransitions.Appear,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val line = selectedLine ?: return@MochiBlurVisibility
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .mochiPressDeform(scale = 0.97f, follow = 2.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentSoft)
                    .border(1.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onConfirmSeek(line.timeMs)
                            pendingSeekIndex = null
                            userBrowsing = false
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "确认跳转",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "跳转到 ${FormatUtils.formatDuration(line.timeMs)} 播放",
                        color = palette.accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "取消",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { pendingSeekIndex = null }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }

        LazyColumn(
            state = listState,
            flingBehavior = MochiScrollDefaults.flingBehavior(),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 36.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(lyrics.lines) { index, line ->
                val isActive = index == activeIndex
                val isPending = index == pendingSeekIndex
                val rowInteraction = remember(index) { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isPending) palette.accentSoft.copy(alpha = 0.45f) else Color.Transparent)
                        .border(
                            width = if (isPending) 1.dp else 0.dp,
                            color = if (isPending) palette.accent else Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable(
                            enabled = lyrics.isSynced,
                            interactionSource = rowInteraction,
                            indication = null,
                        ) {
                            // Step 1: Select line for confirmation instead of seeking immediately
                            pendingSeekIndex = if (pendingSeekIndex == index) null else index
                        }
                        .padding(vertical = 6.dp, horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = line.text,
                        color = when {
                            isPending -> palette.textPrimary
                            isActive -> palette.accent
                            else -> palette.textSecondary.copy(alpha = 0.85f)
                        },
                        fontSize = if (isActive || isPending) 18.sp else 15.sp,
                        fontWeight = if (isActive || isPending) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    )
                    if (!line.translation.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = line.translation,
                            color = if (isActive || isPending) palette.textPrimary.copy(alpha = 0.9f) else palette.textSecondary.copy(alpha = 0.65f),
                            fontSize = if (isActive || isPending) 14.sp else 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // Compact timeline calibration bar (-0.5s / offset / +0.5s) for fine-tuning any song
        if (lyrics.isSynced) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val pillShape = remember { RoundedCornerShape(10.dp) }
                Text(
                    text = "-0.5s",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(palette.surface)
                        .clickable { onAdjustOffset(-500L) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (manualOffsetMs == 0L) {
                        "歌词轴 0.0s"
                    } else {
                        val sign = if (manualOffsetMs > 0L) "+" else ""
                        String.format(java.util.Locale.US, "校准 %s%.1fs（点此重置）", sign, manualOffsetMs / 1000.0)
                    },
                    color = if (manualOffsetMs == 0L) palette.textSecondary else palette.accent,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(pillShape)
                        .clickable(enabled = manualOffsetMs != 0L, onClick = onResetOffset)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "+0.5s",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(palette.surface)
                        .clickable { onAdjustOffset(500L) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
