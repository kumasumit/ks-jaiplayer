package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.player.playbackSpeeds
import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLVideoElement

/** An audio or subtitle track inside the video; [language] may be empty. */
data class Track(val id: Int, val language: String, val selected: Boolean = false)

enum class PlayerProblem { Network, Unsupported, Other }

interface PlayerListener {
    /** The video is open: its length and tracks are known and it starts playing. */
    fun onReady()
    fun onChange()
    fun onEnded()
    fun onError(problem: PlayerProblem)
    /** A line of the chosen subtitle track inside the video, shown for [durationMs]. */
    fun onSubtitle(text: String, durationMs: Long)
}

/** The TV's own player: AVPlay on Samsung, the video element on LG and in a browser. */
interface TvPlayer {
    val speeds: List<Float>
    val positionMs: Long
    val durationMs: Long
    val paused: Boolean
    fun open(url: String, startMs: Long)
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    fun setSpeed(speed: Float)
    fun audioTracks(): List<Track>
    fun selectAudio(id: Int)
    fun subtitleTracks(): List<Track>
    fun selectSubtitle(id: Int?)
    /** The app went to the background, or came back. */
    fun suspend()
    fun restore()
    fun close()
}

fun createPlayer(host: Element, listener: PlayerListener): TvPlayer =
    if (tv == Tv.Tizen && hasAvPlay()) AvPlayPlayer(host, listener) else Html5Player(host, listener)

class Html5Player(host: Element, private val listener: PlayerListener) : TvPlayer {
    private val video = document.createElement("video") as HTMLVideoElement
    private var startMs = 0L
    private var ready = false
    private var closed = false
    private var subtitle: Int? = null

    init {
        host.appendChild(video)
        on("loadedmetadata") {
            if (startMs > 0) video.currentTime = startMs / 1000.0
            ready = true
            listener.onReady()
        }
        listOf("timeupdate", "play", "pause", "ratechange", "waiting", "playing").forEach { on(it) { listener.onChange() } }
        on("ended") { listener.onEnded() }
        on("error") {
            val code = video.asDynamic().error?.code.unsafeCast<Int?>()
            listener.onError(if (code == 2) PlayerProblem.Network else if (code == 3 || code == 4) PlayerProblem.Unsupported else PlayerProblem.Other)
        }
    }

    // A closed player reports nothing: removing its source fires events too.
    private fun on(event: String, run: () -> Unit) = video.addEventListener(event, { if (!closed) run() })

    override val speeds get() = playbackSpeeds.filter { it in 0.5f..2f }
    override val positionMs get() = (video.currentTime * 1000).toLong()
    override val durationMs get() = video.duration.let { if (it.isNaN() || it.isInfinite()) 0L else (it * 1000).toLong() }
    override val paused get() = video.paused

    override fun open(url: String, startMs: Long) {
        this.startMs = startMs
        ready = false
        video.src = url
        play()
    }

    override fun play() {
        // Newer browsers answer with a promise that fails when playing is refused.
        val answer = video.asDynamic().play()
        if (answer != null) answer.then({ }, { })
    }

    override fun pause() = video.pause()
    override fun seekTo(ms: Long) {
        if (ready) video.currentTime = ms / 1000.0
    }

    override fun setSpeed(speed: Float) {
        video.asDynamic().playbackRate = speed.toDouble()
    }

    private fun list(name: String): List<dynamic> {
        val tracks = video.asDynamic()[name] ?: return emptyList()
        return (0 until tracks.length.unsafeCast<Int>()).map { tracks[it] }
    }

    override fun audioTracks() = list("audioTracks").mapIndexed { i, t -> Track(i, t.language.unsafeCast<String?>() ?: "", t.enabled == true) }
    override fun selectAudio(id: Int) = list("audioTracks").forEachIndexed { i, t -> t.enabled = i == id }

    override fun subtitleTracks() = list("textTracks").mapIndexed { i, t -> Track(i, t.language.unsafeCast<String?>() ?: "", i == subtitle) }

    override fun selectSubtitle(id: Int?) {
        subtitle = id
        list("textTracks").forEachIndexed { i, t ->
            // "hidden" keeps the cues coming; the app draws them like those of a subtitle file.
            t.mode = if (i == id) "hidden" else "disabled"
            val changed: () -> Unit = {
                val cues = t.activeCues
                val text = if (cues == null) "" else (0 until cues.length.unsafeCast<Int>())
                    .joinToString("\n") { n -> plainSubtitle(cues[n].text.unsafeCast<String>()) }
                listener.onSubtitle(text, 0)
            }
            t.oncuechange = if (i == id) changed else null
        }
    }

