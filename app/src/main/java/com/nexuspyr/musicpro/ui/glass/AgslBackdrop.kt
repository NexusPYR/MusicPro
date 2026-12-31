package com.nexuspyr.musicpro.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette

private const val AMBIENT_MESH_AGSL = """
    uniform float2 iResolution;
    uniform float3 colorTop;
    uniform float3 colorMid;
    uniform float3 colorBottom;
    uniform float3 colorAccent;

    half4 main(float2 fragCoord) {
        float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
        float aspect = iResolution.x / max(iResolution.y, 1.0);
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

        float w1 = sin(p.x * 2.1 + 0.6) * cos(p.y * 1.9 - 0.4);
        float w2 = cos(p.x * 1.4 - 0.3 + sin(p.y * 2.3 + 0.5));
        float field = clamp((w1 * 0.55 + w2 * 0.45) * 0.5 + 0.5, 0.0, 1.0);

        float3 baseCol = mix(colorTop, colorBottom, smoothstep(0.0, 1.0, uv.y));
        baseCol = mix(baseCol, colorMid, field * 0.65);

        float glow = smoothstep(0.62, 1.0, field) * 0.24;
        float3 finalCol = mix(baseCol, colorAccent, glow);
        return half4(finalCol, 1.0);
    }
"""

/**
 * Hardware-accelerated AGSL ambient mesh backdrop cached in GPU graphics layer.
 * Uses `drawWithCache` + offscreen compositing with zero per-frame redraws so 120Hz
 * list scrolling gets full GPU bandwidth without dropped frames.
 */
@Composable
fun AgslAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Box(
            modifier = modifier
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val shader = RuntimeShader(AMBIENT_MESH_AGSL)
                    shader.setFloatUniform("iResolution", size.width, size.height)
                    shader.setFloatUniform("colorTop", palette.bgTop.red, palette.bgTop.green, palette.bgTop.blue)
                    shader.setFloatUniform("colorMid", palette.bgMid.red, palette.bgMid.green, palette.bgMid.blue)
                    shader.setFloatUniform("colorBottom", palette.bgBottom.red, palette.bgBottom.green, palette.bgBottom.blue)
                    shader.setFloatUniform("colorAccent", palette.accent.red, palette.accent.green, palette.accent.blue)
                    val brush = ShaderBrush(shader)
                    onDrawBehind {
                        drawRect(brush = brush)
                    }
                },
        )
    } else {
        val fallbackBrush = remember(palette.bgTop, palette.bgMid, palette.bgBottom) {
            Brush.verticalGradient(colors = listOf(palette.bgTop, palette.bgMid, palette.bgBottom))
        }
        Box(modifier = modifier.background(fallbackBrush))
    }
}

/**
 * Lightweight translucent glass card with cached border brush.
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
    val borderBrush = remember(palette.borderTop, palette.borderBottom) {
        Brush.verticalGradient(colors = listOf(palette.borderTop, palette.borderBottom))
    }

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
 * when a modal player is expanded — safe single-pass RenderEffect.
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
