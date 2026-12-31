package com.nexuspyr.musicpro.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.nexuspyr.musicpro.data.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot

@Stable
class ThemeRevealController(
    private val scope: CoroutineScope,
    internal val snapshotLayer: GraphicsLayer,
) {
    internal val revealProgress = Animatable(1f)
    internal var origin by mutableStateOf(Offset.Unspecified)
    internal var isRevealing by mutableStateOf(false)
    internal var captureNextDraw by mutableStateOf(false)
    internal var capturedFrameReady: Boolean = false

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
            capturedFrameReady = false
            captureNextDraw = true

            // Wait until the draw phase records the outgoing theme into snapshotLayer (1 frame)
            var waits = 0
            while (!capturedFrameReady && waits < 4) {
                withFrameNanos { }
                waits++
            }
            captureNextDraw = false

            if (!capturedFrameReady) {
                // Fallback if view wasn't drawn yet: MusicProTheme's animateColorAsState still crossfades
                commitTheme()
                return@launch
            }

            revealProgress.snapTo(0f)
            isRevealing = true
            commitTheme()

            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 520,
                    easing = FastOutSlowInEasing,
                ),
            )
            isRevealing = false
        }
    }
}

@Composable
fun rememberThemeRevealController(): ThemeRevealController {
    val scope = rememberCoroutineScope()
    val snapshotLayer = rememberGraphicsLayer()
    return remember(scope, snapshotLayer) {
        ThemeRevealController(scope = scope, snapshotLayer = snapshotLayer)
    }
}

/**
 * Pure GPU Circular Reveal host without Activity.recreate().
 * Zero overhead when idle (passes straight through to `drawContent()`), and zero per-frame
 * Compose recomposition during the 520ms 120Hz circular wave expansion.
 */
@Composable
fun ThemeRevealHost(
    controller: ThemeRevealController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val clipPath = remember { Path() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithContent {
                val shouldCapture = controller.captureNextDraw
                val revealing = controller.isRevealing

                if (shouldCapture) {
                    controller.snapshotLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(controller.snapshotLayer)
                    controller.capturedFrameReady = true
                } else if (revealing) {
                    // 1. Render new theme underneath
                    drawContent()

                    // 2. Render old theme snapshot on top with an expanding circular cutout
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

                    if (currentRadius < maxRadius) {
                        clipPath.reset()
                        clipPath.addOval(Rect(center = center, radius = currentRadius))
                        clipPath(path = clipPath, clipOp = ClipOp.Difference) {
                            drawLayer(controller.snapshotLayer)
                        }
                    }
                } else {
                    drawContent()
                }
            },
    ) {
        content()
    }
}

/**
 * Helper to check whether switching to [targetMode] changes the visible light/dark state.
 */
fun ThemeMode.resolvesToDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
