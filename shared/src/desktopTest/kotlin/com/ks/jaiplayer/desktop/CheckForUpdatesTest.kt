package com.ks.jaiplayer.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.ks.jaiplayer.FakeEngine
import com.ks.jaiplayer.settings.MemorySettingsStore
import com.ks.jaiplayer.ui.FormFactor
import com.ks.jaiplayer.ui.JaiPlayerApp
import com.ks.jaiplayer.ui.JaiPlayerState
import com.ks.jaiplayer.ui.PlatformHost
import com.ks.jaiplayer.update.DevUpdateService
import com.ks.jaiplayer.update.UpdateStatus
import com.ks.utility.playbackengine.player.MediaRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test

private object UpdateTestHost : PlatformHost {
    override val formFactor = FormFactor.Desktop
    override fun pickMedia(onPicked: (MediaRef) -> Unit) {}
    override fun pickFolder(onPicked: (List<MediaRef>) -> Unit) {}
    override fun pickSubtitle(onPicked: (String) -> Unit) {}
    override fun exists(media: MediaRef) = true
    override fun location(media: MediaRef) = ""
}

@OptIn(ExperimentalTestApi::class)
class CheckForUpdatesTest {
    // issue: JP-018
    // issue: JP-020
    @Test
    fun aDevBuildHasTheCheckForUpdatesActionAndSaysItLooksForNoProductionVersion() {
        val updates = DevUpdateService("1.16.1-dev+abc")
        val state = JaiPlayerState(FakeEngine(), UpdateTestHost, MemorySettingsStore(), listOf("en"), emptyList(), updates, scope = CoroutineScope(Dispatchers.Unconfined))
        state.showSettings = true
        runDesktopComposeUiTest(width = 720, height = 800) {
            setContent { JaiPlayerApp(state) }
            onNodeWithText("Check for updates").performScrollTo().assertIsDisplayed().performClick()
            waitForIdle()
            waitUntil(timeoutMillis = 3_000) { updates.status.value == UpdateStatus.DevBuild }
            onNodeWithText("Checked just now", substring = true).performScrollTo().assertIsDisplayed()
        }
    }

    // issue: JP-022
    @Test
    fun theCheckButtonStaysEnabledWhileItChecksSoTheRemoteKeepsItsFocus() {
        val updates = DevUpdateService("1.16.1-dev+abc")
        val state = JaiPlayerState(FakeEngine(), UpdateTestHost, MemorySettingsStore(), listOf("en"), emptyList(), updates, scope = CoroutineScope(Dispatchers.Unconfined))
        state.showSettings = true
        runDesktopComposeUiTest(width = 720, height = 800) {
            setContent { JaiPlayerApp(state) }
            onNodeWithText("Check for updates").performScrollTo().performClick()
            // While the status is "Checking…" the button is still enabled.
            onNodeWithText("Check for updates").assertIsEnabled()
            waitUntil(timeoutMillis = 3_000) { updates.status.value == UpdateStatus.DevBuild }
        }
    }
}
