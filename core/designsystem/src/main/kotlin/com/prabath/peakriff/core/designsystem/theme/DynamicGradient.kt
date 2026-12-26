package com.prabath.peakriff.core.designsystem.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
data class PeakRiffDynamicPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val onAccent: Color,
    val cardTint: Color,
    val pillTint: Color,
    val borderTint: Color,
    val isDynamic: Boolean = true,
    val deepGlow: Color = primaryGlow,
) {
    val topGlow: Color get() = primaryGlow
    val midGlow: Color get() = secondaryGlow
}

object PeakRiffPaletteEngine {

    fun defaultPalette(isDark: Boolean): PeakRiffDynamicPalette =
        fromSeedColors(
            primary = PeakRiffAccentPrimary,
            secondary = PeakRiffAccentSecondary,
            isDark = isDark,
        )

    fun neutralPalette(isDark: Boolean): PeakRiffDynamicPalette =
        if (isDark) {
            PeakRiffDynamicPalette(
                primaryGlow = PitchBlack,
                secondaryGlow = PitchBlack,
                accent = DarkTextPrimary,
                secondaryAccent = DarkTextSecondary,
                tertiaryAccent = DarkTextMuted,
                onAccent = PitchBlack,
                cardTint = DarkCardPrimary,
                pillTint = DarkPillSurface,
                borderTint = DarkOutlineSubtle,
                isDynamic = false,
            )
        } else {
            PeakRiffDynamicPalette(
                primaryGlow = LightCanvas,
                secondaryGlow = LightCanvas,
                accent = LightTextPrimary,
                secondaryAccent = LightTextSecondary,
                tertiaryAccent = LightTextMuted,
                onAccent = LightCardPrimary,
                cardTint = LightCardPrimary,
                pillTint = LightPillSurface,
                borderTint = LightOutlineSubtle,
                isDynamic = false,
            )
        }

    fun fromSeedColors(
        primary: Color,
        secondary: Color,
        isDark: Boolean,
        tertiary: Color? = null,
        deep: Color? = null,
    ): PeakRiffDynamicPalette {
        val baseCanvas = if (isDark) PitchBlack else LightCanvas
        val baseCard = if (isDark) DarkCardPrimary else LightCardPrimary
        val basePill = if (isDark) DarkPillSurface else LightPillSurface
        val baseBorder = if (isDark) DarkOutlineSubtle else LightOutlineSubtle

        val refinedPrimary = refineAtmosphericSeed(primary, isDark)
        val primaryTone = normalizeTone(
            color = refinedPrimary,
            minSaturation = if (isDark) 0.50f else 0.38f,
            maxSaturation = if (isDark) 0.80f else 0.68f,
            minLightness = if (isDark) 0.28f else 0.40f,
            maxLightness = if (isDark) 0.44f else 0.54f,
        )
        val distinctSecondary = if (hueDistance(primaryTone, secondary) < 28f) {
            shiftHue(primaryTone, 40f)
        } else {
            secondary
        }
        val secondaryTone = normalizeTone(
            color = refineAtmosphericSeed(distinctSecondary, isDark),
            minSaturation = if (isDark) 0.44f else 0.32f,
            maxSaturation = if (isDark) 0.76f else 0.62f,
            minLightness = if (isDark) 0.22f else 0.44f,
            maxLightness = if (isDark) 0.38f else 0.58f,
        )
        val distinctTertiary = if (
            tertiary != null &&
            hueDistance(primaryTone, tertiary) >= 28f &&
            hueDistance(secondaryTone, tertiary) >= 28f
        ) {
            tertiary
        } else {
            shiftHue(primaryTone, -48f)
        }
        val tertiaryTone = normalizeTone(
            color = refineAtmosphericSeed(distinctTertiary, isDark),
            minSaturation = if (isDark) 0.46f else 0.34f,
            maxSaturation = if (isDark) 0.80f else 0.64f,
            minLightness = if (isDark) 0.28f else 0.42f,
            maxLightness = if (isDark) 0.44f else 0.56f,
        )
        val deepTone = normalizeTone(
            color = refineAtmosphericSeed(deep ?: shiftHue(primaryTone, -16f), isDark),
            minSaturation = if (isDark) 0.50f else 0.32f,
            maxSaturation = if (isDark) 0.82f else 0.58f,
            minLightness = if (isDark) 0.12f else 0.48f,
            maxLightness = if (isDark) 0.22f else 0.62f,
        )

        val primaryGlow = lerp(baseCanvas, primaryTone, if (isDark) 0.50f else 0.32f)
        val secondaryGlow = lerp(baseCanvas, secondaryTone, if (isDark) 0.30f else 0.22f)
        val deepGlow = lerp(baseCanvas, deepTone, if (isDark) 0.72f else 0.18f)

        val accent = normalizeTone(
            color = primaryTone,
            minSaturation = if (isDark) 0.58f else 0.52f,
            maxSaturation = 0.88f,
            minLightness = if (isDark) 0.58f else 0.36f,
            maxLightness = if (isDark) 0.70f else 0.48f,
        )
        val secondaryAccent = normalizeTone(
            color = secondaryTone,
            minSaturation = if (isDark) 0.54f else 0.46f,
            maxSaturation = 0.86f,
            minLightness = if (isDark) 0.52f else 0.40f,
            maxLightness = if (isDark) 0.66f else 0.52f,
        )
        val tertiaryAccent = normalizeTone(
            color = tertiaryTone,
            minSaturation = if (isDark) 0.54f else 0.44f,
            maxSaturation = 0.88f,
            minLightness = if (isDark) 0.54f else 0.42f,
            maxLightness = if (isDark) 0.70f else 0.54f,
        )
        val onAccent = if (accent.luminance() > 0.46f) Color(0xFF08090C) else Color(0xFFFFFFFF)
        val cardTint = lerp(baseCard, primaryTone, if (isDark) 0.10f else 0.07f)
        val pillTint = lerp(basePill, primaryTone, if (isDark) 0.22f else 0.15f)
        val borderTint = lerp(baseBorder, primaryTone, if (isDark) 0.22f else 0.20f)

        return PeakRiffDynamicPalette(
            primaryGlow = primaryGlow,
            secondaryGlow = secondaryGlow,
            accent = accent,
            secondaryAccent = secondaryAccent,
            tertiaryAccent = tertiaryAccent,
            onAccent = onAccent,
            cardTint = cardTint,
            pillTint = pillTint,
            borderTint = borderTint,
            isDynamic = true,
            deepGlow = deepGlow,
        )
    }

