package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.ActiveTab
import com.example.data.model.LocalTrack
import com.example.data.model.PlaybackMode
import com.example.data.model.TimestampNote
import com.example.data.model.VideoItem
import com.example.data.model.formatTime
import com.example.ui.MyTubeUiState
import com.example.ui.theme.CyanBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.RoseBright
import com.example.ui.theme.RoseSoft

@Composable
fun YouTubeFeedSection(
    state: MyTubeUiState,
    onSelectVideo: (VideoItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onClearHistory: () -> Unit,
    onPickLocalFiles: () -> Unit,
    onSelectLocalTrack: (LocalTrack) -> Unit,
    onRemoveLocalTrack: (String) -> Unit,
    onNoteTextChange: (String) -> Unit,
    onAddNote: () -> Unit,
    onJumpToNote: (TimestampNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val sectionTitle = when (state.activeTab) {
                ActiveTab.QUEUE -> stringResource(R.string.section_up_next)
                ActiveTab.FAVORITES -> stringResource(R.string.section_favorites_title)
                ActiveTab.HISTORY -> stringResource(R.string.section_history_title)
                ActiveTab.LOCAL -> stringResource(R.string.section_local_title)
                ActiveTab.NOTES -> stringResource(R.string.section_notes_title)
            }
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            if (state.activeTab == ActiveTab.HISTORY && state.history.isNotEmpty()) {
                TextButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_history),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText
                    )
                }
            }
        }

        // Feed Body
        when (state.activeTab) {
            ActiveTab.QUEUE -> {
                if (state.queue.isEmpty()) {
                    EmptyFeedHint(stringResource(R.string.empty_queue))
                } else {
                    state.queue.forEach { item ->
                        val isActive =
                            state.playbackMode == PlaybackMode.YOUTUBE &&
                                state.currentVideo.id == item.id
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

            ActiveTab.FAVORITES -> {
                if (state.favorites.isEmpty()) {
                    EmptyFeedHint(stringResource(R.string.empty_favorites))
                } else {
                    state.favorites.forEach { item ->
                        val isActive =
                            state.playbackMode == PlaybackMode.YOUTUBE &&
                                state.currentVideo.id == item.id
                        YouTubeVideoFeedRow(
                            item = item,
                            isActive = isActive,
                            onClick = { onSelectVideo(item) },
                            onDelete = { onToggleFavorite(item) },
                            deleteTint = RoseBright,
                            testTag = "favorite_item_${item.id}"
                        )
                    }
                }
            }

            ActiveTab.HISTORY -> {
                if (state.history.isEmpty()) {
                    EmptyFeedHint(stringResource(R.string.empty_history))
                } else {
                    state.history.forEach { item ->
                        YouTubeVideoFeedRow(
                            item = item,
                            isActive = false,
                            onClick = { onSelectVideo(item) },
                            onDelete = null,
                            deleteTint = palette.textMuted,
                            testTag = "history_item_${item.id}"
                        )
                    }
                }
            }

            ActiveTab.LOCAL -> {
                MyTubeAccentButton(
                    onClick = onPickLocalFiles,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_local_media_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_pick_local_media),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (state.localTracks.isEmpty()) {
                    EmptyFeedHint(stringResource(R.string.empty_local))
                } else {
                    state.localTracks.forEach { track ->
                        val isActive =
                            state.playbackMode == PlaybackMode.LOCAL &&
                                state.currentLocal?.id == track.id
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(if (isActive) palette.activeItemBg else Color.Transparent)
                                .clickable { onSelectLocalTrack(track) }
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp)
                                .testTag("local_track_${track.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.cardBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (track.isVideo) Icons.Filled.Tv else Icons.Filled.MusicNote,
                                    contentDescription = null,
                                    tint = if (track.isVideo) RoseSoft else CyanBright,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (track.isVideo) "Video ngoại tuyến" else "Âm thanh ngoại tuyến",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            IconButton(
                                onClick = { onRemoveLocalTrack(track.id) },
                                modifier = Modifier.testTag("delete_local_${track.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            ActiveTab.NOTES -> {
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
    }
}

@Composable
private fun YouTubeVideoFeedRow(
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
private fun EmptyFeedHint(message: String) {
    val palette = LocalMyTubePalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 16.dp),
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
