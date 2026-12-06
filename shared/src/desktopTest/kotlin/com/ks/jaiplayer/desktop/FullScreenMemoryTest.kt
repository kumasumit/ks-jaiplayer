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
        val access = FakeAccess(java.awt.Rectangle(0, 0, 1536, 864), maximized = true)
        memory.enter(state, access)
        memory.leave(state)
        // Out of full screen the system leaves it borderless and not maximised (JP-014b): it is maximised again.
        access.maximized = false
        kotlinx.coroutines.test.runTest { memory.settle(state, access) { } }
        assertEquals(WindowPlacement.Maximized, state.placement)
        assertTrue(access.maximized)
    }

    private class FakeAccess(override var bounds: java.awt.Rectangle, override var maximized: Boolean = false) : WindowAccess {
        var nudges = 0
        override fun nudge() { nudges++ }
    }

    // issue: JP-014
    @Test
    fun theFrameComesBackInTheWindowsOwnUnitsAtEveryScale() {
        for (scale in listOf(1.25f, 1.5f, 1.75f, 2f)) {
            val state = WindowState(size = DpSize(1120.dp, 720.dp), position = WindowPosition(48.dp, 48.dp))
            val before = java.awt.Rectangle(48, 48, 1120, 720)
            val access = FakeAccess(before)
            val memory = FullScreenMemory()
            memory.enter(state, access)
            // The system comes back with the frame divided by the scale (the bug on the laptop).
            access.bounds = java.awt.Rectangle((48 / scale).toInt(), (48 / scale).toInt(), (1120 / scale).toInt(), (720 / scale).toInt())
            memory.leave(state)
            kotlinx.coroutines.test.runTest { memory.settle(state, access) { } }
            assertEquals(before, access.bounds, "scale $scale")
            assertEquals(1, access.nudges, "the content is laid out again at scale $scale")
        }
    }

    // issue: JP-014
    @Test
    fun theMinimumIs480By360DpWhateverTheScale() {
        assertEquals(DpSize(480.dp, 360.dp), atLeastMinimum(DpSize(384.dp, 288.dp)))
        assertEquals(DpSize(900.dp, 600.dp), atLeastMinimum(DpSize(900.dp, 600.dp)))
        assertEquals(600 to 450, minimumPixels(1.25f))
        assertEquals(720 to 540, minimumPixels(1.5f))
        assertEquals(840 to 630, minimumPixels(1.75f))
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
