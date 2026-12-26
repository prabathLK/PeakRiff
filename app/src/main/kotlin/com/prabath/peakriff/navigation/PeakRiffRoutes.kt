package com.prabath.peakriff.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRouteDest

@Serializable
data object ExploreRouteDest

@Serializable
data object LibraryRouteDest

@Serializable
data object SettingsRouteDest

@Serializable
data object AboutRouteDest

@Serializable
data object AccountSignInRouteDest

@Serializable
data class PlaylistDetailRouteDest(
    val playlistId: String? = null,
    val browseId: String? = null,
    val remotePlaylistId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val coverArtworkUri: String? = null,
    val isMix: Boolean = false,
    val primarySeed: Long = 0xFF5B6CFFL,
    val secondarySeed: Long = 0xFF1EC8A5L,
)