    suspend fun extractFromBitmap(
        bitmap: Bitmap,
        isDark: Boolean,
        fallback: PeakRiffDynamicPalette = defaultPalette(isDark),
    ): PeakRiffDynamicPalette = withContext(Dispatchers.Default) {
        val swatchSet = Palette.from(bitmap)
            .maximumColorCount(16)
            .resizeBitmapArea(48 * 48)
            .generate()
        val rawSwatches = buildList {
            swatchSet.vibrantSwatch?.let(::add)
            swatchSet.darkVibrantSwatch?.let(::add)
            swatchSet.mutedSwatch?.let(::add)
            swatchSet.lightVibrantSwatch?.let(::add)
            swatchSet.dominantSwatch?.let(::add)
            swatchSet.darkMutedSwatch?.let(::add)
            addAll(swatchSet.swatches.sortedByDescending { it.population }.take(12))
        }.distinctBy { it.rgb }

        // Rank swatches to prefer vivid, atmospheric tones and avoid muddy olive/brown/yellow-green
        val rankedCandidates = rawSwatches
            .sortedByDescending { swatch ->
                val col = Color(swatch.rgb)
                swatchAtmosphereScore(col, swatch.population)
            }
            .map { Color(it.rgb) }

        val first = rankedCandidates.firstOrNull { saturationOf(it) >= 0.16f }
            ?: rankedCandidates.firstOrNull()
            ?: return@withContext fallback

        val second = rankedCandidates.firstOrNull {
            hueDistance(first, it) >= 28f && saturationOf(it) >= 0.14f
        } ?: rankedCandidates.firstOrNull { hueDistance(first, it) >= 18f }
            ?: shiftHue(first, 40f)

        val third = rankedCandidates.firstOrNull {
            hueDistance(first, it) >= 28f && hueDistance(second, it) >= 28f && saturationOf(it) >= 0.12f
        } ?: shiftHue(first, -48f)

        val deep = swatchSet.darkVibrantSwatch?.let { Color(it.rgb) }
            ?.takeIf { !isMuddyOliveZone(it) }
            ?: rankedCandidates.filter { saturationOf(it) >= 0.14f && !isMuddyOliveZone(it) }
                .minByOrNull { it.luminance() }
            ?: swatchSet.darkMutedSwatch?.let { Color(it.rgb) }
            ?: rankedCandidates.filter { saturationOf(it) >= 0.12f }.minByOrNull { it.luminance() }

        fromSeedColors(
            primary = first,
            secondary = second,
            isDark = isDark,
            tertiary = third,
            deep = deep,
        )
    }

