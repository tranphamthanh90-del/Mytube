package com.example.data.model

import com.squareup.moshi.JsonClass
import java.net.URI

enum class ThemeId(
    val key: String,
    val displayName: String,
    val description: String,
    val isLight: Boolean = false
) {
    LIQUID_GLASS(
        key = "liquid-glass",
        displayName = "Liquid Glass (Kính Lỏng)",
        description = "Hiệu ứng kính mờ trong suốt nổi khối đa sắc"
    ),
    DEFAULT(
        key = "default",
        displayName = "Mặc định (Midnight)",
        description = "Tối hiện đại, chuẩn giải trí ban đêm"
    ),
    TERRACOTTA(
        key = "terracotta",
        displayName = "Cam Đất (Terracotta)",
        description = "Ấm áp, sang trọng tông đất nung"
    ),
    EMERALD(
        key = "emerald",
        displayName = "Ngọc Lục Bảo",
        description = "Dịu mắt, thư giãn khi nghe nhạc lâu"
    ),
    LIGHT(
        key = "light",
        displayName = "Sáng Tối Giản",
        description = "Rõ nét, dễ nhìn ngoài trời ban ngày",
        isLight = true
    );

    companion object {
        fun fromKey(key: String?): ThemeId =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class QualityId(val key: String, val label: String) {
    DEFAULT("default", "Tự động (Khuyên dùng)"),
    HD1080("hd1080", "1080p Full HD"),
    HD720("hd720", "720p HD"),
    LARGE("large", "480p Tiêu chuẩn"),
    MEDIUM("medium", "360p Tiết kiệm mạng"),
    SMALL("small", "240p Nhẹ nhất (Nghe nhạc)");

    companion object {
        fun fromKey(key: String?): QualityId =
            entries.firstOrNull { it.key == key } ?: HD720
    }
}

enum class RepeatMode {
    OFF, ALL, ONE
}

enum class ActiveTab {
    HOME, SHORTS, QUEUE, YOU
}

enum class TrendingCategory(
    val label: String,
    val browseParams: String?,
    val fallbackQuery: String
) {
    ALL(
        label = "Tất cả",
        browseParams = null,
        fallbackQuery = "thịnh hành việt nam mới nhất"
    ),
    MUSIC(
        label = "Âm nhạc",
        browseParams = "4gINGgt5dG1hX2NoYXJ0cw==",
        fallbackQuery = "nhạc trẻ remix hot thịnh hành việt nam"
    ),
    NEWS(
        label = "Tin tức",
        browseParams = null,
        fallbackQuery = "tin tức thời sự việt nam mới nhất hôm nay"
    ),
    GAMING(
        label = "Trò chơi",
        browseParams = "4gIcGhpnYW1pbmdfY29ycHVzX21vc3RfcG9wdWxhcg==",
        fallbackQuery = "game hot thịnh hành việt nam"
    ),
    SPORTS(
        label = "Thể thao",
        browseParams = null,
        fallbackQuery = "highlight bóng đá thể thao mới nhất"
    ),
    ENTERTAINMENT(
        label = "Giải trí",
        browseParams = null,
        fallbackQuery = "giải trí show truyền hình hài việt nam mới nhất"
    )
}

@JsonClass(generateAdapter = true)
data class VideoItem(
    val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val addedAt: Long,
    val isShort: Boolean = false
)

data class TrendingVideo(
    val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val durationText: String = "",
    val metaText: String = "",
    val channelAvatarUrl: String? = null,
    val isShort: Boolean = false
) {
    fun toVideoItem(): VideoItem = VideoItem(
        id = id,
        title = title,
        author = author,
        thumbnail = thumbnail,
        addedAt = System.currentTimeMillis(),
        isShort = isShort
    )
}

data class SearchHistoryItem(
    val query: String,
    val thumbnailUrl: String? = null,
    val searchedAt: Long = System.currentTimeMillis()
)

data class GoogleAccountInfo(
    val uid: String,
    val displayName: String,
    val email: String? = null,
    val photoUrl: String? = null
)

data class UserProfile(
    val displayName: String = "Trần Thành",
    val handle: String = "@mytube",
    val avatarUri: String? = null
)

@JsonClass(generateAdapter = true)
data class TimestampNote(
    val id: String,
    val videoId: String,
    val videoTitle: String,
    val time: Int,
    val text: String
)

data class AppSettings(
    val themeId: ThemeId = ThemeId.DEFAULT,
    val quality: QualityId = QualityId.HD720,
    val useNoCookie: Boolean = true,
    val autoSkipError: Boolean = true
)

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val app: String = "MyTube by Mr. Trần Thành",
    val author: String = "Trần Phạm Thành",
    val exportedAt: String = "",
    val queue: List<VideoItem> = emptyList(),
    val favorites: List<VideoItem> = emptyList(),
    val notes: List<TimestampNote> = emptyList()
)

object DefaultCatalog {
    fun initialVideos(): List<VideoItem> {
        val now = System.currentTimeMillis()
        return listOf(
            VideoItem(
                id = "LXb3EKWsInQ",
                title = "COSTA RICA IN 4K 60fps HDR (Ultra HD)",
                author = "Jacob + Katie Schwarz",
                thumbnail = "https://i.ytimg.com/vi/LXb3EKWsInQ/hqdefault.jpg",
                addedAt = now - 3000L
            ),
            VideoItem(
                id = "aqz-KE-bpKQ",
                title = "Big Buck Bunny 60fps 4K - Blender Open Movie",
                author = "Blender Foundation",
                thumbnail = "https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
                addedAt = now - 2000L
            ),
            VideoItem(
                id = "jfKfPfyJRdk",
                title = "lofi hip hop radio 📚 beats to relax/study to",
                author = "Lofi Girl",
                thumbnail = "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg",
                addedAt = now - 1000L
            )
        )
    }
}

private val YOUTUBE_ID_EXACT = Regex("^[a-zA-Z0-9_-]{11}$")
private val YOUTUBE_ID_FALLBACK = Regex(
    "(?:youtube\\.com/(?:watch\\?.*v=|embed/|shorts/|live/|v/)|youtu\\.be/)([a-zA-Z0-9_-]{11})"
)

fun extractYouTubeId(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    if (YOUTUBE_ID_EXACT.matches(trimmed)) return trimmed

    val candidate = trimmed.split(Regex("\\s+")).firstOrNull {
        it.contains("youtu", ignoreCase = true) || YOUTUBE_ID_EXACT.matches(it)
    } ?: trimmed

    if (YOUTUBE_ID_EXACT.matches(candidate)) return candidate

    try {
        val normalized = if (candidate.startsWith("http://", true) || candidate.startsWith("https://", true)) {
            candidate
        } else {
            "https://$candidate"
        }
        val uri = URI(normalized)
        val host = (uri.host ?: "").removePrefix("www.").lowercase()

        if (host == "youtu.be") {
            val id = uri.path?.split("/")?.firstOrNull { it.isNotBlank() }
            if (id != null && YOUTUBE_ID_EXACT.matches(id)) return id
        }

        if (host in setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com")) {
            val query = uri.rawQuery
            if (!query.isNullOrBlank()) {
                val vParam = query.split("&")
                    .mapNotNull { part ->
                        val kv = part.split("=", limit = 2)
                        if (kv.size == 2 && kv[0] == "v") kv[1] else null
                    }
                    .firstOrNull()
                if (vParam != null && YOUTUBE_ID_EXACT.matches(vParam)) return vParam
            }
            val segments = uri.path?.split("/")?.filter { it.isNotBlank() }.orEmpty()
            if (segments.size >= 2 && segments[0] in setOf("embed", "shorts", "live", "v")) {
                val segId = segments[1]
                if (YOUTUBE_ID_EXACT.matches(segId)) return segId
            }
        }
    } catch (_: Exception) {
        // Fall through to regex extraction
    }

    val match = YOUTUBE_ID_FALLBACK.find(trimmed)
    return match?.groupValues?.getOrNull(1)
}

fun formatTime(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0) return "00:00"
    return formatTime(seconds.toInt())
}

fun formatTime(totalSeconds: Int): String {
    if (totalSeconds < 0) return "00:00"
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}
