package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.player.naturalNameOrder

/** A file or folder. [path] names it to its source; [url] is what a player opens. */
data class TvEntry(val name: String, val path: String, val url: String, val isFolder: Boolean = false)

private val videoTypes = setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "wmv", "mpg", "mpeg", "ts", "m2ts", "mts", "3gp")
private val audioTypes = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "ac3", "eac3")
private val subtitleTypes = setOf("srt", "vtt")

private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()

fun isMedia(name: String): Boolean = extension(name).let { it in videoTypes || it in audioTypes }
fun isSubtitle(name: String): Boolean = extension(name) in subtitleTypes

/** What a folder shows: folders first, then videos and music, both in natural name order. */
fun browsable(entries: List<TvEntry>): List<TvEntry> =
    entries.filter { !it.name.startsWith(".") && (it.isFolder || isMedia(it.name)) }
        .sortedWith(compareByDescending<TvEntry> { it.isFolder }.thenBy(naturalNameOrder) { it.name })

/** What plays one after another: the media of the folder [media] is in. */
fun episodesOf(entries: List<TvEntry>): List<TvEntry> = browsable(entries).filterNot { it.isFolder }

/** The subtitle files beside [media] named after it: `Name.srt`, `Name.hi.vtt`. */
fun sidecarSubtitles(media: TvEntry, siblings: List<TvEntry>): List<TvEntry> {
    val base = media.name.substringBeforeLast('.').lowercase()
    return siblings.filter { s ->
        if (s.isFolder || !isSubtitle(s.name)) return@filter false
        val stem = s.name.substringBeforeLast('.').lowercase()
        stem == base || stem.startsWith("$base.")
    }.sortedWith(compareBy(naturalNameOrder) { it.name })
}

/** An http or https link with a server name, trimmed; null for anything else. */
fun networkLink(text: String): String? {
    val link = text.trim()
    val scheme = listOf("http://", "https://").firstOrNull { link.startsWith(it, ignoreCase = true) } ?: return null
    val host = link.substring(scheme.length).substringBefore('/').substringBefore('?').substringBefore('#')
    return link.takeIf { host.substringAfterLast('@').isNotEmpty() && link.none { it.isWhitespace() } }
}

/** A link's title: its file name, or the server's name. Never the query, which may hold a key. */
fun linkTitle(link: String): String {
    val path = link.substringBefore('?').substringBefore('#').substringAfter("://").trimEnd('/')
    val name = if ('/' in path) path.substringAfterLast('/') else path.substringAfterLast('@')
    return name.replace("%20", " ")
}
