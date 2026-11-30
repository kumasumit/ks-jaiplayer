package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.player.formatPlaybackTime
import com.ks.jaiplayer.plugins.resume.ResumePositions
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement

/** A screen: it draws itself into the app's element and takes the remote's keys. */
interface Screen {
    fun show()
    fun key(key: RemoteKey)
    fun hide() {}
}

class App {
    val root = document.getElementById("app")!!
    val video = document.getElementById("video")!!
    val positions = ResumePositions(BrowserStore)
    var texts = Texts(pickLanguage(BrowserStore.getString(LANGUAGE), window.navigator.language))
        private set
    private val stack = mutableListOf<Screen>()

    /** The screen shown now; an answer that arrives for another one is dropped. */
    val screen: Screen? get() = stack.lastOrNull()

    fun open(next: Screen) {
        screen?.hide()
        stack += next
        draw()
    }

    /** Back to the screen before, which kept its own focus; from the first one, out of the app. */
    fun back() {
        if (stack.size <= 1) return exitApp()
        stack.removeAt(stack.lastIndex).hide()
        draw()
    }

    fun draw() {
        document.documentElement?.setAttribute("lang", texts.language)
        root.clear()
        screen?.show()
    }

    /** The TV's language, then English, then Hindi, and round again. */
    fun chooseLanguage() {
        val next = when (BrowserStore.getString(LANGUAGE)) {
            null -> "en"
            "en" -> "hi"
            else -> null
        }
        BrowserStore.putString(LANGUAGE, next)
        texts = Texts(pickLanguage(next, window.navigator.language))
        draw()
    }

    fun languageName(): String {
        val choice = BrowserStore.getString(LANGUAGE)
        val key = if (choice == "en") "common.language.english" else if (choice == "hi") "common.language.hindi" else "common.language.system"
        return "${texts.get("common.language")}: ${texts.get(key)}"
    }

    private companion object {
        const val LANGUAGE = "language"
    }
}

/** A screen of rows to choose from. */
abstract class ListScreen(protected val app: App) : Screen {
    protected val rows = FocusRows()

    override fun key(key: RemoteKey) {
        when (key) {
            RemoteKey.Up, RemoteKey.Down, RemoteKey.Left, RemoteKey.Right -> rows.move(key)
            RemoteKey.Ok -> rows.activate()
            RemoteKey.Back -> app.back()
            else -> Unit
        }
    }
}

class HomeScreen(app: App) : ListScreen(app) {
    override fun show() {
        val texts = app.texts
        val page = element("div", "page", parent = app.root)
        element("span", "badge", texts.get("tv.beta"), element("h1", text = texts.get("app.name"), parent = page))
        val list = element("div", "list", parent = page)
        rows.clear()
        val actions = mutableListOf<Pair<HTMLElement, () -> Unit>>()
        if (FileSource.available) {
            actions += button(texts.get("tv.browse"), "small") to { app.open(BrowseScreen(app, null, app.texts.get("tv.browse"))) }
        }
        actions += button(texts.get("tv.openLink"), "small") to { app.open(LinkScreen(app)) }
        actions += button(app.languageName(), "small") to { app.chooseLanguage() }
        rows.add(list, actions)
        if (!FileSource.available) element("p", "note", texts.get("tv.noFiles"), list)
        val recent = app.positions.load()
        if (recent.isNotEmpty()) element("h2", text = texts.get("tv.continue"), parent = list)
        recent.take(8).forEach { entry ->
            val time = texts.get(
                "player.timeOf",
                "position" to formatPlaybackTime(entry.positionMs),
                "duration" to formatPlaybackTime(entry.durationMs),
            )
            rows.add(list, listOf(button("${entry.title}  ·  $time") to {
                app.open(PlayerScreenWeb(app, listOf(TvEntry(entry.title, entry.uri, entry.uri)), 0, emptyList()))
            }))
        }
        rows.show()
    }
}

