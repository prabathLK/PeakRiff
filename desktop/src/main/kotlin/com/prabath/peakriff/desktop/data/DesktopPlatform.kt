package com.prabath.peakriff.desktop.data

import androidx.compose.ui.awt.ComposeWindow
import java.awt.Color
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.roundToInt

enum class DesktopOs {
    WINDOWS,
    MACOS,
    LINUX,
}

data class InitialWindowGeometry(
    val widthDp: Int,
    val heightDp: Int,
    val xDp: Int,
    val yDp: Int,
    val minWidth: Int,
    val minHeight: Int,
)

object DesktopPlatform {
    const val MOBILE_SITE_URL = "https://prabath.top"
    const val MOBILE_SITE_HOST = "prabath.top"

    val os: DesktopOs by lazy {
        val name = System.getProperty("os.name", "").lowercase()
        when {
            name.contains("win") -> DesktopOs.WINDOWS
            name.contains("mac") || name.contains("darwin") -> DesktopOs.MACOS
            else -> DesktopOs.LINUX
        }
    }

    fun computeInitialWindowGeometry(): InitialWindowGeometry {
        val usable: Rectangle = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
        }.getOrElse {
            Rectangle(0, 0, 1280, 720)
        }
        val availW = usable.width.coerceAtLeast(640)
        val availH = usable.height.coerceAtLeast(480)
        val marginW = if (availW >= 1400) 100 else 36
        val marginH = if (availH >= 860) 64 else 20

        val w = (availW * 0.90f).roundToInt().coerceIn(720, 1280).coerceAtMost((availW - marginW).coerceAtLeast(620))
        val h = (availH * 0.90f).roundToInt().coerceIn(500, 780).coerceAtMost((availH - marginH).coerceAtLeast(460))
        val x = usable.x + ((availW - w) / 2).coerceAtLeast(0)
        val y = usable.y + ((availH - h) / 2).coerceAtLeast(2)

