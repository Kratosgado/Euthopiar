package com.euthopiar.ui.icons

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.euthopiar.data.icons.AppIconManager
import com.euthopiar.data.icons.AppIconOption

/** Renders a bundled launcher icon, or a tinted emblem if its asset cannot be read. */
@Composable
fun AppIconArtwork(
    icon: AppIconOption?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(icon?.id) {
        icon?.let { AppIconManager.loadPreviewBitmap(context, it.assetPath) }
    }
    val accent = icon?.accentColor ?: Color.White

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.28f),
                        Color(0xFF0A0C12),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxSize(0.46f),
            )
        }
    }
}