    suspend fun extractFromMediaUris(
        context: Context,
        artworkUri: String?,
        contentUri: String?,
        fallbackPrimary: Color,
        fallbackSecondary: Color,
        isDark: Boolean,
        fallbackTertiary: Color? = null,
    ): PeakRiffDynamicPalette = withContext(Dispatchers.IO) {
        val fallback = fromSeedColors(fallbackPrimary, fallbackSecondary, isDark, fallbackTertiary)
        val decoded = decodeArtworkBitmap(context, artworkUri, contentUri) ?: return@withContext fallback
        try {
            extractFromBitmap(decoded, isDark, fallback)
        } finally {
            decoded.recycle()
        }
    }

    private fun decodeArtworkBitmap(
        context: Context,
        artworkUri: String?,
        contentUri: String?,
    ): Bitmap? {
        if (!contentUri.isNullOrBlank() && contentUri.startsWith("content://") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val thumb = runCatching {
                context.contentResolver.loadThumbnail(contentUri.toUri(), Size(64, 64), null)
            }.getOrNull()
            if (thumb != null) return ensureSoftwareBitmap(thumb)
        }

        if (!artworkUri.isNullOrBlank()) {
            if (artworkUri.startsWith("content://")) {
                val decoded = decodeContentUriSampled(context, artworkUri)
                if (decoded != null) return decoded
            } else if (artworkUri.startsWith("https://")) {
                val decoded = decodeRemoteThumbnailSampled(artworkUri)
                if (decoded != null) return decoded
            }
        }

        if (!contentUri.isNullOrBlank() && (contentUri.startsWith("content://") || contentUri.startsWith("file://"))) {
            return runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    if (contentUri.startsWith("content://")) {
                        retriever.setDataSource(context, contentUri.toUri())
                    } else {
                        retriever.setDataSource(contentUri.toUri().path)
                    }
                    val embedded = retriever.embeddedPicture ?: return@runCatching null
                    decodeSampledBytes(embedded)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
        return null
    }

    private fun decodeContentUriSampled(context: Context, uriString: String): Bitmap? {
        val uri = uriString.toUri()
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = calculateSampleSize(bounds.outWidth, bounds.outHeight, 64)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun decodeRemoteThumbnailSampled(url: String): Bitmap? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 4_000
            instanceFollowRedirects = true
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size > 4_000_000) return@runCatching null
            decodeSampledBytes(bytes)
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun decodeSampledBytes(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight, 64)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun calculateSampleSize(width: Int, height: Int, target: Int): Int {
        val maxSide = max(width, height)
        var sample = 1
        while (maxSide / (sample * 2) >= target) {
            sample *= 2
        }
        return sample
    }

    private fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            val copy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
            bitmap.recycle()
            return copy
        }
        return bitmap
    }

    private fun swatchAtmosphereScore(color: Color, population: Int): Float {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        val h = hsl[0]
        val s = hsl[1]
        val l = hsl[2]
        if (s < 0.12f || l < 0.08f || l > 0.90f) return 0.01f
        val popFactor = kotlin.math.ln(population.coerceAtLeast(1).toFloat() + 2f)
        val satFactor = (s * s) + 0.15f
        val lightFactor = 1f - abs(l - 0.46f)
        val muddyPenalty = when {
            h in 50f..98f -> if (s > 0.76f && l > 0.48f) 0.42f else 0.24f
            h in 40f..50f || h in 98f..108f -> 0.56f
            h in 20f..40f && s < 0.42f -> 0.52f
            else -> 1f
        }
        return popFactor * satFactor * lightFactor.coerceAtLeast(0.18f) * muddyPenalty
    }

    private fun isMuddyOliveZone(color: Color): Boolean {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        return hsl[0] in 44f..104f && (hsl[1] < 0.72f || hsl[2] < 0.55f)
    }

    private fun refineAtmosphericSeed(color: Color, isDark: Boolean): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        var h = hsl[0]
        var s = hsl[1]
        val l = hsl[2]
        if (isDark) {
            when {
                // Steer muddy brown-yellow / ochre smoothly toward rich warm amber-copper
                h in 44f..68f -> {
                    val t = ((h - 44f) / 24f).coerceIn(0f, 1f)
                    h = 30f + t * 9f
                    s = s.coerceAtLeast(0.56f)
                }
                // Steer sickly yellow-green / olive smoothly toward atmospheric deep emerald
                h in 68f..106f -> {
                    val t = ((h - 68f) / 38f).coerceIn(0f, 1f)
                    h = 138f + t * 18f
                    s = s.coerceAtLeast(0.50f)
                }
                // Lift dull cardboard browns in warm orange zone into rich terracotta/amber
                h in 18f..44f && s < 0.44f -> {
                    s = 0.54f
                }
            }
        }
        hsl[0] = ((h % 360f) + 360f) % 360f
        hsl[1] = s.coerceIn(0f, 1f)
        hsl[2] = l
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun normalizeTone(
        color: Color,
        minSaturation: Float,
        maxSaturation: Float,
        minLightness: Float,
        maxLightness: Float,
    ): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = hsl[1].coerceIn(minSaturation, maxSaturation)
        hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun shiftHue(color: Color, degrees: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[0] = ((hsl[0] + degrees) % 360f + 360f) % 360f
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun saturationOf(color: Color): Float {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        return hsl[1]
    }

    private fun hueDistance(a: Color, b: Color): Float {
        val hslA = FloatArray(3)
        val hslB = FloatArray(3)
        ColorUtils.colorToHSL(a.toArgb(), hslA)
        ColorUtils.colorToHSL(b.toArgb(), hslB)
        val diff = abs(hslA[0] - hslB[0])
        return min(diff, 360f - diff)
    }
}

