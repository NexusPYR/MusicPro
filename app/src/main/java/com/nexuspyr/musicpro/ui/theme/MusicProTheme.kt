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
    surface = Color(0x33FFFFFF),
    surfaceElevated = Color(0x401A2847),
    sheetSurface = Color(0xF2131C30),
    miniPlayerSurface = Color(0xEB152038),
    borderTop = Color(0x52FFFFFF),
    borderBottom = Color(0x18FFFFFF),
    textPrimary = Color(0xFFF4F7FB),
    textSecondary = Color(0xFFA6B4CC),
    danger = Color(0xFFFF6B6B),
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    bgTop = Color(0xFFEAF2FB),
    bgMid = Color(0xFFF2F6FC),
    bgBottom = Color(0xFFDDE9F8),
    accent = Color(0xFF1E78D6),
    accentSoft = Color(0x261E78D6),
    surface = Color(0xA6FFFFFF),
    surfaceElevated = Color(0xCCFFFFFF),
    sheetSurface = Color(0xF7F7FAFF),
    miniPlayerSurface = Color(0xF5FFFFFF),
    borderTop = Color(0xCCFFFFFF),
    borderBottom = Color(0x331E3A5F),
    textPrimary = Color(0xFF132035),
    textSecondary = Color(0xFF556680),
    danger = Color(0xFFD93F4C),
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

@Composable
fun resolveIsDark(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MusicProTheme(
    themeMode: ThemeMode,
    instantSwitch: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = resolveIsDark(themeMode)
    val target = if (isDark) DarkGlassPalette else LightGlassPalette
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
    val mochiMaterials = remember { mochiGlassMaterials() }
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
            LocalOverscrollFactory provides overscrollFactory,
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                content = content,
            )
        }
    }
}
