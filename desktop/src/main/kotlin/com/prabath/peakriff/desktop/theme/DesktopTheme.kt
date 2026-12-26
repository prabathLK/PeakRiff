package com.prabath.peakriff.desktop.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.prabath.peakriff.core.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

val PitchBlack = Color(0xFF000000)
val DarkCardPrimary = Color(0xFF101116)
val DarkCardElevated = Color(0xFF171920)
val DarkFloatingBar = Color(0xFF13151B)
val DarkPillSurface = Color(0xFF1D202A)
val DarkOutline = Color(0xFF282C38)
val DarkOutlineSubtle = Color(0xFF1C1F28)

val LightCanvas = Color(0xFFF6F7FB)
val LightCardPrimary = Color(0xFFFFFFFF)
val LightCardElevated = Color(0xFFF0F2F7)
val LightFloatingBar = Color(0xFFFFFFFF)
val LightPillSurface = Color(0xFFE8ECF4)
val LightOutline = Color(0xFFD5DAE5)
val LightOutlineSubtle = Color(0xFFE7EBF3)

val PeakRiffLogoStart = Color(0xFF4F46E5)
val PeakRiffAccentPrimary = Color(0xFF5E6BFF)
val PeakRiffAccentSecondary = Color(0xFF1FD1A5)

@Immutable
data class PeakRiffColors(
    val canvas: Color,
    val cardPrimary: Color,
    val cardElevated: Color,
    val floatingBar: Color,
    val pillSurface: Color,
    val outline: Color,
    val outlineSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val isDark: Boolean,
)

@Immutable
data class PeakRiffDynamicPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val deepGlow: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val onAccent: Color,
    val cardTint: Color,
    val pillTint: Color,
    val borderTint: Color,
    val isDynamic: Boolean,
)

private val DarkExtended = PeakRiffColors(
    canvas = PitchBlack,
    cardPrimary = DarkCardPrimary,
    cardElevated = DarkCardElevated,
    floatingBar = DarkFloatingBar,
    pillSurface = DarkPillSurface,
    outline = DarkOutline,
    outlineSubtle = DarkOutlineSubtle,
    textPrimary = Color(0xFFF5F7FB),
    textSecondary = Color(0xFFA7B0C0),
    textMuted = Color(0xFF6E778A),
    isDark = true,
)

private val LightExtended = PeakRiffColors(
    canvas = LightCanvas,
    cardPrimary = LightCardPrimary,
    cardElevated = LightCardElevated,
    floatingBar = LightFloatingBar,
    pillSurface = LightPillSurface,
    outline = LightOutline,
    outlineSubtle = LightOutlineSubtle,
    textPrimary = Color(0xFF11131A),
    textSecondary = Color(0xFF4F586B),
    textMuted = Color(0xFF7A8499),
    isDark = false,
)

object PeakRiffShapes {
    val Pill = CircleShape
    val Card = RoundedCornerShape(22.dp)
    val HeroCard = RoundedCornerShape(26.dp)
    val Sheet = RoundedCornerShape(28.dp)
    val FloatingBar = RoundedCornerShape(28.dp)
    val ArtworkSmall = RoundedCornerShape(12.dp)
    val ArtworkMedium = RoundedCornerShape(18.dp)
    val ArtworkLarge = RoundedCornerShape(26.dp)
}

object PeakRiffMotion {
    const val PaletteTransitionMs = 740
    val EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val PageSlideEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    val StandardEasing = FastOutSlowInEasing

    fun <T> snappySpring() = spring<T>(dampingRatio = 0.72f, stiffness = 500f)
    fun <T> bouncySpring() = spring<T>(dampingRatio = 0.56f, stiffness = 460f)
    fun <T> gentleBounceSpring() = spring<T>(dampingRatio = 0.68f, stiffness = 360f)
    fun <T> fluidSpring() = spring<T>(dampingRatio = 0.78f, stiffness = 310f)
    fun <T> expressiveSpring() = spring<T>(dampingRatio = 0.72f, stiffness = 380f)
}

val PlusJakartaSansFamily = FontFamily(
    Font("font/plus_jakarta_sans_medium.ttf", FontWeight.Medium),
    Font("font/plus_jakarta_sans_semibold.ttf", FontWeight.SemiBold),
    Font("font/plus_jakarta_sans_bold.ttf", FontWeight.Bold),
    Font("font/plus_jakarta_sans_extrabold.ttf", FontWeight.ExtraBold),
)

