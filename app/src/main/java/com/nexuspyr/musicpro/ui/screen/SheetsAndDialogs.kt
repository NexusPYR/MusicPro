package com.nexuspyr.musicpro.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexuspyr.musicpro.cloud.NeteaseAccount
import com.nexuspyr.musicpro.cloud.NeteaseAudioQuality
import com.nexuspyr.musicpro.cloud.CommentSortMode
import com.nexuspyr.musicpro.cloud.NeteaseComment
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.data.model.FloatingLyricsConfig
import com.nexuspyr.musicpro.data.model.ScanSummary
import com.nexuspyr.musicpro.data.model.Song
import com.nexuspyr.musicpro.data.model.ThemeMode
import com.nexuspyr.musicpro.player.QueueEntry
import com.nexuspyr.musicpro.ui.components.CoverArt
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.glass.liquidGlassCard
import com.nexuspyr.musicpro.ui.glass.rememberGlassSegmentedColors
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import com.nexuspyr.musicpro.ui.viewmodel.CommentsUiState
import com.nexuspyr.musicpro.util.FormatUtils
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.theme.MochiGlassDefaults

@Composable
fun QueueOverlaySheet(
    queue: List<QueueEntry>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val fling = MochiScrollDefaults.flingBehavior()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.24f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 28.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .padding(bottom = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.textSecondary.copy(alpha = 0.35f)),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "当前播放队列（${queue.size} 首）",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.borderBottom)
                Spacer(modifier = Modifier.height(6.dp))
                if (queue.isEmpty()) {
                    Text(
                        text = "播放队列为空，点击曲库任意歌曲即可开始播放。",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        flingBehavior = fling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        itemsIndexed(queue, key = { index, item -> "${item.mediaId}_$index" }) { index, item ->
                            val isCurrent = index == currentIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mochiPressDeform(scale = 0.98f, follow = 2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isCurrent) palette.accentSoft.copy(alpha = 0.45f) else Color.Transparent)
                                    .clickable {
                                        onSelectIndex(index)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = if (isCurrent) palette.accent else palette.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = if (isCurrent) palette.accent else palette.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.artist,
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveIndex(index) },
                                    modifier = Modifier.size(34.dp).mochiPressDeform(scale = 0.88f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "从队列移除",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * In-composition Settings sheet hosted inside ThemeRevealHost so tapping Light/Dark/System
 * emits a unified 120Hz circular reveal wave across BOTH this sheet and the library behind it.
 */
@Composable
fun SettingsOverlaySheet(
    settings: AppSettings,
    lastScan: ScanSummary?,
    neteaseAccount: NeteaseAccount?,
    onThemeChange: (ThemeMode, Offset) -> Unit,
    onGlassIntensityChange: (Float) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
    onPauseOnUnplugChange: (Boolean) -> Unit,
    onAutoResumeChange: (Boolean) -> Unit,
    onExcludeRecordingsChange: (Boolean) -> Unit,
    onQualityClick: () -> Unit,
    onFloatingLyricsClick: () -> Unit,
    onPerformanceClick: () -> Unit,
    onNeteaseLoginClick: () -> Unit,
    onNeteaseLogoutClick: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val themeLabels = remember { persistentListOf("跟随系统", "浅色模式", "深色模式") }
    val themeSegBoundsRef = remember { object { var rect: Rect? = null } }
    val intensityPct = (settings.glassIntensity.coerceIn(0f, 1f) * 100f).toInt()
    val intensityLabel = when {
        settings.glassIntensity <= 0.05f -> "省电关闭 · $intensityPct%"
        settings.glassIntensity < 0.45f -> "柔和折射 · $intensityPct%"
        settings.glassIntensity < 0.76f -> "均衡折射 · $intensityPct%"
        else -> "极致折射 · $intensityPct%"
    }
    val blurDpDisplay = (settings.glassBlur.coerceIn(0f, 1f) * 24f).toInt()
    val blurLabel = when {
        settings.glassBlur <= 0.02f -> "0 dp · 纯净水晶"
        settings.glassBlur < 0.25f -> "${blurDpDisplay} dp · 极致通透"
        settings.glassBlur < 0.60f -> "${blurDpDisplay} dp · 轻柔磨砂"
        else -> "${blurDpDisplay} dp · 经典毛玻璃"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.42f else 0.24f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 28.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .padding(bottom = 6.dp),
            ) {
            // Drag handle bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textSecondary.copy(alpha = 0.35f)),
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "偏好设置",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Text("外观主题（点击体验圆形波纹过渡）", color = palette.textSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { themeSegBoundsRef.rect = it.boundsInRoot() }
                    .liquidGlassCard(cornerRadius = null),
            ) {
                MochiSegmentedControl(
                    selectedIndex = ThemeMode.entries.indexOf(settings.themeMode).coerceAtLeast(0),
                    onSelect = { index ->
                        val mode = ThemeMode.entries.getOrNull(index) ?: return@MochiSegmentedControl
                        val rect = themeSegBoundsRef.rect
                        val origin = if (rect != null) {
                            Offset(
                                x = rect.left + rect.width * (index + 0.5f) / ThemeMode.entries.size,
                                y = rect.center.y,
                            )
                        } else {
                            Offset.Unspecified
                        }
                        onThemeChange(mode, origin)
                    },
                    items = themeLabels,
                    colors = rememberGlassSegmentedColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Global Liquid Glass Intensity Slider + Quick Presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("液态玻璃折射强度", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = intensityLabel,
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            MochiSlider(
                value = settings.glassIntensity.coerceIn(0f, 1f),
                onValueChange = onGlassIntensityChange,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val presets = remember {
                    listOf(
                        "省电" to 0f,
                        "柔和" to 0.35f,
                        "均衡" to 0.72f,
                        "极致" to 1.0f,
                    )
                }
                presets.forEach { (label, value) ->
                    val active = kotlin.math.abs(settings.glassIntensity - value) < 0.08f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .mochiPressDeform(scale = 0.94f)
                            .liquidGlassCard(cornerRadius = null, highlighted = active)
                            .clickable { onGlassIntensityChange(value) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) palette.accent else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Backdrop Gaussian Blur Slider + Quick Presets (0dp Crystal Clear -> 24dp Frosted)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("背景板模糊强度", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = blurLabel,
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            MochiSlider(
                value = settings.glassBlur.coerceIn(0f, 1f),
                onValueChange = onGlassBlurChange,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val blurPresets = remember {
                    listOf(
                        "零模糊" to 0f,
                        "水晶" to 0.12f,
                        "柔和" to 0.42f,
                        "磨砂" to 0.85f,
                    )
                }
                blurPresets.forEach { (label, value) ->
                    val active = kotlin.math.abs(settings.glassBlur - value) < 0.07f
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .mochiPressDeform(scale = 0.94f)
                            .liquidGlassCard(cornerRadius = null, highlighted = active)
                            .clickable { onGlassBlurChange(value) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) palette.accent else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.borderBottom)

            SettingSwitchRow(
                title = "拔出耳机自动暂停",
                subtitle = "监听 AUDIO_BECOMING_NOISY 广播避免外放尴尬",
                checked = settings.pauseOnUnplug,
                onCheckedChange = onPauseOnUnplugChange,
            )
            SettingSwitchRow(
                title = "音频焦点恢复自动续播",
                subtitle = "来电或短语音结束后自动恢复播放",
                checked = settings.autoResumeOnFocus,
                onCheckedChange = onAutoResumeChange,
            )
            SettingSwitchRow(
                title = "自动过滤录音文件",
                subtitle = "跳过 Recordings 目录与时长不足 ${settings.minDurationSec} 秒的音频",
                checked = settings.excludeRecordings,
                onCheckedChange = onExcludeRecordingsChange,
            )

            HorizontalDivider(color = palette.borderBottom)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onQualityClick)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.HighQuality,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("网易云播放音质", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = "${settings.neteaseQuality.label}（${settings.neteaseQuality.description}）",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = settings.neteaseQuality.badge,
                    color = palette.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }

            HorizontalDivider(color = palette.borderBottom)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onFloatingLyricsClick)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("状态栏 / 悬浮歌词", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    val fl = settings.floatingLyrics
                    Text(
                        text = if (fl.enabled) {
                            "已开启 · 宽 ${fl.widthDp}dp · ${if (fl.autoMatchStatusBarHeight) "自动状态栏高度" else "高 ${fl.customHeightDp}dp"}"
                        } else {
                            "自定义状态栏歌词区域长度、高度与位置"
                        },
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (settings.floatingLyrics.enabled) "已开启" else "未开启",
                    color = if (settings.floatingLyrics.enabled) palette.accent else palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (settings.floatingLyrics.enabled) palette.accentSoft else palette.borderBottom)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }

            HorizontalDivider(color = palette.borderBottom)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPerformanceClick)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("性能调度", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    val schedDesc = when {
                        settings.glassIntensity <= 0.05f -> "省电旁路 · 实时帧率、内存与渲染管线监控"
                        settings.glassBlur <= 0.02f -> "零模糊水晶满帧 · 实时 FPS 与 GPU 调度监控"
                        else -> "折射 $intensityPct% · 模糊 ${blurDpDisplay}dp · 实时帧率与内存监控"
                    }
                    Text(
                        text = schedDesc,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (settings.glassIntensity <= 0.05f) "省电" else if (settings.glassBlur <= 0.02f) "满帧" else "均衡",
                    color = palette.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))
            if (neteaseAccount == null) {
                OutlinedButton(
                    onClick = onNeteaseLoginClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.CloudQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("连接网易云音乐账号（官方直连）")
                }
            } else {
                OutlinedButton(
                    onClick = onNeteaseLogoutClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.CloudQueue, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("退出网易云账号（${neteaseAccount.nickname}）", color = palette.danger)
                }
            }

            if (lastScan != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "最近同步：${lastScan.source} · ${lastScan.totalCount} 首 · 耗时 ${lastScan.elapsedMs}ms",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                )
            }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.textSecondary, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        MochiSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun ScanOptionsDialog(
    onFullScan: () -> Unit,
    onPickFolder: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.24f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 26.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("同步本地音乐", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "采用 Room 增量同步策略：保留现有收藏与播放统计，仅更新新增或变动曲目。",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                )
                Button(
                    onClick = {
                        onDismiss()
                        onFullScan()
                    },
                    modifier = Modifier.fillMaxWidth().mochiPressDeform(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("全盘 MediaStore 增量同步")
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickFolder()
                    },
                    modifier = Modifier.fillMaxWidth().mochiPressDeform(),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("选择指定文件夹导入 (SAF)")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End),
                ) { Text("取消") }
            }
        }
    }
}

@Composable
fun SongDetailsDialog(
    song: Song,
    onCopyPath: (String) -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val pathDisplay = song.filePath.ifBlank { song.uri.toString() }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.24f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 26.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("歌曲详情", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = palette.borderBottom)
                DetailRow("歌名", song.title)
                DetailRow("歌手", song.artist)
                DetailRow("专辑", song.album)
                DetailRow("时长", FormatUtils.formatDuration(song.durationMs))
                DetailRow("大小", FormatUtils.formatFileSize(song.fileSizeBytes))
                DetailRow("播放次数", "${song.playCount} 次")
                DetailRow("路径", pathDisplay)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("关闭") }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(onClick = { onCopyPath(pathDisplay) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("复制路径")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = LocalGlassPalette.current
    Column {
        Text(label, color = palette.textSecondary, fontSize = 11.sp)
        Text(value, color = palette.textPrimary, fontSize = 13.sp)
    }
}

@Composable
fun AudioQualitySheet(
    selectedQuality: NeteaseAudioQuality,
    onSelectQuality: (NeteaseAudioQuality) -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.26f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 28.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .padding(bottom = 6.dp),
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textSecondary.copy(alpha = 0.35f)),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "网易云播放音质",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "对齐网易云官方 8 档音质，实际生效受账号会员与曲目版权决定",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(NeteaseAudioQuality.entries, key = { _, q -> q.level }) { _, quality ->
                    val selected = quality == selectedQuality
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mochiPressDeform(scale = 0.98f, follow = 2.dp)
                            .liquidGlassCard(cornerRadius = 16.dp, highlighted = selected)
                            .clickable {
                                onSelectQuality(quality)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = quality.label,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = quality.badge,
                                    color = if (quality.isLosslessOrHigher) palette.accent else palette.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (quality.isLosslessOrHigher) palette.accentSoft else palette.borderBottom)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = quality.description,
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "已选中",
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun CommentsOverlaySheet(
    commentsState: CommentsUiState,
    isLoggedIn: Boolean,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onSortModeChange: (CommentSortMode) -> Unit,
    onLoadMore: () -> Unit,
    onToggleLike: (NeteaseComment) -> Unit,
    onSelectReply: (NeteaseComment?) -> Unit,
    onSubmitComment: (String, () -> Unit) -> Unit,
    onLoginClick: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val sortModes = remember { CommentSortMode.entries }
    val sortLabels = remember { persistentListOf("按热度", "时间 ↓", "时间 ↑") }
    var draftText by remember(commentsState.songId) { mutableStateOf("") }

    LaunchedEffect(commentsState.sortMode, commentsState.songId) {
        listState.scrollToItem(0)
    }

    val handleSubmit = {
        val text = draftText.trim()
        if (text.isNotEmpty() && !commentsState.isSubmitting) {
            onSubmitComment(text) {
                draftText = ""
                keyboardController?.hide()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.48f else 0.28f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 10.dp)
                .heightIn(min = 320.dp, max = 620.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 28.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textSecondary.copy(alpha = 0.35f)),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (commentsState.totalCount > 0L) {
                            "网易云评论（${formatCommentCount(commentsState.totalCount)}）"
                        } else {
                            "网易云评论"
                        },
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (commentsState.songTitle.isNotBlank()) {
                        Text(
                            text = commentsState.songTitle,
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭评论", tint = palette.textSecondary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassCard(cornerRadius = null),
                ) {
                    MochiSegmentedControl(
                        items = sortLabels,
                        selectedIndex = sortModes.indexOf(commentsState.sortMode).coerceAtLeast(0),
                        onSelect = { idx -> sortModes.getOrNull(idx)?.let(onSortModeChange) },
                        colors = rememberGlassSegmentedColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = commentsState.sortMode.description,
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.borderBottom)

            when {
                commentsState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
                commentsState.hotComments.isEmpty() && commentsState.latestComments.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("暂无网易云评论，来抢个沙发吧", color = palette.textSecondary, fontSize = 14.sp)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (commentsState.hotComments.isNotEmpty()) {
                            item(key = "hot_header") {
                                Text(
                                    text = "精彩评论",
                                    color = palette.accent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                            itemsIndexed(
                                items = commentsState.hotComments,
                                key = { idx, c -> "hot_${c.commentId}_$idx" },
                            ) { _, comment ->
                                CommentItemRow(
                                    comment = comment,
                                    isLiking = comment.commentId in commentsState.likingCommentIds,
                                    getCachedRemote = getCachedRemote,
                                    loadRemote = loadRemote,
                                    onLikeClick = { onToggleLike(comment) },
                                    onReplyClick = { onSelectReply(comment) },
                                )
                            }
                        }

                        if (commentsState.latestComments.isNotEmpty()) {
                            if (commentsState.hotComments.isNotEmpty()) {
                                item(key = "latest_header") {
                                    Text(
                                        text = "全部评论",
                                        color = palette.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 12.dp),
                                    )
                                }
                            }
                            itemsIndexed(
                                items = commentsState.latestComments,
                                key = { idx, c -> "lat_${c.commentId}_$idx" },
                            ) { _, comment ->
                                CommentItemRow(
                                    comment = comment,
                                    isLiking = comment.commentId in commentsState.likingCommentIds,
                                    getCachedRemote = getCachedRemote,
                                    loadRemote = loadRemote,
                                    onLikeClick = { onToggleLike(comment) },
                                    onReplyClick = { onSelectReply(comment) },
                                )
                            }
                        }

                        if (commentsState.hasMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (commentsState.isLoadingMore) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.accent,
                                        )
                                    } else {
                                        TextButton(onClick = onLoadMore) {
                                            Text("加载更多评论", color = palette.accent, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.borderBottom)
            Spacer(modifier = Modifier.height(8.dp))

            if (commentsState.replyTarget != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentSoft)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "回复 @${commentsState.replyTarget.userName}：${commentsState.replyTarget.content}",
                        color = palette.accent,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "取消回复",
                        tint = palette.accent,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(16.dp)
                            .clickable { onSelectReply(null) },
                    )
                }
            }

            if (!isLoggedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(cornerRadius = 20.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "登录网易云账号即可点赞和发表评论",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onLoginClick) {
                        Text("去登录", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlassCard(cornerRadius = 20.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draftText.isEmpty()) {
                            Text(
                                text = commentsState.replyTarget?.let { "回复 @${it.userName}..." }
                                    ?: "发条友善的评论...",
                                color = palette.textSecondary.copy(alpha = 0.72f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draftText,
                            onValueChange = { if (it.length <= 140) draftText = it },
                            textStyle = TextStyle(
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            maxLines = 3,
                            enabled = !commentsState.isSubmitting && commentsState.songId != null,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { handleSubmit() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val canSend = draftText.isNotBlank() && !commentsState.isSubmitting && commentsState.songId != null
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .mochiPressDeform(scale = 0.88f)
                            .clip(CircleShape)
                            .background(if (canSend) palette.accent else palette.surface)
                            .clickable(enabled = canSend) { handleSubmit() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (commentsState.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "发送评论",
                                tint = if (canSend) Color.White else palette.textSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun CommentItemRow(
    comment: NeteaseComment,
    isLiking: Boolean,
    getCachedRemote: (String, Int) -> ImageBitmap?,
    loadRemote: suspend (String, Int) -> ImageBitmap?,
    onLikeClick: () -> Unit,
    onReplyClick: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val likeTint = if (comment.liked) palette.accent else palette.textSecondary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                songId = null,
                uri = null,
                getCachedCover = { _, _ -> null },
                loadCover = { _, _, _ -> null },
                remoteUrl = comment.avatarUrl,
                getCachedRemote = getCachedRemote,
                loadRemote = loadRemote,
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                targetPx = 96,
                iconSize = 16.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = comment.userName,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(comment.timeStr, comment.ipLocation)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .mochiPressDeform(scale = 0.86f)
                    .clickable(enabled = !isLiking && comment.commentId > 0L, onClick = onLikeClick)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (comment.likedCount > 0L) {
                    Text(
                        text = formatCommentCount(comment.likedCount),
                        color = likeTint,
                        fontSize = 11.sp,
                        fontWeight = if (comment.liked) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Icon(
                    imageVector = if (comment.liked) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbUpOffAlt,
                    contentDescription = if (comment.liked) "取消点赞" else "点赞评论",
                    tint = likeTint,
                    modifier = Modifier
                        .size(15.dp)
                        .mochiBounce(trigger = comment.liked),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = comment.content,
            color = palette.textPrimary,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            modifier = Modifier
                .padding(start = 44.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = comment.commentId > 0L, onClick = onReplyClick)
                .padding(vertical = 2.dp),
        )
        if (!comment.repliedContent.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${comment.repliedUser?.let { "@$it：" }.orEmpty()}${comment.repliedContent}",
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier
                    .padding(start = 44.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
        if (comment.commentId > 0L) {
            Text(
                text = "回复",
                color = palette.textSecondary.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(start = 44.dp, top = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onReplyClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = palette.borderBottom.copy(alpha = 0.5f))
    }
}

private fun formatCommentCount(count: Long): String = when {
    count >= 100_000L -> "${count / 10_000}万+"
    count >= 10_000L -> String.format(java.util.Locale.US, "%.1f万", count / 10_000.0)
    else -> count.toString()
}

@Composable
fun FloatingLyricsSettingsSheet(
    config: FloatingLyricsConfig,
    detectedStatusBarHeightDp: Int,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onConfigChange: (FloatingLyricsConfig) -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val sheetShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val effectiveHeightDp = config.resolveHeightDp(detectedStatusBarHeightDp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.26f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 28.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.textSecondary.copy(alpha = 0.35f)),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义状态栏 / 悬浮歌词",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (detectedStatusBarHeightDp > 0) {
                            "已自动读取系统状态栏高度：${detectedStatusBarHeightDp} dp"
                        } else {
                            "未能读取系统状态栏高度，请通过下方滑块自定义"
                        },
                        color = palette.accent,
                        fontSize = 11.sp,
                    )
                }
                IconButton(
                    onClick = {
                        onConfigChange(
                            FloatingLyricsConfig(
                                enabled = config.enabled,
                                autoMatchStatusBarHeight = detectedStatusBarHeightDp > 0,
                            ),
                        )
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "恢复默认", tint = palette.textSecondary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = palette.borderBottom)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!hasOverlayPermission) {
                    item(key = "perm_banner") {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        ) {
                            Text("先授予「显示在其他应用上层」权限")
                        }
                    }
                }

                item(key = "toggle_enable") {
                    SettingSwitchRow(
                        title = "开启状态栏 / 悬浮歌词",
                        subtitle = "切到桌面或其他应用时也可实时显示当前歌词",
                        checked = config.enabled && hasOverlayPermission,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && !hasOverlayPermission) {
                                onRequestOverlayPermission()
                            } else {
                                onConfigChange(config.copy(enabled = wantEnable))
                            }
                        },
                    )
                }

                item(key = "toggle_auto_height") {
                    SettingSwitchRow(
                        title = "自动适配系统状态栏高度",
                        subtitle = if (detectedStatusBarHeightDp > 0) {
                            "当前生效高度：${effectiveHeightDp} dp（关闭后可自由拖动高度）"
                        } else {
                            "当前设备未返回状态栏高度，已自动使用自定义高度"
                        },
                        checked = config.autoMatchStatusBarHeight,
                        onCheckedChange = { auto ->
                            onConfigChange(
                                config.copy(
                                    autoMatchStatusBarHeight = auto,
                                    customHeightDp = if (!auto && detectedStatusBarHeightDp in 18..72) {
                                        detectedStatusBarHeightDp
                                    } else {
                                        config.customHeightDp
                                    },
                                ),
                            )
                        },
                    )
                }

                item(key = "slider_height") {
                    LabeledSliderRow(
                        label = "歌词区域高度",
                        valueText = "${effectiveHeightDp} dp${if (config.autoMatchStatusBarHeight && detectedStatusBarHeightDp > 0) "（自动）" else ""}",
                        value = effectiveHeightDp.toFloat(),
                        valueRange = 18f..72f,
                        enabled = !config.autoMatchStatusBarHeight || detectedStatusBarHeightDp <= 0,
                        onValueChange = { v ->
                            onConfigChange(
                                config.copy(
                                    autoMatchStatusBarHeight = false,
                                    customHeightDp = v.toInt().coerceIn(18, 72),
                                ),
                            )
                        },
                    )
                }

                item(key = "slider_width") {
                    LabeledSliderRow(
                        label = "歌词区域长度（宽度）",
                        valueText = "${config.widthDp} dp",
                        value = config.widthDp.toFloat(),
                        valueRange = 80f..360f,
                        enabled = true,
                        onValueChange = { v ->
                            onConfigChange(config.copy(widthDp = v.toInt().coerceIn(80, 360)))
                        },
                    )
                }

                item(key = "pos_presets") {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        Text("状态栏快捷位置（避开前置挖孔）", color = palette.textSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        val posLabels = remember { persistentListOf("状态栏靠左", "状态栏居中", "状态栏靠右") }
                        val posIndex = when {
                            config.offsetXDp <= -60 -> 0
                            config.offsetXDp >= 60 -> 2
                            else -> 1
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassCard(cornerRadius = null),
                        ) {
                            MochiSegmentedControl(
                                selectedIndex = posIndex,
                                onSelect = { idx ->
                                    val x = when (idx) {
                                        0 -> -95
                                        2 -> 95
                                        else -> 0
                                    }
                                    onConfigChange(config.copy(offsetXDp = x, offsetYDp = 0))
                                },
                                items = posLabels,
                                colors = rememberGlassSegmentedColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(3.dp),
                            )
                        }
                    }
                }

                item(key = "slider_offset_x") {
                    LabeledSliderRow(
                        label = "水平微调（X 偏移）",
                        valueText = "${config.offsetXDp} dp",
                        value = config.offsetXDp.toFloat(),
                        valueRange = -180f..180f,
                        enabled = true,
                        onValueChange = { v ->
                            onConfigChange(config.copy(offsetXDp = v.toInt().coerceIn(-180, 180)))
                        },
                    )
                }

                item(key = "slider_offset_y") {
                    LabeledSliderRow(
                        label = "垂直位置（距顶部 Y 偏移）",
                        valueText = if (config.offsetYDp == 0) "0 dp（紧贴状态栏）" else "${config.offsetYDp} dp",
                        value = config.offsetYDp.toFloat(),
                        valueRange = 0f..300f,
                        enabled = true,
                        onValueChange = { v ->
                            onConfigChange(config.copy(offsetYDp = v.toInt().coerceIn(0, 300)))
                        },
                    )
                }

                item(key = "slider_text_size") {
                    LabeledSliderRow(
                        label = "字体大小",
                        valueText = "${config.textSizeSp} sp",
                        value = config.textSizeSp.toFloat(),
                        valueRange = 10f..20f,
                        enabled = true,
                        onValueChange = { v ->
                            onConfigChange(config.copy(textSizeSp = v.toInt().coerceIn(10, 20)))
                        },
                    )
                }

                item(key = "slider_bg_alpha") {
                    LabeledSliderRow(
                        label = "背景透明度",
                        valueText = if (config.bgAlpha <= 0.02f) "0%（纯透明）" else "${(config.bgAlpha * 100).toInt()}%",
                        value = config.bgAlpha,
                        valueRange = 0f..0.85f,
                        enabled = true,
                        onValueChange = { v ->
                            onConfigChange(config.copy(bgAlpha = v.coerceIn(0f, 0.85f)))
                        },
                    )
                }

                item(key = "toggle_touch_through") {
                    SettingSwitchRow(
                        title = "锁定位置（触摸穿透）",
                        subtitle = if (config.touchThrough) {
                            "已锁定：不遮挡顶部点击与下拉状态栏"
                        } else {
                            "已解锁：可直接用手指拖动顶部高亮框微调位置"
                        },
                        checked = config.touchThrough,
                        onCheckedChange = { locked ->
                            onConfigChange(config.copy(touchThrough = locked))
                        },
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val palette = LocalGlassPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = if (enabled) palette.textPrimary else palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = valueText,
                color = if (enabled) palette.accent else palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        MochiSlider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
}

@Composable
fun ConfirmBatchDeleteDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.44f else 0.24f))
            .clickable(interactionSource = scrimInteraction, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = cardModifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clickable(interactionSource = cardInteraction, indication = null, onClick = {}),
            cornerRadius = 26.dp,
            material = MochiGlassDefaults.Thick,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("批量移出曲库", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "确定将选中的 $count 首歌曲从本地曲库移除吗？（不会删除手机存储中的原始音频文件）",
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(onClick = onConfirm) {
                        Text("移除", color = palette.danger, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
