package com.prabath.peakriff.core.stream

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal data class ClientDescriptor(
    val profileId: String,
    val clientName: String,
    val clientVersion: String,
    val clientNameHeader: String,
    val userAgent: String,
    val host: String = RemoteEndpoints.PRIMARY_MUSIC_HOST,
    val origin: String = RemoteEndpoints.PRIMARY_MUSIC_ORIGIN,
    val stringClientFields: Map<String, String> = emptyMap(),
    val intClientFields: Map<String, Int> = emptyMap(),
    val supportsAuth: Boolean = false,
    val sendOriginHeaders: Boolean = false,
)

internal object VisitorDataCache {
    private const val TTL_MS = 25 * 60_000L
    private const val NEGATIVE_TTL_MS = 5 * 60_000L

    private data class Entry(
        val value: String?,
        val fetchedAtMs: Long,
    )

    private val entries = ConcurrentHashMap<String, Entry>()
    private val locks = ConcurrentHashMap<String, Any>()

    fun getOrFetch(client: OkHttpClient, profile: ClientDescriptor): String? {
        val bucket = profile.clientName
        val now = System.currentTimeMillis()
        entries[bucket]?.let { existing ->
            val ttl = if (existing.value != null) TTL_MS else NEGATIVE_TTL_MS
            if (now - existing.fetchedAtMs < ttl) {
                return existing.value
            }
        }
        val lock = locks.computeIfAbsent(bucket) { Any() }
        synchronized(lock) {
            val nowLocked = System.currentTimeMillis()
            entries[bucket]?.let { recheck ->
                val ttl = if (recheck.value != null) TTL_MS else NEGATIVE_TTL_MS
                if (nowLocked - recheck.fetchedAtMs < ttl) {
                    return recheck.value
                }
            }
            val fresh = fetchFresh(client, profile)?.takeIf { it.isNotBlank() }
            entries[bucket] = Entry(value = fresh, fetchedAtMs = System.currentTimeMillis())
            return fresh
        }
    }

    fun updateIfPresent(profile: ClientDescriptor, root: JsonObject) {
        val vd = root["responseContext"]
            ?.asObjectOrNull()
            ?.get("visitorData")
            .asStringOrNull()
            ?.takeIf { it.length >= 12 }
        if (vd != null) {
            entries[profile.clientName] = Entry(value = vd, fetchedAtMs = System.currentTimeMillis())
        }
    }

    fun invalidate(clientName: String? = null) {
        if (clientName.isNullOrBlank()) {
            entries.clear()
        } else {
            entries.remove(clientName)
        }
    }

    private fun fetchFresh(client: OkHttpClient, profile: ClientDescriptor): String? = runCatching {
        val body = buildJsonObject {
            put(
                "context",
                buildJsonObject {
                    put(
                        "client",
                        buildJsonObject {
                            put("clientName", profile.clientName)
                            put("clientVersion", profile.clientVersion)
                            put("hl", "en")
                            put("gl", "US")
                            profile.stringClientFields.forEach { (k, v) -> put(k, v) }
                            profile.intClientFields.forEach { (k, v) -> put(k, v) }
                        },
                    )
                },
            )
        }
        val req = Request.Builder()
            .url("https://${profile.host}/youtubei/v1/visitor_id?prettyPrint=false")
            .header("User-Agent", profile.userAgent)
            .header("X-YouTube-Client-Name", profile.clientNameHeader)
            .header("X-YouTube-Client-Version", profile.clientVersion)
            .post(body.toString().toRequestBody(RemoteEndpoints.jsonMediaType))
            .build()
        val fastClient = client.newBuilder()
            .callTimeout(5, TimeUnit.SECONDS)
            .build()
        fastClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val root = RemoteEndpoints.json.parseToJsonElement(resp.body.string()).jsonObject
            root["responseContext"]?.asObjectOrNull()?.get("visitorData").asStringOrNull()
        }
    }.getOrNull()
}