val InterFamily = FontFamily(
    Font("font/inter_regular.ttf", FontWeight.Normal),
    Font("font/inter_medium.ttf", FontWeight.Medium),
    Font("font/inter_semibold.ttf", FontWeight.SemiBold),
    Font("font/inter_bold.ttf", FontWeight.Bold),
)

val TabularNumberStyle = TextStyle(
    fontFamily = InterFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontFeatureSettings = "tnum",
)

val PeakRiffTypography = Typography(
    displaySmall = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.025).em),
    headlineLarge = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.022).em),
    headlineMedium = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.02).em),
    headlineSmall = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.02).em),
    titleLarge = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.02).em),
    titleMedium = TextStyle(fontFamily = PlusJakartaSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.018).em),
    titleSmall = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = (-0.01).em),
    bodyLarge = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = (-0.005).em),
    labelMedium = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.01.em),
    labelSmall = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.015.em),
)

val PeakRiffMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

val LocalPeakRiffColors = staticCompositionLocalOf { DarkExtended }
val LocalPeakRiffPalette = staticCompositionLocalOf { DesktopPaletteEngine.defaultPalette(true) }
val LocalAudioEnergyProvider = staticCompositionLocalOf<() -> Float> { { 0f } }

object PeakRiffTheme {
    val colors: PeakRiffColors
        @Composable get() = LocalPeakRiffColors.current

    val palette: PeakRiffDynamicPalette
        @Composable get() = LocalPeakRiffPalette.current
}

@Composable
fun shouldUseDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

@Composable
fun PeakRiffDesktopTheme(
    themeMode: ThemeMode,
    dynamicPalette: PeakRiffDynamicPalette,
    content: @Composable () -> Unit,
) {
    val dark = shouldUseDarkTheme(themeMode)
    val extended = if (dark) DarkExtended else LightExtended
    val colorScheme = if (dark) {
        darkColorScheme(
            primary = dynamicPalette.accent,
            onPrimary = dynamicPalette.onAccent,
            secondary = dynamicPalette.secondaryAccent,
            background = extended.canvas,
            surface = extended.cardPrimary,
            onBackground = extended.textPrimary,
            onSurface = extended.textPrimary,
            outline = extended.outline,
            outlineVariant = extended.outlineSubtle,
        )
    } else {
        lightColorScheme(
            primary = dynamicPalette.accent,
            onPrimary = dynamicPalette.onAccent,
            secondary = dynamicPalette.secondaryAccent,
            background = extended.canvas,
            surface = extended.cardPrimary,
            onBackground = extended.textPrimary,
            onSurface = extended.textPrimary,
            outline = extended.outline,
            outlineVariant = extended.outlineSubtle,
        )
    }

    CompositionLocalProvider(
        LocalPeakRiffColors provides extended,
        LocalPeakRiffPalette provides dynamicPalette,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PeakRiffTypography,
            shapes = PeakRiffMaterialShapes,
            content = content,
        )
    }
}

object DesktopPaletteEngine {
    val sharedCache = LinkedHashMap<String, PeakRiffDynamicPalette>(48, 0.75f, true)

    fun defaultPalette(isDark: Boolean): PeakRiffDynamicPalette =
        fromSeedColors(PeakRiffAccentPrimary, PeakRiffAccentSecondary, Color(0xFF9333EA), isDark)

    fun neutralPalette(isDark: Boolean): PeakRiffDynamicPalette {
        val base = if (isDark) PitchBlack else LightCanvas
        val accent = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
        return PeakRiffDynamicPalette(
            primaryGlow = base,
            secondaryGlow = base,
            deepGlow = base,
            accent = accent,
            secondaryAccent = PeakRiffAccentSecondary,
            tertiaryAccent = accent,
            onAccent = if (accent.luminance() > 0.46f) Color(0xFF08090C) else Color.White,
            cardTint = if (isDark) DarkCardPrimary else LightCardPrimary,
            pillTint = if (isDark) DarkPillSurface else LightPillSurface,
            borderTint = if (isDark) DarkOutlineSubtle else LightOutlineSubtle,
            isDynamic = false,
        )
    }

