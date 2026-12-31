package com.nexuspyr.musicpro.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nexuspyr.musicpro.data.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

@Stable
class ThemeRevealController(
    private val scope: CoroutineScope,
    internal val captureLayer: GraphicsLayer,
) {
    internal val revealProgress = Animatable(1f)
    internal var origin by mutableStateOf(Offset.Unspecified)
    internal var frozenOldTheme by mutableStateOf<ImageBitmap?>(null)
    internal var captureNextDraw by mutableStateOf(false)
    internal var captureCompleted: Boolean = false

    val isRevealing: Boolean
        get() = frozenOldTheme != null

    private var activeJob: Job? = null

    fun animateThemeSwitch(
        originInRoot: Offset,
        willVisualDarkChange: Boolean,
        commitTheme: () -> Unit,
    ) {
        if (!willVisualDarkChange) {
            commitTheme()
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            origin = originInRoot
            captureCompleted = false
            captureNextDraw = true

            // Wait 1-2 frames for drawWithContent to record the outgoing theme into captureLayer
            var frames = 0
            while (!captureCompleted && frames < 5) {
                withFrameNanos { }
                frames++
            }
            captureNextDraw = false

            val snapshot = if (captureCompleted) {
                runCatching { captureLayer.toImageBitmap() }.getOrNull()
            } else {
                null
            }

            if (snapshot == null) {
                // Graceful fallback: MusicProTheme's animateColorAsState still crossfades smoothly
                commitTheme()
                return@launch
            }

            // Freeze old theme bitmap on top, switch live tree to new theme underneath
            revealProgress.snapTo(0f)
            frozenOldTheme = snapshot
            commitTheme()

            // Wait 1 frame so the new theme is composed & drawn underneath the frozen overlay
            withFrameNanos { }

            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 620,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
            frozenOldTheme = null
        }
    }
}

@Composable
fun rememberThemeRevealController(): ThemeRevealController {
    val scope = rememberCoroutineScope()
    val captureLayer = rememberGraphicsLayer()
    return remember(scope, captureLayer) {
        ThemeRevealController(scope = scope, captureLayer = captureLayer)
    }
}

/**
 * Guaranteed hardware-accelerated circular reveal overlay using a frozen [ImageBitmap]
 * snapshot erased via [BlendMode.DstOut] inside an offscreen layer.
 * Zero Activity.recreate(), zero HWUI RenderNode clip quirks, and zero idle overhead.
 */
@Composable
fun ThemeRevealHost(
    controller: ThemeRevealController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (controller.captureNextDraw) {
                        controller.captureLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(controller.captureLayer)
                        controller.captureCompleted = true
                    } else {
                        drawContent()
                    }
                },
        ) {
            content()
        }

        val oldBitmap = controller.frozenOldTheme
        if (oldBitmap != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                val progress = controller.revealProgress.value
                val center = if (controller.origin == Offset.Unspecified) {
                    Offset(size.width * 0.5f, size.height * 0.5f)
                } else {
                    controller.origin
                }
                val maxDx = maxOf(center.x, size.width - center.x)
                val maxDy = maxOf(center.y, size.height - center.y)
                val maxRadius = hypot(maxDx.toDouble(), maxDy.toDouble()).toFloat()
                val currentRadius = maxRadius * progress

                drawImage(
                    image = oldBitmap,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                )

                if (currentRadius > 0.5f) {
                    drawCircle(
                        color = Color.Black,
                        radius = currentRadius,
                        center = center,
                        blendMode = BlendMode.DstOut,
                    )
                    if (progress in 0.02f..0.94f) {
                        drawCircle(
                            color = Color.White.copy(alpha = (1f - progress) * 0.35f),
                            radius = currentRadius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

fun ThemeMode.resolvesToDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