private data class AmbientBackdropSpec(
    val canvas: Color,
    val primary: Color,
    val deep: Color,
    val secondary: Color,
    val bloom: Color,
)

@Composable
fun PeakRiffAmbientBackdrop(
    modifier: Modifier = Modifier,
) {
    val extended = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val canvas = extended.canvas
    val isDark = extended.isDark
    val dyn = palette.isDynamic

    val target = AmbientBackdropSpec(
        canvas = canvas,
        primary = if (dyn) palette.primaryGlow else canvas,
        deep = if (dyn) palette.deepGlow else canvas,
        secondary = if (dyn) palette.secondaryGlow else canvas,
        bloom = if (dyn && !isLowPerf) palette.secondaryAccent.copy(alpha = if (isDark) 0.22f else 0.16f) else Color.Transparent,
    )
    var current by remember { mutableStateOf(target) }
    var previous by remember { mutableStateOf<AmbientBackdropSpec?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target, isLowPerf) {
        if (target != current) {
            if (isLowPerf) {
                previous = null
                current = target
                progress.snapTo(1f)
            } else {
                previous = current
                current = target
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 740, easing = FastOutSlowInEasing))
                previous = null
            }
        }
    }

    Box(modifier = modifier) {
        val prev = previous
        if (prev != null) {
            AmbientBackdropLayer(spec = prev, alphaProvider = { 1f })
        }
        AmbientBackdropLayer(
            spec = current,
            alphaProvider = { if (prev != null) progress.value else 1f },
        )
    }
}

@Composable
private fun AmbientBackdropLayer(
    spec: AmbientBackdropSpec,
    alphaProvider: () -> Float,
) {
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaProvider() }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val fadeEndY = h * 0.86f
                val canvasTail = if (spec.canvas.luminance() < 0.1f) Color(0xFF050505) else spec.canvas
                val verticalWash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to spec.primary,
                        0.16f to lerp(spec.primary, spec.deep, 0.54f),
                        0.34f to spec.deep,
                        0.54f to lerp(spec.secondary, canvasTail, 0.44f),
                        0.72f to lerp(spec.secondary, canvasTail, 0.78f),
                        0.88f to lerp(canvasTail, spec.canvas, 0.65f),
                        1.00f to spec.canvas,
                    ),
                    startY = 0f,
                    endY = fadeEndY,
                )
                val topRightBloom = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to spec.bloom,
                        0.38f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.42f),
                        0.72f to spec.bloom.copy(alpha = spec.bloom.alpha * 0.10f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.88f, h * 0.08f),
                    radius = max(w, h) * 0.58f,
                )
                val washSize = size.copy(height = fadeEndY + 2f)
                onDrawBehind {
                    drawRect(color = spec.canvas)
                    drawRect(brush = verticalWash, size = washSize)
                    if (spec.bloom.alpha > 0.001f) {
                        drawRect(brush = topRightBloom)
                    }
                }
            },
    )
}