    fun fromSeedColors(
        primary: Color,
        secondary: Color,
        tertiary: Color? = null,
        isDark: Boolean,
    ): PeakRiffDynamicPalette {
        val baseCanvas = if (isDark) PitchBlack else LightCanvas
        val baseCard = if (isDark) DarkCardPrimary else LightCardPrimary
        val basePill = if (isDark) DarkPillSurface else LightPillSurface
        val baseBorder = if (isDark) DarkOutlineSubtle else LightOutlineSubtle

        val refinedPrimary = refineAtmosphericSeed(primary, isDark)
        val primaryTone = normalizeTone(refinedPrimary, if (isDark) 0.50f else 0.38f, if (isDark) 0.80f else 0.68f, if (isDark) 0.28f else 0.40f, if (isDark) 0.44f else 0.54f)
        val distinctSecondary = if (hueDistance(primaryTone, secondary) < 28f) shiftHue(primaryTone, 40f) else secondary
        val secondaryTone = normalizeTone(refineAtmosphericSeed(distinctSecondary, isDark), if (isDark) 0.44f else 0.32f, if (isDark) 0.76f else 0.62f, if (isDark) 0.22f else 0.44f, if (isDark) 0.38f else 0.58f)
        val distinctTertiary = if (tertiary != null && hueDistance(primaryTone, tertiary) >= 28f && hueDistance(secondaryTone, tertiary) >= 28f) {
            tertiary
        } else {
            shiftHue(primaryTone, -48f)
        }
        val tertiaryTone = normalizeTone(refineAtmosphericSeed(distinctTertiary, isDark), if (isDark) 0.46f else 0.34f, if (isDark) 0.80f else 0.64f, if (isDark) 0.28f else 0.42f, if (isDark) 0.44f else 0.56f)
        val deepTone = normalizeTone(refineAtmosphericSeed(shiftHue(primaryTone, -16f), isDark), if (isDark) 0.50f else 0.32f, if (isDark) 0.82f else 0.58f, if (isDark) 0.12f else 0.48f, if (isDark) 0.22f else 0.62f)

        val primaryGlow = lerp(baseCanvas, primaryTone, if (isDark) 0.50f else 0.32f)
        val secondaryGlow = lerp(baseCanvas, secondaryTone, if (isDark) 0.30f else 0.22f)
        val deepGlow = lerp(baseCanvas, deepTone, if (isDark) 0.72f else 0.18f)
        val accent = normalizeTone(primaryTone, if (isDark) 0.58f else 0.52f, 0.88f, if (isDark) 0.58f else 0.36f, if (isDark) 0.70f else 0.48f)
        val secondaryAccent = normalizeTone(secondaryTone, if (isDark) 0.54f else 0.46f, 0.86f, if (isDark) 0.52f else 0.40f, if (isDark) 0.66f else 0.52f)
        val tertiaryAccent = normalizeTone(tertiaryTone, if (isDark) 0.54f else 0.44f, 0.88f, if (isDark) 0.54f else 0.42f, if (isDark) 0.70f else 0.54f)
        val onAccent = if (accent.luminance() > 0.46f) Color(0xFF08090C) else Color.White

        return PeakRiffDynamicPalette(
            primaryGlow = primaryGlow,
            secondaryGlow = secondaryGlow,
            deepGlow = deepGlow,
            accent = accent,
            secondaryAccent = secondaryAccent,
            tertiaryAccent = tertiaryAccent,
            onAccent = onAccent,
            cardTint = lerp(baseCard, primaryTone, if (isDark) 0.10f else 0.07f),
            pillTint = lerp(basePill, primaryTone, if (isDark) 0.22f else 0.15f),
            borderTint = lerp(baseBorder, primaryTone, if (isDark) 0.22f else 0.20f),
            isDynamic = true,
        )
    }

    suspend fun extractFromUrl(
        okHttpClient: OkHttpClient,
        url: String?,
        fallbackPrimary: Color,
        fallbackSecondary: Color,
        fallbackTertiary: Color,
        isDark: Boolean,
    ): PeakRiffDynamicPalette = withContext(Dispatchers.IO) {
        val fallback = fromSeedColors(fallbackPrimary, fallbackSecondary, fallbackTertiary, isDark)
        if (url.isNullOrBlank() || !url.startsWith("http")) return@withContext fallback

        val bytes = runCatching {
            okHttpClient.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body.bytes()
            }
        }.getOrNull() ?: return@withContext fallback

        val img = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull() ?: return@withContext fallback
        val w = img.width
        val h = img.height
        if (w <= 0 || h <= 0) return@withContext fallback

