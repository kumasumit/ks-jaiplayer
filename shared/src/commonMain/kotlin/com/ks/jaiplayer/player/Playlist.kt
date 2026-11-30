package com.ks.jaiplayer.player

/**
 * What plays one after another: the episodes of a series, a folder or several files. A single
 * file is a playlist of one. Immutable; moving returns a new playlist.
 */
data class Playlist(val items: List<MediaRef>, val index: Int = 0) {
    init {
        require(items.isNotEmpty()) { "A playlist needs at least one item" }
        require(index in items.indices) { "Index $index is outside the playlist" }
    }

    val current: MediaRef get() = items[index]
    val hasNext: Boolean get() = index < items.lastIndex
    val hasPrevious: Boolean get() = index > 0
    val size: Int get() = items.size

    fun next(): Playlist? = if (hasNext) copy(index = index + 1) else null
    fun previous(): Playlist? = if (hasPrevious) copy(index = index - 1) else null
    fun jumpTo(i: Int): Playlist? = if (i in items.indices) copy(index = i) else null
}