/** A folder of the TV or a USB drive; with no [path], the places to start from. */
class BrowseScreen(app: App, private val path: String?, private val title: String) : ListScreen(app) {
    private var entries: List<TvEntry>? = null
    private var loading = false
    private var failed = false

    override fun show() {
        val page = element("div", "page", parent = app.root)
        element("h1", text = title, parent = page)
        val list = element("div", "list", parent = page)
        rows.clear()
        // Subtitle files are kept for the player but not listed.
        val shown = entries?.let { all -> if (path == null) all else browsable(all) }
        when {
            failed -> {
                element("p", "note warn", app.texts.get("browse.noAccess"), list)
                rows.add(list, listOf(button(app.texts.get("common.retry"), "small") to {
                    failed = false
                    app.draw()
                }))
            }
            shown == null -> {
                element("p", "note", app.texts.get("common.loading"), list)
                load()
            }
            shown.isEmpty() -> element("p", "note", app.texts.get("home.noMedia", "name" to title), list)
            else -> shown.forEach { entry ->
                val label = (if (entry.isFolder) "▸ " else "") + entry.name
                rows.add(list, listOf(button(label) to { choose(entry) }))
            }
        }
        rows.show()
    }

    private fun choose(entry: TvEntry) {
        if (entry.isFolder) {
            app.open(BrowseScreen(app, entry.path, entry.name))
        } else {
            val all = entries.orEmpty()
            val episodes = episodesOf(all)
            app.open(PlayerScreenWeb(app, episodes, episodes.indexOf(entry).coerceAtLeast(0), all))
        }
    }

    private fun load() {
        if (loading) return
        loading = true
        fun loaded(result: List<TvEntry>?) {
            loading = false
            if (result == null) failed = true else entries = result
            if (app.screen === this) app.draw()
        }
        // After this drawing is done: an answer may come at once.
        window.setTimeout({
            if (path == null) FileSource.roots(app.texts) { loaded(it) } else FileSource.list(path) { loaded(it) }
        }, 0)
    }
}

/** A video from the network, with a subtitle file's link if wanted. */
class LinkScreen(app: App) : ListScreen(app) {
    private var link = ""
    private var subtitle = ""
    private var bad = false

    override fun show() {
        val texts = app.texts
        val page = element("div", "page", parent = app.root)
        element("h1", text = texts.get("tv.openLink"), parent = page)
        val list = element("div", "list", parent = page)
        rows.clear()
        element("h2", text = texts.get("tv.link.video"), parent = list)
        rows.add(list, listOf(field(link) { link = it } to {}))
        element("h2", text = texts.get("tv.link.subtitle"), parent = list)
        rows.add(list, listOf(field(subtitle) { subtitle = it } to {}))
        if (bad) element("p", "note warn", texts.get("tv.link.bad"), list)
        rows.add(list, listOf(button(texts.get("player.play"), "small") to { play() }))
        rows.show()
    }

    private fun field(value: String, changed: (String) -> Unit): HTMLInputElement {
        val input = element("input", "item") as HTMLInputElement
        input.type = "url"
        input.value = value
        input.addEventListener("input", { changed(input.value) })
        return input
    }

    private fun play() {
        val url = networkLink(link)
        val extra = if (subtitle.isBlank()) null else networkLink(subtitle)
        bad = url == null || (subtitle.isNotBlank() && extra == null)
        if (url == null || bad) return app.draw()
        val files = listOfNotNull(extra?.let { TvEntry(linkTitle(it), it, it) })
        app.open(PlayerScreenWeb(app, listOf(TvEntry(linkTitle(url), url, url)), 0, files, allSubtitles = true))
    }

    override fun key(key: RemoteKey) {
        // While typing, the arrows and OK belong to the field; Back leaves it.
        val typing = document.activeElement as? HTMLInputElement
        if (typing != null && key != RemoteKey.Up && key != RemoteKey.Down) {
            if (key == RemoteKey.Back || key == RemoteKey.Ok) typing.blur()
            return
        }
        super.key(key)
    }
}