        // 18 hue buckets weighted by saturation & mid-lightness
        val bucketScore = FloatArray(18)
        val bucketR = FloatArray(18)
        val bucketG = FloatArray(18)
        val bucketB = FloatArray(18)
        val stepX = (w / 24).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val rgb = img.getRGB(x, y)
                val r = ((rgb ushr 16) and 0xFF) / 255f
                val g = ((rgb ushr 8) and 0xFF) / 255f
                val b = (rgb and 0xFF) / 255f
                val hsl = rgbToHsl(r, g, b)
                val hue = hsl[0]
                val sat = hsl[1]
                val light = hsl[2]
                if (sat > 0.18f && light in 0.14f..0.84f) {
                    val bin = ((hue / 20f).toInt()).coerceIn(0, 17)
                    val muddyPenalty = when {
                        hue in 50f..98f -> if (sat > 0.76f && light > 0.48f) 0.42f else 0.24f
                        hue in 40f..50f || hue in 98f..108f -> 0.56f
                        hue in 20f..40f && sat < 0.42f -> 0.52f
                        else -> 1f
                    }
                    val weight = sat * sat * (1f - abs(light - 0.46f)) * muddyPenalty
                    bucketScore[bin] += weight
                    bucketR[bin] += r * weight
                    bucketG[bin] += g * weight
                    bucketB[bin] += b * weight
                }
                x += stepX
            }
            y += stepY
        }

        val ranked = (0 until 18)
            .filter { bucketScore[it] > 0.01f }
            .sortedByDescending { bucketScore[it] }
        if (ranked.isEmpty()) return@withContext fallback

        fun binColor(bin: Int): Color {
            val s = bucketScore[bin]
            return Color(
                red = (bucketR[bin] / s).coerceIn(0f, 1f),
                green = (bucketG[bin] / s).coerceIn(0f, 1f),
                blue = (bucketB[bin] / s).coerceIn(0f, 1f),
            )
        }

        val primary = binColor(ranked.first())
        val secondary = ranked.drop(1).map(::binColor).firstOrNull { hueDistance(primary, it) >= 34f } ?: fallbackSecondary
        val tertiary = ranked.drop(1).map(::binColor).firstOrNull {
            hueDistance(primary, it) >= 34f && hueDistance(secondary, it) >= 34f
        } ?: fallbackTertiary
        fromSeedColors(primary, secondary, tertiary, isDark)
    }

    private fun refineAtmosphericSeed(color: Color, isDark: Boolean): Color {
        val hsl = rgbToHsl(color.red, color.green, color.blue)
        var h = hsl[0]
        var s = hsl[1]
        val l = hsl[2]
        if (isDark) {
            when {
                // Steer muddy olive-brown/ochre smoothly toward rich warm amber-copper
                h in 44f..68f -> {
                    val t = ((h - 44f) / 24f).coerceIn(0f, 1f)
                    h = 30f + t * 9f
                    s = s.coerceAtLeast(0.56f)
                }
                // Steer sickly yellow-green/olive smoothly toward deep atmospheric emerald
                h in 68f..106f -> {
                    val t = ((h - 68f) / 38f).coerceIn(0f, 1f)
                    h = 138f + t * 18f
                    s = s.coerceAtLeast(0.50f)
                }
                // Lift dull low-saturation warm brown into richer warm amber
                h in 18f..44f && s < 0.44f -> {
                    s = 0.54f
                }
            }
        }
        return hslToColor(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l)
    }

    private fun normalizeTone(color: Color, minS: Float, maxS: Float, minL: Float, maxL: Float): Color {
        val hsl = rgbToHsl(color.red, color.green, color.blue)
        return hslToColor(hsl[0], hsl[1].coerceIn(minS, maxS), hsl[2].coerceIn(minL, maxL))
    }

    private fun shiftHue(color: Color, delta: Float): Color {
        val hsl = rgbToHsl(color.red, color.green, color.blue)
        val nextH = ((hsl[0] + delta) % 360f + 360f) % 360f
        return hslToColor(nextH, hsl[1], hsl[2])
    }

    private fun hueDistance(a: Color, b: Color): Float {
        val ha = rgbToHsl(a.red, a.green, a.blue)[0]
        val hb = rgbToHsl(b.red, b.green, b.blue)[0]
        val d = abs(ha - hb)
        return min(d, 360f - d)
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): FloatArray {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta < 1e-5f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta < 1e-5f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color((r1 + m).coerceIn(0f, 1f), (g1 + m).coerceIn(0f, 1f), (b1 + m).coerceIn(0f, 1f))
    }
}