        return InitialWindowGeometry(
            widthDp = w,
            heightDp = h,
            xDp = x,
            yDp = y,
            minWidth = minOf(780, w),
            minHeight = minOf(500, h),
        )
    }

    fun configureSystemPropertiesBeforeUi() {
        System.setProperty("apple.awt.application.name", "PeakRiff")
        System.setProperty("apple.awt.application.appearance", "system")
        System.setProperty("jetbrains.awt.windowDarkAppearance", "true")
    }

    fun activeMonitorBounds(window: ComposeWindow?): Rectangle = runCatching {
        window?.graphicsConfiguration?.bounds
            ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
    }.getOrElse {
        Rectangle(0, 0, 1280, 720)
    }

    fun configureWindowAppearance(window: ComposeWindow, isDark: Boolean) {
        runCatching {
            window.background = if (isDark) Color(0x00, 0x00, 0x00) else Color(0xF6, 0xF7, 0xFB)
            when (os) {
                DesktopOs.WINDOWS -> {
                    window.rootPane?.putClientProperty("jetbrains.awt.windowDarkAppearance", isDark)
                }
                DesktopOs.MACOS -> {
                    window.rootPane?.putClientProperty(
                        "apple.awt.windowAppearance",
                        if (isDark) "NSAppearanceNameDarkAqua" else "NSAppearanceNameAqua",
                    )
                }
                DesktopOs.LINUX -> Unit
            }
        }
    }

    fun openUrl(url: String): Result<Unit> = runCatching {
        val uri = URI(url.trim())
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https" || scheme == "http") { "Only HTTP/HTTPS links are supported." }
        when (os) {
            DesktopOs.LINUX -> {
                val launched = runCatching {
                    ProcessBuilder("xdg-open", uri.toString()).start()
                    true
                }.getOrDefault(false)
                if (!launched) desktopBrowse(uri)
            }
            DesktopOs.MACOS -> {
                val launched = runCatching {
                    ProcessBuilder("open", uri.toString()).start()
                    true
                }.getOrDefault(false)
                if (!launched) desktopBrowse(uri)
            }
            DesktopOs.WINDOWS -> {
                runCatching { desktopBrowse(uri) }.getOrElse {
                    ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", uri.toString()).start()
                }
            }
        }
    }

    private fun desktopBrowse(uri: URI) {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            throw UnsupportedOperationException("System browser action is not supported on this desktop.")
        }
        Desktop.getDesktop().browse(uri)
    }

    fun copyToClipboard(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrDefault(false)

    fun readClipboardText(): String? = runCatching {
        val cb = Toolkit.getDefaultToolkit().systemClipboard
        if (cb.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
            cb.getData(DataFlavor.stringFlavor) as? String
        } else {
            null
        }
    }.getOrNull()

    fun pickFolder(title: String = "Select Music Folder"): String? = runCatching {
        if (os == DesktopOs.MACOS) {
            val prev = System.getProperty("apple.awt.fileDialogForDirectories")
            try {
                System.setProperty("apple.awt.fileDialogForDirectories", "true")
                val dlg = FileDialog(null as Frame?, title, FileDialog.LOAD)
                dlg.isVisible = true
                val dir = dlg.directory
                val file = dlg.file
                if (dir != null && file != null) File(dir, file).absolutePath else null
            } finally {
                if (prev == null) System.clearProperty("apple.awt.fileDialogForDirectories")
                else System.setProperty("apple.awt.fileDialogForDirectories", prev)
            }
        } else {
            val chooser = JFileChooser().apply {
                dialogTitle = title
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                isAcceptAllFileFilterUsed = false
            }
            val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                chooser.selectedFile?.absolutePath
            } else {
                null
            }
        }
    }.getOrNull()

    fun pickOpenM3u(): File? = runCatching {
        if (os == DesktopOs.MACOS) {
            val dlg = FileDialog(null as Frame?, "Import M3U Playlist", FileDialog.LOAD).apply {
                setFilenameFilter { _, name ->
                    val l = name.lowercase()
                    l.endsWith(".m3u") || l.endsWith(".m3u8")
                }
            }
            dlg.isVisible = true
            if (dlg.directory != null && dlg.file != null) File(dlg.directory, dlg.file) else null
        } else {
            val chooser = JFileChooser().apply {
                dialogTitle = "Import M3U Playlist"
                fileFilter = FileNameExtensionFilter("M3U Playlists (*.m3u, *.m3u8)", "m3u", "m3u8")
            }
            val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        }
    }.getOrNull()

    fun deviceDisplayName(): String {
        val raw = runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull()
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("localhost", true) }
            ?: when (os) {
                DesktopOs.WINDOWS -> "Windows PC"
                DesktopOs.MACOS -> "Mac"
                DesktopOs.LINUX -> "Linux PC"
            }
        return raw.removeSuffix(".local").take(28)
    }

    fun pickCookiesFile(): File? = runCatching {
        if (os == DesktopOs.MACOS) {
            val dlg = FileDialog(null as Frame?, "Select cookies.txt", FileDialog.LOAD).apply {
                setFilenameFilter { _, name ->
                    val l = name.lowercase()
                    l.endsWith(".txt") || l.contains("cookie")
                }
            }
            dlg.isVisible = true
            if (dlg.directory != null && dlg.file != null) File(dlg.directory, dlg.file) else null
        } else {
            val chooser = JFileChooser().apply {
                dialogTitle = "Select cookies.txt"
                fileFilter = FileNameExtensionFilter("Cookies / Text Files (*.txt)", "txt")
            }
            val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        }
    }.getOrNull()

    fun pickSaveM3u(defaultName: String): File? = runCatching {
        val safeName = defaultName.replace(Regex("[^A-Za-z0-9 _-]"), "_").ifBlank { "playlist" } + ".m3u"
        if (os == DesktopOs.MACOS) {
            val dlg = FileDialog(null as Frame?, "Export M3U Playlist", FileDialog.SAVE).apply {
                file = safeName
            }
            dlg.isVisible = true
            if (dlg.directory != null && dlg.file != null) {
                val chosen = File(dlg.directory, dlg.file)
                if (chosen.extension.equals("m3u", true)) chosen else File(chosen.parentFile, "${chosen.name}.m3u")
            } else null
        } else {
            val chooser = JFileChooser().apply {
                dialogTitle = "Export M3U Playlist"
                selectedFile = File(safeName)
            }
            val parent = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
            if (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
                val chosen = chooser.selectedFile
                if (chosen.extension.equals("m3u", true)) chosen else File(chosen.parentFile, "${chosen.name}.m3u")
            } else null
        }
    }.getOrNull()
}
