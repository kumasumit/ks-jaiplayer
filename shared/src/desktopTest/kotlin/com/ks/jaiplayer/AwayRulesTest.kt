package com.ks.jaiplayer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AwayRulesTest {
    @Test fun inUseNothingHappens() = assertNull(pauseDelayMs(topResumed = true, focused = true))

    @Test fun anotherActivityOnTopPausesAlmostAtOnceAndTheShadeLater() {
        assertEquals(NOT_TOP_PAUSE_MS, pauseDelayMs(topResumed = false, focused = false))
        assertEquals(NO_FOCUS_PAUSE_MS, pauseDelayMs(topResumed = true, focused = false))
    }

    @Test fun aSmallOrSharedWindowGoesOn() {
        assertTrue(outOfUse(topResumed = false, focused = false, pictureInPicture = false, multiWindow = false))
        assertFalse(outOfUse(topResumed = false, focused = false, pictureInPicture = true, multiWindow = false))
        assertFalse(outOfUse(topResumed = true, focused = false, pictureInPicture = false, multiWindow = true))
    }
}
