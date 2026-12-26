package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.SponsorSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

class SponsorBlockClient(
    private val httpClient: OkHttpClient,
) {
    private val cache = ConcurrentHashMap<String, List<SponsorSegment>>()

    suspend fun getSegments(trackId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        val remoteId = StreamTrackIds.toRemoteId(trackId) ?: return@withContext emptyList()
        cache[remoteId]?.let { return@withContext it }

        val result = runCatching {
            val encodedId = URLEncoder.encode(remoteId, StandardCharsets.UTF_8.name())
            val categories = URLEncoder.encode(
                """["music_offtopic","sponsor","intro","outro"]""",
                StandardCharsets.UTF_8.name(),
            )
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$encodedId&categories=$categories"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "PeakRiff/1.0 (https://prabath.top)")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching emptyList()
                val raw = response.body.string()
                val arr = RemoteEndpoints.json.parseToJsonElement(raw).asArrayOrNull().orEmpty()
                arr.mapNotNull { el ->
                    val obj = el.asObjectOrNull() ?: return@mapNotNull null
                    val seg = obj["segment"].asArrayOrNull() ?: return@mapNotNull null
                    if (seg.size < 2) return@mapNotNull null
                    val start = seg[0].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                    val end = seg[1].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
                    val cat = obj["category"].asStringOrNull().orEmpty()
                    if (end <= start) return@mapNotNull null
                    SponsorSegment(
                        startMs = (start * 1000.0).toLong(),
                        endMs = (end * 1000.0).toLong(),
                        category = cat,
                    )
                }.sortedBy { it.startMs }
            }
        }.getOrDefault(emptyList())

        cache[remoteId] = result
        result
    }
}
