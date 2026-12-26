package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.StreamDescriptor

data class StreamClientProfile(
    val id: String,
    val priority: Int,
    val requiresAuth: Boolean = false,
)

interface StreamResolver {
    val supportedProfiles: List<StreamClientProfile>

    suspend fun resolve(
        trackId: String,
        quality: AudioQuality = AudioQuality.NORMAL,
    ): StreamDescriptor

    suspend fun refresh(
        expired: StreamDescriptor,
        quality: AudioQuality = AudioQuality.NORMAL,
    ): StreamDescriptor
}
