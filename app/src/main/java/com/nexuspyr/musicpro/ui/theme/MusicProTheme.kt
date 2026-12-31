package com.nexuspyr.musicpro.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nexuspyr.musicpro.data.model.ThemeMode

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
    sheetSurface = Color(0xEE131C30),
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
    sheetSurface = Color(0xF5F7FAFF),
    borderTop = Color(0xCCFFFFFF),
    borderBottom = Color(0x331E3A5F),
    textPrimary = Color(0xFF132035),
    textSecondary = Color(0xFF556680),
    danger = Color(0xFFD93F4C),
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

@Composable
fun MusicProTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = if (isDark) DarkGlassPalette else LightGlassPalette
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

    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
