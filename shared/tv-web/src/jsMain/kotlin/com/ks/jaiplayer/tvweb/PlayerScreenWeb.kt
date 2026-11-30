package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.player.formatPlaybackTime
import com.ks.jaiplayer.player.formatSpeed
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement
import kotlin.js.Date

private const val CONTROLS_MS = 5_000
private const val SAVE_EVERY_MS = 10_000.0

/**
 * Plays [items] from [index]: the media of one folder, one after another. [files] holds the
 * subtitle files that may belong to them; with [allSubtitles] every one is offered.
 */
class PlayerScreenWeb(
    private val app: App,
    private val items: List<TvEntry>,
    private var index: Int,
    private val files: List<TvEntry>,
    private val allSubtitles: Boolean = false,
) : Screen, PlayerListener {
    private var player: TvPlayer? = null
    private val rows = FocusRows()
    private val menuRows = FocusRows()
    private var controls = false
    private var menu: Menu? = null
    private var ready = false
    private var wasPaused = false
    private var problem: String? = null
    private var speed = 1f
    private var hideTimer = 0
    private var cueTimer = 0
    private var savedAt = 0.0
    private var cues: List<Cue> = emptyList()
    private var cueText = ""
    private var subtitleFile: TvEntry? = null
    private var lastFocus: Focus? = null

    private var bar: HTMLElement? = null
    private var time: HTMLElement? = null
    private var line: HTMLElement? = null

    private enum class Menu { Audio, Subtitles, Speed }

    private val item get() = items[index]
    private val texts get() = app.texts

    override fun show() {
        document.body?.classList?.add("playing")
        if (!(tv == Tv.Tizen && hasAvPlay())) document.body?.classList?.add("html5")
        if (player == null) start() else draw()
    }

    override fun hide() {
        save()
        window.clearTimeout(hideTimer)
        window.clearTimeout(cueTimer)
        player?.close()
        player = null
        keepScreenOn(false)
        document.body?.classList?.remove("playing", "html5")
    }

    private fun start() {
        player?.close()
        window.clearTimeout(hideTimer)
        window.clearTimeout(cueTimer)
        ready = false
        wasPaused = false
        controls = false
        menu = null
        problem = null
        lastFocus = null
        cues = emptyList()
        cueText = ""
        subtitleFile = null
        val next = createPlayer(app.video, this)
        player = next
        keepScreenOn(true)
        draw()
        next.open(item.url, app.positions.get(item.url)?.positionMs ?: 0)
    }

    private fun jump(to: Int) {
        if (to !in items.indices) return
        save()
        index = to
        start()
    }

    private fun save() {
        val p = player ?: return
        if (ready && p.durationMs > 0) app.positions.record(item.url, item.name, p.positionMs, p.durationMs, Date.now().toLong())
        savedAt = Date.now()
    }

    fun background(hidden: Boolean) {
        if (hidden) {
            save()
            player?.suspend()
        } else {
            player?.restore()
        }
    }

    // ---- Drawing ----------------------------------------------------------------------------

    private fun draw() {
        app.root.clear()
        rows.clear()
        line = element("div", if (controls) "subtitle raised" else "subtitle", cueText, app.root)
        val message = problem ?: if (!ready) texts.get("tv.loading") else null
        if (message != null) element("div", "centre", message, app.root)
        bar = null
        time = null
        if (!controls && problem == null) return
        element("div", "top", item.name, app.root)
        val osd = element("div", "osd", parent = app.root)
        bar = element("div", parent = element("div", "bar", parent = osd))
        time = element("p", "note", parent = osd)
        val p = player
        val buttons = mutableListOf<Pair<HTMLElement, () -> Unit>>()
        var playAt = 0
        fun add(text: String, action: () -> Unit) {
            buttons += button(text, "small") to action
        }
        if (problem != null) {
            add(texts.get("common.retry")) { start() }
            add(texts.get("player.close")) { app.back() }
        } else if (p != null) {
            if (index > 0) add("⏮") { jump(index - 1) }
            add("−10") { seek(-SEEK_STEP_MS) }
            playAt = buttons.size
            add(texts.get(if (p.paused) "player.play" else "common.pause")) { toggle() }
            add("+10") { seek(SEEK_STEP_MS) }
            if (index < items.lastIndex) add("⏭") { jump(index + 1) }
            if (p.audioTracks().size > 1) add(texts.get("player.audio")) { openMenu(Menu.Audio) }
            if (p.subtitleTracks().isNotEmpty() || subtitleFiles().isNotEmpty()) add(texts.get("player.subtitles")) { openMenu(Menu.Subtitles) }
            if (p.speeds.size > 1) add("${texts.get("player.speed")} ${formatSpeed(speed)}") { openMenu(Menu.Speed) }
        }
        rows.add(osd, buttons)
        // The focus starts on Play, or on Retry after an error.
        rows.show(lastFocus ?: Focus(0, playAt))
        progress()
        drawMenu()
    }

    private fun drawMenu() {
        val open = menu ?: return
        val p = player ?: return
        val box = element("div", "menu", parent = app.root)
        menuRows.clear()
        var selected = 0
        var count = 0
        fun choice(text: String, on: Boolean, action: () -> Unit) {
            if (on) selected = count
            count++
            menuRows.add(box, listOf(button((if (on) "● " else "○ ") + text) to {
                menu = null
                action()
                draw()
                keepControls()
            }))
        }
        fun name(t: Track, n: Int) = t.language.ifEmpty { texts.get("player.track", "number" to n + 1) }
        when (open) {
            Menu.Audio -> p.audioTracks().forEachIndexed { n, t -> choice(name(t, n), t.selected) { p.selectAudio(t.id) } }
            Menu.Subtitles -> {
                val tracks = p.subtitleTracks()
                choice(texts.get("player.subtitlesOff"), subtitleFile == null && tracks.none { it.selected }) { useSubtitles(null, null) }
                tracks.forEachIndexed { n, t -> choice(name(t, n), t.selected && subtitleFile == null) { useSubtitles(t.id, null) } }
                subtitleFiles().forEach { f ->
                    choice(texts.get("tv.subtitleFile", "name" to f.name), f == subtitleFile) { useSubtitles(null, f) }
                }
            }
            Menu.Speed -> p.speeds.forEach { s ->
                choice(if (s == 1f) texts.get("player.speedNormal") else formatSpeed(s), s == speed) {
                    speed = s
                    p.setSpeed(s)
                }
            }
        }
        menuRows.show(Focus(selected, 0))
    }

    private fun subtitleFiles(): List<TvEntry> = if (allSubtitles) files else sidecarSubtitles(item, files)

    private fun useSubtitles(track: Int?, file: TvEntry?) {
        player?.selectSubtitle(track)
        subtitleFile = file
        cues = emptyList()
        window.clearTimeout(cueTimer)
        subtitle("")
        if (file == null) return
        readText(file.url) { text ->
            if (subtitleFile != file || app.screen !== this) return@readText
            val read = text?.let { parseSubtitles(it) }.orEmpty()
            if (read.isEmpty()) {
                subtitleFile = null
                subtitle(texts.get("tv.subtitleBad"))
                cueTimer = window.setTimeout({ subtitle("") }, 4000)
            } else {
                cues = read
                onChange()
            }
        }
    }

    private fun subtitle(text: String) {
        cueText = text
        line?.textContent = text
    }

    private fun progress() {
        val p = player ?: return
        val length = p.durationMs
        val percent = if (length > 0) (p.positionMs * 100 / length).toInt().coerceIn(0, 100) else 0
        bar?.style?.width = "$percent%"
        time?.textContent = texts.get(
            "player.timeOf", "position" to formatPlaybackTime(p.positionMs), "duration" to formatPlaybackTime(length),
        )
    }

    // ---- Remote -----------------------------------------------------------------------------

    private fun toggle() {
        val p = player ?: return
        if (p.paused) p.play() else p.pause()
        showControls()
    }

    private fun seek(by: Long) {
        val p = player ?: return
        if (!ready) return
        p.seekTo(seekTarget(p.positionMs, by, p.durationMs))
        showControls()
    }

    private fun showControls() {
        if (controls) lastFocus = rows.focus
        controls = true
        draw()
        keepControls()
    }

    private fun hideControls() {
        controls = false
        menu = null
        lastFocus = null
        draw()
    }

    /** The controls go away after a few seconds of playing without a key. */
    private fun keepControls() {
        window.clearTimeout(hideTimer)
        hideTimer = window.setTimeout({
            if (menu == null && problem == null && player?.paused == false && app.screen === this) hideControls()
        }, CONTROLS_MS)
    }

    private fun openMenu(which: Menu) {
        lastFocus = rows.focus
        menu = which
        draw()
    }

    override fun key(key: RemoteKey) {
        if (problem != null) {
            when (key) {
                RemoteKey.Back, RemoteKey.Stop -> app.back()
                RemoteKey.Ok -> rows.activate()
                else -> rows.move(key)
            }
            return
        }
        if (controls) keepControls()
        when (playerCommand(key, controls, menu != null)) {
            PlayerCommand.TogglePlay -> toggle()
            PlayerCommand.Play -> player?.play()
            PlayerCommand.Pause -> {
                player?.pause()
                showControls()
            }
            PlayerCommand.SeekBack -> seek(-SEEK_STEP_MS)
            PlayerCommand.SeekForward -> seek(SEEK_STEP_MS)
            PlayerCommand.ShowControls -> showControls()
            PlayerCommand.HideControls -> hideControls()
            PlayerCommand.CloseMenu -> {
                menu = null
                draw()
            }
            PlayerCommand.MoveFocus -> if (menu != null) menuRows.move(key) else rows.move(key)
            PlayerCommand.Activate -> if (menu != null) menuRows.activate() else rows.activate()
            PlayerCommand.Exit -> app.back()
        }
    }

    // ---- The player -------------------------------------------------------------------------

    override fun onReady() {
        ready = true
        if (speed != 1f) player?.setSpeed(speed)
        showControls()
    }

    override fun onChange() {
        val p = player ?: return
        if (cues.isNotEmpty()) subtitle(subtitleAt(cues, p.positionMs))
        if (p.paused != wasPaused) {
            wasPaused = p.paused
            if (controls && menu == null) {
                lastFocus = rows.focus
                draw()
                keepControls()
            }
        }
        progress()
        if (Date.now() - savedAt > SAVE_EVERY_MS) save()
    }

    override fun onEnded() {
        save()
        if (index < items.lastIndex) jump(index + 1) else app.back()
    }

    override fun onError(problem: PlayerProblem) {
        this.problem = when (problem) {
            PlayerProblem.Network -> texts.get("error.network")
            PlayerProblem.Unsupported -> texts.get("error.unsupported", "name" to item.name)
            PlayerProblem.Other -> texts.get("error.cannotOpen", "name" to item.name)
        }
        menu = null
        lastFocus = null
        keepScreenOn(false)
        draw()
    }

    override fun onSubtitle(text: String, durationMs: Long) {
        if (subtitleFile != null) return
        window.clearTimeout(cueTimer)
        subtitle(text)
        if (durationMs in 1..60_000) cueTimer = window.setTimeout({ subtitle("") }, durationMs.toInt())
    }
}
