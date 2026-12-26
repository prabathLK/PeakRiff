package com.prabath.peakriff.core.model

import androidx.compose.runtime.Immutable

enum class SearchScope {
    ALL,
    TRACKS,
    ARTISTS,
    ALBUMS,
    PLAYLISTS,
}

enum class CatalogCollectionKind {
    PLAYLIST,
    ALBUM,
    MIX,
}

@Immutable
data class CatalogCollection(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val browseId: String? = null,
    val playlistId: String? = null,
    val coverArtworkUri: String? = null,
    val kind: CatalogCollectionKind = CatalogCollectionKind.PLAYLIST,
    val primarySeed: Long = 0xFF4F46E5L,
    val secondarySeed: Long = 0xFF0EA5E9L,
    val tertiarySeed: Long = 0xFF14B8A6L,
    val previewTracks: List<Track> = emptyList(),
)

@Immutable
data class CatalogChip(
    val id: String,
    val title: String,
    val params: String? = null,
    val queryFallback: String? = null,
)

enum class CatalogSectionLayout {
    TRACK_PAGES,
    CAROUSEL,
    FEATURED,
    DAILY_MIX,
}

@Immutable
data class CatalogSection(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val strapline: String = "",
    val straplineAvatarUri: String? = null,
    val layout: CatalogSectionLayout = CatalogSectionLayout.CAROUSEL,
    val tracks: List<Track> = emptyList(),
    val collections: List<CatalogCollection> = emptyList(),
    val featuredCollection: CatalogCollection? = null,
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && collections.isEmpty() && featuredCollection == null
}

@Immutable
data class HomeCatalogFeed(
    val chips: List<CatalogChip> = emptyList(),
    val sections: List<CatalogSection> = emptyList(),
)

@Immutable
data class StreamDescriptor(
    val trackId: String,
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val expiresAtEpochMs: Long?,
    val clientProfileId: String,
    val userAgent: String = "",
    val contentLength: Long? = null,
    val itag: Int? = null,
    val codecs: String = "",
    val sampleRateHz: Int? = null,
    val channels: Int? = null,
    val loudnessDb: Float? = null,
    val durationMs: Long? = null,
    val profileLabel: String = "",
)

@Immutable
data class ActiveStreamInfo(
    val trackId: String,
    val container: String = "",
    val codecLabel: String = "",
    val rawCodecs: String = "",
    val mimeType: String = "",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int? = null,
    val channels: Int? = null,
    val loudnessDb: Float? = null,
    val contentLengthBytes: Long? = null,
    val itag: Int? = null,
    val deliveryLabel: String = "",
) {
    val sampleRateLabel: String?
        get() {
            val hz = sampleRateHz ?: return null
            if (hz <= 0) return null
            return if (hz % 1000 == 0) "${hz / 1000} kHz" else "${"%.1f".format(hz / 1000f)} kHz"
        }

    val channelLabel: String?
        get() = when (channels) {
            1 -> "Mono"
            2 -> "Stereo"
            6 -> "5.1"
            8 -> "7.1"
            null, 0 -> null
            else -> "${channels} ch"
        }

    val sizeLabel: String?
        get() {
            val bytes = contentLengthBytes ?: return null
            if (bytes <= 0L) return null
            val mb = bytes / (1024f * 1024f)
            return if (mb >= 10f) "${"%.1f".format(mb)} MB" else "${"%.2f".format(mb)} MB"
        }

    val compactBadge: String?
        get() {
            val parts = buildList {
                val primary = codecLabel.ifBlank { container }
                if (primary.isNotBlank()) add(primary)
                if (bitrateKbps > 0) add("$bitrateKbps kbps")
                sampleRateLabel?.let(::add)
            }
            return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        }
}

@Immutable
data class AccountProfile(
    val displayName: String,
    val handle: String = "",
    val avatarUrl: String? = null,
)

@Immutable
data class RemotePlaylistSummary(
    val browseId: String,
    val title: String,
    val trackCount: Int = 0,
    val coverArtworkUri: String? = null,
)
