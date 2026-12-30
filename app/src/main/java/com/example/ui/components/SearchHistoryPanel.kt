package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.SearchHistoryItem
import com.example.ui.theme.LocalMyTubePalette

/**
 * YouTube-style Search History Screen:
 * History clock icon on the left, query text in the center, optional 16:9 thumbnail preview,
 * and diagonal insert-into-search-bar arrow on the right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun YouTubeSearchHistoryPanel(
    currentInput: String,
    history: List<SearchHistoryItem>,
    onSelectQuery: (String) -> Unit,
    onFillQuery: (String) -> Unit,
    onDeleteQuery: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMyTubePalette.current
    var pendingDeleteItem by remember { mutableStateOf<SearchHistoryItem?>(null) }

    val filtered = remember(currentInput, history) {
        val needle = currentInput.trim()
        if (needle.isEmpty()) history
        else history.filter { it.query.contains(needle, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (filtered.isEmpty()) {
            EmptyFeedHint(
                if (history.isEmpty()) stringResource(R.string.empty_search_history)
                else stringResource(R.string.hint_press_search_to_find, currentInput.trim())
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_search_history),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textMuted
                )
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("clear_search_history_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_clear_search_history),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = filtered,
                    key = { "sh_${it.query.lowercase()}" }
                ) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .combinedClickable(
                                onClick = { onSelectQuery(item.query) },
                                onLongClick = { pendingDeleteItem = item }
                            )
                            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("search_history_row_${item.query.hashCode()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = palette.textPrimary.copy(alpha = 0.84f),
                            modifier = Modifier.size(22.dp)
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        Text(
                            text = item.query,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        if (!item.thumbnailUrl.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black)
                            ) {
                                AsyncImage(
                                    model = item.thumbnailUrl,
                                    contentDescription = item.query,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        IconButton(
                            onClick = { onFillQuery(item.query) },
                            modifier = Modifier.testTag("fill_search_query_${item.query.hashCode()}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NorthWest,
                                contentDescription = stringResource(R.string.cd_fill_search_query),
                                tint = palette.textPrimary.copy(alpha = 0.84f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            containerColor = palette.modalBg,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textPrimary,
            title = {
                Text(
                    text = target.query,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_delete_search_history_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteQuery(target.query)
                        pendingDeleteItem = null
                    },
                    modifier = Modifier.testTag("confirm_delete_search_history")
                ) {
                    Text(stringResource(R.string.cd_delete), color = palette.accentText)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(stringResource(R.string.action_cancel), color = palette.textMuted)
                }
            }
        )
    }
}
