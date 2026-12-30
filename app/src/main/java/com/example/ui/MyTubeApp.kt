package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SmartDisplay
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ActiveTab
import com.example.data.model.VideoItem
import com.example.data.model.extractYouTubeId
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogleAccount
import com.example.ui.components.AmoledDimOverlay
import com.example.ui.components.DoubleTapSeekFeedbackOverlay
import com.example.ui.components.FullscreenPlayerHudOverlay
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MyTubeAtmosphereBackground
import com.example.ui.components.MyTubeTextField
import com.example.ui.components.PlaybackToolsBottomSheet
import com.example.ui.components.QueueUpNextSection
import com.example.ui.components.RelatedUpNextSection
import com.example.ui.components.SettingsDialog
import com.example.ui.components.YouTubeHomeTrendingScreen
import com.example.ui.components.YouTubePlayerErrorOverlay
import com.example.ui.components.YouTubeProfileYouScreen
import com.example.ui.components.YouTubeSearchHistoryPanel
import com.example.ui.components.YouTubeShortsScreen
import com.example.ui.components.YouTubeWatchControls
import com.example.ui.player.InAppYouTubeSearchWebView
import com.example.ui.player.YouTubeWebPlayer
import com.example.ui.theme.AmberTimer
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.MyTubeTheme
import com.example.ui.theme.RoseSoft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class NavDestination(
    val tab: ActiveTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(ActiveTab.HOME, R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(ActiveTab.SHORTS, R.string.tab_shorts, Icons.Filled.SmartDisplay, Icons.Outlined.SmartDisplay),
    NavDestination(ActiveTab.QUEUE, R.string.tab_queue_list, Icons.AutoMirrored.Filled.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic),
    NavDestination(ActiveTab.YOU, R.string.tab_you, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
)

@Composable
fun MyTubeApp(
    viewModel: MyTubeViewModel,
    isInPipMode: Boolean = false,
    isFullscreen: Boolean = false,
    isLandscapeOrientation: Boolean = false,
    onEnterPip: () -> Unit = {},
    onEnterFullscreen: () -> Unit = {},
    onExitFullscreen: () -> Unit = {},
    onToggleOrientation: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Observe real FirebaseAuth state + attempt silent Google auto sign-in on startup
    DisposableEffect(Unit) {
        val auth = try {
            Firebase.auth
        } catch (_: Exception) {
            null
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            viewModel.onGoogleUserChanged(firebaseAuth.currentUser, showWelcomeToast = false)
        }
        auth?.addAuthStateListener(listener)
        onDispose {
            auth?.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        try {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    viewModel.onGoogleUserChanged(user, showWelcomeToast = false)
                },
                onUnauthenticated = {
                    // Stay cleanly in local browsing mode until user taps Sign in with Google
                },
                scope = scope
            )
        } catch (_: Exception) {
        }
    }

    val handleGoogleSignIn: () -> Unit = {
        viewModel.setSigningInGoogle(true)
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { user ->
                viewModel.onGoogleUserChanged(user, showWelcomeToast = true)
            },
            onAuthError = { msg ->
                viewModel.setSigningInGoogle(false)
                viewModel.notify(msg)
            },
            scope = scope,
            onAuthCancelled = {
                viewModel.setSigningInGoogle(false)
            }
        )
    }

    val handleGoogleSignOut: () -> Unit = {
        signOutGoogleAccount(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = {
                viewModel.stopCloudSync()
            },
            onSignOutComplete = {
                viewModel.onGoogleUserChanged(null)
                viewModel.notify("Đã đăng xuất tài khoản Google")
            }
        )
    }

    var searchExpanded by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }

    // Single persistent player geometry anchors (prevents WebView reload/pause across Expanded <-> MiniPlayer <-> PiP)
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var expandedVideoRect by remember { mutableStateOf(Rect.Zero) }
    var miniVideoRect by remember { mutableStateOf(Rect.Zero) }
    var swipeDragOffsetPx by remember { mutableFloatStateOf(0f) }

    // Double-tap seek feedback (+10s / -10s stacking like YouTube)
    var seekOverlayDelta by remember { mutableIntStateOf(0) }
    var seekOverlayForward by remember { mutableStateOf(true) }
    var seekOverlayTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(seekOverlayTick) {
        if (seekOverlayTick > 0) {
            delay(850)
            seekOverlayDelta = 0
        }
    }

    val triggerDoubleTapSeek: (Double) -> Unit = { delta ->
        if (!state.isLiveStream) {
            viewModel.seekBy(delta)
            val forward = delta > 0
            val deltaInt = delta.toInt()
            if (seekOverlayDelta != 0 && seekOverlayForward == forward) {
                seekOverlayDelta += deltaInt
            } else {
                seekOverlayForward = forward
                seekOverlayDelta = deltaInt
            }
            seekOverlayTick++
        }
    }

    // Auto-hiding Fullscreen HUD state
    var showFullscreenHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isFullscreen) {
        if (isFullscreen) {
            showFullscreenHud = true
            hudInteractionTick++
        }
    }

    LaunchedEffect(isFullscreen, showFullscreenHud, hudInteractionTick, state.isPlaying) {
        if (isFullscreen && showFullscreenHud && state.isPlaying) {
            delay(3500)
            showFullscreenHud = false
        }
    }

    val fullBleedPlayer = isInPipMode || isFullscreen
    val showExpandedPlayer = state.hasActivePlayback &&
        !fullBleedPlayer &&
        !state.isPlayerMinimized &&
        !searchExpanded &&
        state.activeSearchQuery == null
    val showMiniPlayer = state.hasActivePlayback && !fullBleedPlayer && !showExpandedPlayer

    BackHandler(enabled = !isInPipMode && isFullscreen) {
        onExitFullscreen()
    }

    BackHandler(enabled = !fullBleedPlayer && (searchExpanded || state.activeSearchQuery != null || showExpandedPlayer)) {
        if (state.activeSearchQuery != null) {
            viewModel.clearSearchResults()
        } else if (searchExpanded) {
            viewModel.updateUrlInput("")
            searchExpanded = false
        } else if (showExpandedPlayer) {
            viewModel.minimizePlayer()
        }
    }

    // Zero-permission Android Photo Picker for Profile Avatar
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            viewModel.updateProfile(
                displayName = state.userProfile.displayName,
                handle = state.userProfile.handle,
                avatarUri = uri.toString()
            )
        }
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
                viewModel.clearSearchResults()
                viewModel.addYouTubeUrl(raw)
                searchExpanded = false
            } else {
                viewModel.searchYouTube(raw)
            }
        }
    }

    val handleSelectTab: (ActiveTab) -> Unit = { tab ->
        viewModel.setActiveTab(tab)
        if (state.activeSearchQuery != null || searchExpanded) {
            viewModel.clearSearchResults()
            searchExpanded = false
        }
        if (showExpandedPlayer) {
            viewModel.minimizePlayer()
        }
    }

    val effectiveNavAvatar = state.userProfile.avatarUri ?: state.googleAccount?.photoUrl

    MyTubeTheme(themeId = state.settings.themeId) {
        val palette = LocalMyTubePalette.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (fullBleedPlayer) Color.Black else Color.Transparent)
                .onGloballyPositioned { coords ->
                    rootBounds = coords.boundsInRoot()
                }
        ) {
            // LAYER 1: Full App Chrome (hidden in PiP & Fullscreen so only full-bleed video is shown)
            if (!fullBleedPlayer) {
                MyTubeAtmosphereBackground {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isWide = maxWidth >= 840.dp
                        val playerCorner = if (isWide) RoundedCornerShape(14.dp) else RoundedCornerShape(0.dp)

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
                                        val selected = state.activeTab == dest.tab && !showExpandedPlayer
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { handleSelectTab(dest.tab) },
                                            icon = {
                                                NavTabIcon(
                                                    dest = dest,
                                                    selected = selected,
                                                    avatarUri = effectiveNavAvatar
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
                                // YouTube-style Top Bar with "MyTube" + "by Mr. Thành"
                                YouTubeTopBar(
                                    searchExpanded = searchExpanded,
                                    query = state.urlInput,
                                    isAddingUrl = state.isAddingUrl || state.isSearching,
                                    sleepSeconds = state.sleepSeconds,
                                    showPipAction = state.hasActivePlayback,
                                    onQueryChange = { newText ->
                                        viewModel.updateUrlInput(newText)
                                        if (state.activeSearchQuery != null && newText != state.activeSearchQuery) {
                                            viewModel.clearSearchResults()
                                        }
                                    },
                                    onToggleSearch = {
                                        if (searchExpanded) {
                                            viewModel.clearSearchResults()
                                            viewModel.updateUrlInput("")
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            searchExpanded = false
                                        } else {
                                            if (showExpandedPlayer) {
                                                viewModel.minimizePlayer()
                                            }
                                            searchExpanded = true
                                        }
                                    },
                                    onSubmitQuery = handleSmartQuerySubmit,
                                    onEnterPip = onEnterPip,
                                    onOpenDimMode = { viewModel.setAudioDimMode(true) },
                                    onOpenSettings = { viewModel.setShowSettings(true) }
                                )

                                if (showExpandedPlayer) {
                                    // EXPANDED WATCH MODE (Mobile & Tablet)
                                    if (isWide) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(16f / 9f)
                                                        .clip(playerCorner)
                                                        .background(Color.Black)
                                                        .onGloballyPositioned { coords ->
                                                            val r = coords.boundsInRoot()
                                                            if (r.width > 0f && r.height > 0f) {
                                                                expandedVideoRect = r
                                                            }
                                                        }
                                                )

                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .verticalScroll(rememberScrollState())
                                                ) {
                                                    YouTubeWatchControls(
                                                        state = state,
                                                        onOpenOnYouTube = { id ->
                                                            openExternalUrl("https://www.youtube.com/watch?v=$id")
                                                        },
                                                        onToggleFavorite = { viewModel.toggleFavorite(state.currentVideo) },
                                                        onEnterPip = onEnterPip,
                                                        onEnterFullscreen = onEnterFullscreen,
                                                        onToggleOrientation = onToggleOrientation,
                                                        onSeek = viewModel::seekTo,
                                                        onToggleShuffle = viewModel::toggleShuffle,
                                                        onPrevious = viewModel::handlePrevious,
                                                        onTogglePlayPause = viewModel::togglePlayPause,
                                                        onNext = viewModel::handleNext,
                                                        onCycleRepeat = viewModel::cycleRepeatMode,
                                                        onOpenToolsSheet = { showToolsSheet = true },
                                                        onOpenNotesTab = {
                                                            viewModel.minimizePlayer()
                                                            viewModel.setActiveTab(ActiveTab.YOU)
                                                        }
                                                    )
                                                }
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .weight(0.38f)
                                                    .verticalScroll(rememberScrollState())
                                            ) {
                                                RelatedUpNextSection(
                                                    state = state,
                                                    onPlayRelated = viewModel::playTrendingVideo,
                                                    onAddRelatedToQueue = viewModel::addTrendingToQueue,
                                                    onSelectQueueVideo = { viewModel.selectVideo(it) },
                                                    onRemoveFromQueue = viewModel::removeFromQueue
                                                )
                                            }
                                        }
                                    } else {
                                        // Mobile Expanded Watch Mode: Taller stage for Shorts, 16:9 for regular videos
                                        val stageAspect = if (state.currentVideo.isShort) 4f / 3f else 16f / 9f
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(stageAspect)
                                                .background(Color.Black)
                                                .onGloballyPositioned { coords ->
                                                    val r = coords.boundsInRoot()
                                                    if (r.width > 0f && r.height > 0f) {
                                                        expandedVideoRect = r
                                                    }
                                                }
                                        )

                                        val dismissThresholdPx = with(density) { 72.dp.toPx() }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            YouTubeWatchControls(
                                                state = state,
                                                onOpenOnYouTube = { id ->
                                                    openExternalUrl("https://www.youtube.com/watch?v=$id")
                                                },
                                                onToggleFavorite = { viewModel.toggleFavorite(state.currentVideo) },
                                                onEnterPip = onEnterPip,
                                                onEnterFullscreen = onEnterFullscreen,
                                                onToggleOrientation = onToggleOrientation,
                                                onSeek = viewModel::seekTo,
                                                onToggleShuffle = viewModel::toggleShuffle,
                                                onPrevious = viewModel::handlePrevious,
                                                onTogglePlayPause = viewModel::togglePlayPause,
                                                onNext = viewModel::handleNext,
                                                onCycleRepeat = viewModel::cycleRepeatMode,
                                                onOpenToolsSheet = { showToolsSheet = true },
                                                onOpenNotesTab = {
                                                    viewModel.minimizePlayer()
                                                    viewModel.setActiveTab(ActiveTab.YOU)
                                                },
                                                modifier = Modifier.pointerInput(Unit) {
                                                    var totalDown = 0f
                                                    detectVerticalDragGestures(
                                                        onDragStart = { totalDown = 0f },
                                                        onVerticalDrag = { _, dragAmount ->
                                                            if (dragAmount > 0f || totalDown > 0f) {
                                                                totalDown = (totalDown + dragAmount).coerceAtLeast(0f)
                                                                swipeDragOffsetPx = totalDown
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            val shouldMinimize = totalDown >= dismissThresholdPx
                                                            swipeDragOffsetPx = 0f
                                                            totalDown = 0f
                                                            if (shouldMinimize) {
                                                                viewModel.minimizePlayer()
                                                            }
                                                        },
                                                        onDragCancel = {
                                                            swipeDragOffsetPx = 0f
                                                            totalDown = 0f
                                                        }
                                                    )
                                                }
                                            )

                                            RelatedUpNextSection(
                                                state = state,
                                                onPlayRelated = viewModel::playTrendingVideo,
                                                onAddRelatedToQueue = viewModel::addTrendingToQueue,
                                                onSelectQueueVideo = { viewModel.selectVideo(it) },
                                                onRemoveFromQueue = viewModel::removeFromQueue
                                            )

                                            Spacer(modifier = Modifier.height(16.dp))
                                        }
                                    }
                                } else {
                                    // BROWSE / SEARCH MODE (Search History, Search Results, Home Trending, Shorts, Queue, You/Profile)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    ) {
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
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else if (searchExpanded) {
                                            // YouTube-style Saved Search History Screen
                                            YouTubeSearchHistoryPanel(
                                                currentInput = state.urlInput,
                                                history = state.searchHistory,
                                                onSelectQuery = { selectedQuery ->
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                    viewModel.searchYouTube(selectedQuery)
                                                },
                                                onFillQuery = { filledQuery ->
                                                    viewModel.updateUrlInput(filledQuery)
                                                },
                                                onDeleteQuery = viewModel::deleteSearchHistoryItem,
                                                onClearAll = viewModel::clearSearchHistory
                                            )
                                        } else {
                                            when (state.activeTab) {
                                                ActiveTab.HOME -> {
                                                    YouTubeHomeTrendingScreen(
                                                        state = state,
                                                        onSelectCategory = { cat ->
                                                            viewModel.loadTrending(cat, forceRefresh = false)
                                                        },
                                                        onRefreshTrending = {
                                                            viewModel.loadTrending(
                                                                category = state.trendingCategory,
                                                                forceRefresh = true
                                                            )
                                                            viewModel.loadShorts(forceRefresh = true)
                                                        },
                                                        onPlayTrending = viewModel::playTrendingVideo,
                                                        onAddToQueue = viewModel::addTrendingToQueue,
                                                        onOpenShortsTab = {
                                                            viewModel.setActiveTab(ActiveTab.SHORTS)
                                                        }
                                                    )
                                                }

                                                ActiveTab.SHORTS -> {
                                                    YouTubeShortsScreen(
                                                        state = state,
                                                        onRefreshShorts = {
                                                            viewModel.loadShorts(forceRefresh = true)
                                                        },
                                                        onPlayShort = viewModel::playTrendingVideo
                                                    )
                                                }

                                                ActiveTab.QUEUE -> {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .verticalScroll(rememberScrollState())
                                                    ) {
                                                        QueueUpNextSection(
                                                            state = state,
                                                            onSelectVideo = { viewModel.selectVideo(it) },
                                                            onRemoveFromQueue = viewModel::removeFromQueue
                                                        )
                                                        Spacer(modifier = Modifier.height(16.dp))
                                                    }
                                                }

                                                ActiveTab.YOU -> {
                                                    YouTubeProfileYouScreen(
                                                        state = state,
                                                        onPickAvatarPhoto = {
                                                            avatarPickerLauncher.launch(
                                                                PickVisualMediaRequest(
                                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                                )
                                                            )
                                                        },
                                                        onUpdateProfile = viewModel::updateProfile,
                                                        onGoogleSignIn = handleGoogleSignIn,
                                                        onGoogleSignOut = handleGoogleSignOut,
                                                        onSelectVideo = { viewModel.selectVideo(it) },
                                                        onToggleFavorite = viewModel::toggleFavorite,
                                                        onRemoveFromQueue = viewModel::removeFromQueue,
                                                        onClearHistory = viewModel::clearHistory,
                                                        onNoteTextChange = viewModel::updateNoteText,
                                                        onAddNote = viewModel::addTimestampNote,
                                                        onJumpToNote = viewModel::jumpToNote,
                                                        onDeleteNote = viewModel::deleteNote,
                                                        onExportBackup = {
                                                            val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                                            exportBackupLauncher.launch("MyTube-Backup-$dateTag.json")
                                                        },
                                                        onImportBackup = {
                                                            importBackupLauncher.launch(
                                                                arrayOf("application/json", "text/plain", "*/*")
                                                            )
                                                        },
                                                        onOpenQueueTab = {
                                                            viewModel.setActiveTab(ActiveTab.QUEUE)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Docked YouTube MiniPlayer Bar (visible while a video is playing & minimized!)
                                    if (showMiniPlayer) {
                                        MiniPlayerBar(
                                            state = state,
                                            onTogglePlayPause = viewModel::togglePlayPause,
                                            onExpand = {
                                                viewModel.clearSearchResults()
                                                searchExpanded = false
                                                viewModel.expandPlayer()
                                            },
                                            onMiniVideoBoundsChanged = { rect ->
                                                if (rect.width > 0f && rect.height > 0f) {
                                                    miniVideoRect = rect
                                                }
                                            },
                                            modifier = if (isWide) Modifier.navigationBarsPadding() else Modifier
                                        )
                                    }
                                }

                                // Clean 4-Tab YouTube Bottom Navigation Bar (Mobile)
                                if (!isWide) {
                                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                                    NavigationBar(
                                        containerColor = palette.headerBg,
                                        contentColor = palette.textPrimary,
                                        tonalElevation = 0.dp,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        NAV_DESTINATIONS.forEach { dest ->
                                            val selected = state.activeTab == dest.tab && !showExpandedPlayer
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { handleSelectTab(dest.tab) },
                                                icon = {
                                                    NavTabIcon(
                                                        dest = dest,
                                                        selected = selected,
                                                        avatarUri = effectiveNavAvatar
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
            }

            // LAYER 2: SINGLE PERSISTENT YOUTUBE PLAYER (Mounts once user plays a video; never reloads across Expanded / MiniPlayer / Fullscreen / PiP!)
            if (state.hasActivePlayback || fullBleedPlayer) {
                val activeTargetRect = when {
                    fullBleedPlayer -> Rect(0f, 0f, rootBounds.width, rootBounds.height)
                    showMiniPlayer -> miniVideoRect
                    else -> expandedVideoRect
                }

                val animX = remember { Animatable(0f) }
                val animY = remember { Animatable(0f) }
                val animW = remember { Animatable(0f) }
                val animH = remember { Animatable(0f) }
                var hasInitializedBounds by remember { mutableStateOf(false) }
                var lastMinimizedState by remember { mutableStateOf(showMiniPlayer) }

                LaunchedEffect(activeTargetRect, rootBounds, showMiniPlayer, fullBleedPlayer) {
                    if (fullBleedPlayer) {
                        lastMinimizedState = false
                        return@LaunchedEffect
                    }
                    if (activeTargetRect.width <= 0f || activeTargetRect.height <= 0f) {
                        return@LaunchedEffect
                    }
                    val targetX = activeTargetRect.left - rootBounds.left
                    val targetY = activeTargetRect.top - rootBounds.top
                    val targetW = activeTargetRect.width
                    val targetH = activeTargetRect.height

                    val modeChanged = hasInitializedBounds && (lastMinimizedState != showMiniPlayer)
                    lastMinimizedState = showMiniPlayer

                    if (!hasInitializedBounds || !modeChanged) {
                        hasInitializedBounds = true
                        animX.snapTo(targetX)
                        animY.snapTo(targetY)
                        animW.snapTo(targetW)
                        animH.snapTo(targetH)
                    } else {
                        val spec = spring<Float>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                        launch { animX.animateTo(targetX, spec) }
                        launch { animY.animateTo(targetY, spec) }
                        launch { animW.animateTo(targetW, spec) }
                        launch { animH.animateTo(targetH, spec) }
                    }
                }

                val playerContainerModifier = if (fullBleedPlayer) {
                    Modifier.fillMaxSize()
                } else if (hasInitializedBounds && animW.value > 0f && animH.value > 0f) {
                    val dragShiftY = if (showExpandedPlayer) swipeDragOffsetPx else 0f
                    val wDp = with(density) { animW.value.toDp() }
                    val hDp = with(density) { animH.value.toDp() }
                    Modifier
                        .offset {
                            IntOffset(
                                x = animX.value.roundToInt(),
                                y = (animY.value + dragShiftY).roundToInt()
                            )
                        }
                        .width(wDp)
                        .height(hDp)
                } else {
                    Modifier.size(1.dp)
                }

                Box(
                    modifier = playerContainerModifier
                        .background(Color.Black)
                        .testTag("persistent_youtube_player_stage")
                ) {
                    YouTubeWebPlayer(
                        videoId = state.currentVideo.id,
                        isShort = state.currentVideo.isShort,
                        useNoCookie = state.settings.useNoCookie,
                        quality = state.settings.quality,
                        playbackRate = state.playbackRate,
                        volume = state.volume,
                        isMuted = state.isMuted,
                        controller = viewModel.youTubeController,
                        onReady = viewModel::onPlayerReady,
                        onPlayingChanged = viewModel::onPlayingChanged,
                        onEnded = viewModel::onPlaybackEnded,
                        onProgress = viewModel::onPlaybackProgress,
                        onError = viewModel::onYouTubeError,
                        swipeDownEnabled = showExpandedPlayer && !isFullscreen,
                        doubleTapSeekEnabled = (showExpandedPlayer || isFullscreen) && !isInPipMode,
                        onSwipeDragOffset = { dyPx -> swipeDragOffsetPx = dyPx },
                        onSwipeDownToMinimize = {
                            swipeDragOffsetPx = 0f
                            viewModel.minimizePlayer()
                        },
                        onDoubleTapSeek = triggerDoubleTapSeek,
                        onSingleTap = {
                            if (isFullscreen) {
                                showFullscreenHud = !showFullscreenHud
                                hudInteractionTick++
                            }
                        },
                        onRequestFullscreen = { enter ->
                            if (enter) onEnterFullscreen() else onExitFullscreen()
                        }
                    )

                    // YouTube-style left/right double-tap seek indicator (+10s / -10s)
                    if ((showExpandedPlayer || isFullscreen) && !isInPipMode) {
                        DoubleTapSeekFeedbackOverlay(
                            accumulatedSeconds = seekOverlayDelta,
                            isForward = seekOverlayForward
                        )
                    }

                    if (showExpandedPlayer && !isFullscreen) {
                        IconButton(
                            onClick = { viewModel.minimizePlayer() },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .testTag("minimize_player_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_minimize_player),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Bottom-right on-video Rotate & Fullscreen quick buttons
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleOrientation,
                                modifier = Modifier.testTag("stage_rotate_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.56f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ScreenRotation,
                                        contentDescription = stringResource(R.string.cd_rotate_screen),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onEnterFullscreen,
                                modifier = Modifier.testTag("stage_fullscreen_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.56f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fullscreen,
                                        contentDescription = stringResource(R.string.cd_enter_fullscreen),
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        if (state.playerError != null) {
                            YouTubePlayerErrorOverlay(
                                errorMessage = state.playerError ?: "",
                                useNoCookie = state.settings.useNoCookie,
                                videoId = state.currentVideo.id,
                                onToggleNoCookie = viewModel::toggleNoCookie,
                                onOpenOnYouTube = { id ->
                                    openExternalUrl("https://www.youtube.com/watch?v=$id")
                                }
                            )
                        }
                    }

                    if (isFullscreen && !isInPipMode) {
                        val speedSteps = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                        FullscreenPlayerHudOverlay(
                            visible = showFullscreenHud,
                            state = state,
                            onExitFullscreen = onExitFullscreen,
                            onToggleOrientation = onToggleOrientation,
                            onEnterPip = onEnterPip,
                            onRewind10s = { triggerDoubleTapSeek(-10.0) },
                            onForward10s = { triggerDoubleTapSeek(10.0) },
                            onPrevious = viewModel::handlePrevious,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::handleNext,
                            onSeek = viewModel::seekTo,
                            onCycleSpeed = {
                                val idx = speedSteps.indexOfFirst { it == state.playbackRate }
                                val nextRate = speedSteps[(idx + 1) % speedSteps.size]
                                viewModel.setPlaybackRate(nextRate)
                            },
                            onUserInteraction = { hudInteractionTick++ }
                        )

                        if (state.playerError != null) {
                            YouTubePlayerErrorOverlay(
                                errorMessage = state.playerError ?: "",
                                useNoCookie = state.settings.useNoCookie,
                                videoId = state.currentVideo.id,
                                onToggleNoCookie = viewModel::toggleNoCookie,
                                onOpenOnYouTube = { id ->
                                    openExternalUrl("https://www.youtube.com/watch?v=$id")
                                }
                            )
                        }
                    }

                    if (showMiniPlayer) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable {
                                    viewModel.clearSearchResults()
                                    searchExpanded = false
                                    viewModel.expandPlayer()
                                }
                                .testTag("mini_player_video_tap_target")
                        )
                    }
                }
            }

            // LAYER 3: Overlays ABOVE the persistent player
            if (!isInPipMode) {
                if (showToolsSheet && !isFullscreen) {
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

                AnimatedVisibility(
                    visible = state.audioDimMode,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    AmoledDimOverlay(
                        title = state.currentVideo.title,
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

                AnimatedVisibility(
                    visible = state.toastMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            horizontal = 20.dp,
                            vertical = if (showMiniPlayer) 136.dp else 72.dp
                        )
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
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean,
    avatarUri: String?
) {
    val palette = LocalMyTubePalette.current
    if (dest.tab == ActiveTab.YOU && !avatarUri.isNullOrBlank()) {
        AsyncImage(
            model = avatarUri,
            contentDescription = stringResource(dest.labelRes),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 1.5.dp else 0.dp,
                    color = if (selected) palette.textPrimary else Color.Transparent,
                    shape = CircleShape
                )
        )
    } else {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = stringResource(dest.labelRes)
        )
    }
}

@Composable
private fun YouTubeTopBar(
    searchExpanded: Boolean,
    query: String,
    isAddingUrl: Boolean,
    sleepSeconds: Int,
    showPipAction: Boolean,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSubmitQuery: () -> Unit,
    onEnterPip: () -> Unit,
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(lineHeight = 22.sp),
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.app_brand_byline),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp
                            ),
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary.copy(alpha = 0.92f)
                        )
                    }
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

                    if (showPipAction) {
                        IconButton(
                            onClick = onEnterPip,
                            modifier = Modifier.testTag("topbar_pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.cd_enter_pip),
                                tint = palette.textPrimary
                            )
                        }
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

    Column(modifier = modifier.fillMaxWidth()) {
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
