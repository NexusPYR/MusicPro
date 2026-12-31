package com.nexuspyr.musicpro.ui.components

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexuspyr.musicpro.ui.theme.LocalGlassPalette

@Composable
fun CoverArt(
    songId: Long?,
    uri: Uri?,
    loadCover: suspend (Long, Uri, Int) -> Bitmap?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    targetPx: Int = 256,
    iconSize: Dp = 24.dp,
) {
    val palette = LocalGlassPalette.current
    var bitmap by remember(songId, uri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(songId, uri) {
        bitmap = if (songId != null && uri != null && uri != Uri.EMPTY) {
            loadCover(songId, uri, targetPx)
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.28f),
                        palette.bgMid.copy(alpha = 0.75f),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null && !loaded.isRecycled) {
            Image(
                bitmap = loaded.asImageBitmap(),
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