internal object RemoteEndpoints {
    const val PRIMARY_MUSIC_HOST = "music.youtube.com"
    const val PRIMARY_MUSIC_ORIGIN = "https://music.youtube.com"
    const val API_HOST = "youtubei.googleapis.com"
    const val API_ORIGIN = "https://www.youtube.com"

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val browseProfile = ClientDescriptor(
        profileId = "web_catalog",
        clientName = "WEB_REMIX",
        clientVersion = "1.20261101.01.00",
        clientNameHeader = "67",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:132.0) Gecko/20100101 Firefox/132.0",
        supportsAuth = true,
        sendOriginHeaders = true,
    )

    val spatialProfile = ClientDescriptor(
        profileId = "profile_spatial",
        clientName = "VISIONOS",
        clientVersion = "1.02",
        clientNameHeader = "101",
        userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
        host = API_HOST,
        origin = API_ORIGIN,
        stringClientFields = mapOf(
            "deviceMake" to "Apple",
            "deviceModel" to "RealityDevice17,1",
            "osName" to "visionOS",
            "osVersion" to "26.5.23O471",
        ),
        supportsAuth = false,
        sendOriginHeaders = false,
    )

    val vrNextProfile = ClientDescriptor(
        profileId = "profile_vr_next",
        clientName = "ANDROID_VR",
        clientVersion = "1.71.26",
        clientNameHeader = "28",
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.71.26 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        host = API_HOST,
        origin = API_ORIGIN,
        stringClientFields = mapOf(
            "deviceMake" to "Oculus",
            "deviceModel" to "Quest 3",
            "osName" to "Android",
            "osVersion" to "12L",
        ),
        intClientFields = mapOf(
            "androidSdkVersion" to 32,
        ),
        supportsAuth = false,
        sendOriginHeaders = false,
    )

    val vrStableProfile = ClientDescriptor(
        profileId = "profile_vr_stable",
        clientName = "ANDROID_VR",
        clientVersion = "1.65.10",
        clientNameHeader = "28",
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        host = API_HOST,
        origin = API_ORIGIN,
        stringClientFields = mapOf(
            "deviceMake" to "Oculus",
            "deviceModel" to "Quest 3",
            "osName" to "Android",
            "osVersion" to "12L",
        ),
        intClientFields = mapOf(
            "androidSdkVersion" to 32,
        ),
        supportsAuth = false,
        sendOriginHeaders = false,
    )

    val mobileAudioProfile = ClientDescriptor(
        profileId = "profile_mobile_audio",
        clientName = "ANDROID_MUSIC",
        clientVersion = "8.06.51",
        clientNameHeader = "21",
        userAgent = "com.google.android.apps.youtube.music/8.06.51 (Linux; U; Android 15; en_US) gzip",
        host = PRIMARY_MUSIC_HOST,
        origin = PRIMARY_MUSIC_ORIGIN,
        stringClientFields = mapOf(
            "osName" to "Android",
            "osVersion" to "15",
        ),
        intClientFields = mapOf(
            "androidSdkVersion" to 35,
        ),
        supportsAuth = true,
        sendOriginHeaders = false,
    )

    val mobileStandardProfile = ClientDescriptor(
        profileId = "profile_mobile_std",
        clientName = "ANDROID",
        clientVersion = "20.10.38",
        clientNameHeader = "3",
        userAgent = "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
        host = API_HOST,
        origin = API_ORIGIN,
        stringClientFields = mapOf(
            "osName" to "Android",
            "osVersion" to "14",
        ),
        intClientFields = mapOf(
            "androidSdkVersion" to 34,
        ),
        supportsAuth = false,
        sendOriginHeaders = false,
    )

    val playbackProfiles: List<ClientDescriptor> = listOf(
        spatialProfile,
        vrNextProfile,
        vrStableProfile,
        mobileStandardProfile,
        mobileAudioProfile,
        browseProfile,
    )

    fun profileById(profileId: String): ClientDescriptor? =
        playbackProfiles.firstOrNull { it.profileId == profileId }

    fun postJson(
        client: OkHttpClient,
        profile: ClientDescriptor,
        path: String,
        payload: Map<String, JsonElement>,
        sessionHeaders: SessionHeaderProvider? = null,
        language: String = "en",
        region: String = "US",
        includeVisitorData: Boolean = false,
        timeoutSeconds: Long = 10L,
        continuation: String? = null,
    ): JsonObject {
        val authHeaders = if (profile.supportsAuth && sessionHeaders != null) {
            sessionHeaders.headersForOrigin(profile.origin).filterValues { it.isNotBlank() }
        } else {
            emptyMap()
        }
        val visitorData = if (includeVisitorData && authHeaders.isEmpty()) {
            VisitorDataCache.getOrFetch(client, profile)
        } else {
            null
        }

        val bodyObject = buildJsonObject {
            put(
                "context",
                buildJsonObject {
                    put(
                        "client",
                        buildJsonObject {
                            put("clientName", profile.clientName)
                            put("clientVersion", profile.clientVersion)
                            put("hl", language)
                            put("gl", region)
                            if (!visitorData.isNullOrBlank()) {
                                put("visitorData", visitorData)
                            }
                            profile.stringClientFields.forEach { (k, v) -> put(k, v) }
                            profile.intClientFields.forEach { (k, v) -> put(k, v) }
                        },
                    )
                },
            )
            payload.forEach { (k, v) -> put(k, v) }
        }

        val contSuffix = if (!continuation.isNullOrBlank()) {
            val encoded = URLEncoder.encode(continuation, StandardCharsets.UTF_8.name())
            "&ctoken=$encoded&continuation=$encoded&type=next"
        } else {
            ""
        }
        val url = "https://${profile.host}/youtubei/v1/$path?prettyPrint=false$contSuffix"
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", profile.userAgent)
            .header("X-YouTube-Client-Name", profile.clientNameHeader)
            .header("X-YouTube-Client-Version", profile.clientVersion)
            .header("Accept-Language", "$language-$region,$language;q=0.9")
            .post(bodyObject.toString().toRequestBody(jsonMediaType))

        if (profile.sendOriginHeaders || authHeaders.isNotEmpty()) {
            requestBuilder
                .header("Origin", profile.origin)
                .header("Referer", "${profile.origin}/")
        }
        if (!visitorData.isNullOrBlank()) {
            requestBuilder.header("X-Goog-Visitor-Id", visitorData)
        }
        authHeaders.forEach { (name, value) ->
            requestBuilder.header(name, value)
        }

        val apiClient = client.newBuilder()
            .callTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()

        apiClient.newCall(requestBuilder.build()).execute().use { response ->
            val raw = response.body.string()
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} for $path (${profile.profileId})")
            }
            val parsed = json.parseToJsonElement(raw).jsonObject
            if (authHeaders.isEmpty() && includeVisitorData) {
                VisitorDataCache.updateIfPresent(profile, parsed)
            }
            return parsed
        }
    }
}

