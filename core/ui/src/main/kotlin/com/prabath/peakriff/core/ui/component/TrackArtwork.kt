package com.prabath.peakriff.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.prabath.peakriff.core.designsystem.icon.PeakRiffIcons
import com.prabath.peakriff.core.designsystem.theme.PeakRiffShapes
import com.prabath.peakriff.core.ui.model.LocalAudioArtModel
import kotlin.math.min

@Composable
fun TrackArtwork(
    artworkUri: String?,
    primarySeed: Long,
    secondarySeed: Long,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentUri: String? = null,
    tertiarySeed: Long = primarySeed,
    shape: Shape = PeakRiffShapes.ArtworkSmall,
    iconSize: Dp = 20.dp,
    showIcon: Boolean = true,
) {
    val startColor = Color(primarySeed)
    val midColor = Color(secondarySeed)
    val endColor = Color(tertiarySeed)
    val placeholderBrush = remember(primarySeed, secondarySeed, tertiarySeed) {
        Brush.linearGradient(
            colors = listOf(startColor, midColor, endColor),
        )
    }
    val imageModel = remember(artworkUri, contentUri) {
        when {
            !contentUri.isNullOrBlank() && contentUri.startsWith("content://") ->
                LocalAudioArtModel(artworkUri = artworkUri, contentUri = contentUri)
            !artworkUri.isNullOrBlank() -> artworkUri
            else -> null
        }
    }
    var isLoaded by remember(imageModel) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(placeholderBrush)
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageModel == null || !isLoaded) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = min(size.width, size.height)
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = minDim * 0.50f,
                    center = Offset(size.width * 0.82f, size.height * 0.16f),
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.20f),
                    radius = minDim * 0.58f,
                    center = Offset(size.width * 0.14f, size.height * 0.90f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = minDim * 0.30f,
                    center = Offset(size.width * 0.50f, size.height * 0.50f),
                    style = Stroke(width = (minDim * 0.025f).coerceAtLeast(1f)),
                )
            }

            if (showIcon) {
                Icon(
                    imageVector = PeakRiffIcons.MusicNote,
                    contentDescription = if (imageModel == null) contentDescription else null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { isLoaded = true },
                onError = { isLoaded = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
