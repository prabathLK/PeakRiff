package com.prabath.peakriff

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.prabath.peakriff.core.designsystem.theme.PeakRiffDynamicPalette
import com.prabath.peakriff.core.designsystem.theme.PeakRiffPaletteEngine
import com.prabath.peakriff.core.designsystem.theme.PeakRiffTheme
import com.prabath.peakriff.core.designsystem.theme.detectPerformanceClass
import com.prabath.peakriff.core.designsystem.theme.shouldUseDarkTheme
import com.prabath.peakriff.core.player.PeakRiffPlaybackService
import com.prabath.peakriff.ui.PeakRiffApp
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.ui.graphics.Color as ComposeColor

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { mainViewModel.loadedPreferences.value == null }
        super.onCreate(savedInstanceState)

        handleLaunchIntent(intent)
        mainViewModel.onAppStart()

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val perfClass = remember(context) { detectPerformanceClass(context) }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        mainViewModel.onAppResume()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val loadedPrefs by mainViewModel.loadedPreferences.collectAsStateWithLifecycle()
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val prefs = loadedPrefs ?: uiState.preferences
            val isDark = shouldUseDarkTheme(prefs.themeMode)
            val activeTrack = uiState.playback.currentTrack

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            val paletteCache = remember { LinkedHashMap<String, PeakRiffDynamicPalette>(48, 0.75f, true) }
            var dynamicPalette by remember {
                mutableStateOf(
                    if (prefs.dynamicGradients) {
                        PeakRiffPaletteEngine.defaultPalette(isDark)
                    } else {
                        PeakRiffPaletteEngine.neutralPalette(isDark)
                    },
                )
            }
            var lastThemeDark by remember { mutableStateOf(isDark) }

            LaunchedEffect(activeTrack?.id, activeTrack?.artworkUri, isDark, prefs.dynamicGradients) {
                val themeChanged = lastThemeDark != isDark
                lastThemeDark = isDark
                if (!prefs.dynamicGradients) {
                    dynamicPalette = PeakRiffPaletteEngine.neutralPalette(isDark)
                    return@LaunchedEffect
                }
                if (activeTrack == null) {
                    dynamicPalette = PeakRiffPaletteEngine.defaultPalette(isDark)
                    return@LaunchedEffect
                }
                val cacheKey = "${activeTrack.id}_${activeTrack.artworkUri.orEmpty()}_$isDark"
                val cached = paletteCache[cacheKey]
                if (cached != null) {
                    dynamicPalette = cached
                    return@LaunchedEffect
                }
                if (themeChanged) {
                    dynamicPalette = PeakRiffPaletteEngine.defaultPalette(isDark)
                }
                val fallback = PeakRiffPaletteEngine.fromSeedColors(
                    primary = ComposeColor(activeTrack.primarySeed),
                    secondary = ComposeColor(activeTrack.secondarySeed),
                    tertiary = ComposeColor(activeTrack.tertiarySeed),
                    isDark = isDark,
                )
                val remoteArt = activeTrack.artworkUri?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                val coilExtracted = if (remoteArt != null) {
                    runCatching {
                        val request = ImageRequest.Builder(context)
                            .data(remoteArt)
                            .size(48, 48)
                            .allowHardware(false)
                            .build()
                        val result = SingletonImageLoader.get(context).execute(request)
                        val bmp = ((result as? SuccessResult)?.image as? BitmapImage)?.bitmap
                        if (bmp != null && !bmp.isRecycled) {
                            PeakRiffPaletteEngine.extractFromBitmap(bmp, isDark, fallback)
                        } else {
                            null
                        }
                    }.getOrNull()
                } else {
                    null
                }
                val extracted = coilExtracted ?: PeakRiffPaletteEngine.extractFromMediaUris(
                    context = context,
                    artworkUri = if (remoteArt != null) null else activeTrack.artworkUri,
                    contentUri = activeTrack.contentUri,
                    fallbackPrimary = ComposeColor(activeTrack.primarySeed),
                    fallbackSecondary = ComposeColor(activeTrack.secondarySeed),
                    fallbackTertiary = ComposeColor(activeTrack.tertiarySeed),
                    isDark = isDark,
                )
                if (paletteCache.size >= 48) {
                    val oldest = paletteCache.entries.iterator().next().key
                    paletteCache.remove(oldest)
                }
                paletteCache[cacheKey] = extracted
                dynamicPalette = extracted
            }

            PeakRiffTheme(
                themeMode = prefs.themeMode,
                dynamicPalette = dynamicPalette,
                hapticsEnabled = prefs.hapticsEnabled,
                performanceClass = perfClass,
            ) {
                PeakRiffApp(
                    uiState = uiState,
                    onboardingCompleted = loadedPrefs?.onboardingCompleted,
                    positionMsFlow = mainViewModel.playbackPositionMs,
                    downloadsFlow = mainViewModel.downloads,
                    sleepTimerFlow = mainViewModel.sleepTimerState,
                    syncStateFlow = mainViewModel.syncState,
                    events = mainViewModel.events,
                    versionName = BuildConfig.VERSION_NAME,
                    viewModel = mainViewModel,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(PeakRiffPlaybackService.EXTRA_OPEN_PLAYER, false) == true) {
            mainViewModel.expandPlayer()
        }
    }
}
