package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.SearchHistoryItem
import com.example.data.model.TimestampNote
import com.example.data.model.VideoItem
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "queue_videos")
data class QueueVideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val addedAt: Long
)

@Entity(tableName = "favorite_videos")
data class FavoriteVideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val addedAt: Long
)

@Entity(tableName = "history_videos")
data class HistoryVideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val thumbnail: String,
    val playedAt: Long
)

@Entity(tableName = "timestamp_notes")
data class TimestampNoteEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val videoTitle: String,
    val timeSeconds: Int,
    val text: String,
    val createdAt: Long
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val normalizedQuery: String,
    val displayQuery: String,
    val thumbnailUrl: String?,
    val searchedAt: Long
)

fun QueueVideoEntity.toModel() = VideoItem(id, title, author, thumbnail, addedAt)
fun VideoItem.toQueueEntity() = QueueVideoEntity(id, title, author, thumbnail, addedAt)

fun FavoriteVideoEntity.toModel() = VideoItem(id, title, author, thumbnail, addedAt)
fun VideoItem.toFavoriteEntity() = FavoriteVideoEntity(id, title, author, thumbnail, addedAt)

fun HistoryVideoEntity.toModel() = VideoItem(id, title, author, thumbnail, playedAt)
fun VideoItem.toHistoryEntity(playedAt: Long = System.currentTimeMillis()) =
    HistoryVideoEntity(id, title, author, thumbnail, playedAt)

fun TimestampNoteEntity.toModel() = TimestampNote(id, videoId, videoTitle, timeSeconds, text)
fun TimestampNote.toEntity(createdAt: Long = System.currentTimeMillis()) =
    TimestampNoteEntity(id, videoId, videoTitle, time, text, createdAt)

fun SearchHistoryEntity.toModel() = SearchHistoryItem(
    query = displayQuery,
    thumbnailUrl = thumbnailUrl,
    searchedAt = searchedAt
)

fun SearchHistoryItem.toEntity() = SearchHistoryEntity(
    normalizedQuery = query.trim().lowercase(),
    displayQuery = query.trim(),
    thumbnailUrl = thumbnailUrl,
    searchedAt = searchedAt
)

@Dao
interface MyTubeDao {
    @Query("SELECT * FROM queue_videos ORDER BY addedAt DESC")
    fun observeQueue(): Flow<List<QueueVideoEntity>>

    @Query("SELECT COUNT(*) FROM queue_videos")
    suspend fun getQueueCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueue(item: QueueVideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueAll(items: List<QueueVideoEntity>)

    @Query("DELETE FROM queue_videos WHERE id = :id")
    suspend fun deleteFromQueue(id: String)

    @Query("DELETE FROM queue_videos")
    suspend fun clearQueue()

    @Query("SELECT * FROM favorite_videos ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(item: FavoriteVideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoritesAll(items: List<FavoriteVideoEntity>)

    @Query("DELETE FROM favorite_videos WHERE id = :id")
    suspend fun deleteFavorite(id: String)

    @Query("DELETE FROM favorite_videos")
    suspend fun clearFavorites()

    @Query("SELECT * FROM history_videos ORDER BY playedAt DESC LIMIT 30")
    fun observeHistory(): Flow<List<HistoryVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(item: HistoryVideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistoryAll(items: List<HistoryVideoEntity>)

    @Query("DELETE FROM history_videos")
    suspend fun clearHistory()

    @Query("SELECT * FROM timestamp_notes ORDER BY createdAt DESC")
    fun observeNotes(): Flow<List<TimestampNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: TimestampNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotesAll(notes: List<TimestampNoteEntity>)

    @Query("DELETE FROM timestamp_notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    @Query("DELETE FROM timestamp_notes")
    suspend fun clearNotes()

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 40")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistoryAll(entries: List<SearchHistoryEntity>)

    @Query("UPDATE search_history SET thumbnailUrl = :thumbnailUrl WHERE normalizedQuery = :normalizedQuery")
    suspend fun updateSearchThumbnail(normalizedQuery: String, thumbnailUrl: String)

    @Query("DELETE FROM search_history WHERE normalizedQuery = :normalizedQuery")
    suspend fun deleteSearchHistory(normalizedQuery: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `search_history` (
                `normalizedQuery` TEXT NOT NULL,
                `displayQuery` TEXT NOT NULL,
                `thumbnailUrl` TEXT,
                `searchedAt` INTEGER NOT NULL,
                PRIMARY KEY(`normalizedQuery`)
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [
        QueueVideoEntity::class,
        FavoriteVideoEntity::class,
        HistoryVideoEntity::class,
        TimestampNoteEntity::class,
        SearchHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MyTubeDatabase : RoomDatabase() {
    abstract fun myTubeDao(): MyTubeDao

    companion object {
        @Volatile
        private var INSTANCE: MyTubeDatabase? = null

        fun getInstance(context: Context): MyTubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MyTubeDatabase::class.java,
                    "mytube_tpt.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
