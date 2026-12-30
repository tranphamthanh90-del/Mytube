package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MyTubeDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.model.ActiveTab
import com.example.data.model.AppSettings
import com.example.data.model.DefaultCatalog
import com.example.data.model.GoogleAccountInfo
import com.example.data.model.QualityId
import com.example.data.model.RepeatMode
import com.example.data.model.SearchHistoryItem
import com.example.data.model.ThemeId
import com.example.data.model.TimestampNote
import com.example.data.model.TrendingCategory
import com.example.data.model.TrendingVideo
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.data.model.extractYouTubeId
import com.example.data.model.formatTime
import com.example.data.remote.MyTubeCloudSyncRepository
import com.example.data.remote.SavedVideoBucket
import com.example.data.remote.YouTubeOEmbedClient
import com.example.data.repository.MyTubeRepository
import com.example.ui.player.YouTubePlayerController
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyTubeUiState(
    val settings: AppSettings = AppSettings(),
    val userProfile: UserProfile = UserProfile(),
    val googleAccount: GoogleAccountInfo? = null,
    val isSigningInGoogle: Boolean = false,
    val isCloudSynced: Boolean = false,
    val queue: List<VideoItem> = DefaultCatalog.initialVideos(),
    val favorites: List<VideoItem> = emptyList(),
    val history: List<VideoItem> = emptyList(),
    val searchHistory: List<SearchHistoryItem> = emptyList(),
    val notes: List<TimestampNote> = emptyList(),
    val relatedVideos: List<TrendingVideo> = emptyList(),
    val isLoadingRelated: Boolean = false,
    val trendingCategory: TrendingCategory = TrendingCategory.ALL,
    val trendingVideos: List<TrendingVideo> = emptyList(),
    val isLoadingTrending: Boolean = false,
    val shortsVideos: List<TrendingVideo> = emptyList(),
    val isLoadingShorts: Boolean = false,
    val currentVideo: VideoItem = DefaultCatalog.initialVideos().first(),
    val hasActivePlayback: Boolean = false,
    val isPlayerMinimized: Boolean = true,
    val isPlaying: Boolean = false,
    val isLiveStream: Boolean = false,
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val volume: Int = 90,
    val isMuted: Boolean = false,
    val playbackRate: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffle: Boolean = false,
    val playerError: String? = null,
    val urlInput: String = "",
    val searchKeyword: String = "",
    val isAddingUrl: Boolean = false,
    val isSearching: Boolean = false,
    val activeSearchQuery: String? = null,
    val searchResults: List<VideoItem> = emptyList(),
    val activeTab: ActiveTab = ActiveTab.HOME,
    val showSettings: Boolean = false,
    val audioDimMode: Boolean = false,
    val loopA: Int? = null,
    val loopB: Int? = null,
    val abEnabled: Boolean = false,
    val sleepSeconds: Int = 0,
    val noteText: String = "",
    val toastMessage: String? = null
) {
    val isCurrentFavorite: Boolean
        get() = favorites.any { it.id == currentVideo.id }
}

