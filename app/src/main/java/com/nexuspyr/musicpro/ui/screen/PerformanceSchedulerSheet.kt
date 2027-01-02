package com.nexuspyr.musicpro.ui.screen

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.view.Choreographer
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexuspyr.musicpro.data.model.AppSettings
import com.nexuspyr.musicpro.player.PlaybackUiState
import com.nexuspyr.musicpro.ui.glass.GlassSurface
import com.nexuspyr.musicpro.ui.glass.liquidGlassCard
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.theme.MochiGlassDefaults
import java.util.Locale
import kotlin.math.roundToInt

private data class RuntimeMemorySnapshot(
    val jvmUsedMb: Float = 0f,
    val jvmMaxMb: Float = 256f,
    val nativeAllocatedMb: Float = 0f,
    val sysAvailGb: Float = 0f,
    val sysTotalGb: Float = 0f,
    val lowMemory: Boolean = false,
    val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
    val activeThreads: Int = Thread.activeCount(),
)

/**
 * Third-level Settings menu: Live Performance Scheduler & Render Telemetry.
 * Samples real Android Choreographer frame timing, display refresh rate, Liquid Glass GPU
 * shader pipeline configuration, and process JVM/Native/System memory only while open.
 */
@Composable
fun PerformanceSchedulerSheet(
    settings: AppSettings,
    playback: PlaybackUiState,
    libraryCount: Int,
    onApplyGlassProfile: (intensity: Float, blur: Float) -> Unit,
    onBackToSettings: () -> Unit,
    onDismiss: () -> Unit,
    cardModifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val scrimInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    val displayRefreshHz = remember(context) { readDisplayRefreshRate(context) }
    val frameBudgetMs = remember(displayRefreshHz) { 1000f / displayRefreshHz.coerceAtLeast(30f) }

    var liveFps by remember { mutableFloatStateOf(displayRefreshHz) }
    var lastFrameMs by remember { mutableFloatStateOf(frameBudgetMs) }
    var jankFrames by remember { mutableIntStateOf(0) }
    var sampledFrames by remember { mutableIntStateOf(0) }
    var recentFrameMs by remember { mutableStateOf(List(24) { frameBudgetMs }) }
    var memSnapshot by remember { mutableStateOf(readRuntimeMemory(context)) }

    // Live Choreographer frame sampler — active ONLY while this 3rd-level page is visible.
    DisposableEffect(displayRefreshHz) {
        val choreographer = Choreographer.getInstance()
        var lastNs = 0L
        var windowStartNs = 0L
        var windowFrames = 0
        val ring = FloatArray(24) { frameBudgetMs }
        var ringPos = 0

        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastNs != 0L) {
                    val dtMs = ((frameTimeNanos - lastNs) / 1_000_000f).coerceIn(1f, 120f)
                    ring[ringPos] = dtMs
                    ringPos = (ringPos + 1) % ring.size
                    sampledFrames++
                    if (dtMs > frameBudgetMs * 1.5f) {
                        jankFrames++
                    }
                    windowFrames++
                    if (windowStartNs == 0L) windowStartNs = frameTimeNanos
                    val elapsedNs = frameTimeNanos - windowStartNs
                    if (elapsedNs >= 450_000_000L) {
                        liveFps = (windowFrames * 1_000_000_000f / elapsedNs)
                            .coerceIn(1f, displayRefreshHz + 1f)
                        lastFrameMs = dtMs
                        recentFrameMs = List(ring.size) { idx -> ring[(ringPos + idx) % ring.size] }
                        windowStartNs = frameTimeNanos
                        windowFrames = 0
                    }
                }
                lastNs = frameTimeNanos
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose { choreographer.removeFrameCallback(callback) }
    }

    // Refresh JVM / Native / System memory every 1s while open.
    LaunchedEffect(Unit) {
        while (true) {
            memSnapshot = readRuntimeMemory(context)
            delay(1_000L)
        }
    }

    val intensityPct = (settings.glassIntensity.coerceIn(0f, 1f) * 100f).roundToInt()
    val blurDp = (settings.glassBlur.coerceIn(0f, 1f) * 24f).roundToInt()
    val liveShaderActive = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && settings.glassIntensity > 0.05f
    val blurPassActive = liveShaderActive && blurDp > 0
    val chromaticActive = liveShaderActive && settings.glassIntensity >= 0.55f
    val jankRatePct = if (sampledFrames > 0) jankFrames * 100f / sampledFrames else 0f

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
                .heightIn(max = 660.dp)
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
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.textSecondary.copy(alpha = 0.35f)),
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Third-level header with back-to-settings button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBackToSettings,
                        modifier = Modifier
                            .size(34.dp)
                            .mochiPressDeform(scale = 0.88f),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回偏好设置",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "性能调度",
                            color = palette.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "偏好设置 / 性能调度与实时渲染监控",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = palette.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.borderBottom)
                Spacer(modifier = Modifier.height(12.dp))

                // Section 1: Live Choreographer FPS & Frame Timing Sparkline
                SectionTitle(icon = Icons.Rounded.Speed, title = "实时帧率与刷新率调度")
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(cornerRadius = 18.dp, elevated = true)
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = String.format(Locale.US, "%.0f", liveFps),
                                color = palette.accent,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "FPS / ${displayRefreshHz.roundToInt()}Hz",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(bottom = 5.dp),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.US, "帧耗时 %.1f ms（预算 %.1f ms）", lastFrameMs, frameBudgetMs),
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "本页采样 %d 帧 · 超预算 %d 帧（%.1f%%）",
                                    sampledFrames,
                                    jankFrames,
                                    jankRatePct,
                                ),
                                color = palette.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val accentColor = palette.accent
                    val dangerColor = palette.danger
                    val trackColor = palette.borderBottom
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                    ) {
                        val count = recentFrameMs.size.coerceAtLeast(1)
                        val gap = 3.dp.toPx()
                        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                        val maxScaleMs = (frameBudgetMs * 2.4f).coerceAtLeast(24f)
                        // Baseline track
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                        recentFrameMs.forEachIndexed { i, ms ->
                            val ratio = (ms / maxScaleMs).coerceIn(0.12f, 1f)
                            val h = size.height * ratio
                            val x = i * (barW + gap)
                            val barColor = if (ms > frameBudgetMs * 1.5f) dangerColor else accentColor.copy(alpha = 0.85f)
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Section 2: Liquid Glass GPU Render Pipeline & Quick Scheduler Profiles
                SectionTitle(icon = Icons.Rounded.Tune, title = "GPU 液态玻璃渲染调度")
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(cornerRadius = 18.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TelemetryRow(
                        label = "光学透镜着色器",
                        value = when {
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> "静态磨砂（API < 33）"
                            liveShaderActive -> "Kyant drawBackdrop 实时开启"
                            else -> "已旁路（省电模式）"
                        },
                        accent = liveShaderActive,
                    )
                    TelemetryRow(
                        label = "折射强度 / RGB 色散",
                        value = "$intensityPct% · ${if (chromaticActive) "色散开启" else "色散关闭"}",
                    )
                    TelemetryRow(
                        label = "背景板高斯模糊 Pass",
                        value = if (blurPassActive) "${blurDp} dp 实时模糊" else "0 dp · 已跳过模糊 Pass（零开销）",
                        accent = !blurPassActive,
                    )
                    TelemetryRow(
                        label = "离屏合成策略",
                        value = "单共享 LayerBackdrop · 0 冗余全屏离屏",
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "一键渲染调度策略",
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val profiles = remember {
                            listOf(
                                Triple("省电续航", 0f, 0f),
                                Triple("水晶满帧", 0.92f, 0f),
                                Triple("磨砂均衡", 0.72f, 0.42f),
                            )
                        }
                        profiles.forEach { (label, targetIntensity, targetBlur) ->
                            val selected = kotlin.math.abs(settings.glassIntensity - targetIntensity) < 0.12f &&
                                kotlin.math.abs(settings.glassBlur - targetBlur) < 0.10f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .mochiPressDeform(scale = 0.94f)
                                    .liquidGlassCard(cornerRadius = null, highlighted = selected)
                                    .clickable { onApplyGlassProfile(targetIntensity, targetBlur) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) palette.accent else palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Section 3: Memory, CPU Cores & Playback Engine
                SectionTitle(icon = Icons.Rounded.Memory, title = "内存、线程与播放引擎")
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassCard(cornerRadius = 18.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val heapRatio = (memSnapshot.jvmUsedMb / memSnapshot.jvmMaxMb.coerceAtLeast(1f)).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("JVM 堆内存占用", color = palette.textSecondary, fontSize = 12.sp)
                        Text(
                            text = String.format(Locale.US, "%.1f / %.0f MB", memSnapshot.jvmUsedMb, memSnapshot.jvmMaxMb),
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { heapRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (heapRatio > 0.8f) palette.danger else palette.accent,
                        trackColor = palette.borderBottom,
                    )
                    TelemetryRow(
                        label = "Native 堆已分配",
                        value = String.format(Locale.US, "%.1f MB", memSnapshot.nativeAllocatedMb),
                    )
                    TelemetryRow(
                        label = "系统可用内存",
                        value = String.format(
                            Locale.US,
                            "%.2f / %.1f GB%s",
                            memSnapshot.sysAvailGb,
                            memSnapshot.sysTotalGb,
                            if (memSnapshot.lowMemory) "（低内存压力）" else "",
                        ),
                    )
                    TelemetryRow(
                        label = "CPU 调度核心 / 活跃线程",
                        value = "${memSnapshot.cpuCores} 核 · ${memSnapshot.activeThreads} 线程",
                    )
                    TelemetryRow(
                        label = "曲库与 Media3 引擎",
                        value = "本地 $libraryCount 首 · 队列 ${playback.queue.size} 首 · ${if (playback.isPlaying) "播放中" else "待机"}",
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
) {
    val palette = LocalGlassPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TelemetryRow(
    label: String,
    value: String,
    accent: Boolean = false,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(end = 10.dp),
        )
        Text(
            text = value,
            color = if (accent) palette.accent else palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Suppress("DEPRECATION")
private fun readDisplayRefreshRate(context: Context): Float {
    val rate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { context.display.refreshRate }.getOrNull()
    } else {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        runCatching { wm?.defaultDisplay?.refreshRate }.getOrNull()
    }
    return (rate ?: 60f).coerceIn(30f, 240f)
}

private fun readRuntimeMemory(context: Context): RuntimeMemorySnapshot {
    val rt = Runtime.getRuntime()
    val jvmUsed = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L) / (1024f * 1024f)
    val jvmMax = rt.maxMemory().coerceAtLeast(1L) / (1024f * 1024f)
    val nativeMb = Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L) / (1024f * 1024f)

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val availGb = memInfo.availMem / (1024f * 1024f * 1024f)
    val totalGb = memInfo.totalMem / (1024f * 1024f * 1024f)

    return RuntimeMemorySnapshot(
        jvmUsedMb = jvmUsed,
        jvmMaxMb = jvmMax,
        nativeAllocatedMb = nativeMb,
        sysAvailGb = availGb,
        sysTotalGb = totalGb,
        lowMemory = memInfo.lowMemory,
        cpuCores = rt.availableProcessors(),
        activeThreads = Thread.activeCount(),
    )
}
