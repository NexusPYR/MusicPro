package com.nexuspyr.musicpro.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette

private const val AMBIENT_FLUID_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float3 colorTop;
    uniform float3 colorMid;
    uniform float3 colorBottom;
    uniform float3 colorAccent;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);
        float t = iTime * 0.22;

        float w1 = sin(p.x * 2.1 + t) * cos(p.y * 1.9 - t * 0.7);
        float w2 = cos(p.x * 1.4 - t * 0.6 + sin(p.y * 2.3 + t * 0.5));
        float field = clamp((w1 * 0.55 + w2 * 0.45) * 0.5 + 0.5, 0.0, 1.0);

        float3 baseCol = mix(colorTop, colorBottom, smoothstep(0.0, 1.0, uv.y));
        baseCol = mix(baseCol, colorMid, field * 0.65);

        float glow = smoothstep(0.65, 1.0, field) * 0.22;
        float3 finalCol = mix(baseCol, colorAccent, glow);
        return half4(finalCol, 1.0);
    }
"""

/**
 * Hardware-accelerated ambient fluid background.
 * Uses Android 13+ native AGSL [RuntimeShader] read exclusively inside the draw phase
 * (zero Compose recomposition per frame), with a smooth gradient fallback on API 29-32.
 */
@Composable
fun AgslAmbientBackdrop(
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    val palette = LocalGlassPalette.current
    val timeSeconds = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate) {
        if (!animate || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@LaunchedEffect
        var startNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) startNanos = frameNanos
                timeSeconds.floatValue = (frameNanos - startNanos) / 1_000_000_000f
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(AMBIENT_FLUID_AGSL) }
        val brush = remember(shader) { ShaderBrush(shader) }
        Box(
            modifier = modifier.drawBehind {
                shader.setFloatUniform("iResolution", size.width, size.height)
                shader.setFloatUniform("iTime", timeSeconds.floatValue)
                shader.setFloatUniform("colorTop", palette.bgTop.red, palette.bgTop.green, palette.bgTop.blue)
                shader.setFloatUniform("colorMid", palette.bgMid.red, palette.bgMid.green, palette.bgMid.blue)
                shader.setFloatUniform("colorBottom", palette.bgBottom.red, palette.bgBottom.green, palette.bgBottom.blue)
                shader.setFloatUniform("colorAccent", palette.accent.red, palette.accent.green, palette.accent.blue)
                drawRect(brush = brush)
            },
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom),
                ),
            ),
        )
    }
}

/**
 * Translucent glass panel with specular rim highlight.
 * Avoids circular RenderNode backdrop capture so it never overflows RenderThread stack.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    backgroundColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalGlassPalette.current
    val fill = backgroundColor ?: if (elevated) palette.surfaceElevated else palette.surface
    val borderBrush = Brush.verticalGradient(
        colors = listOf(palette.borderTop, palette.borderBottom),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content,
    )
}

/**
 * Applies GPU Gaussian blur directly to the underlying scene subtree (API 31+)
 * when a modal player or sheet is expanded — safe single-pass RenderEffect.
 */
fun Modifier.blurSubtreeWhen(active: Boolean, radius: Dp = 18.dp): Modifier =
    if (active && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.graphicsLayer {
            val px = radius.toPx()
            renderEffect = BlurEffect(px, px, TileMode.Clamp)
        }
    } else {
        this
    }
