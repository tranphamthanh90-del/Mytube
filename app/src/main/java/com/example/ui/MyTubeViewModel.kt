package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MyTubeDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.model.ActiveTab
import com.example.data.model.AppSettings
import com.example.data.model.DefaultCatalog
import com.example.data.model.LocalTrack
import com.example.data.model.PlaybackMode
import com.example.data.model.QualityId
import com.example.data.model.RepeatMode
import com.example.data.model.ThemeId
import com.example.data.model.TimestampNote
import com.example.data.model.VideoItem
import com.example.data.model.extractYouTubeId
import com.example.data.model.formatTime
import com.example.data.remote.YouTubeOEmbedClient
import com.example.data.repository.MyTubeRepository
import com.example.ui.player.LocalPlayerController
import com.example.ui.player.YouTubePlayerController
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyTubeUiState(
    val settings: AppSettings = AppSettings(),
    val queue: List<VideoItem> = DefaultCatalog.initialVideos(),
    val favorites: List<VideoItem> = emptyList(),
    val history: List<VideoItem> = emptyList(),
    val notes: List<TimestampNote> = emptyList(),
    val localTracks: List<LocalTrack> = emptyList(),
    val playbackMode: PlaybackMode = PlaybackMode.YOUTUBE,
    val currentVideo: VideoItem = DefaultCatalog.initialVideos().first(),
    val currentLocal: LocalTrack? = null,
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
    val activeTab: ActiveTab = ActiveTab.QUEUE,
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

    val youTubeController = YouTubePlayerController()
    val localController = LocalPlayerController()

    private val _uiState = MutableStateFlow(MyTubeUiState())
    val uiState: StateFlow<MyTubeUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var autoSkipJob: Job? = null
    private var pendingSeekAfterLoad: Double? = null
    private var initializedSelection = false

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
            repository.notesFlow.collect { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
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
        viewModelScope.launch {
            _uiState.update { it.copy(isAddingUrl = true) }
            val added = repository.resolveAndAddVideo(id)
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

    fun selectVideo(video: VideoItem, seekSeconds: Double? = null) {
        autoSkipJob?.cancel()
        localController.pause()
        pendingSeekAfterLoad = seekSeconds
        _uiState.update {
            it.copy(
                playbackMode = PlaybackMode.YOUTUBE,
                currentVideo = video,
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
        }
    }

    fun searchYouTube(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    activeSearchQuery = trimmed,
                    searchResults = emptyList()
                )
            }
            val results = repository.searchVideos(trimmed)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = results
                )
            }
            if (results.isEmpty()) {
                notify("Không tìm thấy video phù hợp. Hãy thử từ khóa khác.")
            }
        }
    }

    fun playFromSearch(video: VideoItem) {
        viewModelScope.launch {
            val saved = repository.addVideoToQueue(video)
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
        }
    }

    fun toggleFavorite(video: VideoItem) {
        val isFav = _uiState.value.favorites.any { it.id == video.id }
        viewModelScope.launch {
            repository.toggleFavorite(video, isFav)
        }
        notify(if (isFav) "Đã bỏ khỏi danh sách Yêu thích" else "Đã lưu vào Yêu thích ❤️")
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
        notify("Đã xóa lịch sử phát")
    }

    fun addLocalTracks(tracks: List<LocalTrack>) {
        if (tracks.isEmpty()) return
        youTubeController.pause()
        _uiState.update { state ->
            state.copy(
                localTracks = tracks + state.localTracks,
                playbackMode = PlaybackMode.LOCAL,
                currentLocal = tracks.first(),
                activeTab = ActiveTab.LOCAL,
                playerError = null,
                loopA = null,
                loopB = null,
                abEnabled = false
            )
        }
        notify("Đã mở ${tracks.size} tệp ngoại tuyến trên máy")
    }

    fun selectLocalTrack(track: LocalTrack) {
        youTubeController.pause()
        _uiState.update {
            it.copy(
                playbackMode = PlaybackMode.LOCAL,
                currentLocal = track,
                playerError = null,
                loopA = null,
                loopB = null,
                abEnabled = false
            )
        }
    }

    fun removeLocalTrack(trackId: String) {
        _uiState.update { state ->
            val updated = state.localTracks.filterNot { it.id == trackId }
            val nextCurrent = if (state.currentLocal?.id == trackId) updated.firstOrNull() else state.currentLocal
            state.copy(localTracks = updated, currentLocal = nextCurrent)
        }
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
        }
        _uiState.update { it.copy(noteText = "") }
        notify("Đã ghim ghi chú tại ${formatTime(timeSec)}")
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
        }
    }

    fun jumpToNote(note: TimestampNote) {
        val state = _uiState.value
        if (state.playbackMode == PlaybackMode.YOUTUBE && state.currentVideo.id == note.videoId) {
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
        if (state.playbackMode == PlaybackMode.YOUTUBE) {
            if (state.isPlaying) {
                youTubeController.pause()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                youTubeController.play()
                _uiState.update { it.copy(isPlaying = true) }
            }
        } else {
            if (localController.isPlaying()) {
                localController.pause()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                localController.play()
                _uiState.update { it.copy(isPlaying = true) }
            }
        }
    }

    fun seekTo(seconds: Double) {
        val clamped = seconds.coerceAtLeast(0.0)
        if (_uiState.value.playbackMode == PlaybackMode.YOUTUBE) {
            youTubeController.seekTo(clamped)
        } else {
            localController.seekTo(clamped)
        }
        _uiState.update { it.copy(currentTime = clamped) }
    }

    fun handleNext() {
        val state = _uiState.value
        if (state.playbackMode == PlaybackMode.LOCAL) {
            val list = state.localTracks
            val cur = state.currentLocal ?: return
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == cur.id }
            val nextIdx = if (state.shuffle && list.size > 1) {
                list.indices.filter { it != idx }.random()
            } else {
                (idx + 1) % list.size
            }
            selectLocalTrack(list[nextIdx])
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
        if (state.playbackMode == PlaybackMode.LOCAL) {
            val list = state.localTracks
            val cur = state.currentLocal ?: return
            if (list.isEmpty()) return
            val idx = list.indexOfFirst { it.id == cur.id }
            val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
            selectLocalTrack(list[prevIdx])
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
                    localController.pause()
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
                if (state.playbackMode == PlaybackMode.YOUTUBE) {
                    youTubeController.play()
                } else {
                    localController.play()
                }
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

    fun onLocalError(message: String) {
        _uiState.update { it.copy(playerError = message, isPlaying = false) }
        notify(message)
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
