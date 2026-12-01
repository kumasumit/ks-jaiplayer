package com.ks.jaiplayer.player

import com.ks.utility.playbackengine.player.MediaRef
import com.ks.utility.playbackui.EpisodeItem
import com.ks.utility.playbackui.EpisodeList
import com.ks.utility.playbackui.SongDetails

/** Sound-only file types: such a file is shown and played as a song. */
val audioExtensions = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "oga", "opus", "wma", "alac", "aiff", "mka")

fun isSong(media: MediaRef): Boolean = listOf(media.title, media.uri.substringBefore('?').substringBefore('#'))
    .any { it.substringAfterLast('.', "").lowercase() in audioExtensions }

/**
 * [list] as the player screen shows it: a folder or series, a queue of songs, or a single song as
 * a queue of one; null for a single video.
 */
fun episodeListOf(list: Playlist): EpisodeList? {
    if (list.size == 1 && !isSong(list.current)) return null
    return EpisodeList(
        list.items.map { EpisodeItem(it.uri, it.title, song = if (isSong(it)) SongDetails() else null) },
        list.index,
    )
}
