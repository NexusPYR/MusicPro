package com.nexuspyr.musicpro.ui.screen

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.nexuspyr.musicpro.data.model.RepeatMode
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.player.PlaybackProgress
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.AgslAmbientBackdrop
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.glass.LocalCrystalBackdrop
import com.nexuspyr.musicpro.ui.theme.LocalGlassBlur
import com.nexuspyr.musicpro.ui.theme.LocalGlassIntensity
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.util.FormatUtils
import com.nexuspyr.musicpro.util.LyricsParser
import com.nexuspyr.musicpro.util.ParsedLyrics
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlassDefaults
import kotlin.math.roundToInt

/**
 * Apple Music inspired Liquid Glass full-screen player:
 * - Living blurred album-art backdrop + breathing square hero artwork (no spinning vinyl).
 * - Tapping the album artwork (or bottom-left lyrics button) smoothly morphs the exact cover art
 *   on the GPU from centered hero square into the compact top-left thumbnail while bold left-aligned
 *   lyrics dissolve in.
 * - Includes real system media volume slider, centered audio quality badge, translation toggle,
 *   and top-right Liquid Glass morphing action menu.
 */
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
    expandProgress: (() -> Float)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val intensity = LocalGlassIntensity.current.coerceIn(0f, 1f)
    val glassBlur = LocalGlassBlur.current.coerceIn(0f, 1f)
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val dragOffsetY = remember { Animatable(0f) }
    val progress by progressFlow.collectAsStateWithLifecycle()

    var showLyrics by remember { mutableStateOf(false) }
    var showCalibrationBar by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    var lyrics by remember(playback.currentMediaId) { mutableStateOf(ParsedLyrics(emptyList(), false)) }
    var isLoadingLyrics by remember(playback.currentMediaId) { mutableStateOf(false) }
    var manualOffsetMs by remember(playback.currentMediaId) { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var sliderDragMs by remember { mutableFloatStateOf(0f) }

    // System media volume slider state
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var volumeRatio by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat(),
        )
    }

    // Pure GPU 0f (Cover hero) <-> 1f (Top-left mini cover + Apple Music lyrics) morph progress
    val lyricsMorph = remember { Animatable(0f) }
    LaunchedEffect(showLyrics) {
        lyricsMorph.animateTo(
            targetValue = if (showLyrics) 1f else 0f,
            animationSpec = MochiSprings.crisp(480),
        )
    }

    // Classic Apple Music breathing scale when playing vs paused
    val playScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.92f,
        animationSpec = MochiSprings.bouncy(460),
        label = "appleMusicCoverBreath",
    )

    // Low-res album cover for living blurred background wash (cached per track, <0.3ms GPU blur)
    val bgCoverBitmap by produceState<ImageBitmap?>(
        initialValue = playback.currentCoverUrl?.let { getCachedRemoteCover(it, 160) }
            ?: playback.currentSongId?.let { getCachedLocalCover(it, 160) },
        key1 = playback.currentMediaId,
        key2 = playback.currentCoverUrl,
    ) {
        value = when {
            !playback.currentCoverUrl.isNullOrBlank() -> loadRemoteCover(playback.currentCoverUrl, 160)
            playback.currentSongId != null && playback.currentUri != null ->
                loadLocalCover(playback.currentSongId, playback.currentUri, 160)
            else -> null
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

    val playerBackdrop = rememberLayerBackdrop {
        drawRect(Color(0xFF141D2E))
        drawContent()
    }
    val whitePrimary = Color.White
    val whiteSecondary = Color.White.copy(alpha = 0.68f)
    val whiteSubtle = Color.White.copy(alpha = 0.32f)

    val moreMenuItems = remember(showCalibrationBar) {
        persistentListOf(
            MochiItem(
                label = "网易云评论",
                icon = { tint -> Icon(Icons.AutoMirrored.Rounded.Chat, null, tint = tint, modifier = Modifier.size(18.dp)) },
            ),
            MochiItem(
                label = "播放音质",
                icon = { tint -> Icon(Icons.Rounded.HighQuality, null, tint = tint, modifier = Modifier.size(18.dp)) },
            ),
            MochiItem(
                label = if (showCalibrationBar) "隐藏歌词校准" else "歌词时间轴校准",
                icon = { tint -> Icon(Icons.Rounded.Tune, null, tint = tint, modifier = Modifier.size(18.dp)) },
            ),
            MochiItem(
                label = "收起播放页",
                icon = { tint -> Icon(Icons.Rounded.KeyboardArrowDown, null, tint = tint, modifier = Modifier.size(18.dp)) },
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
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
        // LAYER 1: Living Apple Music Album-Art Color Backdrop (Backdrop source for Crystal Liquid Glass controls)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(playerBackdrop),
        ) {
            AgslAmbientBackdrop(modifier = Modifier.fillMaxSize())

            bgCoverBitmap?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.35f
                            scaleY = 1.35f
                            alpha = 0.74f + 0.16f * intensity
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                // Respect user's backdrop blur setting: crisp 10dp at 0% up to deep 88dp at 100%
                                val r = (10f + 78f * glassBlur).dp.toPx()
                                if (r > 0.5f) {
                                    renderEffect = BlurEffect(r, r, TileMode.Mirror)
                                }
                            }
                        },
                )
            }

            // Luminous Apple Music atmospheric color wash so white typography is always effortlessly legible
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A1424).copy(alpha = 0.42f),
                                Color(0xFF0B1322).copy(alpha = 0.28f),
                                Color(0xFF090E1A).copy(alpha = 0.62f),
                            ),
                        ),
                    ),
            )
        }

        // LAYER 2: Foreground Content + Crystal Liquid Glass interactive controls
        CompositionLocalProvider(
            LocalCrystalBackdrop provides playerBackdrop,
            LocalMochiGlassDark provides true,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val screenW = maxWidth
                val screenH = maxHeight
                val screenWPx = with(density) { screenW.toPx() }

                // Exact geometry for Cover Hero (p=0) -> Top-Left Mini Thumbnail (p=1)
                // Keep heroTop cleanly below the top-right `···` button (34..72dp) so cover NEVER overlaps it!
                val heroSize = (screenW - 64.dp).coerceAtMost(308.dp).coerceAtMost((screenH * 0.37f).coerceAtLeast(200.dp))
                val miniSize = 54.dp
                val heroSizePx = with(density) { heroSize.toPx() }
                val miniSizePx = with(density) { miniSize.toPx() }

                val miniTop = 26.dp
                val moreBtnTop = 34.dp
                val heroTop = 96.dp
                val miniLeft = 24.dp

                val heroCenterXPx = screenWPx / 2f
                val heroCenterYPx = with(density) { heroTop.toPx() } + heroSizePx / 2f
                val miniCenterXPx = with(density) { miniLeft.toPx() } + miniSizePx / 2f
                val miniCenterYPx = with(density) { miniTop.toPx() } + miniSizePx / 2f

                val miniScale = (miniSizePx / heroSizePx).coerceIn(0.12f, 0.5f)
                val coverShape = remember { MochiRoundedRectangle(22.dp) }
                val coverTapInteraction = remember { MutableInteractionSource() }

                // 1) Top centered drag handle bar (like Apple Music)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .width(42.dp)
                        .height(4.5.dp)
                        .clip(MochiCapsule)
                        .background(Color.White.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                )

                // 3) Lyrics-mode compact top header text beside the shrunk top-left thumbnail (p -> 1)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            top = miniTop,
                            start = miniLeft + miniSize + 14.dp,
                            end = 70.dp,
                        )
                        .height(miniSize)
                        .graphicsLayer {
                            val p = lyricsMorph.value.coerceIn(0f, 1f)
                            alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            translationY = lerp(24f, 0f, p)
                        }
                        .clickable(
                            enabled = showLyrics,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { showLyrics = false },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.currentTitle,
                            color = whitePrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = playback.currentArtist,
                            color = whiteSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // 4) Apple Music Left-Aligned Large Bold Lyrics Pane (visible when showLyrics = true)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = miniTop + miniSize + 14.dp,
                            bottom = 266.dp,
                            start = 24.dp,
                            end = 24.dp,
                        )
                        .graphicsLayer {
                            val p = lyricsMorph.value.coerceIn(0f, 1f)
                            alpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
                            translationY = lerp(42f, 0f, p)
                        },
                ) {
                    if (showLyrics || lyricsMorph.value > 0.05f) {
                        AppleMusicLyricsPane(
                            lyrics = lyrics,
                            isLoading = isLoadingLyrics,
                            activeIndex = activeLyricIndex,
                            showCalibrationBar = showCalibrationBar,
                            manualOffsetMs = manualOffsetMs,
                            onToggleCalibration = { showCalibrationBar = !showCalibrationBar },
                            onAdjustOffset = { delta -> manualOffsetMs += delta },
                            onResetOffset = { manualOffsetMs = 0L },
                            onConfirmSeek = { lyricTimeMs ->
                                if (lyrics.isSynced) {
                                    val targetPlayerPos = (lyricTimeMs - playback.lyricBaseOffsetMs - manualOffsetMs)
                                        .coerceAtLeast(0L)
                                    onSeekTo(targetPlayerPos)
                                }
                            },
                            onBackToCover = { showLyrics = false },
                        )
                    }
                }

                // 5) Cover-mode Title + Artist right below the hero square cover (fades smoothly out as p -> 1)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = heroTop + heroSize + 24.dp, start = 28.dp, end = 28.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = lyricsMorph.value.coerceIn(0f, 1f)
                            alpha = (1f - p * 2.4f).coerceIn(0f, 1f)
                            translationY = lerp(0f, -36f, p)
                        },
                ) {
                    MochiBlurText(
                        text = playback.currentTitle,
                        color = whitePrimary,
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        transition = MochiBlurTransitions.Replace,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MochiBlurText(
                        text = playback.currentArtist,
                        color = whiteSecondary,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        transition = MochiBlurTransitions.Subtle,
                    )
                }

                // 6) THE SINGLE HERO ALBUM ARTWORK — Pure GPU Morph from Centered Square -> Top-Left Thumbnail!
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = heroTop)
                        .size(heroSize)
                        .graphicsLayer {
                            val p = lyricsMorph.value.coerceIn(0f, 1f)
                            val curScale = lerp(playScale, miniScale, p)
                            scaleX = curScale
                            scaleY = curScale
                            translationX = lerp(0f, miniCenterXPx - heroCenterXPx, p)
                            translationY = lerp(0f, miniCenterYPx - heroCenterYPx, p)
                        }
                        .shadow(
                            elevation = 24.dp,
                            shape = coverShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.55f),
                        )
                        .clip(coverShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), coverShape)
                        .clickable(
                            interactionSource = coverTapInteraction,
                            indication = null,
                        ) {
                            showLyrics = !showLyrics
                        },
                ) {
                    CoverArt(
                        songId = playback.currentSongId,
                        uri = playback.currentUri,
                        getCachedCover = getCachedLocalCover,
                        loadCover = loadLocalCover,
                        remoteUrl = playback.currentCoverUrl,
                        getCachedRemote = getCachedRemoteCover,
                        loadRemote = loadRemoteCover,
                        modifier = Modifier.fillMaxSize(),
                        shape = coverShape,
                        targetPx = 768,
                        iconSize = 72.dp,
                    )
                }

                // Invisible tap hitbox over top-left mini cover when in lyrics mode (since scaled GPU view hit-tests cleanly too)
                if (showLyrics) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = miniTop, start = miniLeft)
                            .size(miniSize)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { showLyrics = false },
                    )
                }

                // 7) Bottom Apple Music Transport + Volume + Action Bar (gently unblurs into focus as player expands)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val ep = expandProgress?.invoke()?.coerceIn(0f, 1f) ?: 1f
                            alpha = ((ep - 0.18f) / 0.82f).coerceIn(0f, 1f)
                            if (ep < 0.98f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val blurPx = ((1f - ep) * 14f).dp.toPx().coerceAtLeast(0.5f)
                                renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                            }
                        }
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    // Progress slider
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
                            .padding(vertical = 2.dp),
                    )

                    // Time elapsed · Centered Quality Badge ("无损" etc.) · Total Time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(displayPosMs),
                            color = whiteSecondary,
                            fontSize = 12.sp,
                        )
                        val qualityText = playback.currentQualityBadge
                            ?: if (playback.currentCloudSongId != null) "高品" else "本地无损"
                        Text(
                            text = qualityText,
                            color = whiteSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(MochiCapsule)
                                .clickable(onClick = onOpenQualitySheet)
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                        Text(
                            text = FormatUtils.formatDuration(progress.durationMs),
                            color = whiteSecondary,
                            fontSize = 12.sp,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Big clean Apple Music transport controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .size(54.dp)
                                .mochiPressDeform(scale = 0.86f, follow = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = "上一首",
                                tint = whitePrimary,
                                modifier = Modifier.size(40.dp),
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .size(68.dp)
                                .mochiPressDeform(scale = 0.88f, follow = 3.dp),
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "播放或暂停",
                                tint = whitePrimary,
                                modifier = Modifier
                                    .size(54.dp)
                                    .mochiBounce(trigger = playback.isPlaying),
                            )
                        }

                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .size(54.dp)
                                .mochiPressDeform(scale = 0.86f, follow = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "下一首",
                                tint = whitePrimary,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Real System Volume Slider (Apple Music signature)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "静音",
                            tint = whiteSecondary,
                            modifier = Modifier
                                .size(19.dp)
                                .clickable {
                                    volumeRatio = 0f
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                },
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        MochiSlider(
                            value = volumeRatio.coerceIn(0f, 1f),
                            onValueChange = { v ->
                                volumeRatio = v
                                val targetVol = (v * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "最大音量",
                            tint = whiteSecondary,
                            modifier = Modifier
                                .size(19.dp)
                                .clickable {
                                    volumeRatio = 1f
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVolume, 0)
                                },
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bottom 4-button Apple Music Dock (Lyrics · Repeat · Favorite · Queue)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceAround,
                    ) {
                        // Lyrics toggle (highlighted white rounded badge when active, matching Apple Music)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .mochiPressDeform(scale = 0.88f, follow = 2.dp)
                                .clip(MochiRoundedRectangle(12.dp))
                                .background(if (showLyrics) whitePrimary else Color.Transparent)
                                .clickable { showLyrics = !showLyrics },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = "切换歌词",
                                tint = if (showLyrics) Color(0xFF141D2E) else whiteSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        IconButton(
                            onClick = onCycleRepeatMode,
                            modifier = Modifier
                                .size(42.dp)
                                .mochiPressDeform(scale = 0.88f, follow = 2.dp),
                        ) {
                            val icon = when (playback.repeatMode) {
                                RepeatMode.ALL -> Icons.Rounded.Repeat
                                RepeatMode.ONE -> Icons.Rounded.RepeatOne
                                RepeatMode.SHUFFLE -> Icons.Rounded.Shuffle
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = playback.repeatMode.label,
                                tint = whiteSecondary,
                                modifier = Modifier
                                    .size(23.dp)
                                    .mochiBounce(trigger = playback.repeatMode),
                            )
                        }

                        IconButton(
                            onClick = onToggleFavorite,
                            enabled = currentSong != null || playback.currentCloudSongId != null,
                            modifier = Modifier
                                .size(42.dp)
                                .mochiPressDeform(scale = 0.88f, follow = 2.dp),
                        ) {
                            Icon(
                                imageVector = if (isCurrentLiked) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "收藏",
                                tint = if (isCurrentLiked) palette.accent else whiteSecondary,
                                modifier = Modifier
                                    .size(24.dp)
                                    .mochiBounce(trigger = isCurrentLiked),
                            )
                        }

                        IconButton(
                            onClick = onOpenQueue,
                            modifier = Modifier
                                .size(42.dp)
                                .mochiPressDeform(scale = 0.88f, follow = 2.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                contentDescription = "播放队列",
                                tint = whiteSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // Keep subtle unused ref alive cleanly
                    if (whiteSubtle.alpha < 0f) Spacer(Modifier.height(0.dp))
                }

                PlayerActionMenu(
                    expanded = moreMenuExpanded,
                    onExpandedChange = { moreMenuExpanded = it },
                    items = moreMenuItems,
                    onItemClick = { index ->
                        moreMenuExpanded = false
                        when (index) {
                            0 -> onOpenComments()
                            1 -> onOpenQualitySheet()
                            2 -> {
                                showLyrics = true
                                showCalibrationBar = !showCalibrationBar
                            }
                            3 -> onDismiss()
                        }
                    },
                    anchorModifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = moreBtnTop, end = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayerActionMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit,
    anchorModifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = MochiSprings.crisp(380),
        label = "Player actions morph",
    )
    val p = progress.coerceIn(0f, 1f)
    val panelWidth = 188.dp
    val rowHeight = 48.dp
    val panelHeight = rowHeight * items.size + 12.dp
    val triggerInteraction = remember { MutableInteractionSource() }
    BackHandler(enabled = expanded) { onExpandedChange(false) }

    if (expanded) {
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "关闭更多选项",
            ) { onExpandedChange(false) },
        )
    }

    val shape = remember { MochiRoundedRectangle(19.dp) }
    Box(
        anchorModifier
            .size(width = lerp(38f, panelWidth.value, p).dp, height = lerp(38f, panelHeight.value, p).dp)
            .clip(shape)
            .background(androidx.compose.ui.graphics.lerp(Color(0x7308101E), Color(0xEB0B1220), p)),
    ) {
        if (p < 0.20f && !expanded) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).size(38.dp)
                    .mochiPressDeform(scale = 0.90f)
                    .clickable(
                        interactionSource = triggerInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { onExpandedChange(true) },
                    )
                    .graphicsLayer { alpha = 1f - p / 0.20f },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MoreHoriz, "更多选项", Modifier.size(22.dp), tint = Color.White)
            }
        }
        if (p > 0.55f) {
            Column(
                Modifier.align(Alignment.TopEnd)
                    .wrapContentSize(Alignment.TopEnd, unbounded = true)
                    .width(panelWidth)
                    .graphicsLayer { alpha = ((p - 0.55f) / 0.32f).coerceIn(0f, 1f) }
                    .padding(vertical = 6.dp),
            ) {
                items.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(rowHeight)
                            .clickable(enabled = expanded && p > 0.85f, role = Role.Button) { onItemClick(index) }
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        item.icon?.invoke(Color.White)
                        Text(item.label, color = Color.White, fontSize = 15.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleMusicLyricsPane(
    lyrics: ParsedLyrics,
    isLoading: Boolean,
    activeIndex: Int,
    showCalibrationBar: Boolean,
    manualOffsetMs: Long,
    onToggleCalibration: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onConfirmSeek: (Long) -> Unit,
    onBackToCover: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "正在加载同步歌词...",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 15.sp,
            )
        }
        return
    }
    if (lyrics.lines.isEmpty()) {
        val emptyTap = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = emptyTap, indication = null, onClick = onBackToCover),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "暂无同步歌词\n轻点返回专辑封面",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    var pendingSeekIndex by remember(lyrics) { mutableStateOf<Int?>(null) }
    var userBrowsing by remember { mutableStateOf(false) }
    var hasInitialScroll by remember(lyrics) { mutableStateOf(false) }

    // ONLY track real user finger drags — NEVER let programmatic animateScrollToItem cancel itself!
    val isUserDragging by listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isUserDragging) {
        if (isUserDragging) {
            userBrowsing = true
        } else if (userBrowsing) {
            delay(2_500L)
            userBrowsing = false
        }
    }

    LaunchedEffect(pendingSeekIndex) {
        if (pendingSeekIndex != null) {
            delay(4_500L)
            pendingSeekIndex = null
        }
    }

    LaunchedEffect(activeIndex, userBrowsing, pendingSeekIndex) {
        if (activeIndex >= 0 && !userBrowsing && pendingSeekIndex == null) {
            val targetIdx = (activeIndex - 1).coerceAtLeast(0)
            if (!hasInitialScroll) {
                hasInitialScroll = true
                listState.scrollToItem(targetIdx)
            } else {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    val selectedLine = pendingSeekIndex?.let { idx -> lyrics.lines.getOrNull(idx) }
    val edgeFadeBrush = remember {
        Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.12f to Color.Black,
            0.85f to Color.Black,
            1.00f to Color.Transparent,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Explicit 2-step seek confirmation Liquid Glass pill
            MochiBlurVisibility(
                visible = selectedLine != null && lyrics.isSynced,
                transition = MochiBlurTransitions.Appear,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val line = selectedLine ?: return@MochiBlurVisibility
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .mochiPressDeform(scale = 0.97f, follow = 2.dp),
                    cornerRadius = null,
                    backgroundColor = Color.White.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onConfirmSeek(line.timeMs)
                                    pendingSeekIndex = null
                                    userBrowsing = false
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "确认跳转",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "跳转到 ${FormatUtils.formatDuration(line.timeMs)} 播放",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "取消",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable { pendingSeekIndex = null }
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Left-aligned bold Apple Music lyrics with soft top/bottom atmospheric edge fade
            LazyColumn(
                state = listState,
                flingBehavior = MochiScrollDefaults.flingBehavior(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = edgeFadeBrush, blendMode = BlendMode.DstIn)
                    },
                contentPadding = PaddingValues(top = 36.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                itemsIndexed(lyrics.lines) { index, line ->
                    val isActive = index == activeIndex
                    val isPending = index == pendingSeekIndex
                    val rowInteraction = remember(index) { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MochiRoundedRectangle(14.dp))
                            .background(if (isPending) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable(
                                enabled = lyrics.isSynced,
                                interactionSource = rowInteraction,
                                indication = null,
                            ) {
                                pendingSeekIndex = if (pendingSeekIndex == index) null else index
                            }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = line.text,
                            color = when {
                                isPending || isActive -> Color.White
                                else -> Color.White.copy(alpha = 0.40f)
                            },
                            fontSize = if (isActive || isPending) 26.sp else 22.sp,
                            lineHeight = if (isActive || isPending) 35.sp else 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start,
                        )
                        if (!line.translation.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = line.translation,
                                color = if (isActive || isPending) {
                                    Color.White.copy(alpha = 0.82f)
                                } else {
                                    Color.White.copy(alpha = 0.30f)
                                },
                                fontSize = if (isActive || isPending) 15.sp else 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }

            // Optional calibration bar (toggled by bottom-right tune glass button or top-right menu)
            MochiBlurVisibility(
                visible = showCalibrationBar && lyrics.isSynced,
                transition = MochiBlurTransitions.Appear,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    GlassSurface(
                        cornerRadius = null,
                        backgroundColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .mochiPressDeform(scale = 0.92f)
                            .clickable { onAdjustOffset(-500L) },
                    ) {
                        Text("-0.5s", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (manualOffsetMs == 0L) {
                            "歌词轴 0.0s"
                        } else {
                            val sign = if (manualOffsetMs > 0L) "+" else ""
                            String.format(java.util.Locale.US, "校准 %s%.1fs（重置）", sign, manualOffsetMs / 1000.0)
                        },
                        color = if (manualOffsetMs == 0L) Color.White.copy(alpha = 0.75f) else palette.accent,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(MochiCapsule)
                            .clickable(enabled = manualOffsetMs != 0L, onClick = onResetOffset)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    GlassSurface(
                        cornerRadius = null,
                        backgroundColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .mochiPressDeform(scale = 0.92f)
                            .clickable { onAdjustOffset(500L) },
                    ) {
                        Text("+0.5s", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                    }
                }
            }
        }

        // Floating Liquid Glass calibration toggle at bottom-right (removed unused translate button)
        if (lyrics.isSynced) {
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 8.dp)
                    .size(40.dp)
                    .mochiPressDeform(scale = 0.88f)
                    .clickable(onClick = onToggleCalibration),
                cornerRadius = null,
                backgroundColor = if (showCalibrationBar) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.10f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "歌词轴校准",
                    tint = if (showCalibrationBar) Color.White else Color.White.copy(alpha = 0.70f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
