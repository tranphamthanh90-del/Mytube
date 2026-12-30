package com.example.data.repository

import com.example.data.local.MyTubeDao
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.toEntity
import com.example.data.local.toFavoriteEntity
import com.example.data.local.toHistoryEntity
import com.example.data.local.toModel
import com.example.data.local.toQueueEntity
import com.example.data.model.AppSettings
import com.example.data.model.BackupPayload
import com.example.data.model.DefaultCatalog
import com.example.data.model.QualityId
import com.example.data.model.SearchHistoryItem
import com.example.data.model.ThemeId
import com.example.data.model.TimestampNote
import com.example.data.model.TrendingCategory
import com.example.data.model.TrendingVideo
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.data.remote.YouTubeOEmbedClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MyTubeRepository(
    private val dao: MyTubeDao,
    private val settingsDataStore: SettingsDataStore,
    private val oEmbedClient: YouTubeOEmbedClient,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    val queueFlow: Flow<List<VideoItem>> =
        dao.observeQueue().map { list -> list.map { it.toModel() } }

    val favoritesFlow: Flow<List<VideoItem>> =
        dao.observeFavorites().map { list -> list.map { it.toModel() } }

    val historyFlow: Flow<List<VideoItem>> =
        dao.observeHistory().map { list -> list.map { it.toModel() } }

    val notesFlow: Flow<List<TimestampNote>> =
        dao.observeNotes().map { list -> list.map { it.toModel() } }

    val searchHistoryFlow: Flow<List<SearchHistoryItem>> =
        dao.observeSearchHistory().map { list -> list.map { it.toModel() } }

    val settingsFlow: Flow<AppSettings> = settingsDataStore.settingsFlow

    val profileFlow: Flow<UserProfile> = settingsDataStore.profileFlow

    suspend fun seedInitialQueueIfNeeded() {
        val seeded = settingsDataStore.isInitialSeeded.first()
        if (!seeded && dao.getQueueCount() == 0) {
            dao.upsertQueueAll(DefaultCatalog.initialVideos().map { it.toQueueEntity() })
            settingsDataStore.markInitialSeeded()
        }
    }

    suspend fun resolveAndAddVideo(videoId: String, isShort: Boolean = false): VideoItem {
        val meta = oEmbedClient.fetchMetadata(videoId)
        val item = VideoItem(
            id = videoId,
            title = meta.title,
            author = meta.author,
            thumbnail = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            addedAt = System.currentTimeMillis(),
            isShort = isShort
        )
        dao.upsertQueue(item.toQueueEntity())
        return item
    }

    suspend fun searchVideos(query: String): List<VideoItem> =
        oEmbedClient.searchVideos(query)

    suspend fun fetchTrendingFeed(category: TrendingCategory): List<TrendingVideo> =
        oEmbedClient.fetchTrendingFeed(category)

    suspend fun fetchShortsFeed(): List<TrendingVideo> =
        oEmbedClient.fetchShortsFeed()

    suspend fun fetchRelatedVideos(video: VideoItem): List<TrendingVideo> =
        oEmbedClient.fetchRelatedVideos(
            videoId = video.id,
            title = video.title,
            author = video.author
        )

    suspend fun recordSearchHistory(query: String, thumbnailUrl: String? = null) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        dao.upsertSearchHistory(
            SearchHistoryEntity(
                normalizedQuery = trimmed.lowercase(),
                displayQuery = trimmed,
                thumbnailUrl = thumbnailUrl,
                searchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateSearchThumbnail(query: String, thumbnailUrl: String) {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty() || thumbnailUrl.isBlank()) return
        dao.updateSearchThumbnail(normalized, thumbnailUrl)
    }

    suspend fun deleteSearchHistory(query: String) {
        dao.deleteSearchHistory(query.trim().lowercase())
    }

    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    suspend fun mergeCloudSearchHistory(items: List<SearchHistoryItem>) {
        if (items.isNotEmpty()) {
            dao.upsertSearchHistoryAll(items.map { it.toEntity() })
        }
    }

    suspend fun mergeCloudFavorites(items: List<VideoItem>) {
        if (items.isNotEmpty()) {
            dao.upsertFavoritesAll(items.map { it.toFavoriteEntity() })
        }
    }

    suspend fun mergeCloudQueue(items: List<VideoItem>) {
        if (items.isNotEmpty()) {
            dao.upsertQueueAll(items.map { it.toQueueEntity() })
        }
    }

    suspend fun mergeCloudHistory(items: List<VideoItem>) {
        if (items.isNotEmpty()) {
            dao.upsertHistoryAll(items.map { it.toHistoryEntity(it.addedAt) })
        }
    }

    suspend fun mergeCloudNotes(items: List<TimestampNote>) {
        if (items.isNotEmpty()) {
            dao.upsertNotesAll(items.map { it.toEntity(System.currentTimeMillis()) })
        }
    }

    suspend fun addVideoToQueue(video: VideoItem): VideoItem {
        val stamped = video.copy(addedAt = System.currentTimeMillis())
        dao.upsertQueue(stamped.toQueueEntity())
        return stamped
    }

    suspend fun removeFromQueue(videoId: String) = dao.deleteFromQueue(videoId)

    suspend fun toggleFavorite(video: VideoItem, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.deleteFavorite(video.id)
        } else {
            dao.upsertFavorite(video.copy(addedAt = System.currentTimeMillis()).toFavoriteEntity())
        }
    }

    suspend fun recordHistory(video: VideoItem) {
        dao.upsertHistory(video.toHistoryEntity(System.currentTimeMillis()))
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun addNote(note: TimestampNote) {
        dao.upsertNote(note.toEntity(System.currentTimeMillis()))
    }

    suspend fun deleteNote(noteId: String) = dao.deleteNote(noteId)

    suspend fun setTheme(themeId: ThemeId) = settingsDataStore.setTheme(themeId)
    suspend fun setQuality(quality: QualityId) = settingsDataStore.setQuality(quality)
    suspend fun setUseNoCookie(enabled: Boolean) = settingsDataStore.setUseNoCookie(enabled)
    suspend fun setAutoSkipError(enabled: Boolean) = settingsDataStore.setAutoSkipError(enabled)
    suspend fun updateProfile(displayName: String, handle: String, avatarUri: String?) =
        settingsDataStore.updateProfile(displayName, handle, avatarUri)

    suspend fun exportBackupJson(
        queue: List<VideoItem>,
        favorites: List<VideoItem>,
        notes: List<TimestampNote>
    ): String = withContext(Dispatchers.Default) {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val payload = BackupPayload(
            exportedAt = isoFormat.format(Date()),
            queue = queue,
            favorites = favorites,
            notes = notes
        )
        moshi.adapter(BackupPayload::class.java).indent("  ").toJson(payload)
    }

    suspend fun importBackupJson(jsonText: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val payload = moshi.adapter(BackupPayload::class.java).fromJson(jsonText)
                ?: return@withContext false
            if (payload.queue.isNotEmpty()) {
                dao.clearQueue()
                dao.upsertQueueAll(payload.queue.map { it.toQueueEntity() })
            }
            dao.clearFavorites()
            if (payload.favorites.isNotEmpty()) {
                dao.upsertFavoritesAll(payload.favorites.map { it.toFavoriteEntity() })
            }
            dao.clearNotes()
            if (payload.notes.isNotEmpty()) {
                val baseTime = System.currentTimeMillis()
                dao.upsertNotesAll(
                    payload.notes.mapIndexed { idx, note ->
                        note.toEntity(baseTime - idx * 10L)
                    }
                )
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