internal fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject
internal fun JsonElement?.asArrayOrNull(): JsonArray? = this as? JsonArray
internal fun JsonElement?.asStringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

internal fun JsonElement?.extractRunsText(): String {
    val obj = asObjectOrNull() ?: return asStringOrNull().orEmpty()
    obj["simpleText"].asStringOrNull()?.let { return it }
    val runs = obj["runs"].asArrayOrNull() ?: return ""
    return buildString {
        for (item in runs) {
            append(item.asObjectOrNull()?.get("text").asStringOrNull().orEmpty())
        }
    }
}

internal fun collectObjectsByKey(root: JsonElement, key: String, out: MutableList<JsonObject>) {
    when (root) {
        is JsonObject -> {
            root[key]?.asObjectOrNull()?.let { out.add(it) }
            for ((k, v) in root) {
                if (k != key) collectObjectsByKey(v, key, out)
            }
        }
        is JsonArray -> {
            for (item in root) collectObjectsByKey(item, key, out)
        }
        else -> Unit
    }
}

internal fun parseDurationTextToMs(text: String): Long? {
    val parts = text.trim().split(":")
    if (parts.size !in 2..3) return null
    val nums = parts.map { it.toLongOrNull() ?: return null }
    val seconds = if (nums.size == 2) nums[0] * 60 + nums[1] else nums[0] * 3600 + nums[1] * 60 + nums[2]
    return if (seconds > 0L) seconds * 1000L else null
}

internal fun upscaleThumbnailUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = if (url.startsWith("//")) "https:$url" else url
    return trimmed
        .replace(Regex("=w\\d+-h\\d+[^\\s\"']*"), "=w360-h360-l85-rj")
        .replace(Regex("=s\\d+[^\\s\"']*"), "=s360-c")
}

internal fun upscaleAvatarUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = if (url.startsWith("//")) "https:$url" else url
    return trimmed
        .replace(Regex("=w\\d+-h\\d+[^\\s\"']*"), "=w192-h192-c-l90")
        .replace(Regex("=s\\d+[^\\s\"']*"), "=s192-c")
}
