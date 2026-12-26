package com.prabath.peakriff.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.graphics.toPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.prabath.peakriff.desktop.data.DesktopOs
import com.prabath.peakriff.desktop.data.DesktopPlatform
import com.prabath.peakriff.desktop.data.ErrorCategory
import com.prabath.peakriff.desktop.theme.shouldUseDarkTheme
import com.prabath.peakriff.desktop.ui.DesktopAppState
import com.prabath.peakriff.desktop.ui.DesktopTab
import com.prabath.peakriff.desktop.ui.PeakRiffDesktopApp
import kotlinx.coroutines.CancellationException
import okio.Path.Companion.toOkioPath
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Dimension
import java.awt.LinearGradientPaint
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.net.SocketException
import javax.imageio.ImageIO
import javax.swing.UIManager

fun main() {
    DesktopPlatform.configureSystemPropertiesBeforeUi()
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }

    val appState = DesktopAppState()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        // Ignore benign cancellation or aborted loopback socket exceptions when switching tracks rapidly
        val chain = generateSequence(throwable) { it.cause }.take(6).toList()
        if (chain.any { it is CancellationException }) return@setDefaultUncaughtExceptionHandler
        if (chain.any { it is SocketException }) {
            val msg = chain.mapNotNull { it.message }.joinToString(" ").lowercase()
            if (msg.contains("aborted") || msg.contains("socket closed") || msg.contains("broken pipe") || msg.contains("connection reset")) {
                return@setDefaultUncaughtExceptionHandler
            }
        }
        appState.errorReporter.report(
            category = ErrorCategory.SYSTEM,
            title = "Unexpected application error",
            fallbackSummary = "An unexpected error occurred on ${thread.name}",
            throwable = throwable,
            contextNote = "Thread: ${thread.name}",
        )
    }

    val imageCacheDir = appState.storage.imageCacheDir.apply { mkdirs() }
    SingletonImageLoader.setSafe { ctx ->
        ImageLoader.Builder(ctx)
            .components {
                // Dedicated OkHttp dispatcher for thumbnails so rapid browsing never starves audio streaming
                add(OkHttpNetworkFetcherFactory(callFactory = { appState.imageOkHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(ctx, 0.10)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(imageCacheDir.toOkioPath())
                    .maxSizeBytes(24L * 1024L * 1024L)
                    .build()
            }
            .crossfade(180)
            .build()
    }

    val appIcon = loadOrBuildPeakRiffIcon()
    val initialGeo = DesktopPlatform.computeInitialWindowGeometry()
    val isMacOs = DesktopPlatform.os == DesktopOs.MACOS

    application {
        val windowedState = rememberWindowState(
            size = DpSize(initialGeo.widthDp.dp, initialGeo.heightDp.dp),
            position = WindowPosition.Absolute(initialGeo.xDp.dp, initialGeo.yDp.dp),
        )
        var isFullscreen by remember { mutableStateOf(false) }
        var placementBeforeFullscreen by remember { mutableStateOf(WindowPlacement.Floating) }
        var fullscreenBounds by remember { mutableStateOf(Rectangle(0, 0, initialGeo.widthDp, initialGeo.heightDp)) }
        var currentWindowRef by remember { mutableStateOf<ComposeWindow?>(null) }

        val toggleFullscreen: () -> Unit = {
            if (isMacOs) {
                if (windowedState.placement == WindowPlacement.Fullscreen) {
                    windowedState.placement = placementBeforeFullscreen
                    isFullscreen = false
                } else {
                    placementBeforeFullscreen = windowedState.placement
                    windowedState.placement = WindowPlacement.Fullscreen
                    isFullscreen = true
                }
            } else {
                // On Windows & Linux, swap to a borderless undecorated window spanning the full monitor bounds
                // so BOTH the OS title bar and the taskbar are cleanly hidden (just like F11 in modern browsers/players),
                // while keeping Alt+Tab, dialogs, and audio playback instant and flicker-free.
                if (isFullscreen) {
                    windowedState.placement = placementBeforeFullscreen
                    isFullscreen = false
                } else {
                    placementBeforeFullscreen = windowedState.placement
                    fullscreenBounds = DesktopPlatform.activeMonitorBounds(currentWindowRef)
                    isFullscreen = true
                }
            }
        }

        val closeApp: () -> Unit = {
            appState.dispose()
            exitApplication()
        }

        DisposableEffect(Unit) {
            onDispose { appState.dispose() }
        }

        val effectiveFullscreen = if (isMacOs) windowedState.placement == WindowPlacement.Fullscreen else isFullscreen
        val windowKey = if (isMacOs) false else isFullscreen

        key(windowKey) {
            val activeState: WindowState = if (!isMacOs && isFullscreen) {
                remember(fullscreenBounds) {
                    WindowState(
                        placement = WindowPlacement.Floating,
                        position = WindowPosition.Absolute(fullscreenBounds.x.dp, fullscreenBounds.y.dp),
                        size = DpSize(fullscreenBounds.width.dp, fullscreenBounds.height.dp),
                    )
                }
            } else {
                windowedState
            }

            Window(
                onCloseRequest = closeApp,
                state = activeState,
                title = "PeakRiff",
                icon = remember { appIcon.toPainter() },
                undecorated = !isMacOs && isFullscreen,
                resizable = isMacOs || !isFullscreen,
                onPreviewKeyEvent = { event ->
                    if (event.type != KeyEventType.KeyDown) return@Window false
                    when {
                        event.key == Key.F11 || (event.isAltPressed && event.key == Key.Enter) -> {
                            toggleFullscreen()
                            true
                        }
                        event.key == Key.Escape -> {
                            if (appState.handleEscapeOrBack()) {
                                true
                            } else if (effectiveFullscreen) {
                                toggleFullscreen()
                                true
                            } else {
                                false
                            }
                        }
                        event.isCtrlPressed && event.key == Key.Spacebar -> {
                            appState.audioPlayer.togglePlayPause()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionRight -> {
                            appState.audioPlayer.skipNext()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionLeft -> {
                            appState.audioPlayer.skipPrevious()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionUp -> {
                            appState.audioPlayer.setVolume(appState.volume.value + 0.08f)
                            true
                        }
                        event.isCtrlPressed && event.key == Key.DirectionDown -> {
                            appState.audioPlayer.setVolume(appState.volume.value - 0.08f)
                            true
                        }
                        event.isCtrlPressed && event.key == Key.M -> {
                            appState.audioPlayer.toggleMute()
                            true
                        }
                        event.isCtrlPressed && event.key == Key.F -> {
                            appState.selectTab(DesktopTab.EXPLORE)
                            true
                        }
                        else -> false
                    }
                },
            ) {
                val prefs by appState.preferences.collectAsState()
                val isDark = shouldUseDarkTheme(prefs.themeMode)

                LaunchedEffect(window, isFullscreen) {
                    currentWindowRef = window
                    if (!isMacOs && isFullscreen) {
                        window.bounds = fullscreenBounds
                    } else {
                        window.minimumSize = Dimension(initialGeo.minWidth, initialGeo.minHeight)
                    }
                    window.toFront()
                    window.requestFocus()
                }
                LaunchedEffect(window, isDark) {
                    DesktopPlatform.configureWindowAppearance(window, isDark)
                }

                PeakRiffDesktopApp(
                    state = appState,
                    isFullscreen = effectiveFullscreen,
                    onToggleFullscreen = toggleFullscreen,
                    onCloseApp = closeApp,
                )
            }
        }
    }
}

private fun loadOrBuildPeakRiffIcon(): BufferedImage {
    val fromRes = runCatching {
        Thread.currentThread().contextClassLoader
            ?.getResourceAsStream("peakriff.png")
            ?.use { ImageIO.read(it) }
    }.getOrNull()
    if (fromRes != null) return fromRes

    // 100% exact fallback matching mobile ic_launcher_background.xml + ic_launcher_foreground.xml (18..90 crop of 108x108)
    val size = 128f
    val margin = size * 0.04f
    val box = size - margin * 2f
    val s = box / 72f
    val tx = margin - 18f * s
    val ty = margin - 18f * s
    val img = BufferedImage(size.toInt(), size.toInt(), BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
    val bg = RoundRectangle2D.Float(margin, margin, box, box, box * 0.50f, box * 0.50f)
    g.clip = bg
    g.paint = LinearGradientPaint(
        tx,
        ty,
        tx + 108f * s,
        ty + 108f * s,
        floatArrayOf(0f, 0.5f, 1f),
        arrayOf(Color(0x4F, 0x46, 0xE5), Color(0x5E, 0x6B, 0xFF), Color(0x1F, 0xD1, 0xA5)),
    )
    g.fill(bg)

    g.color = Color(255, 255, 255, 184)
    g.fill(RoundRectangle2D.Float(tx + 29f * s, ty + 53f * s, 7f * s, 21f * s, 7f * s, 7f * s))
    g.color = Color.WHITE
    g.fill(RoundRectangle2D.Float(tx + 72f * s, ty + 47f * s, 7f * s, 27f * s, 7f * s, 7f * s))
    val peak = Path2D.Float().apply {
        moveTo(tx + 40f * s, ty + 70f * s)
        lineTo(tx + 50f * s, ty + 36f * s)
        lineTo(tx + 57.5f * s, ty + 58f * s)
        lineTo(tx + 63f * s, ty + 45f * s)
        lineTo(tx + 68f * s, ty + 70f * s)
    }
    g.stroke = BasicStroke(6.4f * s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
    g.draw(peak)
    g.dispose()
    return img
}
