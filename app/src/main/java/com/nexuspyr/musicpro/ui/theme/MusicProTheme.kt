package com.nexuspyr.musicpro.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nexuspyr.musicpro.data.model.ThemeMode
import ui.feice.mochi.effect.overscroll.MochiOverscrollFactory
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.theme.darkColorScheme as mochiDarkColorScheme
import ui.feice.mochi.theme.lightColorScheme as mochiLightColorScheme

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val accent: Color,
    val accentSoft: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val sheetSurface: Color,
    val miniPlayerSurface: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val danger: Color,
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    bgTop = Color(0xFF0E1729),
    bgMid = Color(0xFF14213D),
    bgBottom = Color(0xFF0A0F1D),
    accent = Color(0xFF4CC9F0),
    accentSoft = Color(0x334CC9F0),
    surface = Color(0x28FFFFFF),
    surfaceElevated = Color(0x3D1A2847),
    sheetSurface = Color(0xEB131C30),
    miniPlayerSurface = Color(0xE0152038),
    borderTop = Color(0x66FFFFFF),
    borderBottom = Color(0x1CFFFFFF),
    textPrimary = Color(0xFFF4F7FB),
    textSecondary = Color(0xFFA6B4CC),
    danger = Color(0xFFFF6B6B),
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    bgTop = Color(0xFFE4EFFC),
    bgMid = Color(0xFFEEF4FC),
    bgBottom = Color(0xFFD5E4F7),
    accent = Color(0xFF1E78D6),
    accentSoft = Color(0x261E78D6),
    surface = Color(0x94FFFFFF),
    surfaceElevated = Color(0xB8FFFFFF),
    sheetSurface = Color(0xF0F7FAFF),
    miniPlayerSurface = Color(0xEBFFFFFF),
    borderTop = Color(0xDEFFFFFF),
    borderBottom = Color(0x301E3A5F),
    textPrimary = Color(0xFF132035),
    textSecondary = Color(0xFF556680),
    danger = Color(0xFFD93F4C),
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }
val LocalGlassIntensity = staticCompositionLocalOf { 0.80f }
val LocalGlassBlur = staticCompositionLocalOf { 0.12f }

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MusicProTheme(
    themeMode: ThemeMode,
    glassIntensity: Float = 0.80f,
    glassBlur: Float = 0.12f,
    instantSwitch: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = resolveIsDark(themeMode)
    val intensity = glassIntensity.coerceIn(0f, 1f)
    val blur = glassBlur.coerceIn(0f, 1f)
    val baseTarget = if (isDark) DarkGlassPalette else LightGlassPalette

    // Dynamically adjust card translucency & specular rim highlight with user's glassIntensity
    val target = remember(baseTarget, intensity) {
        val surfaceAlpha = if (baseTarget.isDark) {
            0.24f - 0.11f * intensity // 0% -> calmer 0.24, 100% -> airy translucent 0.13
        } else {
            0.84f - 0.34f * intensity // 0% -> solid frosted 0.84, 100% -> crystal 0.50
        }
        val elevatedAlpha = if (baseTarget.isDark) {
            0.40f - 0.16f * intensity
        } else {
            0.92f - 0.28f * intensity
        }
        val rimAlpha = if (baseTarget.isDark) {
            0.18f + 0.34f * intensity
        } else {
            0.45f + 0.50f * intensity
        }
        baseTarget.copy(
            surface = baseTarget.surface.copy(alpha = surfaceAlpha.coerceIn(0.08f, 0.92f)),
            surfaceElevated = baseTarget.surfaceElevated.copy(alpha = elevatedAlpha.coerceIn(0.14f, 0.95f)),
            borderTop = baseTarget.borderTop.copy(alpha = rimAlpha.coerceIn(0.14f, 0.98f)),
        )
    }

    val spec = tween<Color>(durationMillis = 360, easing = FastOutSlowInEasing)

    val bgTop by animateColorAsState(target.bgTop, spec, label = "bgTop")
    val bgMid by animateColorAsState(target.bgMid, spec, label = "bgMid")
    val bgBottom by animateColorAsState(target.bgBottom, spec, label = "bgBottom")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val accentSoft by animateColorAsState(target.accentSoft, spec, label = "accentSoft")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, spec, label = "surfaceElevated")
    val sheetSurface by animateColorAsState(target.sheetSurface, spec, label = "sheetSurface")
    val miniPlayerSurface by animateColorAsState(target.miniPlayerSurface, spec, label = "miniPlayerSurface")
    val borderTop by animateColorAsState(target.borderTop, spec, label = "borderTop")
    val borderBottom by animateColorAsState(target.borderBottom, spec, label = "borderBottom")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "textSecondary")
    val danger by animateColorAsState(target.danger, spec, label = "danger")

    val palette = if (instantSwitch) {
        target
    } else {
        GlassPalette(
            isDark = isDark,
            bgTop = bgTop,
            bgMid = bgMid,
            bgBottom = bgBottom,
            accent = accent,
            accentSoft = accentSoft,
            surface = surface,
            surfaceElevated = surfaceElevated,
            sheetSurface = sheetSurface,
            miniPlayerSurface = miniPlayerSurface,
            borderTop = borderTop,
            borderBottom = borderBottom,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            danger = danger,
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.bgBottom,
            surface = palette.sheetSurface,
            onPrimary = Color(0xFF071320),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.bgBottom,
            surface = palette.sheetSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger,
        )
    }

    val mochiColors = animateMochiColorScheme(
        target = if (isDark) {
            mochiDarkColorScheme(keyColor = DarkGlassPalette.accent)
        } else {
            mochiLightColorScheme(keyColor = LightGlassPalette.accent)
        },
        animate = !instantSwitch,
    )

    // Quantize optical material tier so dragging the slider stays 120fps without tearing down shaders
    val glassTier = when {
        intensity <= 0.08f -> 0
        intensity >= 0.76f -> 2
        else -> 1
    }
    val mochiMaterials = remember(glassTier) {
        when (glassTier) {
            0 -> MochiMaterials()
            2 -> mochiGlassMaterials().copy(
                bar = MochiGlassDefaults.Thick,
                control = MochiGlassDefaults.Thick,
                menu = MochiGlassDefaults.Thick,
                sheet = MochiGlassDefaults.Thick,
            )
            else -> mochiGlassMaterials()
        }
    }
    val overscrollFactory = remember { MochiOverscrollFactory() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MochiTheme(
        colors = mochiColors,
        materials = mochiMaterials,
        systemBarAppearance = false,
    ) {
        CompositionLocalProvider(
            LocalGlassPalette provides palette,
            LocalGlassIntensity provides intensity,
            LocalGlassBlur provides blur,
            LocalOverscrollFactory provides overscrollFactory,
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                content = content,
            )
        }
    }
}
