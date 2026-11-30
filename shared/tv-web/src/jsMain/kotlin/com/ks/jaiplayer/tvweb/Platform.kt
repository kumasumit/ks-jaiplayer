package com.ks.jaiplayer.tvweb

import com.ks.jaiplayer.settings.SettingsStore
import kotlinx.browser.localStorage
import kotlinx.browser.window
import org.w3c.xhr.XMLHttpRequest

/** The TV the app runs on; Browser is a computer's browser, for development. */
enum class Tv { Tizen, WebOs, Browser }

private fun hasTizen(): Boolean = js("typeof tizen !== 'undefined'") as Boolean
private fun hasWebOs(): Boolean = js("typeof webOSSystem !== 'undefined' || typeof PalmSystem !== 'undefined'") as Boolean
internal fun hasAvPlay(): Boolean = js("typeof webapis !== 'undefined' && !!webapis.avplay") as Boolean
internal val tizenApi: dynamic get() = js("tizen")
internal val webApis: dynamic get() = js("webapis")

val tv: Tv = when {
    hasTizen() -> Tv.Tizen
    hasWebOs() -> Tv.WebOs
    else -> Tv.Browser
}

/** Runs a TV API call that not every model has; a failure changes nothing. */
internal fun attempt(call: () -> Unit) {
    try {
        call()
    } catch (e: Throwable) {
        console.log("TV call failed")
    }
}

/** Asks Samsung TVs to send the media keys. */
fun registerRemoteKeys() {
    if (tv != Tv.Tizen) return
    listOf("MediaPlayPause", "MediaPlay", "MediaPause", "MediaStop", "MediaRewind", "MediaFastForward")
        .forEach { name -> attempt { tizenApi.tvinputdevice.registerKey(name) } }
}

/** Keeps a Samsung TV's screen saver off while a video plays. */
fun keepScreenOn(on: Boolean) {
    if (tv != Tv.Tizen) return
    attempt {
        val common = webApis.appcommon
        val state = if (on) common.AppCommonScreenSaverState.SCREEN_SAVER_OFF else common.AppCommonScreenSaverState.SCREEN_SAVER_ON
        common.setScreenSaver(state)
    }
}

/** Back on the first screen: leaves the app. */
fun exitApp() {
    when (tv) {
        Tv.Tizen -> attempt { tizenApi.application.getCurrentApplication().exit() }
        Tv.WebOs -> attempt { window.close() }
        Tv.Browser -> Unit
    }
}

object BrowserStore : SettingsStore {
    override fun getString(key: String): String? = localStorage.getItem(key)
    override fun putString(key: String, value: String?) {
        if (value == null) localStorage.removeItem(key) else attempt { localStorage.setItem(key, value) }
    }
}

private const val MAX_SUBTITLE_CHARS = 4_000_000

/** The text of the file or link at [url], or null. */
fun readText(url: String, done: (String?) -> Unit) {
    if (tv == Tv.Tizen && url.startsWith("file:")) {
        FileSource.readText(url, done)
        return
    }
    var answered = false
    fun answer(text: String?) {
        if (!answered) {
            answered = true
            done(text)
        }
    }
    try {
        val request = XMLHttpRequest()
        request.open("GET", url)
        request.asDynamic().timeout = 15000
        request.onload = {
            answer(request.responseText.takeIf { request.status.toInt() in 200..299 && it.length < MAX_SUBTITLE_CHARS })
        }
        request.onerror = { answer(null) }
        request.asDynamic().ontimeout = { answer(null) }
        request.send()
    } catch (e: Throwable) {
        answer(null)
    }
}
