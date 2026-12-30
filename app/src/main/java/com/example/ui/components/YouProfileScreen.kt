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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.TimestampNote
import com.example.data.model.VideoItem
import com.example.ui.MyTubeUiState
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.LocalMyTubePalette
import com.example.ui.theme.RoseBright

private enum class LibraryFilter(val label: String) {
    ALL("Gần đây"),
    LIKED("Video đã thích"),
    PLAYLISTS("Danh sách phát"),
    NOTES("Ghi chú")
}

@Composable
fun YouTubeProfileYouScreen(
    state: MyTubeUiState,
    onPickAvatarPhoto: () -> Unit,
    onUpdateProfile: (String, String, String?) -> Unit,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onSelectVideo: (VideoItem) -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onClearHistory: () -> Unit,
    onNoteTextChange: (String) -> Unit,
    onAddNote: () -> Unit,
    onJumpToNote: (TimestampNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenQueueTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    var selectedFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showGoogleAccountDialog by remember { mutableStateOf(false) }
    var showRecapBanner by remember { mutableStateOf(true) }
    var expandedLikedList by remember { mutableStateOf(false) }
    var expandedNotesList by remember { mutableStateOf(false) }

    val googleAccount = state.googleAccount
    val isSignedIn = googleAccount != null
    val effectiveAvatar = state.userProfile.avatarUri ?: googleAccount?.photoUrl

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Profile Header (YouTube "Bạn" tab)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(palette.accentBg, palette.accentBg.copy(alpha = 0.6f))
                        )
                    )
                    .clickable(onClick = onPickAvatarPhoto)
                    .testTag("profile_avatar_button"),
                contentAlignment = Alignment.Center
            ) {
                if (!effectiveAvatar.isNullOrBlank()) {
                    AsyncImage(
                        model = effectiveAvatar,
                        contentDescription = stringResource(R.string.cd_profile_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = state.userProfile.displayName.firstOrNull()?.uppercase() ?: "M",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accentOnBg
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(palette.headerBg.copy(alpha = 0.9f))
                        .border(1.dp, palette.cardBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = state.userProfile.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = googleAccount?.email ?: state.userProfile.handle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isSignedIn) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = EmeraldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.google_connected_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldAccent
                        )
                    }
                }
            }
        }

        // 2. Two Pill Action Buttons (Edit Profile + Real Google Sign-In / Account Management)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = { showEditProfileDialog = true },
                shape = RoundedCornerShape(50),
                color = palette.textPrimary,
                contentColor = palette.headerBg,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("edit_profile_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_edit_profile),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = {
                    if (isSignedIn) {
                        showGoogleAccountDialog = true
                    } else if (!state.isSigningInGoogle) {
                        onGoogleSignIn()
                    }
                },
                enabled = !state.isSigningInGoogle,
                shape = RoundedCornerShape(50),
                color = if (isSignedIn) palette.cardBg else palette.accentBg,
                contentColor = if (isSignedIn) palette.textPrimary else palette.accentOnBg,
                border = if (isSignedIn) BorderStroke(1.dp, palette.cardBorder) else null,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("google_sign_in_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isSigningInGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.accentOnBg
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = if (isSignedIn) EmeraldAccent else palette.accentOnBg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSignedIn) {
                            stringResource(R.string.action_google_account)
                        } else {
                            stringResource(R.string.action_sign_in_google)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Cloud Sync & Activity Summary Card
        if (showRecapBanner) {
            Surface(
                onClick = {
                    if (!isSignedIn && !state.isSigningInGoogle) onGoogleSignIn()
                    else if (isSignedIn) showGoogleAccountDialog = true
                },
                shape = RoundedCornerShape(16.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSignedIn) EmeraldAccent.copy(alpha = 0.16f)
                                else palette.accentBg.copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudUpload,
                            contentDescription = null,
                            tint = if (isSignedIn) EmeraldAccent else palette.accentText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (isSignedIn) {
                                stringResource(R.string.profile_cloud_synced_title)
                            } else {
                                stringResource(R.string.profile_sign_in_prompt_title)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.profile_stats_summary,
                                state.history.size,
                                state.favorites.size,
                                state.notes.size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    IconButton(
                        onClick = { showRecapBanner = false },
                        modifier = Modifier.testTag("dismiss_profile_banner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 4. "Video đã xem >" Horizontal Scrolling Shelf
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.section_watched_videos),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                if (state.history.isNotEmpty()) {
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

            if (state.history.isEmpty()) {
                EmptyFeedHint(stringResource(R.string.empty_history))
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.history.take(12), key = { "hist_${it.id}" }) { item ->
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectVideo(item) }
                                .testTag("history_card_${item.id}"),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            AsyncImage(
                                model = item.thumbnail,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black)
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.author,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.5f))

        // 5. "Thư viện" Section with Filter Chips & Stacked Playlist Cards
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.section_library),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LibraryFilter.entries) { filter ->
                    val selected = selectedFilter == filter
                    Surface(
                        onClick = { selectedFilter = filter },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.textPrimary else palette.cardBg,
                        contentColor = if (selected) palette.headerBg else palette.textPrimary,
                        border = if (selected) null else BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("library_filter_${filter.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.LIKED) {
                StackedLibraryPlaylistRow(
                    title = stringResource(R.string.library_liked_videos),
                    subtitle = stringResource(R.string.library_private_count, state.favorites.size),
                    coverThumbnail = state.favorites.firstOrNull()?.thumbnail,
                    badgeIcon = Icons.Filled.ThumbUp,
                    onClick = { expandedLikedList = !expandedLikedList },
                    testTag = "library_liked_card"
                )

                if (expandedLikedList || selectedFilter == LibraryFilter.LIKED) {
                    if (state.favorites.isEmpty()) {
                        EmptyFeedHint(stringResource(R.string.empty_favorites))
                    } else {
                        state.favorites.forEach { fav ->
                            YouTubeVideoFeedRow(
                                item = fav,
                                isActive = state.hasActivePlayback && state.currentVideo.id == fav.id,
                                onClick = { onSelectVideo(fav) },
                                onDelete = { onToggleFavorite(fav) },
                                deleteTint = RoseBright,
                                testTag = "favorite_item_${fav.id}"
                            )
                        }
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.PLAYLISTS) {
                StackedLibraryPlaylistRow(
                    title = stringResource(R.string.library_queue_playlist),
                    subtitle = stringResource(R.string.library_videos_count, state.queue.size),
                    coverThumbnail = state.queue.firstOrNull()?.thumbnail,
                    badgeIcon = Icons.AutoMirrored.Filled.PlaylistPlay,
                    onClick = onOpenQueueTab,
                    testTag = "library_queue_card"
                )
                if (selectedFilter == LibraryFilter.PLAYLISTS) {
                    if (state.queue.isEmpty()) {
                        EmptyFeedHint(stringResource(R.string.empty_queue))
                    } else {
                        state.queue.forEach { qItem ->
                            YouTubeVideoFeedRow(
                                item = qItem,
                                isActive = state.hasActivePlayback && state.currentVideo.id == qItem.id,
                                onClick = { onSelectVideo(qItem) },
                                onDelete = { onRemoveFromQueue(qItem.id) },
                                deleteTint = palette.textMuted,
                                testTag = "library_queue_item_${qItem.id}"
                            )
                        }
                    }
                }
            }

            if (selectedFilter == LibraryFilter.ALL || selectedFilter == LibraryFilter.NOTES) {
                StackedLibraryPlaylistRow(
                    title = stringResource(R.string.section_notes_title),
                    subtitle = stringResource(R.string.library_notes_count, state.notes.size),
                    coverThumbnail = state.currentVideo.thumbnail,
                    badgeIcon = Icons.Filled.Bookmark,
                    onClick = { expandedNotesList = !expandedNotesList },
                    testTag = "library_notes_card"
                )
                if (expandedNotesList || selectedFilter == LibraryFilter.NOTES) {
                    TimestampNotesSection(
                        state = state,
                        onNoteTextChange = onNoteTextChange,
                        onAddNote = onAddNote,
                        onJumpToNote = onJumpToNote,
                        onDeleteNote = onDeleteNote
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    // Edit Profile Dialog
    if (showEditProfileDialog) {
        var nameDraft by remember(state.userProfile.displayName) { mutableStateOf(state.userProfile.displayName) }
        var handleDraft by remember(state.userProfile.handle) { mutableStateOf(state.userProfile.handle) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = palette.modalBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textPrimary,
            title = { Text(stringResource(R.string.action_edit_profile), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    MyTubeTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        placeholder = stringResource(R.string.placeholder_profile_name),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    MyTubeTextField(
                        value = handleDraft,
                        onValueChange = { handleDraft = it },
                        placeholder = stringResource(R.string.placeholder_profile_handle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_handle_input")
                    )
                    MyTubeOutlineButton(
                        onClick = onPickAvatarPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_avatar_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pick_avatar))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateProfile(nameDraft, handleDraft, state.userProfile.avatarUri)
                        showEditProfileDialog = false
                    },
                    modifier = Modifier.testTag("save_profile_button")
                ) {
                    Text(stringResource(R.string.action_save), color = palette.accentText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = palette.textMuted)
                }
            }
        )
    }

    // Signed-In Google Account Management & Backup Dialog
    if (showGoogleAccountDialog && googleAccount != null) {
        AlertDialog(
            onDismissRequest = { showGoogleAccountDialog = false },
            containerColor = palette.modalBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textPrimary,
            title = {
                Text(
                    text = stringResource(R.string.action_google_account),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = googleAccount.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        if (!googleAccount.email.isNullOrBlank()) {
                            Text(
                                text = googleAccount.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.google_cloud_sync_active_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MyTubeOutlineButton(
                            onClick = {
                                showGoogleAccountDialog = false
                                onExportBackup()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_export_json),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                        MyTubeOutlineButton(
                            onClick = {
                                showGoogleAccountDialog = false
                                onImportBackup()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Upload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_import_json),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }

                    MyTubeOutlineButton(
                        onClick = {
                            showGoogleAccountDialog = false
                            onGoogleSignOut()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = RoseBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_sign_out_google),
                            color = RoseBright
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoogleAccountDialog = false }) {
                    Text(stringResource(R.string.cd_close), color = palette.accentText)
                }
            }
        )
    }
}

@Composable
private fun StackedLibraryPlaylistRow(
    title: String,
    subtitle: String,
    coverThumbnail: String?,
    badgeIcon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalMyTubePalette.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.width(140.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(palette.cardBorder)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.cardBg)
            ) {
                if (!coverThumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = coverThumbnail,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}
