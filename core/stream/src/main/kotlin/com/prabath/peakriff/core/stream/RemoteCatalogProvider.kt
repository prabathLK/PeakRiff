package com.prabath.peakriff.core.stream

import com.prabath.peakriff.core.model.AccountProfile
import com.prabath.peakriff.core.model.CatalogChip
import com.prabath.peakriff.core.model.CatalogCollection
import com.prabath.peakriff.core.model.CatalogCollectionKind
import com.prabath.peakriff.core.model.CatalogSection
import com.prabath.peakriff.core.model.CatalogSectionLayout
import com.prabath.peakriff.core.model.HomeCatalogFeed
import com.prabath.peakriff.core.model.RemotePlaylistSummary
import com.prabath.peakriff.core.model.SearchScope
import com.prabath.peakriff.core.model.Track
import com.prabath.peakriff.core.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.OkHttpClient
import java.util.Locale
import kotlin.math.abs

class RemoteCatalogProvider(
    private val httpClient: OkHttpClient,
    private val sessionHeaders: SessionHeaderProvider? = null,
) : CatalogProvider {

    private val region: String
        get() = Locale.getDefault().country.takeIf { it.length == 2 } ?: "US"

    private val language: String
        get() = Locale.getDefault().language.takeIf { it == "en" } ?: "en"

    override suspend fun loadHomeSections(): List<CatalogSection> =
        loadHomeFeed(params = null, maxPages = 2).sections

    override suspend fun loadHomeFeed(params: String?, maxPages: Int): HomeCatalogFeed = withContext(Dispatchers.IO) {
        val payload = buildMap<String, JsonElement> {
            put("browseId", JsonPrimitive("FEmusic_home"))
            if (!params.isNullOrBlank()) {
                put("params", JsonPrimitive(params))
            }
        }
        var root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "browse",
            payload = payload,
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            includeVisitorData = true,
            timeoutSeconds = 12L,
        )

        val chips = parseHomeChips(root)
        val sections = mutableListOf<CatalogSection>()
        val seenTitles = HashSet<String>()
        val visitedTokens = HashSet<String>()
        val pageLimit = maxPages.coerceIn(1, 4)
        var page = 0

        while (page < pageLimit && sections.size < 14) {
            val shelves = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "musicCarouselShelfRenderer", shelves)
            collectObjectsByKey(root, "musicShelfRenderer", shelves)

            for (shelf in shelves) {
                val parsed = parseHomeShelf(shelf, sections.size) ?: continue
                val key = "${parsed.strapline.lowercase()}|${parsed.title.lowercase()}"
                if (seenTitles.add(key)) {
                    sections.add(parsed)
                    if (sections.size >= 14) break
                }
            }
            page++
            if (page >= pageLimit || sections.size >= 14) break
            val token = findNextContinuation(root) ?: break
            if (!visitedTokens.add(token)) break
            root = runCatching {
                RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = RemoteEndpoints.browseProfile,
                    path = "browse",
                    payload = emptyMap(),
                    sessionHeaders = sessionHeaders,
                    language = language,
                    region = region,
                    includeVisitorData = true,
                    timeoutSeconds = 10L,
                    continuation = token,
                )
            }.getOrNull() ?: break
        }

        HomeCatalogFeed(chips = chips, sections = sections)
    }

    private fun parseHomeChips(root: JsonObject): List<CatalogChip> {
        val chipNodes = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "chipCloudChipRenderer", chipNodes)
        val seen = HashSet<String>()
        val out = mutableListOf<CatalogChip>()
        for (chip in chipNodes) {
            val title = chip["text"].extractRunsText().trim()
            if (title.isBlank()) continue
            val lower = title.lowercase()
            if (lower == "podcasts" || lower == "episodes") continue
            val browse = chip["navigationEndpoint"]
                ?.asObjectOrNull()
                ?.get("browseEndpoint")
                ?.asObjectOrNull()
                ?: continue
            val chipParams = browse["params"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: continue
            if (seen.add(lower)) {
                out.add(
                    CatalogChip(
                        id = "srv_${lower.replace(Regex("[^a-z0-9]+"), "_")}",
                        title = title,
                        params = chipParams,
                        queryFallback = "$title music",
                    ),
                )
                if (out.size >= 10) break
            }
        }
        return out
    }

    private fun parseHomeShelf(shelf: JsonObject, index: Int): CatalogSection? {
        val header = shelf["header"]
            ?.asObjectOrNull()
            ?.get("musicCarouselShelfBasicHeaderRenderer")
            ?.asObjectOrNull()
        val title = header?.get("title").extractRunsText()
            .ifBlank { shelf["title"].extractRunsText() }
            .trim()
        if (title.isBlank()) return null
        val lowerTitle = title.lowercase()
        if (
            lowerTitle.contains("podcast") ||
            lowerTitle.contains("episode") ||
            lowerTitle.contains("merch") ||
            lowerTitle.contains("concert") ||
            lowerTitle.contains("music video")
        ) {
            return null
        }

        val strapline = header?.get("strapline").extractRunsText().trim()
        val straplineAvatar = extractBestThumbnail(header?.get("thumbnail"))
        val subtitle = header?.get("moreContentButton")
            ?.asObjectOrNull()
            ?.let { "" }
            .orEmpty()

        val contents = shelf["contents"].asArrayOrNull().orEmpty()
        val listTracks = mutableListOf<Track>()
        val cardTracks = mutableListOf<Track>()
        val cardCollections = mutableListOf<CatalogCollection>()

        for (entry in contents) {
            val obj = entry.asObjectOrNull() ?: continue
            obj["musicResponsiveListItemRenderer"]?.asObjectOrNull()?.let { item ->
                parseListItem(item)?.let(listTracks::add)
            }
            obj["musicTwoRowItemRenderer"]?.asObjectOrNull()?.let { card ->
                val col = parseTwoRowCollection(card)
                if (col != null) {
                    cardCollections.add(col)
                } else {
                    parseTwoRowItem(card)?.let(cardTracks::add)
                }
            }
        }

        val uniqueListTracks = listTracks.distinctBy { it.id }.take(16)
        val uniqueCardTracks = cardTracks.distinctBy { it.id }.take(16)
        val uniqueCollections = cardCollections.distinctBy { it.id }.take(14)

        val safeId = "shelf_${index}_${lowerTitle.replace(Regex("[^a-z0-9]+"), "_").take(24)}"
        return when {
            uniqueListTracks.isNotEmpty() && uniqueCollections.isEmpty() -> CatalogSection(
                id = safeId,
                title = title,
                subtitle = subtitle,
                strapline = strapline,
                straplineAvatarUri = straplineAvatar,
                layout = CatalogSectionLayout.TRACK_PAGES,
                tracks = uniqueListTracks,
            )

            uniqueCollections.isNotEmpty() -> {
                val layout = when {
                    lowerTitle.contains("daily discover") || lowerTitle.contains("discover mix") ->
                        CatalogSectionLayout.DAILY_MIX
                    strapline.equals("SIMILAR TO", ignoreCase = true) ->
                        CatalogSectionLayout.CAROUSEL
                    else -> CatalogSectionLayout.CAROUSEL
                }
                CatalogSection(
                    id = safeId,
                    title = title,
                    subtitle = subtitle,
                    strapline = strapline,
                    straplineAvatarUri = straplineAvatar,
                    layout = layout,
                    collections = uniqueCollections,
                    featuredCollection = if (layout == CatalogSectionLayout.DAILY_MIX) uniqueCollections.first() else null,
                )
            }

            uniqueCardTracks.isNotEmpty() -> CatalogSection(
                id = safeId,
                title = title,
                subtitle = subtitle,
                strapline = strapline,
                straplineAvatarUri = straplineAvatar,
                layout = CatalogSectionLayout.CAROUSEL,
                tracks = uniqueCardTracks,
            )

            else -> null
        }
    }

    override suspend fun search(query: String, scope: SearchScope): List<Track> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val payload = buildMap<String, JsonElement> {
            put("query", JsonPrimitive(clean))
            when (scope) {
                SearchScope.TRACKS -> put("params", JsonPrimitive(SEARCH_PARAM_SONGS))
                SearchScope.ALL,
                SearchScope.ARTISTS,
                SearchScope.ALBUMS,
                SearchScope.PLAYLISTS,
                -> Unit
            }
        }
        val root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "search",
            payload = payload,
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            timeoutSeconds = 10L,
        )
        val parsed = parseTracksFromNode(root).distinctBy { it.id }
        if (parsed.size >= 5 || scope == SearchScope.TRACKS) {
            parsed.take(30)
        } else {
            val fallback = runCatching {
                val songRoot = RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = RemoteEndpoints.browseProfile,
                    path = "search",
                    payload = mapOf(
                        "query" to JsonPrimitive(clean),
                        "params" to JsonPrimitive(SEARCH_PARAM_SONGS),
                    ),
                    sessionHeaders = sessionHeaders,
                    language = language,
                    region = region,
                    timeoutSeconds = 8L,
                )
                parseTracksFromNode(songRoot)
            }.getOrDefault(emptyList())
            (parsed + fallback).distinctBy { it.id }.take(30)
        }
    }

    override suspend fun searchCollections(query: String, scope: SearchScope): List<CatalogCollection> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isEmpty()) return@withContext emptyList()
            val param = when (scope) {
                SearchScope.ALBUMS -> SEARCH_PARAM_ALBUMS
                else -> SEARCH_PARAM_PLAYLISTS
            }
            val root = RemoteEndpoints.postJson(
                client = httpClient,
                profile = RemoteEndpoints.browseProfile,
                path = "search",
                payload = mapOf(
                    "query" to JsonPrimitive(clean),
                    "params" to JsonPrimitive(param),
                ),
                sessionHeaders = sessionHeaders,
                language = language,
                region = region,
                timeoutSeconds = 10L,
            )
            val out = LinkedHashMap<String, CatalogCollection>()
            val listItems = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "musicResponsiveListItemRenderer", listItems)
            for (item in listItems) {
                parseListCollection(item)?.let { out.putIfAbsent(it.id, it) }
            }
            val cards = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "musicTwoRowItemRenderer", cards)
            for (card in cards) {
                parseTwoRowCollection(card)?.let { out.putIfAbsent(it.id, it) }
            }
            out.values.take(18)
        }

    override suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        val root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "music/get_search_suggestions",
            payload = mapOf("input" to JsonPrimitive(clean)),
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            timeoutSeconds = 6L,
        )
        val renderers = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "searchSuggestionRenderer", renderers)
        renderers.mapNotNull { it["suggestion"].extractRunsText().trim().takeIf(String::isNotEmpty) }
            .distinct()
            .take(6)
    }

    override suspend fun fetchAccountProfile(): AccountProfile? = withContext(Dispatchers.IO) {
        if (!hasSignedInSession()) return@withContext null
        runCatching {
            val root = RemoteEndpoints.postJson(
                client = httpClient,
                profile = RemoteEndpoints.browseProfile,
                path = "account/account_menu",
                payload = emptyMap(),
                sessionHeaders = sessionHeaders,
                language = language,
                region = region,
                timeoutSeconds = 8L,
            )
            val headersList = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "activeAccountHeaderRenderer", headersList)
            val renderer = headersList.firstOrNull() ?: return@runCatching null
            val displayName = renderer["accountName"].extractRunsText().trim()
            if (displayName.isEmpty()) return@runCatching null
            val handle = renderer["channelHandle"].extractRunsText().trim()
                .ifBlank { renderer["email"].extractRunsText().trim() }
            val thumbs = renderer["accountPhoto"]
                ?.asObjectOrNull()
                ?.get("thumbnails")
                .asArrayOrNull()
                .orEmpty()
                .mapNotNull { it.asObjectOrNull() }
            val avatarRaw = thumbs
                .maxByOrNull { it["width"].asStringOrNull()?.toIntOrNull() ?: 0 }
                ?.get("url")
                .asStringOrNull()
            AccountProfile(
                displayName = displayName,
                handle = handle,
                avatarUrl = upscaleAvatarUrl(avatarRaw),
            )
        }.getOrNull()
    }

    override suspend fun fetchLikedTracks(limit: Int): List<Track> = withContext(Dispatchers.IO) {
        if (!hasSignedInSession()) return@withContext emptyList()
        browseTracksWithContinuations(browseId = "FEmusic_liked_videos", limit = limit, maxPages = 3)
            .map { it.copy(isFavorite = true) }
    }

    override suspend fun fetchListeningHistory(limit: Int): List<Track> = withContext(Dispatchers.IO) {
        if (!hasSignedInSession()) return@withContext emptyList()
        browseTracksWithContinuations(browseId = "FEmusic_history", limit = limit, maxPages = 1)
    }

    override suspend fun fetchPlaylistTracks(browseId: String, limit: Int): List<Track> =
        fetchCollectionTracks(browseId = browseId, playlistId = null, limit = limit)

    override suspend fun fetchCollectionTracks(
        browseId: String?,
        playlistId: String?,
        limit: Int,
    ): List<Track> = withContext(Dispatchers.IO) {
        val cleanBrowse = browseId?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("local_mix:") }
        val cleanPlaylist = playlistId?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanBrowse != null && !cleanBrowse.startsWith("RD")) {
            val normalized = when {
                cleanBrowse.startsWith("VL") ||
                    cleanBrowse.startsWith("FE") ||
                    cleanBrowse.startsWith("MP") -> cleanBrowse
                else -> "VL$cleanBrowse"
            }
            val browsed = runCatching {
                browseTracksWithContinuations(
                    browseId = normalized,
                    limit = limit,
                    maxPages = 3,
                    inheritHeaderArtwork = true,
                )
            }.getOrDefault(emptyList())
            if (browsed.isNotEmpty()) return@withContext browsed
        }

        val fallbackPlaylistId = cleanPlaylist
            ?: cleanBrowse?.removePrefix("VL")?.takeIf {
                it.startsWith("RD") || it.startsWith("PL") || it.startsWith("OLAK")
            }
        if (fallbackPlaylistId != null) {
            return@withContext runCatching {
                fetchNextPanelTracks(
                    videoId = null,
                    playlistId = fallbackPlaylistId,
                    limit = limit,
                    maxPages = 2,
                )
            }.getOrDefault(emptyList())
        }
        emptyList()
    }

    override suspend fun fetchRelatedTracks(seedTrack: Track, limit: Int): List<Track> = withContext(Dispatchers.IO) {
        val remoteId = StreamTrackIds.toRemoteId(seedTrack.id)
        if (remoteId != null) {
            val radio = runCatching {
                fetchNextPanelTracks(
                    videoId = remoteId,
                    playlistId = "RDAMVM$remoteId",
                    limit = limit + 3,
                    maxPages = 1,
                )
            }.getOrDefault(emptyList())
                .filter { it.id != seedTrack.id && StreamTrackIds.toRemoteId(it.id) != remoteId }
            if (radio.isNotEmpty()) {
                return@withContext radio.take(limit)
            }
        }

        val cleanArtist = seedTrack.artist
            .trim()
            .takeIf { it.isNotEmpty() && !it.equals("Unknown Artist", ignoreCase = true) }
        val cleanTitle = seedTrack.title
            .replace(BRACKET_NOISE_REGEX, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val query = when {
            cleanArtist != null && cleanTitle.isNotBlank() -> "$cleanArtist $cleanTitle"
            cleanArtist != null -> cleanArtist
            cleanTitle.isNotBlank() -> cleanTitle
            else -> return@withContext emptyList()
        }
        val seedKey = "${seedTrack.title.lowercase().trim()}|${seedTrack.artist.lowercase().trim()}"
        runCatching { search(query, SearchScope.TRACKS) }
            .getOrDefault(emptyList())
            .filter {
                it.id != seedTrack.id &&
                    "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" != seedKey
            }
            .take(limit)
    }

    override suspend fun fetchUserPlaylists(limit: Int): List<RemotePlaylistSummary> = withContext(Dispatchers.IO) {
        if (!hasSignedInSession()) return@withContext emptyList()
        var root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "browse",
            payload = mapOf("browseId" to JsonPrimitive("FEmusic_liked_playlists")),
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            timeoutSeconds = 12L,
        )
        val out = LinkedHashMap<String, RemotePlaylistSummary>()
        val visitedTokens = HashSet<String>()
        var page = 0
        while (page < 2 && out.size < limit) {
            val cards = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "musicTwoRowItemRenderer", cards)
            for (card in cards) {
                val browseId = card["navigationEndpoint"]
                    ?.asObjectOrNull()
                    ?.get("browseEndpoint")
                    ?.asObjectOrNull()
                    ?.get("browseId")
                    .asStringOrNull()
                    ?.trim()
                    ?: continue
                if (!isSyncablePlaylistBrowseId(browseId)) continue
                val title = card["title"].extractRunsText().trim()
                if (title.isBlank()) continue
                val subtitle = card["subtitle"].extractRunsText()
                val count = PLAYLIST_COUNT_REGEX.find(subtitle)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.replace(",", "")
                    ?.toIntOrNull()
                    ?: 0
                val cover = extractBestThumbnail(card["thumbnailRenderer"])
                out.putIfAbsent(
                    browseId,
                    RemotePlaylistSummary(
                        browseId = browseId,
                        title = title,
                        trackCount = count,
                        coverArtworkUri = cover,
                    ),
                )
                if (out.size >= limit) break
            }
            page++
            if (page >= 2 || out.size >= limit) break
            val token = findNextContinuation(root) ?: break
            if (!visitedTokens.add(token)) break
            root = runCatching {
                RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = RemoteEndpoints.browseProfile,
                    path = "browse",
                    payload = emptyMap(),
                    sessionHeaders = sessionHeaders,
                    language = language,
                    region = region,
                    timeoutSeconds = 10L,
                    continuation = token,
                )
            }.getOrNull() ?: break
        }
        out.values.toList()
    }

    override suspend fun setTrackLiked(remoteId: String, liked: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!hasSignedInSession()) return@withContext false
        val cleanId = StreamTrackIds.toRemoteId(remoteId) ?: return@withContext false
        runCatching {
            RemoteEndpoints.postJson(
                client = httpClient,
                profile = RemoteEndpoints.browseProfile,
                path = if (liked) "like/like" else "like/removelike",
                payload = mapOf(
                    "target" to buildJsonObject {
                        put("videoId", JsonPrimitive(cleanId))
                    },
                ),
                sessionHeaders = sessionHeaders,
                language = language,
                region = region,
                timeoutSeconds = 8L,
            )
            true
        }.getOrDefault(false)
    }

    private fun hasSignedInSession(): Boolean =
        !sessionHeaders?.headersForOrigin(RemoteEndpoints.PRIMARY_MUSIC_ORIGIN).isNullOrEmpty()

    private fun browseTracksWithContinuations(
        browseId: String,
        limit: Int,
        maxPages: Int,
        inheritHeaderArtwork: Boolean = false,
    ): List<Track> {
        val collected = LinkedHashMap<String, Track>()
        val visitedTokens = HashSet<String>()
        var root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "browse",
            payload = mapOf("browseId" to JsonPrimitive(browseId)),
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            includeVisitorData = true,
            timeoutSeconds = 12L,
        )
        val headerArtwork = if (inheritHeaderArtwork) {
            extractHeaderArtwork(root)
        } else {
            null
        }
        var page = 0
        while (page < maxPages && collected.size < limit) {
            for (rawTrack in parseTracksFromNode(root)) {
                val track = if (rawTrack.artworkUri.isNullOrBlank() && headerArtwork != null) {
                    rawTrack.copy(artworkUri = headerArtwork)
                } else {
                    rawTrack
                }
                collected.putIfAbsent(track.id, track)
                if (collected.size >= limit) break
            }
            page++
            if (page >= maxPages || collected.size >= limit) break
            val token = findNextContinuation(root) ?: break
            if (!visitedTokens.add(token)) break
            root = runCatching {
                RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = RemoteEndpoints.browseProfile,
                    path = "browse",
                    payload = emptyMap(),
                    sessionHeaders = sessionHeaders,
                    language = language,
                    region = region,
                    includeVisitorData = true,
                    timeoutSeconds = 12L,
                    continuation = token,
                )
            }.getOrNull() ?: break
        }
        return collected.values.toList()
    }

    private fun fetchNextPanelTracks(
        videoId: String?,
        playlistId: String,
        limit: Int,
        maxPages: Int,
    ): List<Track> {
        val payload = buildMap<String, JsonElement> {
            if (!videoId.isNullOrBlank()) put("videoId", JsonPrimitive(videoId))
            put("playlistId", JsonPrimitive(playlistId))
            put("isAudioOnly", JsonPrimitive(true))
            put("enablePersistentPlaylistPanel", JsonPrimitive(true))
        }
        val collected = LinkedHashMap<String, Track>()
        val visitedTokens = HashSet<String>()
        var root = RemoteEndpoints.postJson(
            client = httpClient,
            profile = RemoteEndpoints.browseProfile,
            path = "next",
            payload = payload,
            sessionHeaders = sessionHeaders,
            language = language,
            region = region,
            includeVisitorData = true,
            timeoutSeconds = 10L,
        )
        var page = 0
        while (page < maxPages && collected.size < limit) {
            val panelItems = mutableListOf<JsonObject>()
            collectObjectsByKey(root, "playlistPanelVideoRenderer", panelItems)
            for (item in panelItems) {
                parsePanelVideoItem(item)?.let { track ->
                    collected.putIfAbsent(track.id, track)
                }
                if (collected.size >= limit) break
            }
            page++
            if (page >= maxPages || collected.size >= limit) break
            val token = findNextContinuation(root) ?: break
            if (!visitedTokens.add(token)) break
            root = runCatching {
                RemoteEndpoints.postJson(
                    client = httpClient,
                    profile = RemoteEndpoints.browseProfile,
                    path = "next",
                    payload = mapOf(
                        "playlistId" to JsonPrimitive(playlistId),
                        "isAudioOnly" to JsonPrimitive(true),
                    ),
                    sessionHeaders = sessionHeaders,
                    language = language,
                    region = region,
                    includeVisitorData = true,
                    timeoutSeconds = 10L,
                    continuation = token,
                )
            }.getOrNull() ?: break
        }
        return collected.values.toList()
    }

    private fun extractHeaderArtwork(root: JsonObject): String? {
        extractBestThumbnail(root["header"])?.let { return it }
        val headers = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicResponsiveHeaderRenderer", headers)
        headers.firstOrNull()?.let { extractBestThumbnail(it["thumbnail"]) }?.let { return it }
        val detailHeaders = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "musicDetailHeaderRenderer", detailHeaders)
        return detailHeaders.firstOrNull()?.let { extractBestThumbnail(it["thumbnail"]) }
    }

    private fun findNextContinuation(root: JsonObject): String? {
        val tokens = mutableListOf<JsonObject>()
        collectObjectsByKey(root, "nextContinuationData", tokens)
        if (tokens.isEmpty()) {
            collectObjectsByKey(root, "nextRadioContinuationData", tokens)
        }
        return tokens.firstOrNull()
            ?.get("continuation")
            .asStringOrNull()
            ?.takeIf { it.length >= 8 }
    }

    private fun isSyncablePlaylistBrowseId(browseId: String): Boolean {
        if (browseId == "VLLM" || browseId == "VLSE" || browseId == "LM" || browseId == "SE") return false
        return browseId.startsWith("VLPL") ||
            browseId.startsWith("VLOLAK") ||
            browseId.startsWith("VLRDCLAK") ||
            browseId.startsWith("VLRDTMAK") ||
            browseId.startsWith("PL") ||
            browseId.startsWith("OLAK") ||
            browseId.startsWith("RDCLAK") ||
            browseId.startsWith("RDTMAK") ||
            browseId.startsWith("MPRE")
    }

    private fun isOpenableCollectionBrowseId(browseId: String): Boolean {
        if (browseId.startsWith("UC") || browseId.startsWith("FEmusic_")) return false
        return browseId.startsWith("VL") ||
            browseId.startsWith("PL") ||
            browseId.startsWith("MPRE") ||
            browseId.startsWith("OLAK") ||
            browseId.startsWith("RD")
    }

    private fun parseTracksFromNode(node: JsonObject): List<Track> {
        val out = mutableListOf<Track>()
        val topCards = mutableListOf<JsonObject>()
        collectObjectsByKey(node, "musicCardShelfRenderer", topCards)
        for (card in topCards) {
            parseCardShelfItem(card)?.let(out::add)
        }
        val listItems = mutableListOf<JsonObject>()
        collectObjectsByKey(node, "musicResponsiveListItemRenderer", listItems)
        for (item in listItems) {
            parseListItem(item)?.let(out::add)
        }
        val cardItems = mutableListOf<JsonObject>()
        collectObjectsByKey(node, "musicTwoRowItemRenderer", cardItems)
        for (item in cardItems) {
            parseTwoRowItem(item)?.let(out::add)
        }
        return out
    }

    private fun parsePanelVideoItem(item: JsonObject): Track? {
        val videoId = item["videoId"].asStringOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = item["title"].extractRunsText().trim()
        if (title.isBlank()) return null
        val longByline = item["longBylineText"].extractRunsText()
            .ifBlank { item["shortBylineText"].extractRunsText() }
            .trim()
        val (artist, album, parsedDur) = parseSubtitleMetadata(longByline)
        val lengthText = item["lengthText"].extractRunsText().trim()
        val durationMs = parseDurationTextToMs(lengthText) ?: parsedDur
        val thumbs = item["thumbnail"]
            ?.asObjectOrNull()
            ?.get("thumbnails")
            .asArrayOrNull()
            .orEmpty()
            .mapNotNull { it.asObjectOrNull() }
        val artRaw = thumbs.maxByOrNull { it["width"].asStringOrNull()?.toIntOrNull() ?: 0 }
            ?.get("url")
            .asStringOrNull()
        val seeds = seedsFor(videoId)
        return Track(
            id = StreamTrackIds.toTrackId(videoId),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            contentUri = StreamTrackIds.toStreamUri(videoId),
            artworkUri = upscaleThumbnailUrl(artRaw),
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
            source = TrackSource.ONLINE,
        )
    }

    private fun parseCardShelfItem(card: JsonObject): Track? {
        val onTap = card["onTap"]?.asObjectOrNull()
        val videoId = onTap?.get("watchEndpoint")?.asObjectOrNull()?.get("videoId").asStringOrNull()
            ?: return null
        val title = card["title"].extractRunsText().trim()
        if (title.isBlank()) return null
        val subtitle = card["subtitle"].extractRunsText().trim()
        val (artist, album, durationMs) = parseSubtitleMetadata(subtitle)
        val artwork = extractBestThumbnail(card["thumbnail"])
        val seeds = seedsFor(videoId)
        return Track(
            id = StreamTrackIds.toTrackId(videoId),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            contentUri = StreamTrackIds.toStreamUri(videoId),
            artworkUri = artwork,
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
            source = TrackSource.ONLINE,
        )
    }

    private fun parseListItem(item: JsonObject): Track? {
        val videoId = findFirstVideoId(item) ?: return null
        val columns = item["flexColumns"].asArrayOrNull().orEmpty()
        val columnTexts = columns.map { col ->
            col.asObjectOrNull()
                ?.get("musicResponsiveListItemFlexColumnRenderer")
                ?.asObjectOrNull()
                ?.get("text")
                .extractRunsText()
                .trim()
        }
        val title = columnTexts.getOrNull(0).orEmpty()
        if (title.isBlank()) return null

        val (artist, album, parsedDur) = parseSubtitleMetadata(columnTexts.getOrNull(1).orEmpty())
        val fixedDur = item["fixedColumns"].asArrayOrNull().orEmpty().firstNotNullOfOrNull { col ->
            val txt = col.asObjectOrNull()
                ?.get("musicResponsiveListItemFixedColumnRenderer")
                ?.asObjectOrNull()
                ?.get("text")
                .extractRunsText()
                .trim()
            parseDurationTextToMs(txt)
        }
        val durationMs = if (parsedDur > 0L) parsedDur else (fixedDur ?: 0L)
        val artwork = extractBestThumbnail(item["thumbnail"])
        val seeds = seedsFor(videoId)

        return Track(
            id = StreamTrackIds.toTrackId(videoId),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            contentUri = StreamTrackIds.toStreamUri(videoId),
            artworkUri = artwork,
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
            source = TrackSource.ONLINE,
        )
    }

    private fun parseListCollection(item: JsonObject): CatalogCollection? {
        val browseId = item["navigationEndpoint"]
            ?.asObjectOrNull()
            ?.get("browseEndpoint")
            ?.asObjectOrNull()
            ?.get("browseId")
            .asStringOrNull()
            ?.trim()
            ?.takeIf(::isOpenableCollectionBrowseId)
            ?: return null
        val columns = item["flexColumns"].asArrayOrNull().orEmpty()
        val texts = columns.map { col ->
            col.asObjectOrNull()
                ?.get("musicResponsiveListItemFlexColumnRenderer")
                ?.asObjectOrNull()
                ?.get("text")
                .extractRunsText()
                .trim()
        }
        val title = texts.getOrNull(0).orEmpty()
        if (title.isBlank()) return null
        val subtitle = texts.getOrNull(1).orEmpty()
        val cover = extractBestThumbnail(item["thumbnail"])
        val seeds = seedsFor(browseId)
        val kind = classifyCollectionKind(browseId, null, title, subtitle)
        return CatalogCollection(
            id = browseId,
            title = title,
            subtitle = subtitle,
            browseId = browseId,
            coverArtworkUri = cover,
            kind = kind,
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
        )
    }

    private fun parseTwoRowCollection(card: JsonObject): CatalogCollection? {
        val nav = card["navigationEndpoint"]?.asObjectOrNull() ?: return null
        if (nav["watchEndpoint"]?.asObjectOrNull()?.get("videoId").asStringOrNull() != null) {
            return null
        }
        val browseId = nav["browseEndpoint"]
            ?.asObjectOrNull()
            ?.get("browseId")
            .asStringOrNull()
            ?.trim()
            ?.takeIf(::isOpenableCollectionBrowseId)
        val watchPlaylistId = nav["watchPlaylistEndpoint"]
            ?.asObjectOrNull()
            ?.get("playlistId")
            .asStringOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: findOverlayPlaylistId(card)
        if (browseId == null && watchPlaylistId == null) return null

        val title = card["title"].extractRunsText().trim()
        if (title.isBlank()) return null
        val subtitle = card["subtitle"].extractRunsText().trim()
        val cover = extractBestThumbnail(card["thumbnailRenderer"])
        val key = browseId ?: watchPlaylistId!!
        val seeds = seedsFor(key)
        val kind = classifyCollectionKind(browseId, watchPlaylistId, title, subtitle)
        return CatalogCollection(
            id = key,
            title = title,
            subtitle = subtitle,
            browseId = browseId,
            playlistId = watchPlaylistId,
            coverArtworkUri = cover,
            kind = kind,
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
        )
    }

    private fun findOverlayPlaylistId(card: JsonObject): String? {
        val overlay = card["thumbnailOverlay"] ?: return null
        val endpoints = mutableListOf<JsonObject>()
        collectObjectsByKey(overlay, "watchPlaylistEndpoint", endpoints)
        return endpoints.firstOrNull()?.get("playlistId").asStringOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun classifyCollectionKind(
        browseId: String?,
        playlistId: String?,
        title: String,
        subtitle: String,
    ): CatalogCollectionKind {
        val subLower = subtitle.lowercase()
        val titleLower = title.lowercase()
        return when {
            browseId?.startsWith("MPRE") == true ||
                browseId?.startsWith("OLAK") == true ||
                subLower.startsWith("album") ||
                subLower.startsWith("ep") ||
                subLower.startsWith("single") -> CatalogCollectionKind.ALBUM
            playlistId?.startsWith("RD") == true ||
                browseId?.contains("RD") == true ||
                titleLower.contains("mix") ||
                subLower.startsWith("mix") -> CatalogCollectionKind.MIX
            else -> CatalogCollectionKind.PLAYLIST
        }
    }

    private fun parseTwoRowItem(item: JsonObject): Track? {
        val nav = item["navigationEndpoint"]?.asObjectOrNull()
        val watch = nav?.get("watchEndpoint")?.asObjectOrNull() ?: return null
        val videoId = watch["videoId"].asStringOrNull() ?: return null
        val title = item["title"].extractRunsText().trim()
        if (title.isBlank()) return null
        val subtitle = item["subtitle"].extractRunsText().trim()
        val (artist, album, durationMs) = parseSubtitleMetadata(subtitle)
        val artwork = extractBestThumbnail(item["thumbnailRenderer"])
        val seeds = seedsFor(videoId)

        return Track(
            id = StreamTrackIds.toTrackId(videoId),
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            contentUri = StreamTrackIds.toStreamUri(videoId),
            artworkUri = artwork,
            primarySeed = seeds.first,
            secondarySeed = seeds.second,
            tertiarySeed = seeds.third,
            source = TrackSource.ONLINE,
        )
    }

    private fun parseSubtitleMetadata(raw: String): Triple<String, String, Long> {
        val parts = raw.split("•")
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.equals("Song", true) &&
                    !it.equals("Video", true) &&
                    !it.contains("plays", true) &&
                    !it.contains("views", true)
            }
        var durationMs = 0L
        val nonDuration = mutableListOf<String>()
        for (part in parts) {
            val parsed = parseDurationTextToMs(part)
            if (parsed != null && durationMs == 0L) {
                durationMs = parsed
            } else {
                nonDuration.add(part)
            }
        }
        val artist = nonDuration.firstOrNull().orEmpty().ifBlank { "Unknown Artist" }
        val album = nonDuration.getOrNull(1).orEmpty()
        return Triple(artist, album, durationMs)
    }

    private fun findFirstVideoId(obj: JsonObject): String? {
        val queue = ArrayDeque<JsonObject>()
        queue.add(obj)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            cur["playlistItemData"]?.asObjectOrNull()?.get("videoId").asStringOrNull()?.let { return it }
            cur["watchEndpoint"]?.asObjectOrNull()?.get("videoId").asStringOrNull()?.let { return it }
            for ((_, v) in cur) {
                v.asObjectOrNull()?.let(queue::add)
                v.asArrayOrNull()?.forEach { el -> el.asObjectOrNull()?.let(queue::add) }
            }
        }
        return null
    }

    private fun extractBestThumbnail(node: JsonElement?): String? {
        val obj = node?.asObjectOrNull() ?: return null
        val thumbs = mutableListOf<JsonObject>()
        collectObjectsByKey(obj, "thumbnail", thumbs)
        val bestUrl = thumbs
            .flatMap { it["thumbnails"].asArrayOrNull().orEmpty() }
            .mapNotNull { it.asObjectOrNull() }
            .maxByOrNull { it["width"].asStringOrNull()?.toIntOrNull() ?: 0 }
            ?.get("url")
            .asStringOrNull()
        return upscaleThumbnailUrl(bestUrl)
    }

    private fun seedsFor(key: String): Triple<Long, Long, Long> =
        SEEDS[abs(key.hashCode()) % SEEDS.size]

    private companion object {
        const val SEARCH_PARAM_SONGS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
        const val SEARCH_PARAM_ALBUMS = "EgWKAQIYAWoKEAkQBRAKEAMQBA%3D%3D"
        const val SEARCH_PARAM_PLAYLISTS = "Eg-KAQwIABAAGAAgACgBMABqChAEEAMQCRAFEAo%3D"
        val PLAYLIST_COUNT_REGEX = Regex("([\\d,]+)\\s+(?:song|track|video)", RegexOption.IGNORE_CASE)
        val BRACKET_NOISE_REGEX = Regex("\\s*[\\(\\[][^\\)\\]]*(official|audio|video|lyric|hd|4k|visualizer)[^\\)\\]]*[\\)\\]]", RegexOption.IGNORE_CASE)
        val SEEDS = listOf(
            Triple(0xFF4F46E5L, 0xFF0EA5E9L, 0xFF14B8A6L),
            Triple(0xFFEA580CL, 0xFFE11D48L, 0xFF9333EAL),
            Triple(0xFF059669L, 0xFF0891B2L, 0xFF2563EBL),
            Triple(0xFF7C3AEDL, 0xFFDB2777L, 0xFFF97316L),
            Triple(0xFFD97706L, 0xFFDC2626L, 0xFFC026D3L),
        )
    }
}
