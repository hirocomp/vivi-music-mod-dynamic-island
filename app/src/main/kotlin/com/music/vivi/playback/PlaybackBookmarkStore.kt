package com.music.vivi.playback

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class PlaybackBookmark(
    val id: String,
    val mediaId: String,
    val title: String,
    val positionMs: Long,
    val createdAtMs: Long,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null
)

class PlaybackBookmarkStore(context: Context) {
    private val preferences = context.getSharedPreferences("playback_bookmarks", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    fun forTrack(mediaId: String): List<PlaybackBookmark> = synchronized(lock) {
        read().filter { it.mediaId == mediaId }.sortedByDescending { it.createdAtMs }
    }

    fun add(
        mediaId: String,
        title: String,
        positionMs: Long,
        loopStartMs: Long? = null,
        loopEndMs: Long? = null
    ): List<PlaybackBookmark> = synchronized(lock) {
        val all = read().toMutableList()
        val bookmark = PlaybackBookmark(
            id = UUID.randomUUID().toString(),
            mediaId = mediaId,
            title = title,
            positionMs = positionMs.coerceAtLeast(0L),
            createdAtMs = System.currentTimeMillis(),
            loopStartMs = loopStartMs,
            loopEndMs = loopEndMs
        )
        all.add(bookmark)
        preferences.edit().putString(KEY_BOOKMARKS, json.encodeToString(all)).apply()
        all.filter { it.mediaId == mediaId }.sortedByDescending { it.createdAtMs }
    }

    fun delete(bookmarkId: String) = synchronized(lock) {
        val remaining = read().filterNot { it.id == bookmarkId }
        preferences.edit().putString(KEY_BOOKMARKS, json.encodeToString(remaining)).apply()
    }

    fun rename(bookmarkId: String, title: String): Boolean = synchronized(lock) {
        require(title.isNotBlank()) { "Timestamp name cannot be blank" }
        val all = read().toMutableList()
        val index = all.indexOfFirst { it.id == bookmarkId }
        if (index < 0) return@synchronized false

        all[index] = all[index].copy(title = title)
        preferences.edit().putString(KEY_BOOKMARKS, json.encodeToString(all)).apply()
        true
    }

    private fun read(): List<PlaybackBookmark> =
        preferences.getString(KEY_BOOKMARKS, null)
            ?.let { json.decodeFromString<List<PlaybackBookmark>>(it) }
            .orEmpty()

    companion object {
        private const val KEY_BOOKMARKS = "saved_bookmarks"
    }
}
