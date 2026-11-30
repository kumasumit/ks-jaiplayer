package com.ks.jaiplayer

/*
 * Leaving the player on Android (KS-Suite playback-ui U2g). A video pauses as soon as the window
 * loses the focus: the app switcher, Home without picture-in-picture, the notification shade.
 * When only the focus was gone (the shade), it plays on by itself once the shade closes. With
 * picture-in-picture, Home moves it into the small window, where it keeps playing. The volume keys
 * and panel take no focus.
 */

/** Rides out the focus flicker of a starting activity; picture-in-picture shows itself sooner. */
internal const val NO_FOCUS_PAUSE_MS = 200L

/**
 * Another activity is on top but the window still has the focus. Home and the app switcher end in a
 * focus loss; a swipe still under the finger must not stop picture-in-picture from taking over.
 */
internal const val NOT_TOP_PAUSE_MS = 2_000L

/** What the activity is told about its place on the screen, and whether a video it paused plays on. */
class AwayRules {
    private var resumed = false
    private var topResumed = true
    private var focused = true
    private var coveredOnly = false

    /** The video was paused here and may still play on: back in view, or in picture-in-picture. */
    var held = false
        private set

    private val inUse get() = topResumed && focused

    fun onResumed(value: Boolean) {
        resumed = value
        if (!value) coveredOnly = false
    }

    fun onTopResumed(value: Boolean) {
        topResumed = value
        if (!value) coveredOnly = false
    }

    fun onFocus(value: Boolean) {
        focused = value
    }

    /** The screen is gone: what was paused stays paused. */
    fun onStopped() {
        held = false
        coveredOnly = false
    }

    /** How long to wait before pausing; null while the app is in use. */
    fun pauseDelayMs(): Long? = when {
        !focused -> NO_FOCUS_PAUSE_MS
        !topResumed -> NOT_TOP_PAUSE_MS
        else -> null
    }

    /** Whether, that long after, a playing video pauses: still out of use, not on show beside or over others. */
    fun shouldPause(pictureInPicture: Boolean, multiWindow: Boolean): Boolean = !inUse && !pictureInPicture && !multiWindow

    /** A playing video is being paused because of [shouldPause]. */
    fun paused() {
        held = true
        coveredOnly = resumed && topResumed
    }

    /** Back in use: true when the video plays on, which is only after something merely covered it. */
    fun takeResumeOnReturn(): Boolean {
        if (!inUse || !held) return false
        held = false
        return coveredOnly
    }

    /** Picture-in-picture took over: true when the video, paused on the way there, plays on in it. */
    fun takeResumeInPictureInPicture(): Boolean = held.also { held = false }
}
