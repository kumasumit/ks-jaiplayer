package com.ks.jaiplayer.tvweb

import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.events.KeyboardEvent

fun main() {
    val app = App()
    registerRemoteKeys()
    document.addEventListener("keydown", { event ->
        val key = remoteKey((event as KeyboardEvent).keyCode)
        if (key != null) {
            // A text field keeps the keys that edit it.
            val typing = document.activeElement?.tagName == "INPUT"
            if (!typing || (key != RemoteKey.Left && key != RemoteKey.Right)) event.preventDefault()
            app.screen?.key(key)
        }
    })
    document.addEventListener("visibilitychange", {
        (app.screen as? PlayerScreenWeb)?.background(document.asDynamic().hidden.unsafeCast<Boolean>())
    })
    window.addEventListener("pagehide", { (app.screen as? PlayerScreenWeb)?.background(true) })
    app.open(HomeScreen(app))
}
