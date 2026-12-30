package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RepeatMode
import com.example.data.model.formatTime
import com.example.ui.MyTubeUiState
import com.example.ui.theme.AmberTimer
import com.example.ui.theme.CyanBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.RoseBright
import com.example.ui.theme.RoseSoft

@Composable
fun YouTubePlayerErrorOverlay(
    errorMessage: String,
    useNoCookie: Boolean,
    videoId: String,
    onToggleNoCookie: () -> Unit,
    onOpenOnYouTube: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.90f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = AmberTimer,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE4E4E7),
                textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val nextHostLabel = if (useNoCookie) {
                    stringResource(R.string.host_standard)
                } else {
                    stringResource(R.string.host_nocookie)
                }
                MyTubeAccentButton(
                    onClick = onToggleNoCookie,
                    modifier = Modifier.testTag("switch_embed_host_button")
                ) {
                    Text(
                        text = stringResource(R.string.error_switch_host, nextHostLabel),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                MyTubeOutlineButton(
                    onClick = { onOpenOnYouTube(videoId) },
                    modifier = Modifier.testTag("error_open_youtube_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.error_open_youtube),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun YouTubeWatchControls(
    state: MyTubeUiState,
    onOpenOnYouTube: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onEnterPip: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onToggleOrientation: () -> Unit,
    onSeek: (Double) -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenToolsSheet: () -> Unit,
    onOpenNotesTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Compact Scrubber & Watch Info (YouTube style)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Sleek Seek Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (state.isLiveStream) "LIVE" else formatTime(state.currentTime),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (state.isLiveStream) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (state.isLiveStream) RoseBright else palette.textMuted
                )
                val maxDur = state.duration.coerceAtLeast(1.0).toFloat()
                Slider(
                    value = if (state.isLiveStream) maxDur else state.currentTime.toFloat().coerceIn(0f, maxDur),
                    onValueChange = { if (!state.isLiveStream) onSeek(it.toDouble()) },
                    enabled = !state.isLiveStream,
                    valueRange = 0f..maxDur,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accentBg,
                        activeTrackColor = palette.accentBg,
                        inactiveTrackColor = palette.cardBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("playback_seek_slider")
                )
                Text(
                    text = if (state.isLiveStream) "Trực tiếp" else formatTime(state.duration),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = palette.textMuted
                )
            }

            // Video Title & Author
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = state.currentVideo.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = state.currentVideo.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                    Text(
                        text = state.settings.quality.label.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            // Clean Compact Transport Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (state.shuffle) palette.accentText else palette.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.testTag("previous_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = palette.accentBg,
                    contentColor = palette.accentOnBg,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) {
                                stringResource(R.string.action_pause)
                            } else {
                                stringResource(R.string.action_play)
                            },
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("repeat_button")
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (state.repeatMode != RepeatMode.OFF) {
                            palette.accentText
                        } else {
                            palette.textMuted
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // YouTube-Style Horizontal Action Pills Row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                YouTubeActionPill(
                    icon = if (state.isCurrentFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    label = if (state.isCurrentFavorite) {
                        stringResource(R.string.pill_liked)
                    } else {
                        stringResource(R.string.pill_like)
                    },
                    highlighted = state.isCurrentFavorite,
                    highlightColor = RoseBright,
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("favorite_current_button")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.Fullscreen,
                    label = stringResource(R.string.pill_fullscreen),
                    highlighted = false,
                    highlightColor = palette.accentText,
                    onClick = onEnterFullscreen,
                    modifier = Modifier.testTag("fullscreen_pill_button")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.ScreenRotation,
                    label = stringResource(R.string.pill_rotate_landscape),
                    highlighted = false,
                    highlightColor = palette.accentText,
                    onClick = onToggleOrientation,
                    modifier = Modifier.testTag("rotate_landscape_pill_button")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.PictureInPictureAlt,
                    label = stringResource(R.string.pill_pip),
                    highlighted = false,
                    highlightColor = palette.accentText,
                    onClick = onEnterPip,
                    modifier = Modifier.testTag("pip_pill_button")
                )
            }

            item {
                val rateLabel = if (state.playbackRate == 1.0f) {
                    "1x"
                } else if (state.playbackRate == 2.0f) {
                    "2x"
                } else {
                    "${state.playbackRate}x"
                }
                YouTubeActionPill(
                    icon = Icons.Filled.Speed,
                    label = rateLabel,
                    highlighted = state.playbackRate != 1.0f,
                    highlightColor = palette.accentText,
                    onClick = onOpenToolsSheet,
                    modifier = Modifier.testTag("open_speed_pill")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.Timer,
                    label = if (state.sleepSeconds > 0) {
                        formatTime(state.sleepSeconds)
                    } else {
                        stringResource(R.string.pill_sleep)
                    },
                    highlighted = state.sleepSeconds > 0,
                    highlightColor = AmberTimer,
                    onClick = onOpenToolsSheet,
                    modifier = Modifier.testTag("open_sleep_pill")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.Repeat,
                    label = stringResource(R.string.pill_ab_loop),
                    highlighted = state.abEnabled,
                    highlightColor = CyanBright,
                    onClick = onOpenToolsSheet,
                    modifier = Modifier.testTag("open_ab_pill")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.Filled.BookmarkAdd,
                    label = stringResource(R.string.tab_notes),
                    highlighted = false,
                    highlightColor = palette.accentText,
                    onClick = onOpenNotesTab,
                    modifier = Modifier.testTag("open_notes_pill")
                )
            }

            item {
                YouTubeActionPill(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    label = stringResource(R.string.label_youtube),
                    highlighted = false,
                    highlightColor = palette.accentText,
                    onClick = { onOpenOnYouTube(state.currentVideo.id) },
                    modifier = Modifier.testTag("open_external_youtube_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
    }
}

@Composable
fun MiniPlayerBar(
    state: MyTubeUiState,
    onTogglePlayPause: () -> Unit,
    onExpand: () -> Unit,
    onMiniVideoBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    val density = LocalDensity.current
    val expandThresholdPx = with(density) { 36.dp.toPx() }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val progress = remember(state.currentTime, state.duration, state.isLiveStream) {
        if (state.isLiveStream) {
            1f
        } else if (state.duration > 0.0) {
            (state.currentTime / state.duration).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    Surface(
        color = palette.headerBg,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumulated += dragAmount
                    },
                    onDragEnd = {
                        if (dragAccumulated <= -expandThresholdPx) {
                            onExpand()
                        }
                        dragAccumulated = 0f
                    },
                    onDragCancel = { dragAccumulated = 0f }
                )
            }
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sleek YouTube-style red progress hairline along top edge
            LinearProgressIndicator(
                progress = { progress },
                color = palette.accentBg,
                trackColor = palette.cardBorder.copy(alpha = 0.5f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clickable(onClick = onExpand),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Anchor box for the single persistent live WebView (16:9 mini video)
                Box(
                    modifier = Modifier
                        .width(114.dp)
                        .height(64.dp)
                        .background(Color.Black)
                        .onGloballyPositioned { coords ->
                            onMiniVideoBoundsChanged(coords.boundsInRoot())
                        }
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = state.currentVideo.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.currentVideo.author,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) {
                            stringResource(R.string.action_pause)
                        } else {
                            stringResource(R.string.action_play)
                        },
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(
                    onClick = onExpand,
                    modifier = Modifier.testTag("mini_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.cd_expand_player),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun YouTubeActionPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    highlightColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (highlighted) highlightColor.copy(alpha = 0.16f) else palette.cardBg,
        contentColor = if (highlighted) highlightColor else palette.textPrimary,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) highlightColor.copy(alpha = 0.45f) else palette.cardBorder
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackToolsBottomSheet(
    state: MyTubeUiState,
    onVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onSelectRate: (Float) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onToggleAbLoop: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMyTubePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.modalBg,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = palette.accentText,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.sheet_playback_tools),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }

            // Volume
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.section_volume),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("mute_button")
                    ) {
                        Icon(
                            imageVector = if (state.isMuted || state.volume == 0) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = stringResource(R.string.cd_mute),
                            tint = palette.textPrimary
                        )
                    }
                    Slider(
                        value = if (state.isMuted) 0f else state.volume.toFloat(),
                        onValueChange = { onVolumeChange(it.toInt()) },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accentBg,
                            activeTrackColor = palette.accentBg,
                            inactiveTrackColor = palette.cardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("volume_slider")
                    )
                    Text(
                        text = "${if (state.isMuted) 0 else state.volume}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = palette.textMuted
                    )
                }
            }

            // Playback Speed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_speed),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textMuted
                    )
                    Text(
                        text = "${state.playbackRate}x",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = palette.accentText
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { rate ->
                        val label = if (rate == 1.0f) "1x" else if (rate == 2.0f) "2x" else "${rate}x"
                        MyTubeChipButton(
                            label = label,
                            selected = state.playbackRate == rate,
                            onClick = { onSelectRate(rate) },
                            modifier = Modifier.testTag("speed_chip_$label")
                        )
                    }
                }
            }

            // Sleep Timer
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_sleep_timer),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textMuted
                    )
                    Text(
                        text = if (state.sleepSeconds > 0) formatTime(state.sleepSeconds)
                        else stringResource(R.string.status_off),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = AmberTimer
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(15, 30, 45, 60).forEach { mins ->
                        MyTubeChipButton(
                            label = "${mins}p",
                            selected = false,
                            onClick = { onStartSleepTimer(mins) },
                            modifier = Modifier.testTag("sleep_chip_${mins}m")
                        )
                    }
                    if (state.sleepSeconds > 0) {
                        MyTubeChipButton(
                            label = stringResource(R.string.action_cancel),
                            selected = true,
                            selectedContainerColor = RoseBright.copy(alpha = 0.22f),
                            selectedContentColor = RoseSoft,
                            onClick = onCancelSleepTimer,
                            modifier = Modifier.testTag("sleep_cancel_button")
                        )
                    }
                }
            }

            // A-B Loop
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_ab_loop),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textMuted
                    )
                    Text(
                        text = if (state.abEnabled) stringResource(R.string.status_on)
                        else stringResource(R.string.status_off),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.abEnabled) CyanBright else palette.textMuted
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MyTubeOutlineButton(
                        onClick = onSetLoopA,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ab_set_a_button")
                    ) {
                        Text(
                            text = "A: ${state.loopA?.let { formatTime(it) } ?: "--:--"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            maxLines = 1
                        )
                    }
                    MyTubeOutlineButton(
                        onClick = onSetLoopB,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ab_set_b_button")
                    ) {
                        Text(
                            text = "B: ${state.loopB?.let { formatTime(it) } ?: "--:--"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            maxLines = 1
                        )
                    }
                    Surface(
                        onClick = onToggleAbLoop,
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.abEnabled) CyanBright else palette.accentBg,
                        contentColor = if (state.abEnabled) Color.Black else palette.accentOnBg,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ab_toggle_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.abEnabled) {
                                    stringResource(R.string.action_clear)
                                } else {
                                    stringResource(R.string.action_enable)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
