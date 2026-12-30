package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.TimestampNote
import com.example.data.model.TrendingVideo
import com.example.data.model.VideoItem
import com.example.data.model.formatTime
import com.example.ui.MyTubeUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMyTubePalette

/**
 * Watch-screen "Tiếp theo" section: defaults to live YouTube Related Videos closely matching
 * the currently playing video, with a one-tap chip to switch to the user's saved Queue.
 */
@Composable
fun RelatedUpNextSection(
    state: MyTubeUiState,
    onPlayRelated: (TrendingVideo) -> Unit,
    onAddRelatedToQueue: (TrendingVideo) -> Unit,
    onSelectQueueVideo: (VideoItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    var showSavedQueue by remember(state.currentVideo.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.section_up_next),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )

            Surface(
                onClick = { showSavedQueue = false },
                shape = RoundedCornerShape(50),
                color = if (!showSavedQueue) palette.textPrimary else palette.cardBg,
                contentColor = if (!showSavedQueue) palette.headerBg else palette.textPrimary,
                border = if (!showSavedQueue) null else BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("up_next_related_chip")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.chip_related_videos),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                onClick = { showSavedQueue = true },
                shape = RoundedCornerShape(50),
                color = if (showSavedQueue) palette.textPrimary else palette.cardBg,
                contentColor = if (showSavedQueue) palette.headerBg else palette.textPrimary,
                border = if (showSavedQueue) null else BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("up_next_queue_chip")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.chip_queue_count, state.queue.size),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (!showSavedQueue) {
            if (state.isLoadingRelated && state.relatedVideos.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentBg
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.loading_related_videos),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            } else if (state.relatedVideos.isNotEmpty()) {
                state.relatedVideos.forEach { video ->
                    RelatedVideoRow(
                        video = video,
                        onClick = { onPlayRelated(video) },
                        onAddToQueue = { onAddRelatedToQueue(video) }
                    )
                }
            } else {
                // Graceful fallback to queue if offline
                state.queue.filterNot { it.id == state.currentVideo.id }.forEach { item ->
                    YouTubeVideoFeedRow(
                        item = item,
                        isActive = false,
                        onClick = { onSelectQueueVideo(item) },
                        onDelete = { onRemoveFromQueue(item.id) },
                        deleteTint = palette.textMuted,
                        testTag = "fallback_queue_item_${item.id}"
                    )
                }
            }
        } else {
            if (state.queue.isEmpty()) {
                EmptyFeedHint(stringResource(R.string.empty_queue))
            } else {
                state.queue.forEach { item ->
                    val isActive = state.hasActivePlayback && state.currentVideo.id == item.id
                    YouTubeVideoFeedRow(
                        item = item,
                        isActive = isActive,
                        onClick = { onSelectQueueVideo(item) },
                        onDelete = { onRemoveFromQueue(item.id) },
                        deleteTint = palette.textMuted,
                        testTag = "queue_item_${item.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun RelatedVideoRow(
    video: TrendingVideo,
    onClick: () -> Unit,
    onAddToQueue: () -> Unit
) {
    val palette = LocalMyTubePalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp)
            .testTag("related_video_${video.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(142.dp)
                .height(80.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black)
        ) {
            AsyncImage(
                model = video.thumbnail,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            if (video.durationText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = video.durationText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = video.author,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (video.metaText.isNotBlank()) {
                Text(
                    text = video.metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onAddToQueue,
            modifier = Modifier.testTag("add_related_to_queue_${video.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = stringResource(R.string.cd_add_to_queue),
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun QueueUpNextSection(
    state: MyTubeUiState,
    onSelectVideo: (VideoItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.library_queue_playlist),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )

        if (state.queue.isEmpty()) {
            EmptyFeedHint(stringResource(R.string.empty_queue))
        } else {
            state.queue.forEach { item ->
                val isActive = state.hasActivePlayback && state.currentVideo.id == item.id
                YouTubeVideoFeedRow(
                    item = item,
                    isActive = isActive,
                    onClick = { onSelectVideo(item) },
                    onDelete = { onRemoveFromQueue(item.id) },
                    deleteTint = palette.textMuted,
                    testTag = "queue_item_${item.id}"
                )
            }
        }
    }
}

@Composable
fun TimestampNotesSection(
    state: MyTubeUiState,
    onNoteTextChange: (String) -> Unit,
    onAddNote: () -> Unit,
    onJumpToNote: (TimestampNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MyTubeTextField(
                value = state.noteText,
                onValueChange = onNoteTextChange,
                placeholder = stringResource(
                    R.string.placeholder_note_at,
                    formatTime(state.currentTime)
                ),
                imeAction = ImeAction.Done,
                onImeAction = onAddNote,
                modifier = Modifier
                    .weight(1f)
                    .testTag("note_input")
            )
            MyTubeAccentButton(
                onClick = onAddNote,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag("pin_note_button")
            ) {
                Text(
                    text = stringResource(R.string.action_pin_note),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (state.notes.isEmpty()) {
            EmptyFeedHint(stringResource(R.string.empty_notes))
        } else {
            state.notes.forEach { note ->
                val shape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(palette.cardBg.copy(alpha = 0.65f))
                        .border(1.dp, palette.cardBorder, shape)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)
                        .testTag("note_item_${note.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { onJumpToNote(note) },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("note_jump_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessTime,
                                contentDescription = null,
                                tint = palette.accentText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = formatTime(note.time),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accentText
                            )
                        }
                        IconButton(
                            onClick = { onDeleteNote(note.id) },
                            modifier = Modifier.testTag("delete_note_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = note.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = note.videoTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun YouTubeVideoFeedRow(
    item: VideoItem,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    deleteTint: Color,
    testTag: String
) {
    val palette = LocalMyTubePalette.current
    val rowShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(if (isActive) palette.activeItemBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = if (isActive) 6.dp else 0.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black)
        ) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.accentBg,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_now_playing),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accentOnBg,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp),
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

        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_$testTag")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = deleteTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun EmptyFeedHint(message: String) {
    val palette = LocalMyTubePalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
            textAlign = TextAlign.Center
        )
    }
}
