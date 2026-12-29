package com.example.data.remote

import com.example.data.model.VideoItem
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val adapter = moshi.adapter(YouTubeOEmbedResponse::class.java)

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

    suspend fun searchVideos(query: String, limit: Int = 15): List<VideoItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://www.youtube.com/results?search_query=$encoded&hl=vi&gl=VN"
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                )
                .header("Accept-Language", "vi-VN,vi;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val html = response.body?.string() ?: return@withContext emptyList()
                val jsonText = extractYtInitialDataJson(html) ?: return@withContext emptyList()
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
            if (jsonStart < 0) continue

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
                        out.add(
                            VideoItem(
                                id = id,
                                title = title,
                                author = author,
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
