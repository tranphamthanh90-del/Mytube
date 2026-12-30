package com.example.data.remote

import com.example.data.model.TrendingCategory
import com.example.data.model.TrendingVideo
import com.example.data.model.VideoItem
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class YouTubeOEmbedResponse(
    val title: String? = null,
    @Json(name = "author_name") val authorName: String? = null
)

data class ResolvedVideoMeta(
    val title: String,
    val author: String
)

class YouTubeOEmbedClient(
    private val moshi: Moshi
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val adapter = moshi.adapter(YouTubeOEmbedResponse::class.java)
    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()

    private val desktopUserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private fun buildWebContext(): JSONObject = JSONObject().apply {
        put(
            "client",
            JSONObject().apply {
                put("clientName", "WEB")
                put("clientVersion", "2.20250201.00.00")
                put("hl", "vi")
                put("gl", "VN")
                put("utcOffsetMinutes", 420)
            }
        )
    }

    suspend fun fetchMetadata(videoId: String): ResolvedVideoMeta = withContext(Dispatchers.IO) {
        val fallback = ResolvedVideoMeta(
            title = "Video YouTube ($videoId)",
            author = "YouTube"
        )
        try {
            val url =
                "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext fallback
                val body = response.body?.string() ?: return@withContext fallback
                val parsed = adapter.fromJson(body) ?: return@withContext fallback
                ResolvedVideoMeta(
                    title = parsed.title?.takeIf { it.isNotBlank() } ?: fallback.title,
                    author = parsed.authorName?.takeIf { it.isNotBlank() } ?: fallback.author
                )
            }
        } catch (_: Exception) {
            fallback
        }
    }

    suspend fun fetchTrendingFeed(
        category: TrendingCategory,
        limit: Int = 24
    ): List<TrendingVideo> = withContext(Dispatchers.IO) {
        // Try official YouTube FEtrending browse feed first for ALL, MUSIC, GAMING
        if (category == TrendingCategory.ALL || category.browseParams != null) {
            val browseResults = fetchInnerTubeBrowse("FEtrending", category.browseParams, limit)
            if (browseResults.isNotEmpty()) return@withContext browseResults
        }

        // Fallback & category-specific live InnerTube search (News, Sports, Entertainment, etc.)
        val searchResults = searchTrendingViaInnerTube(category.fallbackQuery, limit = limit, shortsOnly = false)
        if (searchResults.isNotEmpty()) return@withContext searchResults

        // Final fallback: Desktop HTML search parser
        searchViaDesktopHtml(category.fallbackQuery, limit).map {
            TrendingVideo(
                id = it.id,
                title = it.title,
                author = it.author,
                thumbnail = it.thumbnail
            )
        }
    }

    suspend fun fetchShortsFeed(limit: Int = 20): List<TrendingVideo> = withContext(Dispatchers.IO) {
        val shorts = searchTrendingViaInnerTube(
            query = "#shorts thịnh hành việt nam",
            limit = limit,
            shortsOnly = true
        )
        if (shorts.isNotEmpty()) return@withContext shorts

        searchTrendingViaInnerTube(
            query = "youtube shorts việt nam hot",
            limit = limit,
            shortsOnly = true
        )
    }

    suspend fun searchVideos(query: String, limit: Int = 20): List<VideoItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        // Primary: YouTube InnerTube JSON API (fast, pure JSON, works for all Vietnamese queries)
        val innerTubeResults = searchViaInnerTube(trimmed, limit)
        if (innerTubeResults.isNotEmpty()) return@withContext innerTubeResults

        // Fallback: Desktop HTML ytInitialData parser with consent bypass cookie
        searchViaDesktopHtml(trimmed, limit)
    }

    private fun fetchInnerTubeBrowse(
        browseId: String,
        params: String?,
        limit: Int
    ): List<TrendingVideo> {
        return try {
            val payload = JSONObject().apply {
                put("context", buildWebContext())
                put("browseId", browseId)
                if (!params.isNullOrBlank()) {
                    put("params", params)
                }
            }

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", desktopUserAgent)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/feed/trending")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("X-YouTube-Client-Name", "1")
                .header("X-YouTube-Client-Version", "2.20250201.00.00")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = JSONObject(body)
                val results = ArrayList<TrendingVideo>()
                val seenIds = HashSet<String>()
                collectTrendingRenderers(root, results, seenIds, limit, forceShort = false)
                results
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun searchTrendingViaInnerTube(
        query: String,
        limit: Int,
        shortsOnly: Boolean
    ): List<TrendingVideo> {
        return try {
            val payload = JSONObject().apply {
                put("context", buildWebContext())
                put("query", query)
                if (shortsOnly) {
                    // YouTube search filter for short videos (<4 min)
                    put("params", "EgIYAQ%3D%3D")
                }
            }

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", desktopUserAgent)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("X-YouTube-Client-Name", "1")
                .header("X-YouTube-Client-Version", "2.20250201.00.00")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = JSONObject(body)
                val results = ArrayList<TrendingVideo>()
                val seenIds = HashSet<String>()
                collectTrendingRenderers(root, results, seenIds, limit, forceShort = shortsOnly)
                results
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun searchViaInnerTube(query: String, limit: Int): List<VideoItem> {
        return try {
            val payload = JSONObject().apply {
                put("context", buildWebContext())
                put("query", query)
            }

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("User-Agent", desktopUserAgent)
                .header("Origin", "https://www.youtube.com")
                .header("Referer", "https://www.youtube.com/")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("X-YouTube-Client-Name", "1")
                .header("X-YouTube-Client-Version", "2.20250201.00.00")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val root = JSONObject(body)
                val results = ArrayList<VideoItem>()
                val seenIds = HashSet<String>()
                collectVideoRenderers(root, results, seenIds, limit)
                results
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun searchViaDesktopHtml(query: String, limit: Int): List<VideoItem> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://www.youtube.com/results?search_query=$encoded&hl=vi&gl=VN"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", desktopUserAgent)
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("Cookie", "CONSENT=YES+cb.20230531-04-p0.en+FX+908; SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val html = response.body?.string() ?: return emptyList()
                val jsonText = extractYtInitialDataJson(html) ?: return emptyList()
                val root = JSONObject(jsonText)
                val results = ArrayList<VideoItem>()
                val seenIds = HashSet<String>()
                collectVideoRenderers(root, results, seenIds, limit)
                results
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractYtInitialDataJson(html: String): String? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val startIdx = html.indexOf(marker)
            if (startIdx < 0) continue
            val jsonStart = html.indexOf('{', startIdx + marker.length)
            if (jsonStart < 0 || jsonStart - (startIdx + marker.length) > 12) continue

            var depth = 0
            var inString = false
            var escaped = false
            for (i in jsonStart until html.length) {
                val c = html[i]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (c == '\\' && inString) {
                    escaped = true
                    continue
                }
                if (c == '"') {
                    inString = !inString
                    continue
                }
                if (!inString) {
                    if (c == '{') depth++
                    else if (c == '}') {
                        depth--
                        if (depth == 0) {
                            return html.substring(jsonStart, i + 1)
                        }
                    }
                }
            }
        }
        return null
    }

    private fun collectTrendingRenderers(
        node: Any?,
        out: MutableList<TrendingVideo>,
        seenIds: MutableSet<String>,
        limit: Int,
        forceShort: Boolean
    ) {
        if (out.size >= limit || node == null) return
        when (node) {
            is JSONObject -> {
                // 1. Standard / Trending Video renderers
                val videoRenderer = node.optJSONObject("videoRenderer")
                    ?: node.optJSONObject("videoWithContextRenderer")
                    ?: node.optJSONObject("compactVideoRenderer")
                if (videoRenderer != null) {
                    val id = videoRenderer.optString("videoId", "")
                    if (id.length == 11 && seenIds.add(id)) {
                        val title = extractRunsText(videoRenderer.optJSONObject("title"))
                            ?: extractRunsText(videoRenderer.optJSONObject("headline"))
                            ?: "Video YouTube ($id)"
                        val author = extractRunsText(videoRenderer.optJSONObject("ownerText"))
                            ?: extractRunsText(videoRenderer.optJSONObject("shortBylineText"))
                            ?: extractRunsText(videoRenderer.optJSONObject("longBylineText"))
                            ?: "YouTube"
                        val duration = extractRunsText(videoRenderer.optJSONObject("lengthText")) ?: ""
                        val views = extractRunsText(videoRenderer.optJSONObject("shortViewCountText"))
                            ?: extractRunsText(videoRenderer.optJSONObject("viewCountText"))
                        val published = extractRunsText(videoRenderer.optJSONObject("publishedTimeText"))
                        val meta = listOfNotNull(views, published).joinToString(" • ")

                        val avatarUrl = extractChannelAvatar(videoRenderer)
                        val navUrl = videoRenderer.optJSONObject("navigationEndpoint")
                            ?.optJSONObject("commandMetadata")
                            ?.optJSONObject("webCommandMetadata")
                            ?.optString("url", "") ?: ""
                        val isShort = forceShort || navUrl.contains("/shorts/") || title.contains("#shorts", ignoreCase = true)

                        out.add(
                            TrendingVideo(
                                id = id,
                                title = title,
                                author = author,
                                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                durationText = if (isShort && duration.isBlank()) "SHORTS" else duration,
                                metaText = meta,
                                channelAvatarUrl = avatarUrl,
                                isShort = isShort
                            )
                        )
                        if (out.size >= limit) return
                    }
                }

                // 2. YouTube Shorts renderers (reelItemRenderer / shortsLockupViewModel)
                val reelRenderer = node.optJSONObject("reelItemRenderer")
                if (reelRenderer != null) {
                    val id = reelRenderer.optString("videoId", "")
                    if (id.length == 11 && seenIds.add(id)) {
                        val title = extractRunsText(reelRenderer.optJSONObject("headline"))
                            ?: "YouTube Shorts"
                        val views = extractRunsText(reelRenderer.optJSONObject("viewCountText")) ?: ""
                        out.add(
                            TrendingVideo(
                                id = id,
                                title = title,
                                author = "YouTube Shorts",
                                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                durationText = "SHORTS",
                                metaText = views,
                                isShort = true
                            )
                        )
                        if (out.size >= limit) return
                    }
                }

                val shortsLockup = node.optJSONObject("shortsLockupViewModel")
                if (shortsLockup != null) {
                    val id = shortsLockup.optJSONObject("onTap")
                        ?.optJSONObject("innertubeCommand")
                        ?.optJSONObject("reelWatchEndpoint")
                        ?.optString("videoId", "") ?: ""
                    if (id.length == 11 && seenIds.add(id)) {
                        val title = shortsLockup.optJSONObject("overlayMetadata")
                            ?.optJSONObject("primaryText")
                            ?.optString("content", "")
                            ?.takeIf { it.isNotBlank() }
                            ?: shortsLockup.optString("accessibilityText", "YouTube Shorts")
                        val views = shortsLockup.optJSONObject("overlayMetadata")
                            ?.optJSONObject("secondaryText")
                            ?.optString("content", "") ?: ""
                        out.add(
                            TrendingVideo(
                                id = id,
                                title = title,
                                author = "YouTube Shorts",
                                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                durationText = "SHORTS",
                                metaText = views,
                                isShort = true
                            )
                        )
                        if (out.size >= limit) return
                    }
                }

                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    val k = keys.next()
                    collectTrendingRenderers(node.opt(k), out, seenIds, limit, forceShort)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= limit) break
                    collectTrendingRenderers(node.opt(i), out, seenIds, limit, forceShort)
                }
            }
        }
    }

    private fun extractChannelAvatar(renderer: JSONObject): String? {
        val supported = renderer.optJSONObject("channelThumbnailSupportedRenderers")
            ?.optJSONObject("channelThumbnailWithLinkRenderer")
            ?.optJSONObject("thumbnail")
            ?.optJSONArray("thumbnails")
        val url1 = supported?.optJSONObject(0)?.optString("url", "")
        if (!url1.isNullOrBlank()) return url1

        val direct = renderer.optJSONObject("channelThumbnail")
            ?.optJSONArray("thumbnails")
            ?.optJSONObject(0)
            ?.optString("url", "")
        return direct?.takeIf { it.isNotBlank() }
    }

    private fun collectVideoRenderers(
        node: Any?,
        out: MutableList<VideoItem>,
        seenIds: MutableSet<String>,
        limit: Int
    ) {
        if (out.size >= limit || node == null) return
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("videoRenderer")
                    ?: node.optJSONObject("videoWithContextRenderer")
                    ?: node.optJSONObject("compactVideoRenderer")
                if (renderer != null) {
                    val id = renderer.optString("videoId", "")
                    if (id.length == 11 && seenIds.add(id)) {
                        val title = extractRunsText(renderer.optJSONObject("title"))
                            ?: extractRunsText(renderer.optJSONObject("headline"))
                            ?: "Video YouTube ($id)"
                        val author = extractRunsText(renderer.optJSONObject("ownerText"))
                            ?: extractRunsText(renderer.optJSONObject("shortBylineText"))
                            ?: extractRunsText(renderer.optJSONObject("longBylineText"))
                            ?: "YouTube"
                        val duration = extractRunsText(renderer.optJSONObject("lengthText"))
                        val displayAuthor = if (!duration.isNullOrBlank()) "$author • $duration" else author
                        out.add(
                            VideoItem(
                                id = id,
                                title = title,
                                author = displayAuthor,
                                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                addedAt = System.currentTimeMillis() - out.size * 10L
                            )
                        )
                        if (out.size >= limit) return
                    }
                }
                val keys = node.keys()
                while (keys.hasNext() && out.size < limit) {
                    val k = keys.next()
                    collectVideoRenderers(node.opt(k), out, seenIds, limit)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    if (out.size >= limit) break
                    collectVideoRenderers(node.opt(i), out, seenIds, limit)
                }
            }
        }
    }

    private fun extractRunsText(obj: JSONObject?): String? {
        if (obj == null) return null
        val simple = obj.optString("simpleText", "")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return null
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val part = runs.optJSONObject(i)?.optString("text", "") ?: ""
            sb.append(part)
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }
}
