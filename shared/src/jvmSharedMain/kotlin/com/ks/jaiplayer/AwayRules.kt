package com.ks.jaiplayer

/** Long enough for picture-in-picture to have taken over after Home on a phone. */
internal const val NOT_TOP_PAUSE_MS = 700L

/** A quick look at the notification shade takes only the focus, and is over before this. */
internal const val NO_FOCUS_PAUSE_MS = 3_000L

/**
 * How long a video goes on after the app is taken out of use without being paused or stopped (the
 * app switcher, on some devices); null while it is in use.
 */
fun pauseDelayMs(topResumed: Boolean, focused: Boolean): Long? = when {
    !topResumed -> NOT_TOP_PAUSE_MS
    !focused -> NO_FOCUS_PAUSE_MS
    else -> null
}

/** Whether, that long after, it should pause: still out of use, and not on show beside or over others. */
fun outOfUse(topResumed: Boolean, focused: Boolean, pictureInPicture: Boolean, multiWindow: Boolean): Boolean =
    (!topResumed || !focused) && !pictureInPicture && !multiWindow
