package com.music.vivi.ui.menu

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.models.MediaMetadata
import com.music.vivi.playback.PlaybackBookmarkStore

@Composable
internal fun PlaybackLoopBookmarkDialog(
    mediaMetadata: MediaMetadata,
    onDismiss: () -> Unit,
    onLoopActiveChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val bookmarkStore = remember(context) { PlaybackBookmarkStore(context) }
    val activeLoopBounds = remember(mediaMetadata.id, playerConnection.service) {
        playerConnection.service.activeAbLoopBounds()
    }
    var loopStartMs by remember(mediaMetadata.id, playerConnection.service) {
        mutableStateOf(activeLoopBounds?.first)
    }
    var loopEndMs by remember(mediaMetadata.id, playerConnection.service) {
        mutableStateOf(activeLoopBounds?.second)
    }
    var bookmarks by remember(mediaMetadata.id) {
        mutableStateOf(bookmarkStore.forTrack(mediaMetadata.id))
    }
    var editingBookmarkId by remember(mediaMetadata.id) { mutableStateOf<String?>(null) }
    var editingBookmarkName by remember(mediaMetadata.id) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.mod_ab_loop_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            playerConnection.service.clearAbLoop()
                            loopStartMs = playerConnection.player.currentPosition.coerceAtLeast(0L)
                            loopEndMs = null
                            onLoopActiveChange(false)
                        }
                    ) {
                        Text(stringResource(R.string.mod_set_loop_start))
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            playerConnection.service.clearAbLoop()
                            loopEndMs = playerConnection.player.currentPosition.coerceAtLeast(0L)
                            onLoopActiveChange(false)
                        }
                    ) {
                        Text(stringResource(R.string.mod_set_loop_end))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(
                            R.string.mod_loop_point_a,
                            loopStartMs?.let(::formatPlaybackPosition)
                                ?: stringResource(R.string.mod_loop_point_unset)
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(
                            R.string.mod_loop_point_b,
                            loopEndMs?.let(::formatPlaybackPosition)
                                ?: stringResource(R.string.mod_loop_point_unset)
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val start = loopStartMs
                            val end = loopEndMs
                            if (start == null || end == null || end <= start) {
                                Toast.makeText(context, R.string.mod_invalid_loop_end, Toast.LENGTH_SHORT).show()
                            } else {
                                try {
                                    playerConnection.service.setAbLoop(start, end)
                                    onLoopActiveChange(true)
                                } catch (e: IllegalArgumentException) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: context.getString(R.string.mod_invalid_loop_end),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } catch (e: IllegalStateException) {
                                    Toast.makeText(
                                        context,
                                        e.message ?: context.getString(R.string.mod_invalid_loop_end),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.mod_start_loop))
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            playerConnection.service.clearAbLoop()
                            loopStartMs = null
                            loopEndMs = null
                            onLoopActiveChange(false)
                        }
                    ) {
                        Text(stringResource(R.string.mod_clear_loop))
                    }
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val activeLoop = playerConnection.service.activeAbLoopBounds()
                        bookmarks = bookmarkStore.add(
                            mediaMetadata.id,
                            mediaMetadata.title,
                            playerConnection.player.currentPosition.coerceAtLeast(0L),
                            loopStartMs = activeLoop?.first,
                            loopEndMs = activeLoop?.second
                        )
                        Toast.makeText(context, R.string.mod_bookmark_saved, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.mod_save_bookmark))
                }
                Text(
                    text = stringResource(R.string.mod_bookmarks_title),
                    style = MaterialTheme.typography.titleSmall
                )
                if (bookmarks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.mod_bookmarks_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    bookmarks.forEach { bookmark ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val player = playerConnection.player
                                    if (
                                        player.currentMediaItemIndex < 0 ||
                                        !player.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                                    ) {
                                        Toast.makeText(
                                            context,
                                            R.string.mod_bookmark_seek_unavailable,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@TextButton
                                    }
                                    val savedLoopStart = bookmark.loopStartMs
                                    val savedLoopEnd = bookmark.loopEndMs
                                    if (
                                        (savedLoopStart == null) != (savedLoopEnd == null) ||
                                        (savedLoopStart != null && savedLoopEnd != null && savedLoopEnd <= savedLoopStart)
                                    ) {
                                        Toast.makeText(
                                            context,
                                            R.string.mod_invalid_loop_end,
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        return@TextButton
                                    }
                                    try {
                                        if (savedLoopStart != null && savedLoopEnd != null) {
                                            playerConnection.service.setAbLoop(savedLoopStart, savedLoopEnd)
                                            player.seekTo(player.currentMediaItemIndex, savedLoopStart)
                                            onLoopActiveChange(true)
                                        } else {
                                            player.seekTo(player.currentMediaItemIndex, bookmark.positionMs)
                                        }
                                        player.play()
                                        onDismiss()
                                    } catch (e: IllegalArgumentException) {
                                        Toast.makeText(
                                            context,
                                            e.message ?: context.getString(R.string.mod_invalid_loop_end),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (e: IllegalStateException) {
                                        Toast.makeText(
                                            context,
                                            e.message ?: context.getString(R.string.mod_invalid_loop_end),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            ) {
                                Text(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = "${formatPlaybackPosition(bookmark.positionMs)}  ${bookmark.title}"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        editingBookmarkId = bookmark.id
                                        editingBookmarkName = bookmark.title
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.edit),
                                        contentDescription = stringResource(R.string.mod_bookmark_edit_name),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        bookmarkStore.delete(bookmark.id)
                                        bookmarks = bookmarkStore.forTrack(mediaMetadata.id)
                                    }
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.delete),
                                        contentDescription = stringResource(R.string.mod_bookmark_delete),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        }
    )

    if (editingBookmarkId != null) {
        AlertDialog(
            onDismissRequest = { editingBookmarkId = null },
            title = { Text(stringResource(R.string.mod_bookmark_edit_name_title)) },
            text = {
                OutlinedTextField(
                    value = editingBookmarkName,
                    onValueChange = { editingBookmarkName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.mod_bookmark_name_label)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bookmarkId = editingBookmarkId ?: return@TextButton
                        val name = editingBookmarkName.trim()
                        if (bookmarkStore.rename(bookmarkId, name)) {
                            bookmarks = bookmarkStore.forTrack(mediaMetadata.id)
                            editingBookmarkId = null
                        } else {
                            Toast.makeText(
                                context,
                                R.string.mod_bookmark_rename_failed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    enabled = editingBookmarkName.isNotBlank()
                ) {
                    Text(stringResource(R.string.mod_bookmark_save_name))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmarkId = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

private fun formatPlaybackPosition(positionMs: Long): String {
    val totalSeconds = (positionMs / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
