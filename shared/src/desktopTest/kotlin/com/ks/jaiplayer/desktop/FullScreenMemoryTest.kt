package com.ks.jaiplayer.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FullScreenMemoryTest {
    // issue: JP-014
    @Test
    fun leavingFullScreenPutsTheWindowBackWhereAndHowBigItWas() {
        val state = WindowState(size = DpSize(630.dp, 375.dp), position = WindowPosition(200.dp, 120.dp))
        val memory = FullScreenMemory()
        memory.enter(state)
        assertEquals(WindowPlacement.Fullscreen, state.placement)
        // The window system changes the frame while full screen (here: small and at the corner, as on Windows).
        state.size = DpSize(500.dp, 320.dp)
        state.position = WindowPosition(0.dp, 0.dp)
        memory.leave(state)
        assertEquals(WindowPlacement.Floating, state.placement)
        assertEquals(DpSize(630.dp, 375.dp), state.size)
        assertEquals(WindowPosition(200.dp, 120.dp), state.position)
    }

    // issue: JP-014
    @Test
    fun aMaximisedWindowComesBackMaximised() {
        val state = WindowState(placement = WindowPlacement.Maximized, size = DpSize(900.dp, 600.dp))
        val memory = FullScreenMemory()
        memory.enter(state)
        memory.leave(state)
        assertEquals(WindowPlacement.Maximized, state.placement)
    }

    // issue: JP-015
    @Test
    fun theWindowHandlerRunsShortcutsWithoutAnyScreenElementHoldingTheFocus() {
        var fullScreen = false
        val menus = listOf(TopMenu("View", true, listOf(MenuItemNode("Full screen", shortcut = MenuShortcut(Key.F11), onClick = { fullScreen = !fullScreen }))))
        assertTrue(windowShortcut(true, menus, Key.F11))
        assertTrue(fullScreen)
        assertFalse(windowShortcut(true, menus, Key.A))
    }

    // issue: JP-015
    @Test
    fun macKeepsItsSystemMenuShortcuts() {
        var ran = false
        val menus = listOf(TopMenu("View", true, listOf(MenuItemNode("Full screen", shortcut = MenuShortcut(Key.F11), onClick = { ran = true }))))
        assertFalse(windowShortcut(false, menus, Key.F11))
        assertFalse(ran)
    }
}
