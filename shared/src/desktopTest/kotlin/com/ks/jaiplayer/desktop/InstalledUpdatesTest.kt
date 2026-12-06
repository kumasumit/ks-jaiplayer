package com.ks.jaiplayer.desktop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InstalledUpdatesTest {
    // issue: JP-017
    @Test
    fun theInstallerOfTheVersionThatRunsIsDeletedAndANewerOneStays() {
        val dir = File.createTempFile("ks-jaiplayer-update", "").apply { delete(); mkdirs(); deleteOnExit() }
        val old = File(dir, "ks-jaiplayer-v1.15.0-macos-arm64.dmg").apply { writeText("x") }
        val same = File(dir, "ks-jaiplayer-v1.16.1-macos-arm64.dmg").apply { writeText("x") }
        val newer = File(dir, "ks-jaiplayer-v1.17.0-macos-arm64.dmg").apply { writeText("x") }
        assertEquals(2, removeInstalledUpdates(dir, "1.16.1"))
        assertFalse(old.exists())
        assertFalse(same.exists())
        assertTrue(newer.exists(), "an installer for a newer version, not yet run, stays")
        dir.deleteRecursively()
    }
}
