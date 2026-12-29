package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.ContentScale
import com.example.R
import com.example.data.model.ActiveTab
import com.example.data.model.LocalTrack
import com.example.data.model.PlaybackMode
import com.example.data.model.VideoItem
import com.example.data.model.extractYouTubeId
import com.example.ui.components.AmoledDimOverlay
import com.example.ui.components.MyTubeAtmosphereBackground
import com.example.ui.components.MyTubeTextField
import com.example.ui.components.PlaybackToolsBottomSheet
import com.example.ui.components.SettingsDialog
import com.example.ui.components.YouTubeFeedSection
import com.example.ui.components.YouTubeWatchSection
import com.example.ui.player.InAppYouTubeSearchWebView
import com.example.ui.theme.AmberTimer
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.MyTubeTheme
import com.example.ui.theme.RoseSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class NavDestination(
    val tab: ActiveTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(ActiveTab.QUEUE, R.string.tab_queue, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(ActiveTab.FAVORITES, R.string.tab_favorites, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    NavDestination(ActiveTab.HISTORY, R.string.tab_history, Icons.Filled.History, Icons.Outlined.History),
    NavDestination(ActiveTab.LOCAL, R.string.tab_local, Icons.Filled.Folder, Icons.Outlined.FolderOpen),
    NavDestination(ActiveTab.NOTES, R.string.tab_notes, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder)
)

@Composable
fun MyTubeApp(
    viewModel: MyTubeViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var searchExpanded by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = searchExpanded || state.activeSearchQuery != null) {
        if (state.activeSearchQuery != null) {
            viewModel.clearSearchResults()
        }
        searchExpanded = false
    }

    val localMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val tracks = uris.map { uri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val displayName = resolveDisplayName(context, uri)
            val mimeType = context.contentResolver.getType(uri) ?: ""
            val isVideo = mimeType.startsWith("video/") ||
                displayName.endsWith(".mp4", true) ||
                displayName.endsWith(".mkv", true) ||
                displayName.endsWith(".webm", true)
            LocalTrack(
                id = UUID.randomUUID().toString(),
                name = displayName,
                uriString = uri.toString(),
                isVideo = isVideo
            )
        }
        viewModel.addLocalTracks(tracks)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = viewModel.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
                viewModel.notify("Đã xuất tệp sao lưu danh sách phát (.json)")
            } catch (_: Exception) {
                viewModel.notify("Không thể lưu tệp sao lưu.")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (content != null) {
                viewModel.importBackupJson(content)
            } else {
                viewModel.notify("Tệp sao lưu không hợp lệ.")
            }
        }
    }

    val openExternalUrl: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            viewModel.notify("Không tìm thấy trình duyệt hoặc ứng dụng YouTube.")
        }
    }

    val handleSmartQuerySubmit: () -> Unit = {
        val raw = state.urlInput.trim()
        focusManager.clearFocus()
        keyboardController?.hide()
        if (raw.isNotEmpty()) {
            val ytId = extractYouTubeId(raw)
            if (ytId != null) {
                viewModel.addYouTubeUrl(raw)
                searchExpanded = false
            } else {
                viewModel.searchYouTube(raw)
            }
        }
    }

    MyTubeTheme(themeId = state.settings.themeId) {
        val palette = LocalMyTubePalette.current

        Box(modifier = Modifier.fillMaxSize()) {
            MyTubeAtmosphereBackground {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWide = maxWidth >= 840.dp

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (isWide) {
                            NavigationRail(
                                containerColor = palette.headerBg,
                                contentColor = palette.textPrimary,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                NAV_DESTINATIONS.forEach { dest ->
                                    val selected = state.activeTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.setActiveTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = palette.accentText,
                                            selectedTextColor = palette.textPrimary,
                                            unselectedIconColor = palette.textMuted,
                                            unselectedTextColor = palette.textMuted,
                                            indicatorColor = palette.accentBg.copy(alpha = 0.18f)
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${dest.tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            // Minimal YouTube Top Bar
                            YouTubeTopBar(
                                searchExpanded = searchExpanded,
                                query = state.urlInput,
                                isAddingUrl = state.isAddingUrl || state.isSearching,
                                sleepSeconds = state.sleepSeconds,
                                onQueryChange = viewModel::updateUrlInput,
                                onToggleSearch = {
                                    if (searchExpanded) {
                                        viewModel.clearSearchResults()
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                    searchExpanded = !searchExpanded
                                },
                                onSubmitQuery = handleSmartQuerySubmit,
                                onOpenDimMode = { viewModel.setAudioDimMode(true) },
                                onOpenSettings = { viewModel.setShowSettings(true) }
                            )

                            if (state.activeSearchQuery != null) {
                                SearchResultsPanel(
                                    query = state.activeSearchQuery ?: "",
                                    isSearching = state.isSearching,
                                    results = state.searchResults,
                                    onSelectVideo = { video ->
                                        viewModel.playFromSearch(video)
                                        searchExpanded = false
                                    },
                                    onSelectVideoId = { videoId ->
                                        viewModel.clearSearchResults()
                                        viewModel.addYouTubeUrl(videoId)
                                        searchExpanded = false
                                    },
                                    onClose = {
                                        viewModel.clearSearchResults()
                                        searchExpanded = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else if (isWide) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(0.62f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        YouTubeWatchSection(
                                            state = state,
                                            youTubeController = viewModel.youTubeController,
                                            localController = viewModel.localController,
                                            isWideLayout = true,
                                            onPlayerReady = viewModel::onPlayerReady,
                                            onPlayingChanged = viewModel::onPlayingChanged,
                                            onProgress = viewModel::onPlaybackProgress,
                                            onEnded = viewModel::onPlaybackEnded,
                                            onYouTubeError = viewModel::onYouTubeError,
                                            onLocalError = viewModel::onLocalError,
                                            onToggleNoCookie = viewModel::toggleNoCookie,
                                            onOpenOnYouTube = { id ->
                                                openExternalUrl("https://www.youtube.com/watch?v=$id")
                                            },
                                            onToggleFavorite = { viewModel.toggleFavorite(state.currentVideo) },
                                            onSeek = viewModel::seekTo,
                                            onToggleShuffle = viewModel::toggleShuffle,
                                            onPrevious = viewModel::handlePrevious,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onNext = viewModel::handleNext,
                                            onCycleRepeat = viewModel::cycleRepeatMode,
                                            onOpenToolsSheet = { showToolsSheet = true },
                                            onOpenNotesTab = { viewModel.setActiveTab(ActiveTab.NOTES) },
                                            onOpenLocalFiles = {
                                                localMediaPicker.launch(arrayOf("audio/*", "video/*"))
                                            }
                                        )
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(0.38f)
                                            .verticalScroll(rememberScrollState())
                                    ) {
                                        YouTubeFeedSection(
                                            state = state,
                                            onSelectVideo = { viewModel.selectVideo(it) },
                                            onRemoveFromQueue = viewModel::removeFromQueue,
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onClearHistory = viewModel::clearHistory,
                                            onPickLocalFiles = {
                                                localMediaPicker.launch(arrayOf("audio/*", "video/*"))
                                            },
                                            onSelectLocalTrack = viewModel::selectLocalTrack,
                                            onRemoveLocalTrack = viewModel::removeLocalTrack,
                                            onNoteTextChange = viewModel::updateNoteText,
                                            onAddNote = viewModel::addTimestampNote,
                                            onJumpToNote = viewModel::jumpToNote,
                                            onDeleteNote = viewModel::deleteNote
                                        )
                                    }
                                }
                            } else {
                                // Mobile YouTube Layout: Scrollable Watch + Up-Next Feed + Bottom NavigationBar
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    YouTubeWatchSection(
                                        state = state,
                                        youTubeController = viewModel.youTubeController,
                                        localController = viewModel.localController,
                                        isWideLayout = false,
                                        onPlayerReady = viewModel::onPlayerReady,
                                        onPlayingChanged = viewModel::onPlayingChanged,
                                        onProgress = viewModel::onPlaybackProgress,
                                        onEnded = viewModel::onPlaybackEnded,
                                        onYouTubeError = viewModel::onYouTubeError,
                                        onLocalError = viewModel::onLocalError,
                                        onToggleNoCookie = viewModel::toggleNoCookie,
                                        onOpenOnYouTube = { id ->
                                            openExternalUrl("https://www.youtube.com/watch?v=$id")
                                        },
                                        onToggleFavorite = { viewModel.toggleFavorite(state.currentVideo) },
                                        onSeek = viewModel::seekTo,
                                        onToggleShuffle = viewModel::toggleShuffle,
                                        onPrevious = viewModel::handlePrevious,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::handleNext,
                                        onCycleRepeat = viewModel::cycleRepeatMode,
                                        onOpenToolsSheet = { showToolsSheet = true },
                                        onOpenNotesTab = { viewModel.setActiveTab(ActiveTab.NOTES) },
                                        onOpenLocalFiles = {
                                            localMediaPicker.launch(arrayOf("audio/*", "video/*"))
                                        }
                                    )

                                    YouTubeFeedSection(
                                        state = state,
                                        onSelectVideo = { viewModel.selectVideo(it) },
                                        onRemoveFromQueue = viewModel::removeFromQueue,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onClearHistory = viewModel::clearHistory,
                                        onPickLocalFiles = {
                                            localMediaPicker.launch(arrayOf("audio/*", "video/*"))
                                        },
                                        onSelectLocalTrack = viewModel::selectLocalTrack,
                                        onRemoveLocalTrack = viewModel::removeLocalTrack,
                                        onNoteTextChange = viewModel::updateNoteText,
                                        onAddNote = viewModel::addTimestampNote,
                                        onJumpToNote = viewModel::jumpToNote,
                                        onDeleteNote = viewModel::deleteNote
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                // Clean YouTube Bottom Navigation Bar
                                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                                NavigationBar(
                                    containerColor = palette.headerBg,
                                    contentColor = palette.textPrimary,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    NAV_DESTINATIONS.forEach { dest ->
                                        val selected = state.activeTab == dest.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.setActiveTab(dest.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = palette.textPrimary,
                                                selectedTextColor = palette.textPrimary,
                                                unselectedIconColor = palette.textMuted,
                                                unselectedTextColor = palette.textMuted,
                                                indicatorColor = palette.cardBg
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${dest.tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Playback Tools Bottom Sheet (Volume, Speed, Sleep Timer, A-B Loop)
            if (showToolsSheet) {
                PlaybackToolsBottomSheet(
                    state = state,
                    onVolumeChange = viewModel::setVolume,
                    onToggleMute = viewModel::toggleMute,
                    onSelectRate = viewModel::setPlaybackRate,
                    onStartSleepTimer = viewModel::startSleepTimer,
                    onCancelSleepTimer = viewModel::cancelSleepTimer,
                    onSetLoopA = viewModel::setLoopPointA,
                    onSetLoopB = viewModel::setLoopPointB,
                    onToggleAbLoop = viewModel::toggleAbLoop,
                    onDismiss = { showToolsSheet = false }
                )
            }

            // AMOLED Audio Dimmer Overlay
            AnimatedVisibility(
                visible = state.audioDimMode,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                AmoledDimOverlay(
                    title = if (state.playbackMode == PlaybackMode.YOUTUBE) {
                        state.currentVideo.title
                    } else {
                        state.currentLocal?.name ?: stringResource(R.string.label_offline_playing)
                    },
                    currentTime = state.currentTime,
                    duration = state.duration,
                    sleepSeconds = state.sleepSeconds,
                    isPlaying = state.isPlaying,
                    onPrevious = viewModel::handlePrevious,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::handleNext,
                    onDismiss = { viewModel.setAudioDimMode(false) }
                )
            }

            // Settings Modal
            if (state.showSettings) {
                SettingsDialog(
                    settings = state.settings,
                    onSelectTheme = viewModel::setTheme,
                    onSelectQuality = viewModel::setQuality,
                    onToggleNoCookie = viewModel::toggleNoCookie,
                    onToggleAutoSkipError = viewModel::toggleAutoSkipError,
                    onExportBackup = {
                        val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportBackupLauncher.launch("MyTube-Backup-$dateTag.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onDismiss = { viewModel.setShowSettings(false) }
                )
            }

            // Floating Toast Pill
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 72.dp)
            ) {
                state.toastMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.toastBg,
                        contentColor = Color.White,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = RoseSoft,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YouTubeTopBar(
    searchExpanded: Boolean,
    query: String,
    isAddingUrl: Boolean,
    sleepSeconds: Int,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSubmitQuery: () -> Unit,
    onOpenDimMode: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalMyTubePalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.headerBg)
            .statusBarsPadding()
    ) {
        if (searchExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier.testTag("close_search_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textPrimary
                    )
                }
                MyTubeTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = stringResource(R.string.placeholder_search_or_paste),
                    imeAction = ImeAction.Search,
                    onImeAction = onSubmitQuery,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("youtube_url_input")
                )
                IconButton(
                    onClick = onSubmitQuery,
                    enabled = !isAddingUrl,
                    modifier = Modifier.testTag("play_url_button")
                ) {
                    if (isAddingUrl) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.accentText
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.action_play_now),
                            tint = palette.textPrimary
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Iconic YouTube-style Red Play Pill
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFFFF0033)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier.testTag("open_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search_or_add),
                            tint = palette.textPrimary
                        )
                    }

                    IconButton(
                        onClick = onOpenDimMode,
                        modifier = Modifier.testTag("open_dim_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.action_background_audio),
                            tint = if (sleepSeconds > 0) AmberTimer else palette.textPrimary
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                            tint = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String {
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
    } catch (_: Exception) {
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "Tệp ngoại tuyến"
}

@Composable
private fun SearchResultsPanel(
    query: String,
    isSearching: Boolean,
    results: List<VideoItem>,
    onSelectVideo: (VideoItem) -> Unit,
    onSelectVideoId: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    var useWebYouTubeSearch by remember(query) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kết quả: \"$query\"",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = { useWebYouTubeSearch = !useWebYouTubeSearch },
                modifier = Modifier.testTag("toggle_web_search_button")
            ) {
                Text(
                    text = if (useWebYouTubeSearch) "Danh sách gọn" else "Web YouTube",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentText
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("close_search_results_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = palette.textPrimary
                )
            }
        }

        if (isSearching && !useWebYouTubeSearch) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = palette.accentBg)
            }
        } else if (useWebYouTubeSearch || results.isEmpty()) {
            // Directly load m.youtube.com/results inside MyTube's own WebView (NEVER launches Chrome!)
            InAppYouTubeSearchWebView(
                query = query,
                onSelectVideoId = onSelectVideoId,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                results.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectVideo(item) }
                            .padding(vertical = 6.dp)
                            .testTag("search_result_${item.id}"),
                        verticalAlignment = Alignment.Top
                    ) {
                        AsyncImage(
                            model = item.thumbnail,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(136.dp)
                                .height(76.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.author,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
