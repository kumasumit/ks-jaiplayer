package com.ks.jaiplayer.desktop

import java.io.File

/**
 * A DEV-only test hook: when a DEV build runs with `JAIPLAYER_STATE_FILE` set, the app writes what is on screen to that
 * file each time it changes (one JSON line, the file replaced), so a script can check the app without anyone looking at it
 * (owner rule 2026-12-06: no hand tests). Never active in a production build.
 */
object StateReport {
    /** The file to write, or null: a production build never reports. */
    fun target(isDev: Boolean, env: (String) -> String? = System::getenv): File? =
        if (isDev) env("JAIPLAYER_STATE_FILE")?.takeIf { it.isNotBlank() }?.let(::File) else null

    fun json(screen: String, openProblem: String?, openProblemName: String, title: String?, settingsOpen: Boolean, widthPx: Int, heightPx: Int): String =
        "{" +
            "\"screen\":" + quote(screen) +
            ",\"openProblem\":" + (openProblem?.let(::quote) ?: "null") +
            ",\"openProblemName\":" + quote(openProblemName) +
            ",\"title\":" + (title?.let(::quote) ?: "null") +
            ",\"settingsOpen\":" + settingsOpen +
            ",\"widthPx\":" + widthPx + ",\"heightPx\":" + heightPx +
            "}"

    private fun quote(s: String): String {
        val out = StringBuilder("\"")
        for (c in s) when {
            c == '"' -> out.append("\\\"")
            c == '\\' -> out.append("\\\\")
            c < ' ' -> out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> out.append(c)
        }
        return out.append('"').toString()
    }

    /** Replaces the file (a temp file renamed over it, so a reader never sees half a line). */
    fun write(file: File, json: String) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(file)) file.writeText(json)
        }
    }
}
