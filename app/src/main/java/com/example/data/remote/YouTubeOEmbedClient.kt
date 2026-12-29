package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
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
}
