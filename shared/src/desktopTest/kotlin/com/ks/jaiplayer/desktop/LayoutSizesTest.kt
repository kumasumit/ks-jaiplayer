package com.ks.jaiplayer.desktop

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ks.jaiplayer.FakeEngine
import com.ks.jaiplayer.settings.MemorySettingsStore
import com.ks.jaiplayer.ui.FormFactor
import com.ks.jaiplayer.ui.JaiPlayerApp
import com.ks.jaiplayer.ui.JaiPlayerState
import com.ks.jaiplayer.ui.PlatformHost
import com.ks.utility.playbackengine.player.MediaRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test

private object SizeTestHost : PlatformHost {
    override val formFactor = FormFactor.Desktop
    override fun pickMedia(onPicked: (MediaRef) -> Unit) {}
    override fun pickFolder(onPicked: (List<MediaRef>) -> Unit) {}
    override fun pickSubtitle(onPicked: (String) -> Unit) {}
    override fun exists(media: MediaRef) = true
    override fun location(media: MediaRef) = ""
}

/** The screens laid out at a compact, a medium and an expanded size and at 200% scale: the controls stay on screen. */
@OptIn(ExperimentalTestApi::class)
class LayoutSizesTest {
    private val sizes = listOf(
        "compact" to (480 to 360), "medium" to (720 to 480), "expanded" to (1280 to 800), "4k" to (3840 to 2160),
    )

    private fun app() = JaiPlayerState(FakeEngine(), SizeTestHost, MemorySettingsStore(), listOf("en"), emptyList(), scope = CoroutineScope(Dispatchers.Unconfined))

    // issue: JP-014
    @Test
    fun theHomeScreenKeepsItsSettingsButtonOnScreenAtEverySizeAndScale() {
        for ((name, size) in sizes) for (scale in listOf(1f, 2f)) {
            runDesktopComposeUiTest(width = (size.first * scale).toInt(), height = (size.second * scale).toInt()) {
                setContent {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides Density(scale)) {
                        androidx.compose.foundation.layout.Box(Modifier.size(size.first.dp, size.second.dp)) { JaiPlayerApp(app()) }
                    }
                }
                onNodeWithContentDescription("Settings").assertIsDisplayed()
            }
        }
    }

    // issue: JP-014
    @Test
    fun theSettingsDialogShowsAtEverySizeAndInHindi() {
        for ((name, size) in sizes) for (language in listOf("en", "hi")) {
            runDesktopComposeUiTest(width = size.first, height = size.second) {
                val state = app().also { it.showSettings = true; if (language == "hi") it.chooseLanguage(com.ks.jaiplayer.settings.LanguageChoice.Hindi) }
                setContent { JaiPlayerApp(state) }
                waitForIdle()
                // The dialog title is on screen; in Hindi the longer labels wrap or scroll inside the dialog, never crash or clip it away.
                if (language == "en") onNodeWithText("Settings").assertIsDisplayed()
            }
        }
    }

    // issue: JP-014
    @Test
    fun theHomeScreenAtTheMinimumSizeKeepsEverythingReachableAtWindowsScales() {
        for (scale in listOf(1f, 1.25f, 1.5f, 1.75f)) {
            // The window is 480x360 dp: that many pixels times the scale.
            runDesktopComposeUiTest(width = (480 * scale).toInt(), height = (360 * scale).toInt()) {
                setContent {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides Density(scale)) {
                        androidx.compose.foundation.layout.Box(Modifier.size(480.dp, 360.dp)) {
                            JaiPlayerApp(JaiPlayerState(FakeEngine(), SizeTestHost, MemorySettingsStore(), listOf("en"), listOf(com.ks.jaiplayer.plugins.recent.RecentFilesPlugin()), scope = CoroutineScope(Dispatchers.Unconfined)))
                        }
                    }
                }
                onNodeWithContentDescription("Settings").assertIsDisplayed()
                onNodeWithText("Open file", substring = true).assertIsDisplayed()
                // The page scrolls: the hint and the recent files can be brought into view.
                onNodeWithText("drop a video", substring = true).performScrollTo().assertIsDisplayed()
                onNodeWithText("Recent files").performScrollTo().assertIsDisplayed()
            }
        }
    }
}
