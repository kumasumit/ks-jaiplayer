package com.ks.jaiplayer.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState

/**
 * Remembers where the window was before full screen and puts it back exactly (JP-014): on Windows the frame
 * came back smaller and cropped, because it was left to the window system to restore itself.
 */
internal class FullScreenMemory {
    private var placement: WindowPlacement? = null
    private var size = androidx.compose.ui.unit.DpSize.Unspecified
    private var position: WindowPosition = WindowPosition.PlatformDefault

    fun enter(state: WindowState) {
        if (state.placement != WindowPlacement.Fullscreen) {
            placement = state.placement
            size = state.size
            position = state.position
        }
        state.placement = WindowPlacement.Fullscreen
    }

    fun leave(state: WindowState) {
        val before = placement
        placement = null
        if (before == WindowPlacement.Maximized) {
            state.placement = WindowPlacement.Maximized
            return
        }
        // Size and position go with the placement in one change, so the layout follows the restored size.
        if (size.isSpecified) state.size = size
        if (position.isSpecified) state.position = position
        state.placement = WindowPlacement.Floating
    }
}

/**
 * The shortcut handler for the whole window (JP-015): it sees every key whatever has the focus, so a shortcut
 * works right after a menu is closed with Escape, when no screen element holds the focus.
 */
internal fun windowShortcutHandler(ownMenuBar: Boolean, menus: () -> List<TopMenu>): (KeyEvent) -> Boolean =
    { event -> ownMenuBar && handleMenuShortcut(menus(), event) }

/** What the window handler does for a pressed key; the part the tests drive. */
internal fun windowShortcut(ownMenuBar: Boolean, menus: List<TopMenu>, key: Key): Boolean =
    ownMenuBar && runMenuShortcut(menus, key, ctrl = false, shift = false, alt = false, meta = false)
