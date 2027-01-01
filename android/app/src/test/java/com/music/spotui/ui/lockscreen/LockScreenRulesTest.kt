/*
 * Spotishit - an open music player framework.
 * Copyright (C) 2026 Spotishit contributors. Portions are derived from the
 * upstream projects listed in NOTICE.md, whose authors retain their copyright.
 *
 * This file is part of Spotishit and is distributed under the terms of the
 * GNU Affero General Public License version 3. See LICENSE and NOTICE.md in
 * the project root. Spotishit is not affiliated with, endorsed by, or
 * sponsored by any music streaming service.
 */
package com.music.spotui.ui.lockscreen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The lock screen player stands over the keyguard, so when it may appear is decided here rather
 * than in the activity: these are the cases that decide it.
 */
class LockScreenRulesTest {

    @Test
    fun nothingShowsUntilItIsTurnedOnAndThePhoneAllowsIt() {
        assertFalse("setting off", LockScreenRules.wanted(enabled = false, granted = true))
        assertFalse("overlay access missing", LockScreenRules.wanted(enabled = true, granted = false))
        assertTrue(LockScreenRules.wanted(enabled = true, granted = true))
    }

    @Test
    fun screenOffDrawsItOnlyWhileSomethingPlays() {
        assertTrue(LockScreenRules.showOnScreenOff(wanted = true, playing = true))
        assertFalse("paused", LockScreenRules.showOnScreenOff(wanted = true, playing = false))
        assertFalse("not allowed", LockScreenRules.showOnScreenOff(wanted = false, playing = true))
    }

    @Test
    fun screenOnCoversALockTheScreenOffMissed() {
        assertTrue(
            LockScreenRules.showOnScreenOn(
                wanted = true,
                playing = true,
                dismissedWhileLocked = false,
                alreadyVisible = false,
                keyguardLocked = true,
            ),
        )
    }

    @Test
    fun anAppThatWasInTheBackgroundBeforeLockingStillGetsThePlayer() {
        // BitChord issue #2694: nothing in the rule asks whether Spotishit was on screen. The
        // receiver lives in the playback service, so a backgrounded app locks the same way.
        assertTrue(
            LockScreenRules.showOnScreenOn(
                wanted = true,
                playing = true,
                dismissedWhileLocked = false,
                alreadyVisible = false,
                keyguardLocked = true,
            ),
        )
    }

    @Test
    fun nothingIsPutBackThatTheListenerPutAway() {
        assertFalse(
            "swiped away while locked",
            LockScreenRules.showOnScreenOn(
                wanted = true,
                playing = true,
                dismissedWhileLocked = true,
                alreadyVisible = false,
                keyguardLocked = true,
            ),
        )
        assertFalse(
            "already up",
            LockScreenRules.showOnScreenOn(
                wanted = true,
                playing = true,
                dismissedWhileLocked = false,
                alreadyVisible = true,
                keyguardLocked = true,
            ),
        )
    }

    @Test
    fun itDoesNotCoverAnUnlockedPhone() {
        assertFalse(
            LockScreenRules.showOnScreenOn(
                wanted = true,
                playing = true,
                dismissedWhileLocked = false,
                alreadyVisible = false,
                keyguardLocked = false,
            ),
        )
        assertFalse(LockScreenRules.staysWhileLocked(enabled = true, keyguardLocked = false))
        assertTrue(LockScreenRules.staysWhileLocked(enabled = true, keyguardLocked = true))
        assertFalse("turned off while up", LockScreenRules.staysWhileLocked(enabled = false, keyguardLocked = true))
    }
}
