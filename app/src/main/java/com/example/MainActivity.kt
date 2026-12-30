package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.BackgroundPlaybackControlBus
import com.example.service.BackgroundPlaybackService
import com.example.ui.MyTubeApp
import com.example.ui.MyTubeViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MyTubeViewModel by viewModels()
    private var isInPipMode by mutableStateOf(false)
    private var isFullscreen by mutableStateOf(false)
    private var isLandscapeOrientation by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleIncomingIntent(intent)

        BackgroundPlaybackControlBus.onTogglePlayPause = { viewModel.togglePlayPause() }
        BackgroundPlaybackControlBus.onPrevious = { viewModel.handlePrevious() }
        BackgroundPlaybackControlBus.onNext = { viewModel.handleNext() }
        BackgroundPlaybackControlBus.onStopPlayback = {
            exitFullscreen()
            viewModel.stopBackgroundPlayback()
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val isLight = state.settings.themeId.isLight && !state.audioDimMode && !isFullscreen

            // Politely request POST_NOTIFICATIONS once on Android 13+ so background media controls show cleanly
            var askedNotificationPermission by remember { mutableStateOf(false) }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                // Non-blocking: mediaPlayback foreground service continues functioning either way
            }

            LaunchedEffect(state.hasActivePlayback, state.isPlaying) {
                if (state.hasActivePlayback && state.isPlaying && !askedNotificationPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    askedNotificationPermission = true
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            // Sync Play-compliant mediaPlayback Foreground Service & WebView background keep-alive
            LaunchedEffect(
                state.hasActivePlayback,
                state.currentVideo.title,
                state.currentVideo.author,
                state.isPlaying
            ) {
                viewModel.youTubeController.setKeepAliveInBackground(
                    state.hasActivePlayback && state.isPlaying
                )
                BackgroundPlaybackService.syncPlaybackState(
                    context = this@MainActivity,
                    hasActivePlayback = state.hasActivePlayback,
                    title = state.currentVideo.title,
                    author = state.currentVideo.author,
                    isPlaying = state.isPlaying
                )
            }

            // Keep screen awake during active foreground watching (released in Dim mode or when paused)
            LaunchedEffect(state.isPlaying, state.audioDimMode) {
                if (state.isPlaying && !state.audioDimMode) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(isLight) {
                enableEdgeToEdge(
                    statusBarStyle = if (isLight) {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isLight) {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                )
            }

            LaunchedEffect(isFullscreen, isInPipMode) {
                applySystemBarsVisibility(hide = isFullscreen && !isInPipMode)
            }

            LaunchedEffect(state.isPlaying) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isPipSupported()) {
                    try {
                        setPictureInPictureParams(buildPipParams(autoEnter = state.isPlaying))
                    } catch (_: Exception) {
                    }
                }
            }

            MyTubeApp(
                viewModel = viewModel,
                isInPipMode = isInPipMode,
                isFullscreen = isFullscreen,
                isLandscapeOrientation = isLandscapeOrientation,
                onEnterPip = ::enterPipMode,
                onEnterFullscreen = {
                    val preferLandscape = !viewModel.uiState.value.currentVideo.isShort
                    enterFullscreen(landscape = preferLandscape)
                },
                onExitFullscreen = ::exitFullscreen,
                onToggleOrientation = ::toggleScreenOrientation
            )
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            BackgroundPlaybackControlBus.onTogglePlayPause = null
            BackgroundPlaybackControlBus.onPrevious = null
            BackgroundPlaybackControlBus.onNext = null
            BackgroundPlaybackControlBus.onStopPlayback = null
            BackgroundPlaybackService.stop(this)
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isLandscapeOrientation = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Auto-enter PiP on Android 8–11 when user presses Home while video is playing
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (viewModel.uiState.value.isPlaying && !isInPipMode && isPipSupported()) {
                enterPipMode()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        if (isInPictureInPictureMode && isFullscreen) {
            isFullscreen = false
            applySystemBarsVisibility(hide = false)
        }
    }

    private fun enterFullscreen(landscape: Boolean) {
        viewModel.expandPlayer()
        isFullscreen = true
        isLandscapeOrientation = landscape
        requestedOrientation = if (landscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        applySystemBarsVisibility(hide = true)
    }

    private fun exitFullscreen() {
        isFullscreen = false
        isLandscapeOrientation = false
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        applySystemBarsVisibility(hide = false)
    }

    private fun toggleScreenOrientation() {
        val nextLandscape = !isLandscapeOrientation
        isLandscapeOrientation = nextLandscape
        if (nextLandscape) {
            viewModel.expandPlayer()
            isFullscreen = true
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            applySystemBarsVisibility(hide = true)
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            // Stay in fullscreen portrait if already fullscreen (e.g. Shorts), or normal portrait otherwise
            applySystemBarsVisibility(hide = isFullscreen)
        }
    }

    private fun applySystemBarsVisibility(hide: Boolean) {
        try {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hide) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        } catch (_: Exception) {
        }
    }

    private fun isPipSupported(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun enterPipMode() {
        if (!isPipSupported()) {
            viewModel.notify("Thiết bị không hỗ trợ cửa sổ nổi (PiP).")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                if (isFullscreen) {
                    exitFullscreen()
                }
                viewModel.setAudioDimMode(false)
                viewModel.setShowSettings(false)
                enterPictureInPictureMode(buildPipParams(autoEnter = viewModel.uiState.value.isPlaying))
            } catch (_: Exception) {
                viewModel.notify("Không thể bật chế độ cửa sổ nổi (PiP).")
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder
                .setAutoEnterEnabled(autoEnter)
                .setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.handleSharedText(sharedText)
            }
        }
    }
}
