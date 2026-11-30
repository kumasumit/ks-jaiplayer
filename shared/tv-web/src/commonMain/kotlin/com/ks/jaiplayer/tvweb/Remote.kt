package com.ks.jaiplayer.tvweb

/** What a key of the remote means. */
enum class RemoteKey { Up, Down, Left, Right, Ok, Back, PlayPause, Play, Pause, Stop, Rewind, Forward }

/** The key codes of Samsung (Back 10009) and LG (Back 461) remotes, and a keyboard's for testing. */
fun remoteKey(code: Int): RemoteKey? = when (code) {
    38 -> RemoteKey.Up
    40 -> RemoteKey.Down
    37 -> RemoteKey.Left
    39 -> RemoteKey.Right
    13 -> RemoteKey.Ok
    10009, 461, 27 -> RemoteKey.Back
    10252 -> RemoteKey.PlayPause
    415 -> RemoteKey.Play
    19 -> RemoteKey.Pause
    413 -> RemoteKey.Stop
    412 -> RemoteKey.Rewind
    417 -> RemoteKey.Forward
    else -> null
}

/** Where the focus is among rows of things: [rows] holds each row's number of items. */
data class Focus(val row: Int = 0, val column: Int = 0) {
    fun move(key: RemoteKey, rows: List<Int>): Focus {
        if (rows.isEmpty()) return Focus()
        val here = within(rows)
        return when (key) {
            RemoteKey.Up -> Focus(here.row - 1, here.column).within(rows)
            RemoteKey.Down -> Focus(here.row + 1, here.column).within(rows)
            RemoteKey.Left -> Focus(here.row, here.column - 1).within(rows)
            RemoteKey.Right -> Focus(here.row, here.column + 1).within(rows)
            else -> here
        }
    }

    /** This focus moved inside what is there now. */
    fun within(rows: List<Int>): Focus {
        if (rows.isEmpty()) return Focus()
        val r = row.coerceIn(0, rows.lastIndex)
        return Focus(r, column.coerceIn(0, maxOf(0, rows[r] - 1)))
    }
}

const val SEEK_STEP_MS = 10_000L

/** What the player does for a key. */
enum class PlayerCommand { TogglePlay, Play, Pause, SeekBack, SeekForward, ShowControls, HideControls, CloseMenu, MoveFocus, Activate, Exit }

/**
 * The player's keys. With the controls hidden the arrows seek and OK pauses; with them shown the
 * arrows move the focus. Back closes a menu, then hides the controls, then leaves the video.
 */
fun playerCommand(key: RemoteKey, controls: Boolean, menu: Boolean): PlayerCommand = when (key) {
    RemoteKey.PlayPause -> PlayerCommand.TogglePlay
    RemoteKey.Play -> PlayerCommand.Play
    RemoteKey.Pause -> PlayerCommand.Pause
    RemoteKey.Rewind -> PlayerCommand.SeekBack
    RemoteKey.Forward -> PlayerCommand.SeekForward
    RemoteKey.Stop -> PlayerCommand.Exit
    RemoteKey.Back -> if (menu) PlayerCommand.CloseMenu else if (controls) PlayerCommand.HideControls else PlayerCommand.Exit
    RemoteKey.Ok -> if (menu || controls) PlayerCommand.Activate else PlayerCommand.TogglePlay
    RemoteKey.Left -> if (menu || controls) PlayerCommand.MoveFocus else PlayerCommand.SeekBack
    RemoteKey.Right -> if (menu || controls) PlayerCommand.MoveFocus else PlayerCommand.SeekForward
    RemoteKey.Up, RemoteKey.Down -> if (menu || controls) PlayerCommand.MoveFocus else PlayerCommand.ShowControls
}

/** A seek target inside the video; an unknown length (0) limits nothing but the start. */
fun seekTarget(positionMs: Long, byMs: Long, durationMs: Long): Long {
    val target = maxOf(0, positionMs + byMs)
    return if (durationMs > 0) minOf(target, maxOf(0, durationMs - 1000)) else target
}
