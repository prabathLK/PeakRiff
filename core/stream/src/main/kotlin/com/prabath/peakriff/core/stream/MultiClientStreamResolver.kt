package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.AudioQuality
import com.prabath.peakriff.core.model.StreamDescriptor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

class MultiClientStreamResolver(
    private val httpClient: OkHttpClient,
    private val sessionHeaders: SessionHeaderProvider? = null,
) : StreamResolver {

    private val cache = ConcurrentHashMap<String, StreamDescriptor>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<StreamDescriptor>>()
    private val lastWorkingProfileId = AtomicReference<String?>(null)
    private val lastProfileByTrack = ConcurrentHashMap<String, String>()
    private val lastDescriptorByTrack = ConcurrentHashMap<String, StreamDescriptor>()
    private val failedProfilesByTrack = ConcurrentHashMap<String, MutableSet<String>>()
    private val profileCooldownUntilMs = ConcurrentHashMap<String, Long>()

    override val supportedProfiles: List<StreamClientProfile> =
        RemoteEndpoints.playbackProfiles.mapIndexed { index, descriptor ->
            StreamClientProfile(
                id = descriptor.profileId,
                priority = index,
                requiresAuth = false,
            )
        }

    override suspend fun resolve(
        trackId: String,
        quality: AudioQuality,
    ): StreamDescriptor = resolveMatching(
        trackId = trackId,
        quality = quality,
    ) ?: throw IOException("Unable to resolve playable audio stream")

    suspend fun resolveMatching(
        trackId: String,
        quality: AudioQuality,
        preferredItag: Int? = null,
        preferredContentLength: Long? = null,
        forceFresh: Boolean = false,
        requireExactFormat: Boolean = false,
        preferProfileId: String? = null,
    ): StreamDescriptor? = withContext(Dispatchers.IO) {
        val remoteId = StreamTrackIds.toRemoteId(trackId)
            ?: throw IOException("Invalid stream track id")
        val baseCacheKey = "${remoteId}_${quality.name}"
        val now = System.currentTimeMillis()
        if (!forceFresh) {
            cache[baseCacheKey]?.let { cached ->
                val expiry = cached.expiresAtEpochMs
                val matchesFormat = preferredItag == null ||
                    (cached.itag == preferredItag && matchesLength(cached.contentLength, preferredContentLength))
                val matchesProfile = preferProfileId == null || cached.clientProfileId == preferProfileId
                if ((expiry == null || expiry - EXPIRY_MARGIN_MS > now) && matchesFormat && matchesProfile) {
                    lastProfileByTrack[remoteId] = cached.clientProfileId
                    return@withContext cached
                }
                if (expiry != null && expiry - EXPIRY_MARGIN_MS <= now) {
                    cache.remove(baseCacheKey, cached)
                }
            }
        }

        val flightKey = if (forceFresh) {
            null
        } else {
            "${baseCacheKey}_${preferredItag ?: -1}_${preferredContentLength ?: -1}_${preferProfileId.orEmpty()}"
        }
        val created = if (flightKey != null) CompletableDeferred<StreamDescriptor>() else null
        if (flightKey != null && created != null) {
            val existing = inFlight.putIfAbsent(flightKey, created)
            if (existing != null) {
                return@withContext runCatching { existing.await() }.getOrElse { err ->
                    if (requireExactFormat && err is NoMatchingFormatException) null else throw err
                }
            }
        }

        try {
            val failed = failedProfilesByTrack[remoteId]?.toSet().orEmpty()
            val resolved = resolveWithFallback(
                remoteId = remoteId,
                quality = quality,
                excludedProfiles = failed,
                preferredItag = preferredItag,
                preferredContentLength = preferredContentLength,
                requireExactFormat = requireExactFormat,
                preferProfileId = preferProfileId,
            )
            if (resolved == null) {
                created?.completeExceptionally(NoMatchingFormatException())
                return@withContext null
            }
            cache[baseCacheKey] = resolved
            lastProfileByTrack[remoteId] = resolved.clientProfileId
            lastDescriptorByTrack[remoteId] = resolved
            lastWorkingProfileId.set(resolved.clientProfileId)
            created?.complete(resolved)
            resolved
        } catch (t: Throwable) {
            created?.completeExceptionally(t)
            throw t
        } finally {
            if (flightKey != null && created != null) {
                inFlight.remove(flightKey, created)
            }
        }
    }

    override suspend fun refresh(
        expired: StreamDescriptor,
        quality: AudioQuality,
    ): StreamDescriptor = withContext(Dispatchers.IO) {
        val remoteId = StreamTrackIds.toRemoteId(expired.trackId)
            ?: throw IOException("Invalid stream track id")
        reportFailure(remoteId, expired.clientProfileId, httpCode = 403)
        val failed = failedProfilesByTrack[remoteId]?.toSet().orEmpty()
        val resolved = resolveWithFallback(
            remoteId = remoteId,
            quality = quality,
            excludedProfiles = failed,
            preferredItag = expired.itag,
            preferredContentLength = expired.contentLength,
            requireExactFormat = false,
            preferProfileId = null,
        ) ?: throw IOException("Unable to resolve playable audio stream")
        val cacheKey = "${remoteId}_${quality.name}"
        cache[cacheKey] = resolved
        lastProfileByTrack[remoteId] = resolved.clientProfileId
        lastDescriptorByTrack[remoteId] = resolved
        lastWorkingProfileId.set(resolved.clientProfileId)
        resolved
    }

    fun getLastDescriptor(trackId: String): StreamDescriptor? {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return null
        return lastDescriptorByTrack[remoteId]
    }

    suspend fun prefetch(trackId: String, quality: AudioQuality) {
        runCatching { resolve(trackId, quality) }
    }

    fun invalidateForRefresh(trackId: String, profileId: String? = null) {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return
        val target = profileId ?: lastProfileByTrack[remoteId]
        if (!target.isNullOrBlank()) {
            RemoteEndpoints.profileById(target)?.let { profile ->
                VisitorDataCache.invalidate(profile.clientName)
            }
        }
        invalidate(remoteId)
    }

    fun reportFailure(trackId: String, profileId: String? = null, httpCode: Int? = null) {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return
        val target = profileId ?: lastProfileByTrack[remoteId]
        if (!target.isNullOrBlank()) {
            failedProfilesByTrack.computeIfAbsent(remoteId) {
                ConcurrentHashMap.newKeySet()
            }.add(target)
            lastWorkingProfileId.compareAndSet(target, null)
            if (httpCode == 403 || httpCode == 410) {
                profileCooldownUntilMs[target] = System.currentTimeMillis() + PROFILE_COOLDOWN_MS
                RemoteEndpoints.profileById(target)?.let { profile ->
                    VisitorDataCache.invalidate(profile.clientName)
                }
            }
        }
        invalidate(remoteId)
    }

    fun hasUntriedProfiles(trackId: String): Boolean {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return false
        val failed = failedProfilesByTrack[remoteId].orEmpty()
        val isSignedIn = sessionHeaders
            ?.headersForOrigin(RemoteEndpoints.PRIMARY_MUSIC_ORIGIN)
            ?.isNotEmpty() == true
        return RemoteEndpoints.playbackProfiles.any { profile ->
            if (profile.profileId == RemoteEndpoints.mobileAudioProfile.profileId && !isSignedIn) {
                false
            } else {
                profile.profileId !in failed
            }
        }
    }

    fun clearFailures(trackId: String) {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return
        failedProfilesByTrack.remove(remoteId)
    }

    fun invalidate(trackId: String) {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return
        AudioQuality.entries.forEach { cache.remove("${remoteId}_${it.name}") }
    }

    fun clearSessionState() {
        cache.clear()
        failedProfilesByTrack.clear()
        profileCooldownUntilMs.clear()
        lastProfileByTrack.clear()
        lastDescriptorByTrack.clear()
        lastWorkingProfileId.set(null)
        VisitorDataCache.invalidate()
    }

    private fun isProfileInCooldown(profileId: String, nowMs: Long): Boolean {
        val until = profileCooldownUntilMs[profileId] ?: return false
        if (until <= nowMs) {
            profileCooldownUntilMs.remove(profileId, until)
            return false
        }
        return true
    }

    private fun resolveWithFallback(
        remoteId: String,
        quality: AudioQuality,
        excludedProfiles: Set<String>,
        preferredItag: Int? = null,
        preferredContentLength: Long? = null,
        requireExactFormat: Boolean = false,
        preferProfileId: String? = null,
    ): StreamDescriptor? {
        val isSignedIn = sessionHeaders
            ?.headersForOrigin(RemoteEndpoints.PRIMARY_MUSIC_ORIGIN)
            ?.isNotEmpty() == true
        val now = System.currentTimeMillis()

        val eligible = RemoteEndpoints.playbackProfiles.filter { profile ->
            profile.profileId != RemoteEndpoints.mobileAudioProfile.profileId || isSignedIn
        }
        val (cooled, healthy) = eligible.partition { isProfileInCooldown(it.profileId, now) }

        val baseOrder = buildList {
            if (!preferProfileId.isNullOrBlank()) {
                eligible.firstOrNull { it.profileId == preferProfileId }?.let(::add)
            }
            val sticky = lastWorkingProfileId.get()
            if (sticky != null) {
                healthy.firstOrNull { it.profileId == sticky }?.let(::add)
            }
            if (isSignedIn) {
                healthy.firstOrNull { it.profileId == RemoteEndpoints.mobileAudioProfile.profileId }?.let(::add)
            }
            addAll(healthy)
            addAll(cooled.sortedBy { profileCooldownUntilMs[it.profileId] ?: 0L })
        }.distinctBy { it.profileId }

        val untried = baseOrder.filter { it.profileId !in excludedProfiles }
        val candidates = if (untried.isNotEmpty() || requireExactFormat) untried else baseOrder
        if (candidates.isEmpty()) {
            return if (requireExactFormat) null else throw IOException("No playback profiles available")
        }

        var lastError: Throwable? = null
        var sawPlayableWithoutExactMatch = false
        val refreshedVisitorBuckets = HashSet<String>()

        for (profile in candidates) {
            try {
                var outcome = tryProfile(
                    remoteId = remoteId,
                    quality = quality,
                    profile = profile,
                    preferredItag = preferredItag,
                    preferredContentLength = preferredContentLength,
                    requireExactFormat = requireExactFormat,
                )
                if (outcome.descriptor != null) return outcome.descriptor
                if (outcome.hadPlayableAudio) sawPlayableWithoutExactMatch = true
                if (
                    outcome.needsVisitorRefresh &&
                    !profile.supportsAuth &&
                    refreshedVisitorBuckets.add(profile.clientName)
                ) {
                    VisitorDataCache.invalidate(profile.clientName)
                    outcome = tryProfile(
                        remoteId = remoteId,
                        quality = quality,
                        profile = profile,
                        preferredItag = preferredItag,
                        preferredContentLength = preferredContentLength,
                        requireExactFormat = requireExactFormat,
                    )
                    if (outcome.descriptor != null) return outcome.descriptor
                    if (outcome.hadPlayableAudio) sawPlayableWithoutExactMatch = true
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        if (requireExactFormat && (sawPlayableWithoutExactMatch || lastError == null)) {
            return null
        }
        throw IOException("Unable to resolve playable audio stream", lastError)
    }

    private fun tryProfile(
        remoteId: String,
        quality: AudioQuality,
        profile: ClientDescriptor,
        preferredItag: Int?,
        preferredContentLength: Long?,
        requireExactFormat: Boolean,
    ): ProfileOutcome {
        val payload = mapOf(
            "videoId" to JsonPrimitive(remoteId),
            "racyCheckOk" to JsonPrimitive(true),
            "contentCheckOk" to JsonPrimitive(true),
        )
        val root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = profile,
            path = "player",
            payload = payload,
            sessionHeaders = sessionHeaders,
            includeVisitorData = !profile.supportsAuth,
            timeoutSeconds = 8L,
        )
        val playability = root["playabilityStatus"]?.asObjectOrNull()
        val status = playability?.get("status").asStringOrNull()
        if (status != "OK") {
            return ProfileOutcome(
                descriptor = null,
                needsVisitorRefresh = status == "LOGIN_REQUIRED",
            )
        }

        val streamingData = root["streamingData"]?.asObjectOrNull()
            ?: return ProfileOutcome(null, false)
        val adaptive = streamingData["adaptiveFormats"].asArrayOrNull().orEmpty()
        val progressive = streamingData["formats"].asArrayOrNull().orEmpty()
        val expiresInSec = streamingData["expiresInSeconds"].asStringOrNull()?.toLongOrNull()

        val candidates = (adaptive + progressive)
            .mapNotNull { it.asObjectOrNull() }
            .mapNotNull { parseCandidate(it) }
            .filter { it.mimeType.startsWith("audio/") }

        if (candidates.isEmpty()) return ProfileOutcome(null, false)
        val chosen = pickBestFormat(
            candidates = candidates,
            quality = quality,
            preferredItag = preferredItag,
            preferredContentLength = preferredContentLength,
            requireExactFormat = requireExactFormat,
        ) ?: return ProfileOutcome(
            descriptor = null,
            needsVisitorRefresh = false,
            hadPlayableAudio = true,
        )
        val urlExpiryMs = parseExpireFromUrl(chosen.url)
        val fallbackExpiryMs = expiresInSec?.let { System.currentTimeMillis() + it * 1000L }
        val loudnessDb = root["playerConfig"]
            ?.asObjectOrNull()
            ?.get("audioConfig")
            ?.asObjectOrNull()
            ?.get("loudnessDb")
            .asStringOrNull()
            ?.toFloatOrNull()
        val parsedCodecs = CODECS_REGEX.find(chosen.mimeType)?.groupValues?.getOrNull(1).orEmpty()

        return ProfileOutcome(
            descriptor = StreamDescriptor(
                trackId = StreamTrackIds.toTrackId(remoteId),
                url = chosen.url,
                mimeType = chosen.mimeType.substringBefore(';'),
                bitrateKbps = (chosen.bitrateBps / 1000).coerceAtLeast(32),
                expiresAtEpochMs = urlExpiryMs ?: fallbackExpiryMs,
                clientProfileId = profile.profileId,
                userAgent = profile.userAgent,
                contentLength = chosen.contentLength ?: RangeUrlHelper.extractContentLength(chosen.url),
                itag = chosen.itag,
                codecs = parsedCodecs,
                sampleRateHz = chosen.sampleRateHz,
                channels = chosen.channels,
                loudnessDb = loudnessDb,
                durationMs = chosen.durationMs,
                profileLabel = friendlyProfileLabel(profile.profileId),
            ),
            needsVisitorRefresh = false,
            hadPlayableAudio = true,
        )
    }

    private fun friendlyProfileLabel(profileId: String): String = when (profileId) {
        RemoteEndpoints.spatialProfile.profileId -> "Spatial Direct"
        RemoteEndpoints.vrStableProfile.profileId -> "VR Direct"
        RemoteEndpoints.vrNextProfile.profileId -> "VR Stream"
        RemoteEndpoints.mobileAudioProfile.profileId -> "Account Audio"
        RemoteEndpoints.mobileStandardProfile.profileId -> "Mobile Direct"
        else -> "Web Stream"
    }

    private fun parseCandidate(obj: JsonObject): FormatCandidate? {
        val url = obj["url"].asStringOrNull()?.takeIf { it.startsWith("https://") } ?: return null
        val mime = obj["mimeType"].asStringOrNull().orEmpty()
        val bitrate = obj["averageBitrate"].asStringOrNull()?.toIntOrNull()
            ?: obj["bitrate"].asStringOrNull()?.toIntOrNull()
            ?: 0
        val contentLength = obj["contentLength"].asStringOrNull()?.toLongOrNull()
            ?: RangeUrlHelper.extractContentLength(url)
        val itag = obj["itag"].asStringOrNull()?.toIntOrNull()
        val sampleRateHz = obj["audioSampleRate"].asStringOrNull()?.toIntOrNull()
        val channels = obj["audioChannels"].asStringOrNull()?.toIntOrNull()
        val durationMs = obj["approxDurationMs"].asStringOrNull()?.toLongOrNull()
        return FormatCandidate(
            url = url,
            mimeType = mime,
            bitrateBps = bitrate,
            contentLength = contentLength,
            itag = itag,
            sampleRateHz = sampleRateHz,
            channels = channels,
            durationMs = durationMs,
        )
    }

    private fun pickBestFormat(
        candidates: List<FormatCandidate>,
        quality: AudioQuality,
        preferredItag: Int? = null,
        preferredContentLength: Long? = null,
        requireExactFormat: Boolean = false,
    ): FormatCandidate? {
        if (preferredItag != null) {
            val exact = candidates.firstOrNull { candidate ->
                candidate.itag == preferredItag &&
                    matchesLength(candidate.contentLength, preferredContentLength)
            }
            if (exact != null) return exact
            if (requireExactFormat) return null
        }
        val targetMaxBps = when (quality) {
            AudioQuality.DATA_SAVER -> 80_000
            AudioQuality.NORMAL -> 165_000
            AudioQuality.HIGH -> Int.MAX_VALUE
        }
        val withinCap = candidates.filter { it.bitrateBps in 1..targetMaxBps }
        val pool = withinCap.ifEmpty { candidates }
        return if (quality == AudioQuality.DATA_SAVER && withinCap.isEmpty()) {
            pool.minByOrNull { it.bitrateBps }
        } else {
            pool.maxByOrNull { candidate ->
                val codecBonus = when {
                    candidate.mimeType.contains("opus", ignoreCase = true) -> 20_000
                    candidate.mimeType.contains("mp4a", ignoreCase = true) -> 10_000
                    else -> 0
                }
                candidate.bitrateBps + codecBonus
            }
        }
    }

    private fun matchesLength(actual: Long?, expected: Long?): Boolean {
        if (expected == null || expected <= 0L) return true
        return actual == expected
    }

    private fun parseExpireFromUrl(url: String): Long? {
        val match = EXPIRE_REGEX.find(url) ?: return null
        val sec = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return null
        return sec * 1000L
    }

    private class NoMatchingFormatException : IOException("No matching audio format available")

    private data class ProfileOutcome(
        val descriptor: StreamDescriptor?,
        val needsVisitorRefresh: Boolean,
        val hadPlayableAudio: Boolean = false,
    )

    private data class FormatCandidate(
        val url: String,
        val mimeType: String,
        val bitrateBps: Int,
        val contentLength: Long?,
        val itag: Int?,
        val sampleRateHz: Int?,
        val channels: Int?,
        val durationMs: Long?,
    )

    private companion object {
        const val EXPIRY_MARGIN_MS = 120_000L
        const val PROFILE_COOLDOWN_MS = 10 * 60_000L
        val EXPIRE_REGEX = Regex("[?&]expire=(\\d+)")
        val CODECS_REGEX = Regex("codecs=\"([^\"]+)\"")
    }
}
