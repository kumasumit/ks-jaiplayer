package com.ks.jaiplayer.tvweb

data class Cue(val startMs: Long, val endMs: Long, val text: String)

private val timing = Regex("""^\s*(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{1,3})\s*-->\s*(?:(\d+):)?(\d{1,2}):(\d{2})[.,](\d{1,3}).*$""")
private val markup = Regex("""<[^>]*>|\{\\[^}]*\}""")

/** The cues of an SRT or WebVTT file, in time order; lines that are neither are skipped. */
fun parseSubtitles(file: String): List<Cue> {
    val lines = file.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val cues = mutableListOf<Cue>()
    var i = 0
    while (i < lines.size) {
        val match = timing.matchEntire(lines[i++]) ?: continue
        val g = match.groupValues
        fun time(h: Int) = (g[h].toLongOrNull() ?: 0) * 3_600_000 + g[h + 1].toLong() * 60_000 +
            g[h + 2].toLong() * 1000 + g[h + 3].padEnd(3, '0').toLong()
        val text = mutableListOf<String>()
        while (i < lines.size && lines[i].isNotBlank()) {
            if (timing.matches(lines[i])) break
            text += plainSubtitle(lines[i++])
        }
        val joined = text.joinToString("\n").trim()
        if (joined.isNotEmpty() && time(5) > time(1)) cues += Cue(time(1), time(5), joined)
    }
    return cues.sortedBy { it.startMs }
}

/** A subtitle line without its styling tags, as plain text. */
fun plainSubtitle(line: String): String = line.replace("<br />", "\n").replace("<br>", "\n").replace(markup, "")
    .replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&")

/** What is on screen at [positionMs]; overlapping cues show together. */
fun subtitleAt(cues: List<Cue>, positionMs: Long): String =
    cues.filter { positionMs >= it.startMs && positionMs < it.endMs }.joinToString("\n") { it.text }