    override fun suspend() = pause()
    override fun restore() {}

    override fun close() {
        closed = true
        video.pause()
        video.removeAttribute("src")
        video.load()
        video.parentNode?.removeChild(video)
    }
}

class AvPlayPlayer(host: Element, private val listener: PlayerListener) : TvPlayer {
    private val av: dynamic = webApis.avplay
    private val surface = document.createElement("object").also {
        it.setAttribute("type", "application/avplayer")
        host.appendChild(it)
    }
    private var position = 0L
    private var length = 0L
    private var isPaused = false
    private var closed = false
    private var audio: Int? = null
    private var subtitle: Int? = null

    // AVPlay's trick speeds are whole numbers.
    override val speeds = listOf(1f, 2f)
    override val positionMs get() = position
    override val durationMs get() = length
    override val paused get() = isPaused

    override fun open(url: String, startMs: Long) {
        position = startMs
        try {
            av.open(url)
            val events: dynamic = js("({})")
            events.oncurrentplaytime = { ms: Int ->
                position = ms.toLong()
                listener.onChange()
            }
            events.onstreamcompleted = { listener.onEnded() }
            events.onerror = { type: dynamic -> listener.onError(problem(type)) }
            events.onsubtitlechange = { duration: dynamic, text: dynamic ->
                if (subtitle != null) listener.onSubtitle(plainSubtitle("$text"), "$duration".toLongOrNull() ?: 3000L)
            }
            av.setListener(events)
            // The screen in AVPlay's own units, whatever the panel's resolution.
            av.setDisplayRect(0, 0, 1920, 1080)
            val prepared: () -> Unit = {
                if (!closed) {
                    try {
                        length = av.getDuration().unsafeCast<Int>().toLong()
                        if (startMs > 0) av.seekTo(startMs.toInt())
                        av.play()
                        isPaused = false
                        // Subtitles stay off until one is chosen.
                        attempt { av.setSilentSubtitle(true) }
                        listener.onReady()
                    } catch (e: Throwable) {
                        listener.onError(PlayerProblem.Other)
                    }
                }
            }
            val failed: (dynamic) -> Unit = { error -> if (!closed) listener.onError(problem(error?.name ?: error)) }
            av.prepareAsync(prepared, failed)
        } catch (e: Throwable) {
            listener.onError(PlayerProblem.Other)
        }
    }

    private fun problem(error: dynamic): PlayerProblem {
        val name = "$error"
        return when {
            "CONNECTION" in name || "NETWORK" in name -> PlayerProblem.Network
            "NOT_SUPPORTED" in name || "UNSUPPORTED" in name -> PlayerProblem.Unsupported
            else -> PlayerProblem.Other
        }
    }

    override fun play() = attempt {
        av.play()
        isPaused = false
        listener.onChange()
    }

    override fun pause() = attempt {
        av.pause()
        isPaused = true
        listener.onChange()
    }

    override fun seekTo(ms: Long) = attempt {
        av.seekTo(ms.toInt())
        position = ms
        listener.onChange()
    }

    override fun setSpeed(speed: Float) = attempt { av.setSpeed(speed.toInt()) }

    private fun tracks(type: String, chosen: Int?): List<Track> = try {
        av.getTotalTrackInfo().unsafeCast<Array<dynamic>>().filter { it.type == type }.mapIndexed { n, info ->
            val id = info.index.unsafeCast<Int>()
            val language = try {
                val extra: dynamic = JSON.parse<dynamic>(info.extra_info.unsafeCast<String>())
                (extra.language ?: extra.track_lang ?: "").unsafeCast<String>()
            } catch (e: Throwable) {
                ""
            }
            Track(id, language.trim(), if (chosen == null) type == "AUDIO" && n == 0 else id == chosen)
        }
    } catch (e: Throwable) {
        emptyList()
    }

    override fun audioTracks() = tracks("AUDIO", audio)
    override fun selectAudio(id: Int) = attempt {
        av.setSelectTrack("AUDIO", id)
        audio = id
    }

    override fun subtitleTracks() = tracks("TEXT", subtitle ?: -1)
    override fun selectSubtitle(id: Int?) = attempt {
        subtitle = id
        av.setSilentSubtitle(id == null)
        if (id != null) av.setSelectTrack("TEXT", id)
    }

    override fun suspend() = attempt { av.suspend() }
    override fun restore() = attempt {
        av.restore()
        if (isPaused) av.pause()
    }

    override fun close() {
        closed = true
        attempt { av.stop() }
        attempt { av.close() }
        surface.parentNode?.removeChild(surface)
    }
}