class MyTubeViewModel(application: Application) : AndroidViewModel(application) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val repository = MyTubeRepository(
        dao = MyTubeDatabase.getInstance(application).myTubeDao(),
        settingsDataStore = SettingsDataStore(application),
        oEmbedClient = YouTubeOEmbedClient(moshi),
        moshi = moshi
    )
    private val cloudSync: MyTubeCloudSyncRepository? = try {
        MyTubeCloudSyncRepository(application)
    } catch (e: Exception) {
        Log.w("MyTubeCloudSync", "Cloud sync unavailable in this runtime: ${e.message}")
        null
    }

    val youTubeController = YouTubePlayerController()

    private val _uiState = MutableStateFlow(MyTubeUiState())
    val uiState: StateFlow<MyTubeUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var autoSkipJob: Job? = null
    private var trendingJob: Job? = null
    private var shortsJob: Job? = null
    private var relatedJob: Job? = null
    private var cloudSyncJobs: MutableList<Job> = mutableListOf()
    private var activeCloudUid: String? = null
    private var pendingSeekAfterLoad: Double? = null
    private var initializedSelection = false
    private val trendingCache = mutableMapOf<TrendingCategory, List<TrendingVideo>>()
    private val relatedCache = mutableMapOf<String, List<TrendingVideo>>()

    init {
        viewModelScope.launch {
            repository.seedInitialQueueIfNeeded()
        }
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repository.profileFlow.collect { profile ->
                _uiState.update { it.copy(userProfile = profile) }
            }
        }
        viewModelScope.launch {
            repository.queueFlow.collect { queue ->
                _uiState.update { state ->
                    val updatedCurrent = if (!initializedSelection && queue.isNotEmpty()) {
                        initializedSelection = true
                        queue.first()
                    } else {
                        state.currentVideo
                    }
                    state.copy(queue = queue, currentVideo = updatedCurrent)
                }
            }
        }
        viewModelScope.launch {
            repository.favoritesFlow.collect { favorites ->
                _uiState.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            repository.historyFlow.collect { history ->
                _uiState.update { it.copy(history = history) }
            }
        }
        viewModelScope.launch {
            repository.searchHistoryFlow.collect { searchHistory ->
                _uiState.update { it.copy(searchHistory = searchHistory) }
            }
        }
        viewModelScope.launch {
            repository.notesFlow.collect { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
        }
        loadTrending(TrendingCategory.ALL, forceRefresh = false)
        loadShorts(forceRefresh = false)
    }

    // --- GOOGLE SIGN-IN & CLOUD FIRESTORE SYNC (Auth-Gated by UID) ---

    fun setSigningInGoogle(loading: Boolean) {
        _uiState.update { it.copy(isSigningInGoogle = loading) }
    }

    fun onGoogleUserChanged(user: FirebaseUser?, showWelcomeToast: Boolean = false) {
        if (user == null || user.uid.isBlank()) {
            stopCloudSync()
            _uiState.update {
                it.copy(
                    googleAccount = null,
                    isSigningInGoogle = false,
                    isCloudSynced = false
                )
            }
            return
        }

        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: _uiState.value.userProfile.displayName
        val handle = user.email?.substringBefore("@")?.let { "@$it" }
            ?: _uiState.value.userProfile.handle
        val photoUrl = user.photoUrl?.toString()

        val account = GoogleAccountInfo(
            uid = uid,
            displayName = displayName,
            email = user.email,
            photoUrl = photoUrl
        )
        _uiState.update {
            it.copy(
                googleAccount = account,
                isSigningInGoogle = false
            )
        }

        if (showWelcomeToast) {
            notify("Đã đăng nhập Google: $displayName")
        }

        // Start authenticated Firestore listeners strictly when UID changes
        if (activeCloudUid != uid) {
            startCloudSyncForUser(uid, displayName, handle, photoUrl)
        }
    }

    fun stopCloudSync() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
        activeCloudUid = null
        _uiState.update { it.copy(isCloudSynced = false) }
    }

    private fun startCloudSyncForUser(
        uid: String,
        googleDisplayName: String,
        googleHandle: String,
        googlePhotoUrl: String?
    ) {
        stopCloudSync()
        val sync = cloudSync ?: return
        activeCloudUid = uid

        // 1. Sync local profile with Google details if user hasn't customized or on first link
        cloudSyncJobs += viewModelScope.launch {
            repository.updateProfile(
                displayName = googleDisplayName,
                handle = googleHandle,
                avatarUri = googlePhotoUrl ?: _uiState.value.userProfile.avatarUri
            )
            sync.upsertUserProfile(googleDisplayName, googleHandle, googlePhotoUrl)
            _uiState.update { it.copy(isCloudSynced = true) }
        }

        // 2. Observe Cloud Profile
        cloudSyncJobs += viewModelScope.launch {
            sync.observeProfile(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MyTubeCloudSync", "Profile stream stopped: ${(firestoreError ?: error).message}")
                }
                .collect { cloudProfile ->
                    if (cloudProfile != null) {
                        repository.updateProfile(
                            displayName = cloudProfile.displayName,
                            handle = cloudProfile.handle,
                            avatarUri = cloudProfile.avatarUri ?: googlePhotoUrl ?: _uiState.value.userProfile.avatarUri
                        )
                    }
                }
        }

        // 3. Observe Cloud Search History
        cloudSyncJobs += viewModelScope.launch {
            sync.observeSearchHistory(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MyTubeCloudSync", "Search history stream stopped: ${(firestoreError ?: error).message}")
                }
                .collect { cloudSearches ->
                    repository.mergeCloudSearchHistory(cloudSearches)
                }
        }

        // 4. Observe Cloud Saved Videos (Favorites, Queue, History)
        cloudSyncJobs += viewModelScope.launch {
            sync.observeSavedVideos(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MyTubeCloudSync", "Saved videos stream stopped: ${(firestoreError ?: error).message}")
                }
                .collect { pairs ->
                    val favs = pairs.filter { it.first == SavedVideoBucket.FAVORITE }.map { it.second }
                    val q = pairs.filter { it.first == SavedVideoBucket.QUEUE }.map { it.second }
                    val hist = pairs.filter { it.first == SavedVideoBucket.HISTORY }.map { it.second }
                    repository.mergeCloudFavorites(favs)
                    repository.mergeCloudQueue(q)
                    repository.mergeCloudHistory(hist)
                }
        }

        // 5. Observe Cloud Notes
        cloudSyncJobs += viewModelScope.launch {
            sync.observeNotes(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MyTubeCloudSync", "Notes stream stopped: ${(firestoreError ?: error).message}")
                }
                .collect { cloudNotes ->
                    repository.mergeCloudNotes(cloudNotes)
                }
        }

        // 6. Push existing local search history & favorites up on initial link
        cloudSyncJobs += viewModelScope.launch {
            val snapshot = _uiState.value
            snapshot.searchHistory.take(15).forEach { entry ->
                sync.upsertSearchHistory(entry.query, entry.thumbnailUrl)
            }
            snapshot.favorites.take(25).forEach { fav ->
                sync.upsertSavedVideo(SavedVideoBucket.FAVORITE, fav)
            }
            snapshot.notes.take(25).forEach { note ->
                sync.upsertNote(note)
            }
        }
    }

    private fun runIfSignedIn(block: suspend (MyTubeCloudSyncRepository) -> Unit) {
        if (activeCloudUid.isNullOrBlank()) return
        val sync = cloudSync ?: return
        viewModelScope.launch {
            block(sync)
        }
    }

    // --- RELATED VIDEOS ("Tiếp theo" closely matching currently playing video) ---

    private fun loadRelatedVideos(video: VideoItem) {
        val cached = relatedCache[video.id]
        if (!cached.isNullOrEmpty()) {
            _uiState.update { it.copy(relatedVideos = cached, isLoadingRelated = false) }
            return
        }
        relatedJob?.cancel()
        relatedJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRelated = true) }
            val related = repository.fetchRelatedVideos(video)
            if (related.isNotEmpty()) {
                relatedCache[video.id] = related
            }
            _uiState.update { state ->
                if (state.currentVideo.id == video.id) {
                    state.copy(relatedVideos = related, isLoadingRelated = false)
                } else {
                    state
                }
            }
        }
    }

    fun loadTrending(category: TrendingCategory = _uiState.value.trendingCategory, forceRefresh: Boolean = false) {
        val cached = trendingCache[category]
        if (!forceRefresh && !cached.isNullOrEmpty()) {
            _uiState.update {
                it.copy(
                    trendingCategory = category,
                    trendingVideos = cached,
                    isLoadingTrending = false
                )
            }
            return
        }
        trendingJob?.cancel()
        trendingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    trendingCategory = category,
                    isLoadingTrending = true
                )
            }
            val list = repository.fetchTrendingFeed(category)
            if (list.isNotEmpty()) {
                trendingCache[category] = list
            }
            _uiState.update {
                it.copy(
                    trendingVideos = if (list.isNotEmpty()) list else cached.orEmpty(),
                    isLoadingTrending = false
                )
            }
        }
    }

    fun loadShorts(forceRefresh: Boolean = false) {
        if (!forceRefresh && _uiState.value.shortsVideos.isNotEmpty()) return
        shortsJob?.cancel()
        shortsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingShorts = true) }
            val list = repository.fetchShortsFeed()
            _uiState.update {
                it.copy(
                    shortsVideos = if (list.isNotEmpty()) list else it.shortsVideos,
                    isLoadingShorts = false
                )
            }
        }
    }

    fun playTrendingVideo(video: TrendingVideo) {
        viewModelScope.launch {
            val item = video.toVideoItem()
            val saved = repository.addVideoToQueue(item)
            runIfSignedIn { it.upsertSavedVideo(SavedVideoBucket.QUEUE, saved) }
            selectVideo(saved)
        }
    }

    fun addTrendingToQueue(video: TrendingVideo) {
        viewModelScope.launch {
            val saved = repository.addVideoToQueue(video.toVideoItem())
            runIfSignedIn { it.upsertSavedVideo(SavedVideoBucket.QUEUE, saved) }
            notify("Đã thêm vào hàng đợi phát")
        }
    }

    fun updateProfile(displayName: String, handle: String, avatarUri: String?) {
        viewModelScope.launch {
            repository.updateProfile(displayName, handle, avatarUri)
            runIfSignedIn { it.upsertUserProfile(displayName, handle, avatarUri) }
            notify("Đã cập nhật hồ sơ MyTube")
        }
    }

    fun notify(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(3000)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun updateUrlInput(value: String) {
        _uiState.update { it.copy(urlInput = value) }
    }

    fun updateSearchKeyword(value: String) {
        _uiState.update { it.copy(searchKeyword = value) }
    }

    fun updateNoteText(value: String) {
        _uiState.update { it.copy(noteText = value) }
    }

    fun setActiveTab(tab: ActiveTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setShowSettings(show: Boolean) {
        _uiState.update { it.copy(showSettings = show) }
    }

    fun setAudioDimMode(enabled: Boolean) {
        _uiState.update { it.copy(audioDimMode = enabled) }
    }

    fun addYouTubeUrl(explicitInput: String? = null) {
        val raw = explicitInput ?: _uiState.value.urlInput
        val id = extractYouTubeId(raw)
        if (id == null) {
            notify("Link YouTube chưa đúng định dạng. Hỗ trợ watch, youtu.be, shorts, live hoặc mã 11 ký tự.")
            return
        }
        val isShort = raw.contains("/shorts/", ignoreCase = true)
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingUrl = true) }
            val added = repository.resolveAndAddVideo(id, isShort = isShort)
            runIfSignedIn { it.upsertSavedVideo(SavedVideoBucket.QUEUE, added) }
            selectVideo(added)
            _uiState.update {
                it.copy(
                    urlInput = if (explicitInput == null) "" else it.urlInput,
                    isAddingUrl = false
                )
            }
            notify("Đã thêm và phát: ${added.title}")
        }
    }

    fun handleSharedText(sharedText: String) {
        val id = extractYouTubeId(sharedText)
        if (id != null) {
            addYouTubeUrl(sharedText)
        } else {
            _uiState.update { it.copy(urlInput = sharedText) }
        }
    }

    fun minimizePlayer() {
        _uiState.update { it.copy(isPlayerMinimized = true) }
    }

    fun expandPlayer() {
        _uiState.update {
            it.copy(
                hasActivePlayback = true,
                isPlayerMinimized = false
            )
        }
    }

    fun selectVideo(video: VideoItem, seekSeconds: Double? = null) {
        autoSkipJob?.cancel()
        pendingSeekAfterLoad = seekSeconds
        _uiState.update {
            it.copy(
                currentVideo = video,
                hasActivePlayback = true,
                isPlayerMinimized = false,
                playerError = null,
                isLiveStream = false,
                loopA = null,
                loopB = null,
                abEnabled = false,
                currentTime = seekSeconds ?: 0.0,
                duration = 0.0
            )
        }
        viewModelScope.launch {
            repository.recordHistory(video)
            runIfSignedIn { it.upsertSavedVideo(SavedVideoBucket.HISTORY, video) }
        }
        loadRelatedVideos(video)
    }

    fun searchYouTube(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            // Save search history immediately so it persists locally and in cloud
            repository.recordSearchHistory(trimmed)
            runIfSignedIn { it.upsertSearchHistory(trimmed, null) }

            _uiState.update {
                it.copy(
                    urlInput = trimmed,
                    isSearching = true,
                    isPlayerMinimized = true,
                    activeSearchQuery = trimmed,
                    searchResults = emptyList()
                )
            }
            val results = repository.searchVideos(trimmed)
            val firstThumb = results.firstOrNull()?.thumbnail
            if (!firstThumb.isNullOrBlank()) {
                repository.updateSearchThumbnail(trimmed, firstThumb)
                runIfSignedIn { it.upsertSearchHistory(trimmed, firstThumb) }
            }
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = results
                )
            }
            if (results.isEmpty()) {
                notify("Đang mở tìm kiếm trực tiếp trên YouTube...")
            }
        }
    }

    fun playFromSearch(video: VideoItem) {
        val activeQuery = _uiState.value.activeSearchQuery
        viewModelScope.launch {
            if (!activeQuery.isNullOrBlank()) {
                repository.updateSearchThumbnail(activeQuery, video.thumbnail)
                runIfSignedIn { it.upsertSearchHistory(activeQuery, video.thumbnail) }
            }
            val saved = repository.addVideoToQueue(video)
            runIfSignedIn { it.upsertSavedVideo(SavedVideoBucket.QUEUE, saved) }
            selectVideo(saved)
            _uiState.update {
                it.copy(
                    activeSearchQuery = null,
                    searchResults = emptyList(),
                    urlInput = ""
                )
            }
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch {
            repository.deleteSearchHistory(query)
            runIfSignedIn { it.deleteSearchHistory(query) }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            runIfSignedIn { it.clearSearchHistory() }
        }
        notify("Đã xóa lịch sử tìm kiếm")
    }

    fun clearSearchResults() {
        _uiState.update {
            it.copy(
                isSearching = false,
                activeSearchQuery = null,
                searchResults = emptyList()
            )
        }
    }

    fun removeFromQueue(videoId: String) {
        viewModelScope.launch {
            repository.removeFromQueue(videoId)
            runIfSignedIn { it.deleteSavedVideo(SavedVideoBucket.QUEUE, videoId) }
        }
    }

    fun toggleFavorite(video: VideoItem) {
        val isFav = _uiState.value.favorites.any { it.id == video.id }
        viewModelScope.launch {
            repository.toggleFavorite(video, isFav)
            runIfSignedIn { sync ->
                if (isFav) sync.deleteSavedVideo(SavedVideoBucket.FAVORITE, video.id)
                else sync.upsertSavedVideo(SavedVideoBucket.FAVORITE, video)
            }
        }
        notify(if (isFav) "Đã bỏ khỏi danh sách Yêu thích" else "Đã lưu vào Yêu thích ❤️")
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            runIfSignedIn { it.clearSavedBucket(SavedVideoBucket.HISTORY) }
        }
        notify("Đã xóa lịch sử phát")
    }

    fun addTimestampNote() {
        val state = _uiState.value
        val trimmed = state.noteText.trim()
        if (trimmed.isEmpty()) return
        val timeSec = state.currentTime.toInt()
        val note = TimestampNote(
            id = "${System.currentTimeMillis()}",
            videoId = state.currentVideo.id,
            videoTitle = state.currentVideo.title,
            time = timeSec,
            text = trimmed
        )
        viewModelScope.launch {
            repository.addNote(note)
            runIfSignedIn { it.upsertNote(note) }
        }
        _uiState.update { it.copy(noteText = "") }
        notify("Đã ghim ghi chú tại ${formatTime(timeSec)}")
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
            runIfSignedIn { it.deleteNote(noteId) }
        }
    }

    fun jumpToNote(note: TimestampNote) {
        val state = _uiState.value
        if (state.currentVideo.id == note.videoId) {
            expandPlayer()
            seekTo(note.time.toDouble())
        } else {
            val target = state.queue.firstOrNull { it.id == note.videoId }
                ?: state.favorites.firstOrNull { it.id == note.videoId }
                ?: VideoItem(
                    id = note.videoId,
                    title = note.videoTitle,
                    author = "YouTube",
                    thumbnail = "https://i.ytimg.com/vi/${note.videoId}/hqdefault.jpg",
                    addedAt = System.currentTimeMillis()
                )
            selectVideo(target, seekSeconds = note.time.toDouble())
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isPlaying) {
            youTubeController.pause()
            _uiState.update { it.copy(isPlaying = false) }
        } else {
            youTubeController.play()
            _uiState.update { it.copy(isPlaying = true) }
        }
    }

    fun seekTo(seconds: Double) {
        val clamped = seconds.coerceAtLeast(0.0)
        youTubeController.seekTo(clamped)
        _uiState.update { it.copy(currentTime = clamped) }
    }

    fun seekBy(deltaSeconds: Double) {
        val state = _uiState.value
        if (state.isLiveStream) return
        val maxDur = if (state.duration > 0.0) state.duration else Double.MAX_VALUE
        val target = (state.currentTime + deltaSeconds).coerceIn(0.0, maxDur)
        youTubeController.seekBy(deltaSeconds)
        _uiState.update { it.copy(currentTime = target) }
    }

    fun stopBackgroundPlayback() {
        youTubeController.pause()
        youTubeController.setKeepAliveInBackground(false)
        _uiState.update {
            it.copy(
                isPlaying = false,
                hasActivePlayback = false,
                isPlayerMinimized = true,
                audioDimMode = false
            )
        }
    }

    fun handleNext() {
        val state = _uiState.value
        // Prioritize YouTube-like related videos when available!
        val related = state.relatedVideos
        if (related.isNotEmpty()) {
            val pick = if (state.shuffle && related.size > 1) {
                related.random()
            } else {
                related.first()
            }
            playTrendingVideo(pick)
            return
        }

        val q = state.queue
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.id == state.currentVideo.id }
        val nextIdx = if (state.shuffle && q.size > 1) {
            q.indices.filter { it != idx }.random()
        } else {
            if (idx == -1) 0 else (idx + 1) % q.size
        }
        selectVideo(q[nextIdx])
    }

    fun handlePrevious() {
        val state = _uiState.value
        val hist = state.history
        val histIdx = hist.indexOfFirst { it.id == state.currentVideo.id }
        if (histIdx >= 0 && histIdx + 1 < hist.size) {
            selectVideo(hist[histIdx + 1])
            return
        }

        val q = state.queue
        if (q.isEmpty()) return
        val idx = q.indexOfFirst { it.id == state.currentVideo.id }
        val prevIdx = if (idx <= 0) q.lastIndex else idx - 1
        selectVideo(q[prevIdx])
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeatMode() {
        _uiState.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setPlaybackRate(rate: Float) {
        _uiState.update { it.copy(playbackRate = rate) }
    }

    fun setVolume(vol: Int) {
        val clamped = vol.coerceIn(0, 100)
        _uiState.update {
            it.copy(volume = clamped, isMuted = if (clamped > 0 && it.isMuted) false else it.isMuted)
        }
    }

    fun toggleMute() {
        _uiState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun setLoopPointA() {
        val sec = _uiState.value.currentTime.toInt()
        _uiState.update { it.copy(loopA = sec) }
        notify("Đặt điểm A tại ${formatTime(sec)}")
    }

    fun setLoopPointB() {
        val state = _uiState.value
        val sec = state.currentTime.toInt()
        val enableNow = state.loopA != null && sec > state.loopA
        _uiState.update { it.copy(loopB = sec, abEnabled = enableNow || it.abEnabled) }
        notify("Đặt điểm B tại ${formatTime(sec)}")
    }

    fun toggleAbLoop() {
        val state = _uiState.value
        if (state.abEnabled) {
            _uiState.update { it.copy(abEnabled = false, loopA = null, loopB = null) }
        } else if (state.loopA != null && state.loopB != null && state.loopB > state.loopA) {
            _uiState.update { it.copy(abEnabled = true) }
        } else {
            notify("Hãy chọn điểm A nhỏ hơn điểm B")
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalSec = minutes * 60
        _uiState.update { it.copy(sleepSeconds = totalSec) }
        notify("Hẹn tắt nhạc sau $minutes phút")
        sleepTimerJob = viewModelScope.launch {
            while (_uiState.value.sleepSeconds > 0) {
                delay(1000)
                val next = _uiState.value.sleepSeconds - 1
                if (next <= 0) {
                    _uiState.update { it.copy(sleepSeconds = 0, isPlaying = false) }
                    youTubeController.pause()
                    notify("Đã hết giờ hẹn, MyTube tự động tạm dừng phát nhạc.")
                    break
                } else {
                    _uiState.update { it.copy(sleepSeconds = next) }
                }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepSeconds = 0) }
    }

    fun onPlayerReady() {
        _uiState.update { it.copy(playerError = null) }
        val seekTarget = pendingSeekAfterLoad
        if (seekTarget != null) {
            pendingSeekAfterLoad = null
            viewModelScope.launch {
                delay(700)
                seekTo(seekTarget)
            }
        }
    }

    fun onPlayingChanged(playing: Boolean) {
        _uiState.update {
            it.copy(
                isPlaying = playing,
                playerError = if (playing) null else it.playerError
            )
        }
        if (playing) {
            val seekTarget = pendingSeekAfterLoad
            if (seekTarget != null) {
                pendingSeekAfterLoad = null
                seekTo(seekTarget)
            }
        }
    }

    fun onPlaybackProgress(currentSec: Double, durationSec: Double) {
        val state = _uiState.value
        val isLive = durationSec > 86400.0 || currentSec > 86400.0
        val cleanCurrent = if (isLive || !currentSec.isFinite() || currentSec < 0) 0.0 else currentSec
        val cleanDuration = if (isLive || !durationSec.isFinite() || durationSec <= 0) 0.0 else durationSec

        _uiState.update {
            it.copy(
                isLiveStream = isLive,
                currentTime = cleanCurrent,
                duration = if (isLive) 0.0 else if (cleanDuration > 0.0) cleanDuration else it.duration
            )
        }
        val a = state.loopA
        val b = state.loopB
        if (!isLive && state.abEnabled && a != null && b != null && b > a && cleanCurrent >= b.toDouble()) {
            seekTo(a.toDouble())
        }
    }

    fun onPlaybackEnded() {
        val state = _uiState.value
        when (state.repeatMode) {
            RepeatMode.ONE -> {
                seekTo(0.0)
                youTubeController.play()
                _uiState.update { it.copy(isPlaying = true) }
            }
            RepeatMode.ALL -> handleNext()
            RepeatMode.OFF -> _uiState.update { it.copy(isPlaying = false) }
        }
    }

    fun onYouTubeError(code: Int) {
        val msg = when (code) {
            2 -> "Mã video YouTube không hợp lệ."
            5 -> "Lỗi trình phát HTML5 trên thiết bị."
            100 -> "Video đã bị xóa hoặc đặt ở chế độ riêng tư."
            101, 150, 153 -> "Chủ sở hữu video hạn chế phát nhúng ngoài YouTube. Hãy thử đổi máy chủ nhúng hoặc mở trực tiếp."
            else -> "Không thể phát trực tiếp video này (mã $code)."
        }
        _uiState.update { it.copy(playerError = msg, isPlaying = false) }
        autoSkipJob?.cancel()
        if (_uiState.value.settings.autoSkipError && code in setOf(100, 101, 150)) {
            autoSkipJob = viewModelScope.launch {
                delay(3500)
                handleNext()
            }
        }
    }

    fun setTheme(themeId: ThemeId) {
        viewModelScope.launch {
            repository.setTheme(themeId)
        }
        notify("Đã đổi chủ đề: ${themeId.displayName}")
    }

    fun setQuality(quality: QualityId) {
        viewModelScope.launch {
            repository.setQuality(quality)
        }
        notify("Đã cập nhật chất lượng ưu tiên")
    }

    fun toggleNoCookie() {
        val next = !_uiState.value.settings.useNoCookie
        viewModelScope.launch {
            repository.setUseNoCookie(next)
        }
        _uiState.update { it.copy(playerError = null) }
    }

    fun toggleAutoSkipError() {
        val next = !_uiState.value.settings.autoSkipError
        viewModelScope.launch {
            repository.setAutoSkipError(next)
        }
    }

    suspend fun buildBackupJson(): String {
        val state = _uiState.value
        return repository.exportBackupJson(
            queue = state.queue,
            favorites = state.favorites,
            notes = state.notes
        )
    }

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val ok = repository.importBackupJson(jsonText)
            notify(
                if (ok) "Khôi phục danh sách phát thành công!"
                else "Tệp sao lưu không hợp lệ."
            )
        }
    }
}
