package com.nexuspyr.musicpro.ui.components

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette

@Composable
fun CoverArt(
    songId: Long?,
    uri: Uri?,
    getCachedCover: (Long, Int) -> ImageBitmap?,
    loadCover: suspend (Long, Uri, Int) -> ImageBitmap?,
    modifier: Modifier = Modifier,
    remoteUrl: String? = null,
    getCachedRemote: ((String, Int) -> ImageBitmap?)? = null,
    loadRemote: (suspend (String, Int) -> ImageBitmap?)? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    targetPx: Int = 192,
    iconSize: Dp = 22.dp,
) {
    val palette = LocalGlassPalette.current
    val initialImage = remember(songId, remoteUrl, targetPx) {
        when {
            !remoteUrl.isNullOrBlank() && getCachedRemote != null -> getCachedRemote(remoteUrl, targetPx)
            songId != null -> getCachedCover(songId, targetPx)
            else -> null
        }
    }
    var image by remember(songId, uri, remoteUrl, targetPx) { mutableStateOf(initialImage) }

    LaunchedEffect(songId, uri, remoteUrl, targetPx) {
        if (image != null) return@LaunchedEffect
        image = when {
            !remoteUrl.isNullOrBlank() && loadRemote != null -> loadRemote(remoteUrl, targetPx)
            songId != null && uri != null && uri != Uri.EMPTY -> loadCover(songId, uri, targetPx)
            else -> null
        }
    }

    val placeholderBrush = remember(palette.accent, palette.bgMid) {
        Brush.linearGradient(
            colors = listOf(
                palette.accent.copy(alpha = 0.28f),
                palette.bgMid.copy(alpha = 0.75f),
            ),
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(placeholderBrush),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = image
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