private data class NowPlayingBackdropSpec(
    val canvas: Color,
    val top: Color,
    val deep: Color,
    val mid: Color,
    val topBloom: Color,
    val lowerBloom: Color,
)

@Composable
fun PeakRiffNowPlayingBackdrop(
    modifier: Modifier = Modifier,
) {
    val extended = PeakRiffTheme.colors
    val palette = PeakRiffTheme.palette
    val isLowPerf = LocalPerformanceClass.current == DevicePerformanceClass.LOW
    val canvas = extended.canvas
    val isDark = extended.isDark
    val dyn = palette.isDynamic

    val target = NowPlayingBackdropSpec(
        canvas = canvas,
        top = if (dyn) lerp(canvas, palette.primaryGlow, if (isDark) 0.96f else 0.92f) else canvas,
        deep = if (dyn) lerp(canvas, palette.deepGlow, if (isDark) 0.90f else 0.70f) else canvas,
        mid = if (dyn) lerp(canvas, palette.secondaryGlow, if (isDark) 0.72f else 0.64f) else canvas,
        topBloom = if (dyn && !isLowPerf) palette.accent.copy(alpha = if (isDark) 0.34f else 0.24f) else Color.Transparent,
        lowerBloom = if (dyn && !isLowPerf) palette.tertiaryAccent.copy(alpha = if (isDark) 0.22f else 0.16f) else Color.Transparent,
    )
    var current by remember { mutableStateOf(target) }
    var previous by remember { mutableStateOf<NowPlayingBackdropSpec?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target, isLowPerf) {
        if (target != current) {
            if (isLowPerf) {
                previous = null
                current = target
                progress.snapTo(1f)
            } else {
                previous = current
                current = target
                progress.snapTo(0f)
                progress.animateTo(1f, animationSpec = tween(durationMillis = 740, easing = FastOutSlowInEasing))
                previous = null
            }
        }
    }

    Box(modifier = modifier) {
        val prev = previous
        if (prev != null) {
            NowPlayingBackdropLayer(spec = prev, alphaProvider = { 1f })
        }
        NowPlayingBackdropLayer(
            spec = current,
            alphaProvider = { if (prev != null) progress.value else 1f },
        )
    }
}

@Composable
private fun NowPlayingBackdropLayer(
    spec: NowPlayingBackdropSpec,
    alphaProvider: () -> Float,
) {
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaProvider() }
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val washEndY = h * 0.98f
                val canvasTail = if (spec.canvas.luminance() < 0.1f) Color(0xFF050505) else spec.canvas
                val mainWash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to spec.top,
                        0.18f to lerp(spec.top, spec.deep, 0.52f),
                        0.38f to spec.deep,
                        0.58f to lerp(spec.mid, canvasTail, 0.34f),
                        0.76f to lerp(spec.mid, canvasTail, 0.72f),
                        0.90f to canvasTail,
                        1.00f to spec.canvas,
                    ),
                    startY = 0f,
                    endY = washEndY,
                )
                val topSpot = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to spec.topBloom,
                        0.38f to spec.topBloom.copy(alpha = spec.topBloom.alpha * 0.42f),
                        0.72f to spec.topBloom.copy(alpha = spec.topBloom.alpha * 0.10f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.18f, h * 0.16f),
                    radius = max(w, h) * 0.62f,
                )
                val lowerSpot = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to spec.lowerBloom,
                        0.38f to spec.lowerBloom.copy(alpha = spec.lowerBloom.alpha * 0.38f),
                        0.72f to spec.lowerBloom.copy(alpha = spec.lowerBloom.alpha * 0.09f),
                        1.00f to Color.Transparent,
                    ),
                    center = Offset(w * 0.84f, h * 0.62f),
                    radius = max(w, h) * 0.58f,
                )
                onDrawBehind {
                    drawRect(color = spec.canvas)
                    drawRect(brush = mainWash)
                    if (spec.topBloom.alpha > 0.001f) {
                        drawRect(brush = topSpot)
                    }
                    if (spec.lowerBloom.alpha > 0.001f) {
                        drawRect(brush = lowerSpot)
                    }
                }
            },
    )
}
