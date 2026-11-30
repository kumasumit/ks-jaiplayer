package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.plugins.resume.ResumePositions
import com.ks.jaiplayer.settings.MemorySettingsStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TvWebTest {
    private fun file(name: String, folder: Boolean = false) = TvEntry(name, "/v/$name", "file:///v/$name", folder)

    @Test
    fun folderShowsFoldersThenMediaInNaturalOrder() {
        val all = listOf(file("Episode 10.mkv"), file("Episode 2.MKV"), file("notes.txt"), file(".hidden.mp4"),
            file("Zed", folder = true), file("Episode 2.srt"))
        assertEquals(listOf("Zed", "Episode 2.MKV", "Episode 10.mkv"), browsable(all).map { it.name })
        assertEquals(listOf("Episode 2.MKV", "Episode 10.mkv"), episodesOf(all).map { it.name })
    }

    @Test
    fun subtitlesBesideTheVideoAreFoundByName() {
        val video = file("Show S01E01.mkv")
        val all = listOf(video, file("Show S01E01.srt"), file("show s01e01.hi.vtt"), file("Show S01E010.srt"), file("Show S01E02.srt"))
        assertEquals(listOf("show s01e01.hi.vtt", "Show S01E01.srt"), sidecarSubtitles(video, all).map { it.name }.sortedBy { it.lowercase() })
    }

    @Test
    fun onlyHttpLinksWithAServerAreAccepted() {
        assertEquals("http://nas.local/a.mp4", networkLink("  http://nas.local/a.mp4 "))
        assertEquals("HTTPS://x.test/a", networkLink("HTTPS://x.test/a"))
        listOf("", "nas/a.mp4", "file:///a.mp4", "http://", "https:///a", "http://a b/c").forEach { assertNull(networkLink(it), it) }
    }

    @Test
    fun linkTitleNeverShowsTheQuery() {
        assertEquals("My film.mp4", linkTitle("https://x.test/a/My%20film.mp4?token=secret"))
        assertEquals("x.test", linkTitle("https://user:pw@x.test/?token=secret"))
    }

    @Test
    fun readsSrt() {
        val cues = parseSubtitles("﻿1\r\n00:00:01,500 --> 00:00:03,000\r\n<i>Hello</i>\r\nworld &amp; all\r\n\r\n2\r\n01:00:00,000 --> 01:00:02,000\r\n{\\an8}Later\r\n")
        assertEquals(listOf(Cue(1500, 3000, "Hello\nworld & all"), Cue(3_600_000, 3_602_000, "Later")), cues)
    }

    @Test
    fun readsWebVttWithShortTimesAndSettings() {
        val cues = parseSubtitles("WEBVTT\n\nNOTE skip\n\nid1\n00:02.000 --> 00:04.500 line:80%\nनमस्ते\n")
        assertEquals(listOf(Cue(2000, 4500, "नमस्ते")), cues)
        assertEquals("नमस्ते", subtitleAt(cues, 2000))
        assertEquals("", subtitleAt(cues, 4500))
    }

    @Test
    fun bothRemotesHaveBack() {
        assertEquals(RemoteKey.Back, remoteKey(10009))
        assertEquals(RemoteKey.Back, remoteKey(461))
        assertNull(remoteKey(65))
    }

    @Test
    fun focusStaysOnWhatIsThere() {
        val rows = listOf(3, 1, 5)
        assertEquals(Focus(0, 0), Focus().move(RemoteKey.Left, rows))
        assertEquals(Focus(0, 0), Focus().move(RemoteKey.Up, rows))
        assertEquals(Focus(1, 0), Focus(0, 2).move(RemoteKey.Down, rows))
        assertEquals(Focus(2, 4), Focus(2, 4).move(RemoteKey.Right, rows))
        assertEquals(Focus(0, 0), Focus(5, 5).within(emptyList()))
    }

    @Test
    fun backClosesMenuThenControlsThenVideo() {
        assertEquals(PlayerCommand.CloseMenu, playerCommand(RemoteKey.Back, controls = true, menu = true))
        assertEquals(PlayerCommand.HideControls, playerCommand(RemoteKey.Back, controls = true, menu = false))
        assertEquals(PlayerCommand.Exit, playerCommand(RemoteKey.Back, controls = false, menu = false))
        assertEquals(PlayerCommand.SeekBack, playerCommand(RemoteKey.Left, controls = false, menu = false))
        assertEquals(PlayerCommand.TogglePlay, playerCommand(RemoteKey.Ok, controls = false, menu = false))
        assertEquals(PlayerCommand.Activate, playerCommand(RemoteKey.Ok, controls = true, menu = false))
    }

    @Test
    fun seekStaysInsideTheVideo() {
        assertEquals(0, seekTarget(4000, -SEEK_STEP_MS, 60_000))
        assertEquals(59_000, seekTarget(55_000, SEEK_STEP_MS, 60_000))
        assertEquals(65_000, seekTarget(55_000, SEEK_STEP_MS, 0))
    }

    @Test
    fun textsFollowTheChoiceThenTheTv() {
        assertEquals("hi", pickLanguage(null, "hi-IN"))
        assertEquals("en", pickLanguage("en", "hi-IN"))
        assertEquals("en", pickLanguage(null, "fr-FR"))
        assertTrue(Texts("hi").get("tv.browse") != Texts("en").get("tv.browse"))
        assertEquals("USB drive A", Texts("en").get("tv.usb", "name" to "A"))
        assertEquals("Back 10 seconds", Texts("en").count("player.seekBack", 10))
    }

    @Test
    fun everyEnglishTextHasHindi() = assertEquals(emptySet(), strings_en.keys - strings_hi.keys)

    @Test
    fun resumeIsTheSharedOne() {
        val positions = ResumePositions(MemorySettingsStore())
        positions.record("file:///a.mkv", "a", 60_000, 600_000, 1)
        assertEquals(60_000, positions.get("file:///a.mkv")?.positionMs)
        positions.record("file:///a.mkv", "a", 599_000, 600_000, 2)
        assertNull(positions.get("file:///a.mkv"))
    }
}
