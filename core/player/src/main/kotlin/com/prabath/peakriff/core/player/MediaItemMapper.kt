package com.prabath.peakriff.core.player

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource

object MediaItemMapper {

    private const val KEY_CONTENT_URI = "pr_content_uri"
    private const val KEY_ARTWORK_URI = "pr_artwork_uri"
    private const val KEY_FOLDER_PATH = "pr_folder_path"
    private const val KEY_MIME_TYPE = "pr_mime_type"
    private const val KEY_BITRATE = "pr_bitrate"
    private const val KEY_PRIMARY_SEED = "pr_primary_seed"
    private const val KEY_SECONDARY_SEED = "pr_secondary_seed"
    private const val KEY_TERTIARY_SEED = "pr_tertiary_seed"
    private const val KEY_SOURCE = "pr_source"
    private const val KEY_DURATION = "pr_duration"
    private const val KEY_FAVORITE = "pr_favorite"

    @OptIn(UnstableApi::class)
    fun toMediaItem(track: Track): MediaItem {
        val extras = Bundle().apply {
            putString(KEY_CONTENT_URI, track.contentUri)
            putString(KEY_ARTWORK_URI, track.artworkUri)
            putString(KEY_FOLDER_PATH, track.folderPath)
            putString(KEY_MIME_TYPE, track.mimeType)
            putInt(KEY_BITRATE, track.bitrateKbps)
            putLong(KEY_PRIMARY_SEED, track.primarySeed)
            putLong(KEY_SECONDARY_SEED, track.secondarySeed)
            putLong(KEY_TERTIARY_SEED, track.tertiarySeed)
            putString(KEY_SOURCE, track.source.name)
            putLong(KEY_DURATION, track.durationMs)
            putBoolean(KEY_FAVORITE, track.isFavorite)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setDisplayTitle(track.title)
            .setArtist(track.artist)
            .setSubtitle(track.artist)
            .setAlbumTitle(track.album.ifBlank { null })
            .setArtworkUri(track.artworkUri?.takeIf { it.isNotBlank() }?.toUri())
            .setDurationMs(track.durationMs.coerceAtLeast(0L))
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.contentUri.orEmpty())
            .setMimeType(track.mimeType.takeIf { it.isNotBlank() })
            .setMediaMetadata(metadata)
            .build()
    }

    fun fromMediaItem(item: MediaItem, favoriteIds: Set<String> = emptySet()): Track {
        val meta = item.mediaMetadata
        val extras = meta.extras
        val sourceName = extras?.getString(KEY_SOURCE)
        val source = TrackSource.entries.firstOrNull { it.name == sourceName } ?: TrackSource.LOCAL
        val id = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() }
        return Track(
            id = id,
            title = meta.title?.toString().orEmpty().ifBlank { "Untitled" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = meta.albumTitle?.toString().orEmpty(),
            durationMs = (extras?.getLong(KEY_DURATION) ?: 0L).coerceAtLeast(0L),
            contentUri = extras?.getString(KEY_CONTENT_URI) ?: item.localConfiguration?.uri?.toString(),
            artworkUri = extras?.getString(KEY_ARTWORK_URI) ?: meta.artworkUri?.toString(),
            folderPath = extras?.getString(KEY_FOLDER_PATH).orEmpty(),
            mimeType = extras?.getString(KEY_MIME_TYPE).orEmpty(),
            bitrateKbps = extras?.getInt(KEY_BITRATE) ?: 0,
            primarySeed = extras?.getLong(KEY_PRIMARY_SEED, 0xFF5B6CFFL) ?: 0xFF5B6CFFL,
            secondarySeed = extras?.getLong(KEY_SECONDARY_SEED, 0xFF1EC8A5L) ?: 0xFF1EC8A5L,
            tertiarySeed = extras?.getLong(KEY_TERTIARY_SEED, 0xFF9333EAL) ?: 0xFF9333EAL,
            source = source,
            isFavorite = id in favoriteIds || (extras?.getBoolean(KEY_FAVORITE) ?: false),
        )
    }
}
