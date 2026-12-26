package com.prabath.peakriff.desktop.data

import com.prabath.peakriff.core.model.ScanSummary
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

object DesktopLocalScanner {
    private val supportedExtensions = setOf("mp3", "flac", "m4a", "aac", "opus", "ogg", "wav")

    private val seedPairs = listOf(
        Triple(0xFF5B6CFFL, 0xFF1EC8A5L, 0xFF9333EAL),
        Triple(0xFFEC4899L, 0xFF8B5CF6L, 0xFF06B6D4L),
        Triple(0xFFF59E0BL, 0xFFEF4444L, 0xFFA855F7L),
        Triple(0xFF10B981L, 0xFF3B82F6L, 0xFF6366F1L),
        Triple(0xFF14B8A6L, 0xFF0EA5E9L, 0xFF8B5CF6L),
        Triple(0xFFF97316L, 0xFFE11D48L, 0xFF6366F1L),
    )

    suspend fun scanFolders(folders: List<String>): Pair<List<Track>, ScanSummary> = withContext(Dispatchers.IO) {
        val results = mutableListOf<Track>()
        val seenPaths = HashSet<String>()
        var validFolders = 0

        for (folderPath in folders) {
            val dir = File(folderPath)
            if (!dir.isDirectory) continue
            validFolders++
            dir.walkTopDown()
                .maxDepth(6)
                .onEnter { sub -> !sub.name.startsWith(".") }
                .filter { file ->
                    file.isFile &&
                        file.length() >= 16 * 1024L &&
                        file.extension.lowercase() in supportedExtensions &&
                        seenPaths.add(file.absolutePath.lowercase())
                }
                .forEach { file ->
                    results.add(trackFromFile(file))
                }
        }

        val summary = ScanSummary(
            totalTracks = results.size,
            totalFolders = validFolders,
            addedOrUpdated = results.size,
            removed = 0,
        )
        results to summary
    }

    fun trackFromFile(file: File): Track {
        val rawName = file.nameWithoutExtension.trim()
        val parts = rawName.split(" - ", " — ", " – ", limit = 2)
        val artist: String
        val title: String
        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
            artist = parts[0].trim()
            title = parts[1].trim()
        } else {
            title = rawName.ifBlank { "Unknown Track" }
            artist = file.parentFile?.name?.takeIf { it.isNotBlank() && !it.equals("Music", true) } ?: "Local Audio"
        }
        val ext = file.extension.lowercase()
        val mime = when (ext) {
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "m4a", "aac" -> "audio/mp4"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            else -> "audio/*"
        }
        val hash = sha1Short(file.absolutePath.lowercase())
        val seedIdx = abs(hash.hashCode()) % seedPairs.size
        val (p, s, t) = seedPairs[seedIdx]
        val estBitrate = when (ext) {
            "flac" -> 900
            "wav" -> 1411
            "opus" -> 160
            else -> 256
        }
        val estDurationMs = if (estBitrate > 0) {
            ((file.length() * 8L) / estBitrate).coerceIn(10_000L, 3_600_000L)
        } else {
            180_000L
        }
        return Track(
            id = "local_$hash",
            title = title,
            artist = artist,
            album = file.parentFile?.name.orEmpty(),
            durationMs = estDurationMs,
            contentUri = file.absolutePath,
            artworkUri = null,
            folderPath = file.parentFile?.absolutePath.orEmpty(),
            mimeType = mime,
            bitrateKbps = estBitrate,
            primarySeed = p,
            secondarySeed = s,
            tertiarySeed = t,
            source = TrackSource.LOCAL,
            dateAddedEpochMs = file.lastModified(),
        )
    }

    private fun sha1Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
