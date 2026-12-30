package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.SearchHistoryItem
import com.example.data.model.TimestampNote
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

enum class SavedVideoBucket {
    FAVORITE,
    QUEUE,
    HISTORY;

    companion object {
        fun fromRaw(raw: String?): SavedVideoBucket? =
            entries.firstOrNull { it.name == raw }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val avatarUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSearchHistoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    val thumbnailUrl: String? = null,
    @ServerTimestamp val searchedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedVideoDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val bucket: String = "FAVORITE",
    val title: String = "",
    val author: String = "",
    val thumbnail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudNoteDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val videoTitle: String = "",
    val timeSeconds: Long = 0L,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class MyTubeCloudSyncRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun safeDocIdForQuery(query: String): String {
        val normalized = query.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return "sh_$hex"
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }.take(120)
    }

    private fun isValidYouTubeId(id: String): Boolean =
        id.length == 11 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) return@map null
                    val doc = snapshot.toObject(
                        CloudUserProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@map null
                    if (doc.displayName.isBlank()) return@map null
                    UserProfile(
                        displayName = doc.displayName,
                        handle = doc.handle.ifBlank { "@mytube" },
                        avatarUri = doc.avatarUrl?.takeIf { it.isNotBlank() }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSearchHistory(uid: String): Flow<List<SearchHistoryItem>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/searchHistory"
        emitAll(
            db.collection("users").document(uid).collection("searchHistory")
                .orderBy("searchedAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSearchHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { doc ->
                        val q = doc.query.trim()
                        if (q.isEmpty()) null
                        else SearchHistoryItem(
                            query = q,
                            thumbnailUrl = doc.thumbnailUrl?.takeIf { it.isNotBlank() },
                            searchedAt = doc.searchedAt?.toDate()?.time
                                ?: doc.updatedAt?.toDate()?.time
                                ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedVideos(uid: String): Flow<List<Pair<SavedVideoBucket, VideoItem>>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/savedVideos"
        emitAll(
            db.collection("users").document(uid).collection("savedVideos")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudSavedVideoDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { doc ->
                        val bucket = SavedVideoBucket.fromRaw(doc.bucket) ?: return@mapNotNull null
                        if (!isValidYouTubeId(doc.videoId)) return@mapNotNull null
                        bucket to VideoItem(
                            id = doc.videoId,
                            title = doc.title.ifBlank { "Video YouTube (${doc.videoId})" },
                            author = doc.author.ifBlank { "YouTube" },
                            thumbnail = doc.thumbnail.ifBlank { "https://i.ytimg.com/vi/${doc.videoId}/hqdefault.jpg" },
                            addedAt = doc.updatedAt?.toDate()?.time
                                ?: doc.createdAt?.toDate()?.time
                                ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotes(uid: String): Flow<List<TimestampNote>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return@flow
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudNoteDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { doc ->
                        if (doc.id.isBlank() || !isValidYouTubeId(doc.videoId) || doc.text.isBlank()) {
                            return@mapNotNull null
                        }
                        TimestampNote(
                            id = doc.id,
                            videoId = doc.videoId,
                            videoTitle = doc.videoTitle.ifBlank { "Video YouTube" },
                            time = doc.timeSeconds.toInt().coerceIn(0, 86400),
                            text = doc.text
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(
        displayName: String,
        handle: String,
        avatarUrl: String?
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().ifEmpty { "Người dùng MyTube" }.take(80)
            val safeHandle = handle.trim().let {
                val base = if (it.isEmpty()) "@mytube" else if (it.startsWith("@")) it else "@$it"
                base.take(60)
            }
            // Only sync remote HTTPS avatar URLs (device content:// URIs are local-only)
            val safeAvatar = avatarUrl?.trim()
                ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
                ?.take(1000)

            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = buildMap<String, Any?> {
                    put("displayName", safeName)
                    put("handle", safeHandle)
                    if (safeAvatar != null) put("avatarUrl", safeAvatar)
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = buildMap<String, Any?> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("handle", safeHandle)
                    if (safeAvatar != null) put("avatarUrl", safeAvatar)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSearchHistory(query: String, thumbnailUrl: String?): Result<Unit> {
        var path = "users/unauthenticated/searchHistory"
        return try {
            val uid = requireUserId()
            val safeQuery = query.trim().take(200)
            if (safeQuery.isEmpty()) return Result.success(Unit)
            val safeThumb = thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
            val docId = safeDocIdForQuery(safeQuery)
            val docRef = db.collection("users").document(uid).collection("searchHistory").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = buildMap<String, Any?> {
                    put("query", safeQuery)
                    if (safeThumb != null) put("thumbnailUrl", safeThumb)
                    put("searchedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                val createMap = buildMap<String, Any?> {
                    put("userId", uid)
                    put("query", safeQuery)
                    if (safeThumb != null) put("thumbnailUrl", safeThumb)
                    put("searchedAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSearchHistory(query: String): Result<Unit> {
        var path = "users/unauthenticated/searchHistory"
        return try {
            val uid = requireUserId()
            val docId = safeDocIdForQuery(query)
            val docRef = db.collection("users").document(uid).collection("searchHistory").document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSearchHistory(): Result<Unit> {
        var path = "users/unauthenticated/searchHistory"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("searchHistory")
            path = colRef.path
            val docs = colRef.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSavedVideo(bucket: SavedVideoBucket, video: VideoItem): Result<Unit> {
        var path = "users/unauthenticated/savedVideos"
        return try {
            val uid = requireUserId()
            if (!isValidYouTubeId(video.id)) return Result.success(Unit)
            val docId = "${bucket.name}_${video.id}"
            val docRef = db.collection("users").document(uid).collection("savedVideos").document(docId)
            path = docRef.path
            val safeTitle = video.title.trim().ifEmpty { "Video YouTube (${video.id})" }.take(300)
            val safeAuthor = video.author.trim().ifEmpty { "YouTube" }.take(160)
            val safeThumb = video.thumbnail.trim()
                .ifEmpty { "https://i.ytimg.com/vi/${video.id}/hqdefault.jpg" }
                .take(1000)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "author" to safeAuthor,
                        "thumbnail" to safeThumb,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "bucket" to bucket.name,
                        "title" to safeTitle,
                        "author" to safeAuthor,
                        "thumbnail" to safeThumb,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedVideo(bucket: SavedVideoBucket, videoId: String): Result<Unit> {
        var path = "users/unauthenticated/savedVideos"
        return try {
            val uid = requireUserId()
            if (!isValidYouTubeId(videoId)) return Result.success(Unit)
            val docId = "${bucket.name}_$videoId"
            val docRef = db.collection("users").document(uid).collection("savedVideos").document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSavedBucket(bucket: SavedVideoBucket): Result<Unit> {
        var path = "users/unauthenticated/savedVideos"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("savedVideos")
            path = colRef.path
            val docs = colRef.whereEqualTo("bucket", bucket.name).get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertNote(note: TimestampNote): Result<Unit> {
        var path = "users/unauthenticated/notes"
        return try {
            val uid = requireUserId()
            if (!isValidYouTubeId(note.videoId)) return Result.success(Unit)
            val docId = sanitizeId(note.id)
            val safeText = note.text.trim().take(500)
            if (safeText.isEmpty()) return Result.success(Unit)
            val safeTitle = note.videoTitle.trim().ifEmpty { "Video YouTube" }.take(300)
            val safeTime = note.time.coerceIn(0, 86400).toLong()

            val docRef = db.collection("users").document(uid).collection("notes").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "videoTitle" to safeTitle,
                        "timeSeconds" to safeTime,
                        "text" to safeText,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to note.videoId,
                        "videoTitle" to safeTitle,
                        "timeSeconds" to safeTime,
                        "text" to safeText,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/unauthenticated/notes"
        return try {
            val uid = requireUserId()
            val docId = sanitizeId(noteId)
            val docRef = db.collection("users").document(uid).collection("notes").document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
