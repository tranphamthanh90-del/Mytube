package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.formatTime
import com.example.ui.MyTubeUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RoseBright
import com.example.ui.theme.RosePrimary
import kotlin.math.abs

/**
 * YouTube-style left/right curved double-tap seek indicator (+10s / -10s stacking).
 * Intentionally non-clickable so rapid consecutive double-taps pass right through to the player.
 */
@Composable
fun DoubleTapSeekFeedbackOverlay(
    accumulatedSeconds: Int,
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    val visible = accumulatedSeconds != 0
    val absSeconds = abs(accumulatedSeconds)

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
        ) {
            val shape = if (isForward) {
                RoundedCornerShape(topStart = 240.dp, bottomStart = 240.dp)
            } else {
                RoundedCornerShape(topEnd = 240.dp, bottomEnd = 240.dp)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .testTag(if (isForward) "double_tap_seek_forward_overlay" else "double_tap_seek_rewind_overlay"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isForward) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = (if (isForward) "+" else "-") + stringResource(R.string.seek_seconds_label, absSeconds),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * YouTube-style auto-hiding Fullscreen Cinema HUD with top title/rotate/PiP bar,
 * centered transport controls (including -10s/+10s), and bottom seek scrubber + exit fullscreen.
 */
@Composable
fun FullscreenPlayerHudOverlay(
    visible: Boolean,
    state: MyTubeUiState,
    onExitFullscreen: () -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onRewind10s: () -> Unit,
    onForward10s: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Double) -> Unit,
    onCycleSpeed: () -> Unit,
    onUserInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_hud_overlay")
        ) {
            // Top dark gradient scrim + header controls
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            onUserInteraction()
                            onExitFullscreen()
                        },
                        modifier = Modifier.testTag("fullscreen_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_exit_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.currentVideo.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.currentVideo.author,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            onUserInteraction()
                            onToggleOrientation()
                        },
                        modifier = Modifier.testTag("fullscreen_rotate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = stringResource(R.string.cd_rotate_screen),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            onUserInteraction()
                            onEnterPip()
                        },
                        modifier = Modifier.testTag("fullscreen_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = stringResource(R.string.cd_enter_pip),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Center transport cluster
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                IconButton(
                    onClick = {
                        onUserInteraction()
                        onPrevious()
                    },
                    modifier = Modifier.testTag("fullscreen_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onUserInteraction()
                        onRewind10s()
                    },
                    modifier = Modifier.testTag("fullscreen_rewind_10s_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Replay10,
                        contentDescription = stringResource(R.string.cd_rewind_10s),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Surface(
                    onClick = {
                        onUserInteraction()
                        onTogglePlayPause()
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    contentColor = Color.White,
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .size(62.dp)
                        .testTag("fullscreen_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) {
                                stringResource(R.string.action_pause)
                            } else {
                                stringResource(R.string.action_play)
                            },
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onUserInteraction()
                        onForward10s()
                    },
                    modifier = Modifier.testTag("fullscreen_forward_10s_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forward10,
                        contentDescription = stringResource(R.string.cd_forward_10s),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onUserInteraction()
                        onNext()
                    },
                    modifier = Modifier.testTag("fullscreen_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Bottom dark gradient scrim + live seek bar & exit fullscreen
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.isLiveStream) {
                                "LIVE"
                            } else {
                                "${formatTime(state.currentTime)} / ${formatTime(state.duration)}"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (state.isLiveStream) RoseBright else Color.White
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val rateLabel = if (state.playbackRate == 1.0f) {
                                "1x"
                            } else if (state.playbackRate == 2.0f) {
                                "2x"
                            } else {
                                "${state.playbackRate}x"
                            }
                            Surface(
                                onClick = {
                                    onUserInteraction()
                                    onCycleSpeed()
                                },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("fullscreen_speed_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = rateLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(2.dp))

                            IconButton(
                                onClick = {
                                    onUserInteraction()
                                    onExitFullscreen()
                                },
                                modifier = Modifier.testTag("fullscreen_exit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FullscreenExit,
                                    contentDescription = stringResource(R.string.cd_exit_fullscreen),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    val maxDur = state.duration.coerceAtLeast(1.0).toFloat()
                    Slider(
                        value = if (state.isLiveStream) maxDur else state.currentTime.toFloat().coerceIn(0f, maxDur),
                        onValueChange = {
                            onUserInteraction()
                            if (!state.isLiveStream) onSeek(it.toDouble())
                        },
                        enabled = !state.isLiveStream,
                        valueRange = 0f..maxDur,
                        colors = SliderDefaults.colors(
                            thumbColor = RosePrimary,
                            activeTrackColor = RosePrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("fullscreen_seek_slider")
                    )
                }
            }
        }
    }
}
