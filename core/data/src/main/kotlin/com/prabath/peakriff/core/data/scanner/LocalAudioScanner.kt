package com.prabath.peakriff.core.data.scanner

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.prabath.peakriff.core.common.IoDispatcher
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

object AudioPermissions {
    val readAudioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasReadAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, readAudioPermission) == PackageManager.PERMISSION_GRANTED
}

@Singleton
class LocalAudioScanner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun scan(): List<Track> = withContext(ioDispatcher) {
        if (!AudioPermissions.hasReadAudioPermission(context)) return@withContext emptyList()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.IS_MUSIC)
            add(MediaStore.Audio.Media.IS_RINGTONE)
            add(MediaStore.Audio.Media.IS_ALARM)
            add(MediaStore.Audio.Media.IS_NOTIFICATION)
            add(MediaStore.Audio.Media.IS_PODCAST)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.IS_AUDIOBOOK)
                add(MediaStore.Audio.Media.RELATIVE_PATH)
                add(MediaStore.Audio.Media.IS_PENDING)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.IS_TRASHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(MediaStore.Audio.Media.IS_RECORDING)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} >= ? AND ${MediaStore.Audio.Media.SIZE} > 0"
        val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val albumArtBase = "content://media/external/audio/albumart".toUri()
        val results = mutableListOf<Track>()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val isMusicCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_MUSIC)
                val isRingtoneCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_RINGTONE)
                val isAlarmCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_ALARM)
                val isNotifCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_NOTIFICATION)
                val isPodcastCol = cursor.getColumnIndex(MediaStore.Audio.Media.IS_PODCAST)
                val isAudiobookCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.IS_AUDIOBOOK)
                } else {
                    -1
                }
                val isRecordingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.IS_RECORDING)
                } else {
                    -1
                }
                val isPendingCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.IS_PENDING)
                } else {
                    -1
                }
                val isTrashedCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.IS_TRASHED)
                } else {
                    -1
                }
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    if (isPendingCol >= 0 && cursor.getInt(isPendingCol) != 0) continue
                    if (isTrashedCol >= 0 && cursor.getInt(isTrashedCol) != 0) continue
                    if (isRingtoneCol >= 0 && cursor.getInt(isRingtoneCol) != 0) continue
                    if (isAlarmCol >= 0 && cursor.getInt(isAlarmCol) != 0) continue
                    if (isNotifCol >= 0 && cursor.getInt(isNotifCol) != 0) continue
                    if (isPodcastCol >= 0 && cursor.getInt(isPodcastCol) != 0) continue
                    if (isAudiobookCol >= 0 && cursor.getInt(isAudiobookCol) != 0) continue
                    if (isRecordingCol >= 0 && cursor.getInt(isRecordingCol) != 0) continue
                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (sizeBytes <= 0L) continue

                    val mediaId = cursor.getLong(idCol)
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    if (displayName.startsWith(".")) continue
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val extension = displayName.substringAfterLast('.', "").lowercase()
                    val isMusic = if (isMusicCol >= 0) cursor.getInt(isMusicCol) != 0 else false

                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    if (durationMs < MIN_DURATION_MS) continue

                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && rawPath.isNotBlank()) {
                        val file = File(rawPath)
                        if (!file.isFile || file.length() <= 0L) continue
                    }
                    val folderPath = normalizeFolderPath(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            rawPath
                        } else {
                            File(rawPath).parent.orEmpty()
                        },
                    )

                    if (!isSupportedAudio(extension, mimeType, isMusic, folderPath)) continue

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty().trim() else ""
                    if (isCacheOrHiddenPath(folderPath, displayName, rawTitle)) continue
                    val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { "Untitled" } }
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty().trim() else ""
                    val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Unknown Artist"
                    } else {
                        rawArtist
                    }
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty().trim() else ""
                    val album = if (rawAlbum.equals("<unknown>", ignoreCase = true)) "" else rawAlbum
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val dateAddedSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val bitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0

                    val contentUri = ContentUris.withAppendedId(collection, mediaId).toString()
                    val artworkUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else {
                        null
                    }
                    val seeds = pickSeeds("${album.ifBlank { artist }}::$title")

                    results.add(
                        Track(
                            id = "local_$mediaId",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            contentUri = contentUri,
                            artworkUri = artworkUri,
                            folderPath = folderPath,
                            mimeType = mimeType.ifBlank { "audio/$extension" },
                            bitrateKbps = (bitrateBps / 1000).coerceAtLeast(0),
                            primarySeed = seeds.first,
                            secondarySeed = seeds.second,
                            tertiarySeed = seeds.third,
                            source = TrackSource.LOCAL,
                            dateAddedEpochMs = dateAddedSec * 1000L,
                        ),
                    )
                }
            }
        }

        results
    }

    private fun isCacheOrHiddenPath(folderPath: String, displayName: String, rawTitle: String): Boolean {
        val normalized = folderPath.replace('\\', '/').lowercase()
        if (
            normalized.contains("android/data") ||
            normalized.contains("android/obb") ||
            normalized.contains("android/media")
        ) {
            return true
        }
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        if (segments.any { seg -> seg.startsWith(".") || seg in IGNORED_FOLDER_SEGMENTS || seg.contains("cache") }) {
            return true
        }
        val lowerName = displayName.lowercase().trim()
        val lowerTitle = rawTitle.lowercase().trim()
        if (lowerName.endsWith(".tmp") || lowerName.endsWith(".part") || lowerName.endsWith(".mg")) return true
        return matchesExcludedName(lowerName) || (lowerTitle.isNotEmpty() && matchesExcludedName(lowerTitle))
    }

    private fun matchesExcludedName(value: String): Boolean =
        CALL_RECORDING_NUMBER.matches(value) ||
            CALL_RECORDING_WORD.matches(value) ||
            CALL_RECORDING_DATED.matches(value) ||
            VOICE_RECORDING_NAME.matches(value) ||
            MESSAGING_AUDIO_NAME.matches(value) ||
            VOICE_NOTE_NAME.matches(value)

    private fun isSupportedAudio(
        extension: String,
        mimeType: String,
        isMusic: Boolean,
        folderPath: String,
    ): Boolean {
        val lowerMime = mimeType.lowercase()
        if (lowerMime.contains("amr") || lowerMime.contains("3gpp")) return false
        val formatOk = extension in SUPPORTED_EXTENSIONS ||
            lowerMime in SUPPORTED_MIME_TYPES ||
            (isMusic && lowerMime.startsWith("audio/"))
        if (!formatOk) return false
        return isMusic || isPrimaryMusicFolder(folderPath)
    }

    private fun pickSeeds(key: String): Triple<Long, Long, Long> {
        val index = abs(key.hashCode()) % SEED_PALETTES.size
        return SEED_PALETTES[index]
    }

    companion object {
        private const val MIN_DURATION_MS = 15_000L

        fun normalizeFolderPath(raw: String): String =
            raw.replace('\\', '/').trim().trimEnd('/').ifBlank { "Internal Storage" }

        fun normalizeFolderKey(raw: String): String = normalizeFolderPath(raw).lowercase()

        fun isPrimaryMusicFolder(folderPath: String): Boolean {
            val segments = normalizeFolderKey(folderPath).split('/').filter { it.isNotEmpty() }
            if (segments.isEmpty()) return false
            val first = segments.first()
            val last = segments.last()
            return first in PRIMARY_MUSIC_SEGMENTS || last in PRIMARY_MUSIC_SEGMENTS
        }

        fun isDefaultIncludedFolder(folderPath: String): Boolean {
            val normalized = normalizeFolderKey(folderPath)
            val segments = normalized.split('/').filter { it.isNotEmpty() }
            if (segments.isEmpty()) return false
            if (segments.any { it in IGNORED_FOLDER_SEGMENTS || it.startsWith(".") }) return false
            if (isPrimaryMusicFolder(normalized)) return true
            return segments.size == 1 && segments.first() in DEFAULT_DOWNLOAD_ROOTS
        }

        private val PRIMARY_MUSIC_SEGMENTS = setOf("music", "songs", "mp3", "flac", "albums")
        private val DEFAULT_DOWNLOAD_ROOTS = setOf("download", "downloads")

        private val IGNORED_FOLDER_SEGMENTS = setOf(
            "cache",
            "caches",
            "temp",
            "tmp",
            "thumbnails",
            "statuses",
            "stickers",
            "ringtones",
            "notifications",
            "alarms",
            "ui",
            "backup",
            "backups",
            "logs",
            "podcasts",
            "audiobooks",
            "dcim",
            "pictures",
            "movies",
            "camera",
            "screenshots",
            "call",
            "calls",
            "call_rec",
            "callrec",
            "callrecord",
            "callrecords",
            "call recording",
            "call recordings",
            "call_recording",
            "call_recordings",
            "recording",
            "recordings",
            "sound_recorder",
            "soundrecorder",
            "voice",
            "voice recorder",
            "voice_recorder",
            "voicerecorder",
            "voice notes",
            "voice_notes",
            "voicenotes",
            "screenrecordings",
            "screen recordings",
            "screen_recordings",
            "whatsapp",
            "whatsapp voice notes",
            "whatsapp audio",
            "whatsapp documents",
            "whatsapp media",
            "telegram",
            "telegram audio",
            "telegram documents",
            "viber",
            "messenger",
            "imo",
            "signal",
            "line",
            "wechat",
            "sent",
            "private",
            "peakriff_audio_cache",
            "peakriff_image_cache",
        )

        private val CALL_RECORDING_NUMBER = Regex("^call[ _+-]+\\+?\\d{4,}.*")
        private val CALL_RECORDING_WORD = Regex("^call[ _-]*record(ing)?\\b.*")
        private val CALL_RECORDING_DATED = Regex("^call[ _+-]+.+[_-]\\d{6,}[_-]\\d{4,}.*")
        private val VOICE_RECORDING_NAME = Regex("^(voice|rec|recording|sound)[ _-]*\\d{3,}.*")
        private val MESSAGING_AUDIO_NAME = Regex("^aud-\\d{6,}(-wa\\d+)?.*")
        private val VOICE_NOTE_NAME = Regex("^ptt-\\d{6,}(-wa\\d+)?.*")

        val SUPPORTED_EXTENSIONS = setOf("mp3", "flac", "m4a", "opus", "wav", "ogg", "aac")
        val SUPPORTED_MIME_TYPES = setOf(
            "audio/mpeg",
            "audio/mp3",
            "audio/flac",
            "audio/x-flac",
            "audio/mp4",
            "audio/m4a",
            "audio/x-m4a",
            "audio/aac",
            "audio/opus",
            "audio/ogg",
            "audio/wav",
            "audio/x-wav",
            "audio/vnd.wave",
        )

        val SEED_PALETTES = listOf(
            Triple(0xFF3B82F6L, 0xFF14B8A6L, 0xFF6366F1L),
            Triple(0xFFF97316L, 0xFFE11D48L, 0xFFA855F7L),
            Triple(0xFF10B981L, 0xFF06B6D4L, 0xFF3B82F6L),
            Triple(0xFF8B5CF6L, 0xFFEC4899L, 0xFFF97316L),
            Triple(0xFFEAB308L, 0xFFEF4444L, 0xFFD946EFL),
            Triple(0xFF0EA5E9L, 0xFF6366F1L, 0xFFEC4899L),
            Triple(0xFFF43F5EL, 0xFFFB7185L, 0xFFF59E0BL),
            Triple(0xFF22C55EL, 0xFF0D9488L, 0xFF8B5CF6L),
        )
    }
}
