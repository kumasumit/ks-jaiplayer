package com.ks.jaiplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ks.utility.playbackengine.player.MediaRef
import com.ks.jaiplayer.player.PlayerController
import com.ks.utility.playbackengine.player.PlayerEngine
import com.ks.jaiplayer.player.Playlist
import com.ks.jaiplayer.plugin.JaiPlugin
import com.ks.jaiplayer.plugin.PluginContext
import com.ks.jaiplayer.plugin.PluginRegistry
import com.ks.jaiplayer.plugin.PrefixedSettings
import com.ks.jaiplayer.settings.LanguageChoice
import com.ks.jaiplayer.settings.SettingsStore
import com.ks.jaiplayer.settings.SoundSettingsStore
import com.ks.jaiplayer.player.PlayerAction
import com.ks.utility.playbackui.EpisodeItem
import com.ks.utility.playbackui.EpisodeList
import com.ks.utility.playbackui.EpisodeNavigator
import com.ks.utility.playbackui.PlaybackMarks
import com.ks.utility.playbackui.PlayerEvent
import com.ks.utility.playbackui.PlayerStateHolder
import com.ks.utility.playbackui.ProgressListener
import com.ks.utility.playbackui.marksFromChapters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.ks.jaiplayer.settings.languageChoice
import com.ks.jaiplayer.settings.resolveLanguage
import com.ks.jaiplayer.settings.setLanguageChoice
import com.ks.jaiplayer.update.UpdateService

enum class Screen { Home, Player }

/** The state of the whole app, the same on every platform. */
class JaiPlayerState(
    val engine: PlayerEngine,
    val host: PlatformHost,
    private val settings: SettingsStore,
    /** The system's preferred languages, most preferred first (BCP 47 tags). */
    private val systemLanguages: List<String>,
    plugins: List<JaiPlugin> = emptyList(),
    /** App updates from GitHub; null where the platform has none. */
    val updates: UpdateService? = null,
    /** Runs on the interface's thread; the player's state is made in it. */
    private val scope: CoroutineScope = MainScope(),
) {
    val controller = PlayerController(engine)
    val plugins = PluginRegistry()

    var screen by mutableStateOf(Screen.Home)
        private set
    /** What is playing and what comes next; null on the home screen. */
    var playlist by mutableStateOf<Playlist?>(null)
        private set
    var fullScreen by mutableStateOf(false)
    var languageChoice by mutableStateOf(settings.languageChoice())
        private set
    var showSettings by mutableStateOf(false)

    val language: String get() = resolveLanguage(languageChoice, systemLanguages)

    /** The folder or series playing, as the player screen lists it; null for a single file. */
    private val episodes = MutableStateFlow<EpisodeList?>(null)
    private val titles = mutableMapOf<String, String>()

    private val navigator = object : EpisodeNavigator {
        override val episodes = this@JaiPlayerState.episodes
        override fun play(id: String) {
            val list = playlist ?: return
            jumpTo(list.items.indexOfFirst { it.uri == id })
        }
    }

    /** Skip intro and the credits come from the file's own chapters. */
    private val chapterMarks = PlaybackMarks { id ->
        engine.state.map { s -> if (s.media?.uri == id) marksFromChapters(s.chapters, s.durationMs) else emptyList() }
            .distinctUntilChanged()
    }

    /** The state behind ks-utility's player screen. */
    val player: PlayerStateHolder

    init {
        require(plugins.map { it.id }.toSet().size == plugins.size) { "Two plugins share an id" }
        plugins.forEach { plugin ->
            plugin.install(
                PluginContext(engine, controller, host, PrefixedSettings(settings, "plugin.${plugin.id}."), ::open, this.plugins),
            )
        }
        player = PlayerStateHolder(
            engine, scope, navigator, chapterMarks,
            progress = ProgressListener { uri, positionMs, durationMs ->
                this.plugins.progress(uri, titles[uri] ?: uri, positionMs, durationMs)
            },
            sound = SoundSettingsStore(settings),
        )
    }

    /** Plays one file. */
    fun open(media: MediaRef) = play(Playlist(listOf(media)), resume = true)

    /** Plays [items] one after another (a series, a folder, several dropped files), from [start]. */
    fun openAll(items: List<MediaRef>, start: Int = 0) {
        if (items.isNotEmpty()) play(Playlist(items, start.coerceIn(items.indices)), resume = true)
    }

    fun next() { playlist?.next()?.let(::play) }
    fun previous() { playlist?.previous()?.let(::play) }
    fun jumpTo(index: Int) { playlist?.jumpTo(index)?.let(::play) }

    /**
     * What a key outside the player screen does (a media key, the menu bar, the picture-in-picture
     * window's buttons).
     */
    fun perform(action: PlayerAction) {
        when (action) {
            PlayerAction.TogglePlay -> player.onEvent(PlayerEvent.TogglePlay)
            PlayerAction.NextItem -> next()
            PlayerAction.PreviousItem -> previous()
            else -> controller.perform(action)
        }
    }

    /** The app leaves the screen or quits: the position is kept. */
    fun onBackground() = player.onEvent(PlayerEvent.Background)

    fun dispose() = scope.cancel()

    /**
     * Plays the current item of [list]. A file the viewer picked ([resume]) may continue where it
     * was left, after asking; the next and previous ones start at the beginning.
     */
    private fun play(list: Playlist, resume: Boolean = false) {
        // The position of what is left behind is reported before the playlist moves on.
        if (playlist != null) onBackground()
        playlist = list
        val media = list.current
        list.items.forEach { titles[it.uri] = it.title }
        episodes.value = if (list.size > 1) EpisodeList(list.items.map { EpisodeItem(it.uri, it.title) }, list.index) else null
        val saved = if (resume) plugins.savedPosition(media.uri) else null
        if (resume) player.open(media, saved?.first ?: 0, saved?.second ?: 0) else engine.open(media)
        screen = Screen.Player
        plugins.mediaOpened(media)
    }

    /** The in-app media browser while it is open (the TV app, which often has no system picker). */
    var browse by mutableStateOf<BrowseMode?>(null)

    fun pickAndOpen() { if (host.library != null) browse = BrowseMode.File else host.pickMedia(::open) }

    fun pickFolderAndOpen() { if (host.library != null) browse = BrowseMode.Folder else host.pickFolder { openAll(it) } }

    /** Called by the browser with what was chosen. */
    fun browsed(items: List<MediaRef>) {
        browse = null
        openAll(items)
    }

    fun closePlayer() {
        player.onEvent(PlayerEvent.Close)
        engine.stop()
        playlist = null
        episodes.value = null
        fullScreen = false
        screen = Screen.Home
    }

    fun chooseLanguage(choice: LanguageChoice) {
        settings.setLanguageChoice(choice)
        languageChoice = choice
    }
}
