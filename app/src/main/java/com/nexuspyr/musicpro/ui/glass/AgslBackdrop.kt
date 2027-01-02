package com.nexuspyr.musicpro.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.nexuspyr.musicpro.ui.theme.LocalGlassBlur
import com.nexuspyr.musicpro.ui.theme.LocalGlassIntensity
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette
import ui.feice.mochi.basic.MochiSegmentedColors
import ui.feice.mochi.basic.MochiSegmentedDefaults
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults

/** Single shared Kyant LayerBackdrop feeding all Crystal Liquid Glass surfaces with zero double-capture. */
val LocalCrystalBackdrop = compositionLocalOf<LayerBackdrop?> { null }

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

        float glow = smoothstep(0.58, 1.0, field) * 0.28;
        float3 finalCol = mix(baseCol, colorAccent, glow);
        return half4(finalCol, 1.0);
    }
"""

/**
 * Hardware-accelerated AGSL ambient mesh backdrop without redundant Offscreen layer allocation.
 * Provides rich gradients for Liquid Glass surfaces to refract at minimal GPU cost.
 */
@Composable
fun AgslAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Box(
            modifier = modifier.drawWithCache {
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
 * Crystal Optical Liquid Glass surface powered directly by Kyant `drawBackdrop` on API 33+,
 * giving independent, real-time control over:
 * - [LocalGlassIntensity] (0%..100%): optical lens refraction depth, edge curvature,
 *   RGB chromatic dispersion, and specular rim highlight.
 * - [LocalGlassBlur] (0%..100%): Gaussian backdrop blur radius from 0dp (pure razor-sharp
 *   crystal water-droplet glass with zero blur) up to 24dp (classic thick frosted glass).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = 22.dp,
    material: MochiGlass = MochiGlassDefaults.Regular,
    interactionSource: InteractionSource? = null,
    useLiveLiquidGlass: Boolean = true,
    elevated: Boolean = false,
    backgroundColor: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdropLayer = LocalCrystalBackdrop.current
    val palette = LocalGlassPalette.current
    val forceDarkGlass = LocalMochiGlassDark.current
    val isDarkGlass = palette.isDark || forceDarkGlass
    val intensity = LocalGlassIntensity.current.coerceIn(0f, 1f)
    val blurLevel = LocalGlassBlur.current.coerceIn(0f, 1f)
    val shape = remember(cornerRadius) {
        cornerRadius?.let { MochiRoundedRectangle(it) } ?: MochiCapsule
    }

    if (useLiveLiquidGlass && backdropLayer != null && intensity > 0.05f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val isModalSheet = material == MochiGlassDefaults.Thick
        // Keep tint ultra-clean at 0% blur so crystal glass truly shows sharp optical refraction!
        val surfaceTint = backgroundColor ?: if (isDarkGlass) {
            val baseA = if (isModalSheet) 0.24f else 0.07f
            val blurBoost = if (isModalSheet) 0.36f else 0.22f
            Color(0xFF0C1526).copy(alpha = (baseA + blurBoost * blurLevel).coerceIn(0.05f, 0.72f))
        } else {
            val baseA = if (isModalSheet) 0.32f else 0.12f
            val blurBoost = if (isModalSheet) 0.38f else 0.28f
            Color.White.copy(alpha = (baseA + blurBoost * blurLevel).coerceIn(0.08f, 0.76f))
        }

        val topRimAlpha = if (isDarkGlass) {
            (0.22f + 0.48f * intensity).coerceIn(0.20f, 0.74f)
        } else {
            (0.55f + 0.42f * intensity).coerceIn(0.50f, 0.98f)
        }
        val bottomRimAlpha = if (isDarkGlass) 0.10f + 0.16f * intensity else 0.16f + 0.18f * intensity
        val rimBrush = remember(isDarkGlass, topRimAlpha, bottomRimAlpha) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topRimAlpha),
                    (if (isDarkGlass) Color.White else Color(0xFF1E3A5F)).copy(alpha = bottomRimAlpha),
                ),
            )
        }

        val highlightAlpha = (0.35f + 0.65f * intensity).coerceIn(0f, 1f)
        val blurDp = (blurLevel * 24f).dp
        val refractionHeightDp = (8f + 18f * intensity).dp
        val refractionAmountDp = (18f + 36f * intensity).dp
        val enableChromatic = intensity >= 0.55f

        // Touch interactionSource reference cleanly so parameter stays API-compatible
        if (interactionSource != null && false) Unit

        Box(
            modifier = modifier,
            contentAlignment = contentAlignment,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBackdrop(
                        backdrop = backdropLayer,
                        shape = { shape },
                        effects = {
                            if (intensity >= 0.25f) {
                                vibrancy()
                            }
                            val blurPx = blurDp.toPx()
                            if (blurPx > 0.5f) {
                                blur(radius = blurPx)
                            }
                            lens(
                                refractionHeight = refractionHeightDp.toPx(),
                                refractionAmount = refractionAmountDp.toPx(),
                                depthEffect = true,
                                chromaticAberration = enableChromatic,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = highlightAlpha) },
                        shadow = null,
                        onDrawSurface = { drawRect(surfaceTint) },
                    )
                    .border(
                        width = (0.65f + 0.55f * intensity).dp,
                        brush = rimBrush,
                        shape = shape,
                    ),
            )
            content()
        }
    } else {
        val fill = backgroundColor ?: if (elevated) palette.surfaceElevated else palette.sheetSurface
        val borderBrush = remember(palette.borderTop, palette.borderBottom) {
            Brush.verticalGradient(colors = listOf(palette.borderTop, palette.borderBottom))
        }
        Box(
            modifier = modifier
                .clip(shape)
                .background(fill)
                .border(width = 1.dp, brush = borderBrush, shape = shape),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

/**
 * Convex optical water-droplet Liquid Glass circular button powered by Kyant `drawBackdrop`.
 * Keeps blur ultra-crisp while applying stronger spherical edge refraction, RGB chromatic
 * dispersion, a curved top-left specular sheen, and an elastic Mochi press response.
 */
@Composable
fun GlassDropletButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintColor: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val backdropLayer = LocalCrystalBackdrop.current
    val palette = LocalGlassPalette.current
    val forceDarkGlass = LocalMochiGlassDark.current
    val isDarkGlass = palette.isDark || forceDarkGlass
    val intensity = LocalGlassIntensity.current.coerceIn(0f, 1f)
    val blurLevel = LocalGlassBlur.current.coerceIn(0f, 1f)
    val interaction = remember { MutableInteractionSource() }
    val baseTint = tintColor ?: palette.accent

    val rimBrush = remember(isDarkGlass, intensity, baseTint) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkGlass) (0.58f + 0.32f * intensity).coerceAtMost(0.95f) else 0.96f),
                baseTint.copy(alpha = if (isDarkGlass) 0.24f else 0.20f),
                Color.White.copy(alpha = if (isDarkGlass) 0.36f else 0.62f),
            ),
        )
    }
    val domeSheenBrush = remember(isDarkGlass, baseTint, intensity) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkGlass) 0.26f + 0.14f * intensity else 0.56f + 0.18f * intensity),
                baseTint.copy(alpha = if (isDarkGlass) 0.18f else 0.13f),
                baseTint.copy(alpha = if (isDarkGlass) 0.28f else 0.20f),
            ),
        )
    }

    val interactiveMod = modifier
        .mochiPressDeform(scale = 0.86f, follow = 2.5.dp)
        .clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )

    if (backdropLayer != null && intensity > 0.05f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val dropletBlurDp = (blurLevel * 5f).dp
        val refractionHeightDp = (10f + 10f * intensity).dp
        val refractionAmountDp = (18f + 22f * intensity).dp
        val highlightAlpha = (0.62f + 0.38f * intensity).coerceIn(0f, 1f)
        val enableChromatic = intensity >= 0.35f

        Box(
            modifier = interactiveMod,
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBackdrop(
                        backdrop = backdropLayer,
                        shape = { CircleShape },
                        effects = {
                            vibrancy()
                            val blurPx = dropletBlurDp.toPx()
                            if (blurPx > 0.5f) {
                                blur(radius = blurPx)
                            }
                            lens(
                                refractionHeight = refractionHeightDp.toPx(),
                                refractionAmount = refractionAmountDp.toPx(),
                                depthEffect = true,
                                chromaticAberration = enableChromatic,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = highlightAlpha) },
                        shadow = null,
                        onDrawSurface = {
                            drawRect(brush = domeSheenBrush)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isDarkGlass) 0.34f else 0.62f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(size.width * 0.32f, size.height * 0.24f),
                                    radius = size.minDimension * 0.52f,
                                ),
                            )
                        },
                    )
                    .border(
                        width = (0.9f + 0.45f * intensity).dp,
                        brush = rimBrush,
                        shape = CircleShape,
                    ),
            )
            content()
        }
    } else {
        Box(
            modifier = interactiveMod
                .clip(CircleShape)
                .background(domeSheenBrush)
                .border(width = 1.dp, brush = rimBrush, shape = CircleShape),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/**
 * Unified, lightweight G2 Liquid Glass card surface for high-frequency scrolling lists & controls.
 * Avoids per-item backdrop shader overhead while matching floating Liquid Glass bars in corners,
 * translucency, top sheen, and specular rim highlight — and responds live to [LocalGlassIntensity].
 */
fun Modifier.liquidGlassCard(
    cornerRadius: Dp? = 18.dp,
    highlighted: Boolean = false,
    selected: Boolean = false,
    elevated: Boolean = false,
): Modifier = composed {
    val palette = LocalGlassPalette.current
    val intensity = LocalGlassIntensity.current.coerceIn(0f, 1f)
    val shape = remember(cornerRadius) {
        cornerRadius?.let { MochiRoundedRectangle(it) } ?: MochiCapsule
    }

    val baseFill = when {
        selected -> palette.accentSoft
        highlighted -> palette.accentSoft.copy(alpha = if (palette.isDark) 0.34f else 0.24f)
        elevated -> palette.surfaceElevated
        else -> palette.surface
    }
    val topSheen = if (palette.isDark) {
        Color.White.copy(alpha = (0.04f + 0.08f * intensity).coerceIn(0.03f, 0.14f))
    } else {
        Color.White.copy(alpha = (0.20f + 0.25f * intensity).coerceIn(0.18f, 0.48f))
    }
    val fillBrush = remember(baseFill, topSheen) {
        Brush.verticalGradient(colors = listOf(topSheen, Color.Transparent))
    }
    val rimBrush = remember(highlighted, selected, palette.accent, palette.borderTop, palette.borderBottom) {
        if (highlighted || selected) {
            Brush.verticalGradient(
                colors = listOf(
                    palette.accent.copy(alpha = 0.65f),
                    palette.borderBottom,
                ),
            )
        } else {
            Brush.verticalGradient(colors = listOf(palette.borderTop, palette.borderBottom))
        }
    }

    this
        .clip(shape)
        .background(baseFill)
        .background(fillBrush)
        .border(
            width = if (highlighted || selected) 1.dp else (0.75f + 0.35f * intensity).dp,
            brush = rimBrush,
            shape = shape,
        )
}

/**
 * Shared transparent-track Liquid Glass palette for every [ui.feice.mochi.basic.MochiSegmentedControl],
 * letting the enclosing optical [GlassSurface] or [liquidGlassCard] shine through cleanly.
 */
@Composable
fun rememberGlassSegmentedColors(): MochiSegmentedColors {
    val palette = LocalGlassPalette.current
    val intensity = LocalGlassIntensity.current.coerceIn(0f, 1f)
    val thumbColor = if (palette.isDark) {
        Color.White.copy(alpha = (0.16f + 0.10f * intensity).coerceIn(0.14f, 0.28f))
    } else {
        Color.White.copy(alpha = (0.72f + 0.16f * intensity).coerceIn(0.68f, 0.90f))
    }
    val shadowColor = if (palette.isDark) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        Color(0xFF1E3A5F).copy(alpha = 0.12f)
    }
    return MochiSegmentedDefaults.colors(
        track = Color.Transparent,
        thumb = thumbColor,
        selectedContent = palette.textPrimary,
        content = palette.textSecondary,
        shadow = shadowColor,
    )
}

/**
 * Applies GPU Gaussian blur directly to the underlying scene subtree (API 31+) when desired.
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
